package io.github.yashwanthkamireddi.skykeep.sync

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import uniffi.quince_mobile.AccountInterface
import uniffi.quince_mobile.DItem
import uniffi.quince_mobile.KCopy
import uniffi.quince_mobile.KKind
import uniffi.quince_mobile.KPhoto
import uniffi.quince_mobile.PSize

/**
 * Copies kept on the phone (#590), as iCloud for Windows keeps them on a PC, when the person
 * turns them on (off by default): each photo's and film's original inside the app
 * (filesDir/photos, the default: no other app reads it, and it moves to a new phone) or, if the
 * person chose so, in Pictures/DroiCloud, where the gallery and every app's picker find it. A
 * hidden photo's original is only ever kept inside the app, apart (filesDir/photos/hidden), and
 * leaves the gallery once it is hidden. Each iCloud Drive file goes in Download/DroiCloud, in its
 * folders. Shared storage is written through MediaStore as this app's own files, so no storage
 * permission is asked for.
 *
 * Kept up to date as iCloud changes: new photos after each Photos sync, Drive gone through every
 * few hours (Drive has no sync of its own here), a file changed in iCloud written again in
 * place, one moved or renamed moved with it. Never deleted from here: a copy stays when its photo
 * or file is deleted in iCloud, and one the person deletes on the phone is not made again (until
 * the setting is turned off and on, which brings every missing copy back). The engine keeps the
 * record of what was copied where (keep.rs), so nothing is copied twice.
 *
 * Its own WorkManager work, on Wi-Fi (or any unmetered network), never with the battery or
 * storage low, and never filling the phone: it stops with [SPARE_BYTES] still free. A run stops
 * after [BUDGET_MS], inside Android's ten minutes for a job, and the next carries on.
 */
object KeepCopies {
  private const val PREFS = "keep-copies"

  /** How long one run copies before it hands over to the next. */
  private const val BUDGET_MS = 9L * 60 * 1000

  /** How often a run comes on its own: iCloud Drive is gone through at most this often. */
  private const val EVERY_HOURS = 6L

  /** Room always left free on the phone: copies stop before they would take it. */
  private const val SPARE_BYTES = 2L shl 30

  /** Where the copies go, as MediaStore names folders. */
  private val PICTURES = "${android.os.Environment.DIRECTORY_PICTURES}/DroiCloud/"
  private val DOWNLOADS = "${android.os.Environment.DIRECTORY_DOWNLOADS}/DroiCloud/"

  /**
   * How a copy kept inside the app is recorded (in place of a MediaStore address): `internal:`,
   * then `normal/` or `hidden/` and the file's name, under [internalDir]'s parent. Relative, so
   * a copy brought over to a new phone is the same record there.
   */
  private const val INTERNAL = "internal:"

  /** Where a photo's original is kept: inside the app (the default) or in the phone's gallery. */
  enum class Place { App, Gallery }

  /** Where originals go now. Hidden photos are always kept inside the app, whatever this says. */
  fun place(context: Context): Place = if (prefs(context).getString("photos-place", null) == "gallery") Place.Gallery else Place.App

  /** Whether the person has chosen a place yet (asked the first time copies are turned on). */
  fun placeChosen(context: Context): Boolean = prefs(context).contains("photos-place")

  /** A place chosen: the copies already made are moved there by the next run, never fetched again. */
  fun setPlace(context: Context, place: Place) {
    prefs(context).edit().putString("photos-place", if (place == Place.Gallery) "gallery" else "app").commit()
    if (on(context, KKind.PHOTOS)) Work.scope.launch { now(context) }
  }

  /**
   * The app's own folders for originals, in its private storage (filesDir/photos/…): no other app
   * reads them, and only these, of all the app keeps, go to a new phone (data_extraction_rules).
   */
  fun internalDir(context: Context, hidden: Boolean): File = File(context.filesDir, if (hidden) "photos/hidden" else "photos/normal")

  private fun internalUri(hidden: Boolean, name: String) = "$INTERNAL${if (hidden) "hidden" else "normal"}/$name"

  /** The file a record names inside the app, or null when it names a MediaStore address. */
  private fun internalFile(context: Context, uri: String): File? =
    if (uri.startsWith(INTERNAL)) File(context.filesDir, "photos/${uri.removePrefix(INTERNAL)}") else null

  /** The original of photo `id` kept inside the app, if there is one: what the viewer reads first. */
  fun kept(context: Context, id: String): File? {
    val name = DriveFiles.keyOf(id)
    return listOf(false, true).map { File(internalDir(context, it), name) }.firstOrNull { it.isFile && it.length() > 0 }
  }

  private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

  private fun key(kind: KKind) = if (kind == KKind.PHOTOS) "photos" else "drive"

  fun on(context: Context, kind: KKind) = prefs(context).getBoolean(key(kind), false)

  /**
   * Turned on or off. Turned on, every copy the record has that is no longer on the phone is let
   * go of first, so the run makes it again: turning it on means every copy is there.
   */
  fun set(context: Context, kind: KKind, on: Boolean) {
    prefs(context).edit().putBoolean(key(kind), on).apply {
      if (on) putBoolean("recheck-${key(kind)}", true).putLong("drive-walked", 0)
    }.commit()
    schedule(context)
    if (on) Work.scope.launch { now(context) }
  }

  /** Why copying stopped, when the phone is too full to go on; null otherwise. */
  fun full(context: Context) = prefs(context).getBoolean("full", false)

  /** What the photo and film copies made here take on the phone: in the gallery by MediaStore's own count, and inside the app. */
  fun photosBytes(context: Context): Long {
    var sum = File(context.filesDir, "photos").walkTopDown().filter { it.isFile }.sumOf { it.length() }
    for (collection in listOf(images, videos)) {
      context.contentResolver.query(
        collection, arrayOf(MediaStore.MediaColumns.SIZE),
        "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?", arrayOf("$PICTURES%"), null,
      )?.use { c -> while (c.moveToNext()) sum += c.getLong(0) }
    }
    return sum
  }

  /** What Photos' thumbnails and previews take in the app's cache (they are fetched again when wanted). */
  fun cacheBytes(context: Context): Long =
    File(context.cacheDir, "photos").walkTopDown().filter { it.isFile }.sumOf { it.length() }

  /** The thumbnails and previews let go of. */
  fun clearCache(context: Context) {
    File(context.cacheDir, "photos").deleteRecursively()
  }

  /** About how much is still to copy: the sizes the library knows of the photos with no copy yet. */
  fun leftBytes(engine: AccountInterface): Long =
    engine.keepPhotosDue(50_000u, emptyList()).sumOf { it.size ?: 0L }

  /** The signed-in account's tag, from its phone account: what the work is named for. */
  private fun tag(context: Context): String? = currentAccount(context)?.let { Work.tagOf(context, it) }

  private fun constraints() = Constraints.Builder()
    .setRequiredNetworkType(NetworkType.UNMETERED)
    .setRequiresBatteryNotLow(true)
    .setRequiresStorageNotLow(true)
    .build()

  /** The work made to match the settings: a run every few hours while either is on; none when both are off. */
  fun schedule(context: Context) {
    val tag = tag(context) ?: return
    val manager = WorkManager.getInstance(context)
    if (!on(context, KKind.PHOTOS) && !on(context, KKind.DRIVE)) {
      for (kind in listOf("keep-copies", "keep-copies-every")) manager.cancelUniqueWork(Work.name(kind, tag))
      return
    }
    val every = PeriodicWorkRequestBuilder<KeepCopiesWorker>(EVERY_HOURS, TimeUnit.HOURS)
      .setInputData(workDataOf("tag" to tag))
      .setConstraints(constraints())
      .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
      .addTag(Work.accountTag(tag))
      .build()
    manager.enqueueUniquePeriodicWork(Work.name("keep-copies-every", tag), ExistingPeriodicWorkPolicy.UPDATE, every)
  }

  /** A run as soon as the conditions allow (after a Photos sync, a setting turned on), once more after one running now. */
  suspend fun now(context: Context) {
    if (!on(context, KKind.PHOTOS) && !on(context, KKind.DRIVE)) return
    val tag = tag(context) ?: return
    val request = OneTimeWorkRequestBuilder<KeepCopiesWorker>()
      .setInputData(workDataOf("tag" to tag))
      .setConstraints(constraints())
      .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
      .addTag(Work.accountTag(tag))
      .build()
    Work.enqueueOnceMore(context, Work.name("keep-copies", tag), request)
  }

  /** One run at a time, whichever work started it. */
  internal val lane = Mutex()

  /** How a run ended. */
  enum class Ended {
    /** Everything there is to copy is copied. */
    Done,

    /** Out of time, or Android asked the work to stop: the next run carries on. */
    More,

    /** Left Wi-Fi: carried on once back on it. */
    Offline,

    /** The phone is nearly full: nothing more until there is room (a later run looks again). */
    Full,
  }

  /** On a network that costs nothing per byte. */
  private fun unmetered(context: Context): Boolean {
    val cm = context.getSystemService(android.net.ConnectivityManager::class.java) ?: return false
    return cm.activeNetwork != null && !cm.isActiveNetworkMetered
  }

  private class Budget(val until: Long, val stopped: () -> Boolean, val online: () -> Boolean) {
    fun out() = SystemClock.elapsedRealtime() >= until || stopped()

    /** Room for `size` more bytes (unknown: as much as a large photo) with [SPARE_BYTES] left over. */
    fun room(size: Long?): Boolean {
      @Suppress("DEPRECATION")
      val free = android.os.StatFs(android.os.Environment.getExternalStorageDirectory().path).availableBytes
      return free - (size ?: (64L shl 20)) > SPARE_BYTES
    }

    /** Why the loop must stop before the next copy, or null to go on. */
    fun stop(size: Long?): Ended? = when {
      out() -> Ended.More
      !online() -> Ended.Offline
      !room(size) -> Ended.Full
      else -> null
    }
  }

  /**
   * One run: photos first (the newest first), then iCloud Drive when it is due. `online`: whether
   * copying may go on over the network the phone is on now.
   */
  fun run(context: Context, engine: AccountInterface, until: Long, stopped: () -> Boolean, online: () -> Boolean = { unmetered(context) }): Ended {
    val budget = Budget(until, stopped, online)
    val p = prefs(context)
    val photos = if (on(context, KKind.PHOTOS)) keepPhotos(context, engine, budget) else Ended.Done
    val drive = if (photos == Ended.Done && on(context, KKind.DRIVE)) keepDrive(context, engine, budget) else photos
    p.edit().putBoolean("full", drive == Ended.Full).apply()
    return drive
  }

  /** The copies made here still on the phone, in `collection` under `folder`: each one's address, with where it is now. */
  private fun owned(resolver: ContentResolver, collection: Uri, folder: String): Map<String, Placed> {
    val out = HashMap<String, Placed>()
    resolver.query(
      collection,
      arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.RELATIVE_PATH, MediaStore.MediaColumns.DISPLAY_NAME),
      "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?", arrayOf("$folder%"), null,
    )?.use { c ->
      while (c.moveToNext()) out[ContentUris.withAppendedId(collection, c.getLong(0)).toString()] = Placed(c.getString(1) ?: "", c.getString(2) ?: "")
    }
    return out
  }

  private data class Placed(val folder: String, val name: String)

  private val images get() = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
  private val videos get() = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
  private val downloads get() = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

  /** Copies the record has that the phone no longer does, let go of (once, after the setting is turned on). */
  private fun recheck(context: Context, engine: AccountInterface, kind: KKind, here: Set<String>) {
    val p = prefs(context)
    val flag = "recheck-${key(kind)}"
    if (!p.getBoolean(flag, false)) return
    // A copy inside the app is there when its file is; one in shared storage when MediaStore lists it.
    val gone = engine.keepCopies(kind).filter { c -> internalFile(context, c.uri)?.isFile?.not() ?: (c.uri !in here) }.map { it.item }
    if (gone.isNotEmpty()) engine.keepForget(kind, gone)
    p.edit().putBoolean(flag, false).apply()
  }

  private fun keepPhotos(context: Context, engine: AccountInterface, budget: Budget): Ended {
    val resolver = context.contentResolver
    recheck(context, engine, KKind.PHOTOS, owned(resolver, images, PICTURES).keys + owned(resolver, videos, PICTURES).keys)
    // Moves first: a photo hidden since its copy was made leaves the gallery before anything new is fetched.
    relocate(context, engine, budget)?.let { return it }
    keepDue(context, engine, budget, hidden = false) { skip -> engine.keepPhotosDue(25u, skip) }?.let { return it }
    return keepDue(context, engine, budget, hidden = true) { skip -> engine.keepHiddenDue(25u, skip) } ?: Ended.Done
  }

  /** The photos `due` lists copied, a batch at a time, until none are left (null) or the run must stop. */
  private fun keepDue(context: Context, engine: AccountInterface, budget: Budget, hidden: Boolean, due: (List<String>) -> List<KPhoto>): Ended? {
    // Photos that couldn't be copied this run (no original at Apple, a moment's failure): left for the next.
    val skip = ArrayList<String>()
    while (true) {
      val batch = due(skip)
      if (batch.isEmpty()) return null
      for (photo in batch) {
        budget.stop(photo.size)?.let { return it }
        val copied = try {
          copyPhoto(context, engine, photo, hidden)
        } catch (x: Exception) {
          if (!x.fromEngine() && x !is java.io.IOException && x !is IllegalStateException && x !is SecurityException) throw x
          android.util.Log.w("DroiCloud", "A photo's copy wasn't made this time: ${x.javaClass.simpleName}")
          false
        }
        if (!copied) skip += photo.id
      }
    }
  }

  /**
   * The photo's original fetched into the cache, then put where it belongs (inside the app when
   * hidden or so chosen, else Pictures/DroiCloud), then recorded. One already there with no
   * record (brought over from another phone, or this app's own after its library was removed)
   * is taken as it is, not fetched again.
   */
  private fun copyPhoto(context: Context, engine: AccountInterface, photo: KPhoto, hidden: Boolean): Boolean {
    if (hidden || place(context) == Place.App) {
      val target = File(internalDir(context, hidden), DriveFiles.keyOf(photo.id))
      val whole = target.isFile && target.length() > 0 && (photo.size == null || target.length() == photo.size)
      if (!whole) {
        val staged = staged(context, photo.id)
        try {
          if (!engine.photoFile(photo.id, PSize.ORIGINAL, staged.path)) return false
          target.parentFile?.mkdirs()
          // The cache and the app's files are on one disk: a rename, so the file appears whole.
          if (!staged.renameTo(target)) staged.copyTo(target, overwrite = true)
        } finally {
          staged.delete()
        }
      }
      engine.keepDone(KKind.PHOTOS, photo.id, internalUri(hidden, target.name), target.length(), null)
      return true
    }
    val name = publicName(photo.name)
    val collection = if (photo.video) videos else images
    found(context.contentResolver, collection, name, photo.size)?.let {
      engine.keepDone(KKind.PHOTOS, photo.id, it.toString(), photo.size ?: 0, null)
      return true
    }
    val staged = staged(context, photo.id)
    try {
      if (!engine.photoFile(photo.id, PSize.ORIGINAL, staged.path)) return false
      val uri = insert(context.contentResolver, collection, PICTURES, name, mimeOf(name, photo.video), staged, photo.takenAt * 1000)
      engine.keepDone(KKind.PHOTOS, photo.id, uri.toString(), staged.length(), null)
      return true
    } finally {
      staged.delete()
    }
  }

  /**
   * A copy of this name and size already in Pictures/DroiCloud, made before the record of it was
   * lost (the library removed, or the app installed again, when Android lets it read the photos).
   */
  private fun found(resolver: ContentResolver, collection: Uri, name: String, size: Long?): Uri? {
    if (size == null) return null
    return resolver.query(
      collection, arrayOf(MediaStore.MediaColumns._ID),
      "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.SIZE} = ?",
      arrayOf(PICTURES, name, size.toString()), null,
    )?.use { c -> if (c.moveToFirst()) ContentUris.withAppendedId(collection, c.getLong(0)) else null }
  }

  private enum class Where { App, Hidden, Gallery }

  private fun whereOf(uri: String) = when {
    uri.startsWith("${INTERNAL}hidden/") -> Where.Hidden
    uri.startsWith(INTERNAL) -> Where.App
    else -> Where.Gallery
  }

  /**
   * Every copy moved to where it belongs now: a hidden photo's inside the app, apart; the rest
   * where the person chose. Moved, never fetched again: written whole in the new place,
   * recorded, and only then taken from the old one, so a run cut short loses nothing.
   */
  private fun relocate(context: Context, engine: AccountInterface, budget: Budget): Ended? {
    val hidden = engine.keepHiddenCopies().toHashSet()
    val gallery = place(context) == Place.Gallery
    for (copy in engine.keepCopies(KKind.PHOTOS)) {
      val want = when {
        copy.item in hidden -> Where.Hidden
        gallery -> Where.Gallery
        else -> Where.App
      }
      if (whereOf(copy.uri) == want) continue
      if (budget.out()) return Ended.More
      if (!budget.room(null)) return Ended.Full
      try {
        move(context, engine, copy, want)
      } catch (x: Exception) {
        if (!x.fromEngine() && x !is java.io.IOException && x !is IllegalStateException && x !is SecurityException) throw x
        android.util.Log.w("DroiCloud", "A photo's copy wasn't moved this time: ${x.javaClass.simpleName}")
      }
    }
    return null
  }

  private fun move(context: Context, engine: AccountInterface, copy: KCopy, to: Where) {
    val resolver = context.contentResolver
    val from = internalFile(context, copy.uri)
    val source = if (from == null) Uri.parse(copy.uri) else null
    val present = from?.isFile ?: runCatching { resolver.openFileDescriptor(source!!, "r")?.use { true } ?: false }.getOrDefault(false)
    // Deleted from where it was: let go of, so it is made again where it now belongs.
    if (!present) { engine.keepForget(KKind.PHOTOS, listOf(copy.item)); return }
    val uri: String
    val size: Long
    if (to == Where.Gallery) {
      val item = engine.photoItem(copy.item) ?: return
      val name = publicName(item.filename ?: "IMG_${copy.item.filter(Char::isLetterOrDigit).take(16)}.${if (item.video) "MOV" else "JPG"}")
      val made = insert(resolver, if (item.video) videos else images, PICTURES, name, mimeOf(name, item.video), from!!, item.takenAt * 1000)
      uri = made.toString()
      size = from.length()
    } else {
      val target = File(internalDir(context, to == Where.Hidden), DriveFiles.keyOf(copy.item)).also { it.parentFile?.mkdirs() }
      if (from != null) {
        // Between the app's own two folders: one disk, a rename.
        if (!from.renameTo(target)) from.copyTo(target, overwrite = true)
      } else {
        val part = File(target.path + ".part")
        try {
          (resolver.openInputStream(source!!) ?: throw java.io.IOException("not readable")).use { input -> part.outputStream().use { input.copyTo(it) } }
          if (!part.renameTo(target)) throw java.io.IOException("not moved")
        } finally {
          part.delete()
        }
      }
      uri = internalUri(to == Where.Hidden, target.name)
      size = target.length()
    }
    engine.keepDone(KKind.PHOTOS, copy.item, uri, size, null)
    // The old copy goes only once the new one is whole and recorded.
    if (from != null) from.delete()
    else runCatching { resolver.delete(source!!, null, null) }.onFailure {
      // Not this install's own file (made before the app was installed again): Android won't let it go unasked.
      android.util.Log.w("DroiCloud", "A gallery copy couldn't be removed: ${it.javaClass.simpleName}")
    }
  }

  /**
   * iCloud Drive gone through, folder by folder from the top, read fresh from Apple: each file
   * new to the phone copied, each changed in iCloud written again in place, each moved or
   * renamed moved with it. At most every few hours, unless the last walk was cut short.
   */
  private fun keepDrive(context: Context, engine: AccountInterface, budget: Budget): Ended {
    val p = prefs(context)
    val walked = p.getLong("drive-walked", 0)
    if (System.currentTimeMillis() - walked < TimeUnit.HOURS.toMillis(EVERY_HOURS) - TimeUnit.MINUTES.toMillis(15)) return Ended.Done
    val resolver = context.contentResolver
    val here = owned(resolver, downloads, DOWNLOADS)
    recheck(context, engine, KKind.DRIVE, here.keys)
    val records = engine.keepCopies(KKind.DRIVE).associateBy { it.item }
    val folders = ArrayDeque(listOf(engine.driveRoot() to DOWNLOADS))
    while (folders.isNotEmpty()) {
      budget.stop(0)?.let { return it }
      val (folder, at) = folders.removeFirst()
      for (item in engine.driveChildren(folder, true)) {
        if (item.folder) { folders += item.id to "$at${publicName(item.name)}/"; continue }
        budget.stop(item.size)?.let { return it }
        try {
          keepFile(context, engine, item, at, records[item.id], here)
        } catch (x: Exception) {
          if (!x.fromEngine() && x !is java.io.IOException && x !is IllegalStateException && x !is SecurityException) throw x
          android.util.Log.w("DroiCloud", "A Drive file's copy wasn't made this time: ${x.javaClass.simpleName}")
        }
      }
    }
    p.edit().putLong("drive-walked", System.currentTimeMillis()).apply()
    return Ended.Done
  }

  /** One Drive file kept: copied when new, written again when changed in iCloud, moved when moved. */
  private fun keepFile(context: Context, engine: AccountInterface, item: DItem, at: String, kept: KCopy?, here: Map<String, Placed>) {
    val resolver = context.contentResolver
    val name = publicName(item.name)
    if (kept == null) {
      val staged = staged(context, item.id)
      try {
        engine.driveDownload(item.id, staged.path)
        val uri = insert(resolver, downloads, at, name, mimeOf(name, false), staged, null)
        engine.keepDone(KKind.DRIVE, item.id, uri.toString(), staged.length(), item.etag)
      } finally {
        staged.delete()
      }
      return
    }
    // Deleted on the phone by the person: left deleted.
    val placed = here[kept.uri] ?: return
    val uri = Uri.parse(kept.uri)
    if (kept.version != item.etag) {
      val staged = staged(context, item.id)
      try {
        engine.driveDownload(item.id, staged.path)
        resolver.openOutputStream(uri, "wt")?.use { out -> staged.inputStream().use { it.copyTo(out) } } ?: throw java.io.IOException("not writable")
        engine.keepDone(KKind.DRIVE, item.id, kept.uri, staged.length(), item.etag)
      } finally {
        staged.delete()
      }
    }
    if (placed.folder != at || placed.name != name) {
      resolver.update(uri, ContentValues().apply {
        put(MediaStore.MediaColumns.RELATIVE_PATH, at)
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
      }, null, null)
    }
  }

  /**
   * A name from iCloud (its owner's, or whoever shared it) made one plain, visible name in shared
   * storage: no slash, never hidden (a leading dot), never empty.
   */
  private fun publicName(name: String): String = DriveFiles.safeName(name).trimStart('.').ifEmpty { "file" }

  /** Where a copy is fetched to before it goes into shared storage: the app's cache, emptied after. */
  private fun staged(context: Context, id: String): File =
    File(context.cacheDir, "keep/${DriveFiles.keyOf(id)}").also { it.parentFile?.mkdirs(); it.delete() }

  private fun mimeOf(name: String, video: Boolean): String =
    MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
      ?: if (video) "video/quicktime" else "application/octet-stream"

  /**
   * `file` copied into `collection` at `folder` as `name`: hidden from other apps (pending) until
   * it is whole, so no app ever opens half a copy; taken away again if the copy fails.
   */
  private fun insert(resolver: ContentResolver, collection: Uri, folder: String, name: String, mime: String, file: File, takenMs: Long?): Uri {
    val uri = resolver.insert(collection, ContentValues().apply {
      put(MediaStore.MediaColumns.DISPLAY_NAME, name)
      put(MediaStore.MediaColumns.MIME_TYPE, mime)
      put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
      put(MediaStore.MediaColumns.IS_PENDING, 1)
      takenMs?.let { put(MediaStore.MediaColumns.DATE_TAKEN, it) }
    }) ?: throw java.io.IOException("MediaStore made no entry")
    try {
      resolver.openOutputStream(uri, "w")?.use { out -> file.inputStream().use { it.copyTo(out) } } ?: throw java.io.IOException("not writable")
      resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
      return uri
    } catch (x: Exception) {
      runCatching { resolver.delete(uri, null, null) }
      throw x
    }
  }
}

/** One run of keeping copies, for the account it was asked for only. */
class KeepCopiesWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    val engine = io.github.yashwanthkamireddi.skykeep.Engine.account(applicationContext)
    // Signed out, or another Apple Account signed in since: nobody else's iCloud is copied here.
    val tag = inputData.getString("tag")
    if (tag == null || tag != engine.accountTag()) return Result.success()
    when (PhotoBackup.before(SessionEnded.ended(applicationContext, tag)) { withContext(Dispatchers.IO) { engine.ensureSession() } }) {
      PhotoBackup.Before.Send -> {}
      PhotoBackup.Before.Later -> return Result.retry()
      PhotoBackup.Before.Ended -> { SessionEnded.mark(applicationContext, tag); return Result.success() }
      PhotoBackup.Before.Stop -> return Result.success()
    }
    val until = SystemClock.elapsedRealtime() + 9L * 60 * 1000
    val ended = try {
      KeepCopies.lane.withLock {
        withContext(Dispatchers.IO) { KeepCopies.run(applicationContext, engine, until, { isStopped }) }
      }
    } catch (x: Exception) {
      // Apple out of reach mid-way (a Drive folder that couldn't be read): tried again later.
      if (!x.fromEngine()) throw x
      return Result.retry()
    }
    return when (ended) {
      KeepCopies.Ended.Done, KeepCopies.Ended.Full -> Result.success()
      KeepCopies.Ended.More -> { KeepCopies.now(applicationContext); Result.success() }
      KeepCopies.Ended.Offline -> Result.retry()
    }
  }
}
