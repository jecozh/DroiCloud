package io.github.yashwanthkamireddi.skykeep.ui

import androidx.compose.foundation.layout.height
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.text.format.DateFormat
import androidx.annotation.StringRes
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.sp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale as drawScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.util.lerp
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import io.github.yashwanthkamireddi.skykeep.Clock
import io.github.yashwanthkamireddi.skykeep.R
import io.github.yashwanthkamireddi.skykeep.sync.Outcome
import io.github.yashwanthkamireddi.skykeep.sync.PHOTOS_AUTHORITY
import io.github.yashwanthkamireddi.skykeep.sync.SendToIphone
import io.github.yashwanthkamireddi.skykeep.ui.theme.Palette
import io.github.yashwanthkamireddi.skykeep.ui.theme.mark
import java.io.File
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import uniffi.quince_mobile.Account
import uniffi.quince_mobile.AccountInterface
import uniffi.quince_mobile.EngineException
import uniffi.quince_mobile.PAlbum
import uniffi.quince_mobile.PFlag
import uniffi.quince_mobile.PIndex
import uniffi.quince_mobile.PLibrary
import uniffi.quince_mobile.PLibraryChoice
import uniffi.quince_mobile.PSharedAlbum
import uniffi.quince_mobile.PSize
import uniffi.quince_mobile.PView

/**
 * Thumbnails decoded, the most recently shown kept: a grid scrolls back without decoding again.
 * A sixth of what the app may hold (64 to 256 MB): 48 MB was a few screens, so a fast fling
 * pushed out what it had just shown and scrolling back decoded it all again.
 */
private val thumbs = object : LruCache<String, ImageBitmap>(
  (Runtime.getRuntime().maxMemory() / 6).coerceIn(64L * 1024 * 1024, 256L * 1024 * 1024).toInt(),
) {
  // What the picture really holds: a compact thumbnail is half a full one.
  override fun sizeOf(key: String, value: ImageBitmap) = value.asAndroidBitmap().allocationByteCount
}

/** A few pictures fetched at once: a grid flung fast asks for hundreds. */
private val fetching = Semaphore(6)

private fun syncPhotos(context: Context) {
  phoneAccount(context)?.let {
    ContentResolver.requestSync(it, PHOTOS_AUTHORITY, Bundle().apply {
      putBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, true)
      putBoolean(ContentResolver.SYNC_EXTRAS_EXPEDITED, true)
    })
  }
}

/** Where a photo's picture of a size is kept on the phone. */
private fun cached(context: Context, id: String, size: String): File =
  File(context.cacheDir, "photos/$size/${io.github.yashwanthkamireddi.skykeep.sync.DriveFiles.keyOf(id)}")

/**
 * A picture decoded no larger than `long` pixels on its long side. `compact` decodes it at two
 * bytes a pixel, not four: a thumbnail has no see-through parts and is too small to band, and
 * twice as many then fit in memory.
 */
private fun decode(file: File, long: Int, compact: Boolean = false): ImageBitmap? {
  val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
  BitmapFactory.decodeFile(file.path, bounds)
  if (bounds.outWidth <= 0) return null
  var sample = 1
  while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= long) sample *= 2
  return BitmapFactory.decodeFile(
    file.path,
    BitmapFactory.Options().apply {
      inSampleSize = sample
      if (compact) inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
    },
  )?.asImageBitmap()
}

/** A photo's thumbnail: decoded from memory, the phone's copy, or fetched once from Apple. */
private suspend fun thumbnail(context: Context, engine: AccountInterface, id: String, px: Int): ImageBitmap? {
  thumbs.get(id)?.let { return it }
  return withContext(Dispatchers.IO) {
    val file = cached(context, id, "thumb")
    // Only a fetch from Apple waits its turn: one already on the phone is decoded at once,
    // rather than queueing behind downloads of photos a fling has not shown yet.
    val ready = file.exists() || fetching.withPermit {
      runCatching { engine.photoFile(id, PSize.THUMB, file.path) }.getOrDefault(false)
    }
    if (ready) runCatching { decode(file, px.coerceAtLeast(120), compact = true) }.getOrNull() else null
  }?.also { thumbs.put(id, it) }
}

/**
 * The places Photos has besides the library, as the desktop's sidebar lists them. A view is named
 * by Apple's word in the person's language ([res]); an album by its own [name], or [res] when it
 * has none.
 */
private data class PhotoPlace(val key: String, @StringRes val res: Int, val icon: Int, val view: PView, val name: String? = null)

@Composable
private fun PhotoPlace.title(): String = name ?: stringResource(res)

private val PLACES = listOf(
  PhotoPlace("library", R.string.photos_library, R.drawable.ic_photos, PView.Library),
  PhotoPlace("favorites", R.string.photos_favorites, R.drawable.ic_heart, PView.Favorites),
  PhotoPlace("recents", R.string.photos_recents, R.drawable.ic_clock, PView.Recents),
  PhotoPlace("videos", R.string.photos_videos, R.drawable.ic_video, PView.Videos),
  PhotoPlace("screenshots", R.string.photos_screenshots, R.drawable.ic_screenshot, PView.Screenshots),
  PhotoPlace("panoramas", R.string.photos_panoramas, R.drawable.ic_panorama, PView.Panoramas),
  PhotoPlace("portrait", R.string.photos_portrait, R.drawable.ic_portrait, PView.Portrait),
  PhotoPlace("hidden", R.string.photos_hidden, R.drawable.ic_eye_off, PView.Hidden),
  PhotoPlace("deleted", R.string.recently_deleted, R.drawable.ic_trash, PView.RecentlyDeleted),
)

private fun placeOf(key: String, albums: List<PAlbum>, shared: List<PSharedAlbum>): PhotoPlace =
  PLACES.firstOrNull { it.key == key }
    ?: if (key.startsWith(QUERY)) PhotoPlace(key, R.string.action_search, R.drawable.ic_search, PView.Query(key.removePrefix(QUERY)))
    else if (key.startsWith(SHARED)) key.removePrefix(SHARED).let { zone ->
      PhotoPlace(key, R.string.photos_shared_album, R.drawable.ic_albums, PView.Shared(zone), shared.firstOrNull { it.zone == zone }?.title)
    } else key.removePrefix("album:").let { id -> PhotoPlace(key, R.string.photos_album, R.drawable.ic_albums, PView.Album(id), albums.firstOrNull { it.id == id }?.name) }

/** A shared album's key: other people's photos too, looked at and shared from here, never changed. */
// How many rows from the target the "back to newest" jump animates through, rather than crawling
// the whole library. Enough to read as a quick scroll, few enough to stay fast on thousands.
private const val RUN_IN_ROWS = 24

private const val SHARED = "shared:"

/** A search's key: the typed words after it. Search shows what the engine's photo index finds. */
private const val QUERY = "q:"

/** The library switcher's choices, in the desktop's words. */
private val LIBRARIES = listOf(PLibrary.BOTH to R.string.photos_both_libraries, PLibrary.PERSONAL to R.string.photos_personal_library, PLibrary.SHARED to R.string.photos_shared_library)

/** Height of the iCloud Photos Library's fixed top bar, below the status bar. */
private val LIBRARY_BAR = 92.dp

/** Height of the Search field's row, below the status bar. */
private val SEARCH_BAR = 68.dp

/**
 * A page's own filter (an album, Favorites…), as the iPhone's album filter: what of its photos
 * are shown, read from the index's marks (kind in the low two bits, 4 for a favorite).
 */
private enum class PageFilter(@StringRes val label: Int, val keep: (Int) -> Boolean) {
  All(R.string.photos_all_items, { true }),
  Favorites(R.string.photos_favorites, { it and 4 != 0 }),
  Photos(R.string.photos_photos, { it and 3 != 1 }),
  Videos(R.string.photos_videos, { it and 3 == 1 }),
}

/** The Library filter's real views: every one is a view the engine can actually show. */
private val FILTER_VIEWS = listOf(
  "library" to R.string.photos_library,
  "favorites" to R.string.photos_favorites,
  "videos" to R.string.photos_videos,
  "screenshots" to R.string.photos_screenshots,
  "panoramas" to R.string.photos_panoramas,
  "portrait" to R.string.photos_portrait,
  "hidden" to R.string.photos_hidden,
  "deleted" to R.string.recently_deleted,
)

/** One row of the grid: a month's heading, or a photo by its place in the index. */
private sealed interface Cell {
  data class Month(val label: String, val first: Int) : Cell
  data class Photo(val at: Int) : Cell

  /**
   * A row of photos kept in their own shapes (the aspect-ratio grid): their places in the index,
   * each one's width over height, and the row's height in dp. Every photo in it is as wide as its
   * shape makes it at that height, so a full row is exactly as wide as the screen.
   */
  data class Strip(val ats: List<Int>, val ratios: List<Float>, val height: Float) : Cell
}

/** What laying out rows of photos in their own shapes needs: the width to fill and the height to aim for, in dp. */
private class Justify(val widthDp: Float, val targetDp: Float)

/**
 * How the Library draws its photos, chosen in the filter menu's View Options: every one cropped
 * square (the default); the iPhone's Aspect Ratio Grid, as many a row as ever, each whole inside
 * its square; or Fill, rows that keep each photo's shape and run edge to edge.
 */
private enum class GridStyle(val key: String, @StringRes val label: Int) {
  Square("square", R.string.photos_grid_square),
  Fit("aspect", R.string.photos_aspect_grid),
  Fill("fill", R.string.photos_grid_fill),
}

/** A photo's width over its height, from the index (thousandths), held to shapes a cell can still show. */
private fun aspectOf(idx: PIndex, at: Int): Float = ((idx.aspects.getOrNull(at)?.toInt() ?: 1000) / 1000f).coerceIn(0.25f, 4f)

/** A month as the person's language writes it with its year: "October 2026", "Oktober 2026", "2026年10月". */
private fun monthYear(): DateTimeFormatter =
  DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMMy"), Locale.getDefault())

/**
 * What the Library's second line says about syncing, after its count ("1,614 items • Syncing"):
 * the short word `status`, and, when it is touched, the alert that says more (`title` and
 * `message`) with its one action: `action` runs `onAction` (a plain OK when there is none).
 */
internal class PhotoSyncNote(
  val status: String, val syncing: Boolean, val message: String,
  val action: String? = null, val onAction: (() -> Unit)? = null,
) {
  /** iCloud waits on the person's approval (Advanced Data Protection): the alert rises by itself, unless they said not to. */
  var approval = false
}

/**
 * Whether the Library raises its alert by itself when iCloud waits on an approval: on unless the
 * person chose Don't Remind Me (or turned it off in Settings), after which the Library's second
 * line alone says so. At most once each launch, so it never comes back while they are looking.
 */
internal object ApprovalAlert {
  private fun prefs(context: Context) = context.getSharedPreferences("photos_ui", Context.MODE_PRIVATE)

  fun on(context: Context) = prefs(context).getBoolean("approval_alert", true)

  fun set(context: Context, on: Boolean) {
    prefs(context).edit().putBoolean("approval_alert", on).apply()
    // Turned back on: the next wait on an approval is said again, this launch too.
    if (on) raised = false
  }

  /** Raised already since the app started. */
  var raised = false
}

/** How the Library groups its photos, as the iOS Photos app's Years / Months / Days / All. */
internal enum class Zoom(val columns: Int, @StringRes val label: Int) {
  Years(7, R.string.photos_years),
  Months(5, R.string.photos_months),
  Days(3, R.string.photos_days),
  All(5, R.string.photos_all),
}

/**
 * The grid's rows: a heading before each group (a month by default), in the index's order. With
 * `justify` the photos of a group are laid in rows that keep their own shapes (not at Years,
 * where they are too small to tell apart).
 */
private fun cells(idx: PIndex, zoom: Zoom? = Zoom.Months, newestFirst: Boolean = true, justify: Justify? = null, only: ((Int) -> Boolean)? = null): List<Cell> {
  // Oldest first (the iPhone's order, newest photos at the foot) walks the index from its end.
  val all = if (newestFirst) idx.ids.indices else idx.ids.indices.reversed()
  // A page's own filter (an album's Favorites, Videos…) keeps its photos alone.
  val order: List<Int> = if (only != null) all.filter(only) else all.toList()
  val shaped = if (justify != null && zoom != Zoom.Years) justify else null
  if (zoom == Zoom.All) return if (shaped != null) strips(order, idx, shaped) else order.map { Cell.Photo(it) }
  val zone = ZoneId.systemDefault()
  val pattern = when (zoom) {
    Zoom.Years -> "y"
    Zoom.Days -> "yMMMEd"
    else -> "MMMMy"
  }
  val format = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), pattern), Locale.getDefault())
  val out = ArrayList<Cell>(idx.ids.size + idx.ids.size / 20 + 1)
  var group: Any? = null
  val pending = ArrayList<Int>()
  fun flush() {
    if (pending.isEmpty()) return
    if (shaped != null) out += strips(pending, idx, shaped) else pending.forEach { out += Cell.Photo(it) }
    pending.clear()
  }
  for (i in order) {
    val at = Instant.ofEpochSecond(idx.taken[i]).atZone(zone)
    val g: Any = when (zoom) {
      Zoom.Years -> at.year
      Zoom.Days -> at.toLocalDate()
      else -> YearMonth.from(at)
    }
    if (g != group) {
      flush()
      group = g
      out += Cell.Month(format.format(at), i)
    }
    pending += i
  }
  flush()
  return out
}

/**
 * Photos in rows that keep their shapes, as the iPhone's aspect-ratio grid has them: each row
 * takes photos until, side by side at the height aimed for, they fill the width, then is made
 * exactly that wide by changing the one height they share. The last row, short of the width, is
 * left at the height aimed for rather than stretched.
 */
private fun strips(photos: List<Int>, idx: PIndex, j: Justify): List<Cell> {
  val gap = 2f
  val out = ArrayList<Cell>()
  // A panorama or a tall screenshot is held to a shape a row can still share with others.
  fun ratio(i: Int) = ((idx.aspects.getOrNull(i)?.toInt() ?: 1000) / 1000f).coerceIn(0.5f, 2.2f)
  var row = ArrayList<Int>()
  var sum = 0f
  for (i in photos) {
    row += i
    sum += ratio(i)
    val room = j.widthDp - gap * (row.size - 1)
    if (sum * j.targetDp >= room) {
      out += Cell.Strip(row.toList(), row.map(::ratio), room / sum)
      row = ArrayList()
      sum = 0f
    }
  }
  if (row.isNotEmpty()) out += Cell.Strip(row.toList(), row.map(::ratio), j.targetDp)
  return out
}

/** The years the photos on screen cover ("2026", or "2025 – 2026"), the small line under the title. */
private fun yearSpan(newest: Long?, oldest: Long?): String? {
  if (newest == null || oldest == null) return null
  val zone = ZoneId.systemDefault()
  val a = Instant.ofEpochSecond(newest).atZone(zone).year
  val b = Instant.ofEpochSecond(oldest).atZone(zone).year
  return if (a == b) "$a" else "$b – $a"
}

/**
 * "July – October 2026", the span a grid covers, as the desktop's header says it, in the
 * person's language; `range` is R.string.photos_span ("%1$s – %2$s").
 */
private fun span(idx: PIndex, range: String): String? {
  if (idx.taken.isEmpty()) return null
  val zone = ZoneId.systemDefault()
  val a = YearMonth.from(Instant.ofEpochSecond(idx.taken.min()).atZone(zone))
  val b = YearMonth.from(Instant.ofEpochSecond(idx.taken.max()).atZone(zone))
  val withYear = monthYear()
  val month = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), "LLLL"), Locale.getDefault())
  return when {
    a == b -> a.format(withYear)
    a.year == b.year -> String.format(range, a.format(month), b.format(withYear))
    else -> String.format(range, a.format(withYear), b.format(withYear))
  }
}

/**
 * The newest photo's date, the Library hero's subtitle ("Jul 19, 2025"). Written the way the
 * person's language writes a full date, as the Photos app does under its large title.
 */
private fun latestDate(idx: PIndex): String? {
  val newest = idx.taken.maxOrNull() ?: return null
  val pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMdy")
  return DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
    .format(Instant.ofEpochSecond(newest).atZone(ZoneId.systemDefault()))
}

/**
 * The span of dates the gallery covers, newest to oldest, like the Gallery app's floating title
 * ("Dec 9 – Nov 24"). A single day shows as one date. Written in the person's language.
 */
private fun dateSpan(idx: PIndex, range: String): String? =
  dateSpan(idx.taken.maxOrNull(), idx.taken.minOrNull(), range)

/**
 * Same span, but from whatever photos are currently on screen. The Library title follows the
 * viewport while scrolling instead of staying pinned to the whole library's first/last date.
 */
private fun dateSpan(newest: Long?, oldest: Long?, range: String): String? {
  if (newest == null || oldest == null) return null
  val zone = ZoneId.systemDefault()
  // Earliest first, in full ("2025年3月1日 - 2026年5月6日"). The end drops what it shares
  // with the start: the year ("- 5月6日"), then the month too ("- 6日"); one day shows alone.
  val a = Instant.ofEpochSecond(minOf(newest, oldest)).atZone(zone).toLocalDate()
  val b = Instant.ofEpochSecond(maxOf(newest, oldest)).atZone(zone).toLocalDate()
  fun fmt(skeleton: String) =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton), Locale.getDefault())
  val start = a.format(fmt("yMMMd"))
  val end = when {
    a == b -> return start
    a.year != b.year -> b.format(fmt("yMMMd"))
    a.month != b.month -> b.format(fmt("MMMd"))
    else -> b.format(fmt("d"))
  }
  return "$start - $end"
}

/** The person proves it is them (fingerprint, face, or the phone's screen lock) before Hidden opens. */
private fun unlock(context: Context, onOk: () -> Unit) {
  val prompt = BiometricPrompt.Builder(context).setTitle(context.getString(R.string.photos_show_hidden)).setSubtitle(context.getString(R.string.photos_show_hidden_detail))
  if (Build.VERSION.SDK_INT >= 30) {
    prompt.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
  } else {
    @Suppress("DEPRECATION")
    prompt.setDeviceCredentialAllowed(true)
  }
  // authenticate() throws (SecurityException without USE_BIOMETRIC, or IllegalArgumentException
  // when the phone has neither a strong biometric nor a device credential). Never let that
  // take down the app: if it can't ask, Hidden simply stays locked.
  runCatching {
    prompt.build().authenticate(CancellationSignal(), context.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
      override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = onOk()
    })
  }
}

/** Photos handed to another app: each fetched at the viewer's size and shared as one copy. */
private suspend fun share(context: Context, engine: AccountInterface, ids: List<String>) {
  val uris = withContext(Dispatchers.IO) {
    // Copies shared before stay a day (the app they went to may still be reading), then go.
    val dayAgo = System.currentTimeMillis() - 86_400_000
    File(context.cacheDir, "share").listFiles()?.filter { it.lastModified() < dayAgo }?.forEach { it.deleteRecursively() }
    ids.mapNotNull { id ->
      val item = runCatching { engine.photoItem(id) }.getOrNull() ?: return@mapNotNull null
      val base = item.filename?.substringBeforeLast('.') ?: "photo"
      val name = if (item.video) "$base.mp4" else "$base.jpg"
      val file = File(context.cacheDir, "share/${io.github.yashwanthkamireddi.skykeep.sync.DriveFiles.keyOf(id)}/${io.github.yashwanthkamireddi.skykeep.sync.DriveFiles.safeName(name)}").also { it.parentFile?.mkdirs() }
      val size = if (item.video) PSize.VIDEO else PSize.MEDIUM
      if (!file.exists() && !runCatching { engine.photoFile(id, size, file.path) }.getOrDefault(false)) return@mapNotNull null
      FileProvider.getUriForFile(context, "${context.packageName}.share", file)
    }
  }
  if (uris.isEmpty()) return
  val send = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0]).setType("*/*")
  else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris)).setType("*/*")
  send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
  context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/**
 * Photos, as the desktop's Photos app has it: the library newest first, month by month, from one
 * compact index (a library of any size opens at once); pinch for more or fewer photos a row; a
 * date scrubber for a long library; Collections for Favorites, Recents, Videos and the rest,
 * Hidden behind the phone's own lock, Recently Deleted and the albums. Hold a photo to select;
 * Favorite, Hide, Delete (with Undo) and Share are shown at once and sent behind. Thumbnails are
 * fetched once as they come into view and kept.
 */
@Composable
internal fun PhotosPage(
  engine: AccountInterface,
  collections: Boolean = false,
  onCollectionsChange: (Boolean) -> Unit = {},
  standalone: Boolean = false,
  onSelectionChange: (Boolean) -> Unit = {},
  search: Boolean = false,
  onSearchChange: (Boolean) -> Unit = {},
  zoom: Zoom = Zoom.All,
  onZoomChange: (Zoom) -> Unit = {},
  onAtEarliest: (Boolean) -> Unit = {},
  onScrollStart: () -> Unit = {},
  jumpToNewest: Int = 0,
  accountButton: (@Composable () -> Unit)? = null,
  syncNote: PhotoSyncNote? = null,
  // A place opened from Collections is a page of its own: `startKey` is the place it shows and
  // `onClose` returns to Collections. Both null is the Library page itself.
  startKey: String? = null,
  onClose: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var key by rememberSaveable { mutableStateOf(startKey ?: "library") }
  // A page opened for Hidden was unlocked before it opened (Collections asks).
  var hiddenOpen by remember { mutableStateOf(startKey == "hidden") }
  var albums by remember { mutableStateOf<List<PAlbum>>(emptyList()) }
  var shared by remember { mutableStateOf<List<PSharedAlbum>>(emptyList()) }
  var library by remember { mutableStateOf<PLibraryChoice?>(null) }
  var index by remember { mutableStateOf<PIndex?>(null) }
  var open by rememberSaveable { mutableStateOf<Int?>(null) }
  // The screen bounds of the tapped thumbnail, so the viewer can grow from it and shrink back.
  var openBounds by remember { mutableStateOf<Rect?>(null) }
  // Live screen bounds of every laid-out thumbnail, keyed by photo id, so closing shrinks back to
  // the photo CURRENTLY being viewed (which may differ after paging) at its CURRENT grid position.
  val thumbBounds = remember { mutableStateMapOf<String, Rect>() }
  // The photo the viewer is showing right now (updates as the user pages); null when closed.
  var viewingIndex by remember { mutableStateOf<Int?>(null) }
  var columns by rememberSaveable { mutableIntStateOf(5) }
  // Where the newest photos sit: at the foot (the default), as the iPhone has it, or at the top.
  // Kept across launches.
  val uiPrefs = remember { context.getSharedPreferences("photos_ui", Context.MODE_PRIVATE) }
  var newestBottom by rememberSaveable { mutableStateOf(uiPrefs.getBoolean("newest_bottom", true)) }
  // Square, the iPhone's Aspect Ratio Grid, or Fill. "aspect_grid" was Fill before it had a name.
  var gridStyle by rememberSaveable {
    mutableStateOf(
      uiPrefs.getString("grid_style", null)?.let { k -> GridStyle.entries.firstOrNull { it.key == k } }
        ?: if (uiPrefs.getBoolean("aspect_grid", false)) GridStyle.Fill else GridStyle.Square,
    )
  }
  var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
  // Select enters this mode with nothing picked yet; long-press does too. It ends on Cancel,
  // Back, or leaving the view. Distinct from `selected` so the bar can show before a first tap.
  var selecting by remember { mutableStateOf(false) }
  var filterOpen by remember { mutableStateOf(false) }
  var noteOpen by remember { mutableStateOf(false) }
  // Waiting on an approval: the Library (never a page opened from Collections) says so once by itself.
  val approval = syncNote?.approval == true
  LaunchedEffect(approval) {
    if (approval && startKey == null && onClose == null && !ApprovalAlert.raised && ApprovalAlert.on(context)) {
      ApprovalAlert.raised = true
      noteOpen = true
    }
  }
  var moreOpen by remember { mutableStateOf(false) }
  // Where the filter button sits (in root pixels), so its menu opens from it.
  var filterAnchor by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
  var generation by remember { mutableIntStateOf(0) }
  val snackbar = remember { SnackbarHostState() }
  // Hidden never opens without the person proving it is them in this sitting.
  if (key == "hidden" && !hiddenOpen) key = "library"
  val place = placeOf(key, albums, shared)
  val readOnly = key.startsWith(SHARED)
  // Selection shows Skykeep's ordinary "N selected / Cancel" bar, so the immersive Library
  // chrome gives way while picking. Other places and the embedded Photos tab keep the standard bar.
  val selectingNow = selecting || selected.isNotEmpty()
  // The iCloud Photos app's Library, in its own task, uses the immersive header. It stays in
  // selection too, so the title and the filter/Select controls share one row as in Photos.
  val heroLibrary = standalone && key == "library" && !search
  // A page of its own in the iCloud Photos app (an album, Favorites…): its own filter and the
  // Library's view options, from the same round button.
  val pageOwn = standalone && !heroLibrary && !search
  var pageFilter by remember(key) { mutableStateOf(PageFilter.All) }
  // Let the owner hide its bottom tab bar while photos are being selected (the Photos app does).
  // Searching hides the owner's tab bar too, so the keyboard and results have the screen.
  LaunchedEffect(selectingNow, search) { onSelectionChange(selectingNow || search) }
  var query by rememberSaveable { mutableStateOf("") }
  // The typed words become the place shown, a moment after typing stops; closing Search
  // returns to the Library.
  LaunchedEffect(search, query) {
    if (search) { delay(250); key = QUERY + query.trim() }
    else if (key.startsWith(QUERY)) key = "library"
  }
  DisposableEffect(Unit) { onDispose { onSelectionChange(false) } }

  // Hidden, and Recently Deleted (which can hold hidden photos), stay out of the Recents
  // thumbnail and of screenshots while shown, a photo opened from them included.
  val window = remember(context) {
    generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }
      .filterIsInstance<android.app.Activity>().firstOrNull()?.window
  }
  val sensitive = key == "hidden" || key == "deleted"
  DisposableEffect(sensitive, window) {
    if (sensitive) window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
    onDispose { window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE) }
  }
  // Hidden locks again whenever Skykeep leaves the screen: unlocking holds for this sitting only.
  val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
  DisposableEffect(lifecycle) {
    val watch = androidx.lifecycle.LifecycleEventObserver { _, event ->
      if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
        hiddenOpen = false
        if (key == "hidden") { open = null; if (onClose != null) onClose() else key = "library" }
      }
    }
    lifecycle.addObserver(watch)
    onDispose { lifecycle.removeObserver(watch) }
  }

  // Asking Apple whether anything is new, and the upload banners, belong to the Library page: a
  // place opened over Collections leaves them to it.
  LaunchedEffect(Unit) { if (startKey == null) syncPhotos(context) }
  DisposableEffect(Unit) {
    val stop = Outcome.watch(context) { generation++ }
    onDispose { stop() }
  }
  LaunchedEffect(key, generation) {
    withContext(Dispatchers.IO) {
      runCatching { engine.photoIndex(place.view) }.getOrNull()?.let { index = it }
      runCatching { engine.photoAlbums() }.getOrNull()?.let { albums = it.filter { a -> !a.folder } }
      runCatching { engine.photoSharedAlbums() }.getOrNull()?.let { shared = it }
      runCatching { engine.photoLibrary() }.getOrNull()?.let { library = it }
    }
  }
  LaunchedEffect(key) { if (key != "hidden") hiddenOpen = false; selected = emptySet(); selecting = false; filterOpen = false }

  // Uploads from the Upload button, read from their own folders (so they are right after the
  // app was closed mid-way): each second while one goes, every few seconds otherwise. One that
  // ended with everything gone is said once and let go of; one with failures stays until OK.
  var uploads by remember { mutableStateOf<List<SendToIphone.Upload>>(emptyList()) }
  LaunchedEffect(Unit) {
    if (startKey != null) return@LaunchedEffect
    var ended = emptySet<String>()
    while (true) {
      val now = withContext(Dispatchers.IO) { SendToIphone.uploads(context) }
      val through = now.filter { it.ended && it.tally.failed.isEmpty() }
      // Just ended with photos in iCloud: the library read again, so they appear.
      if (now.any { it.ended && it.batch.name !in ended && it.tally.uploaded > 0 }) syncPhotos(context)
      ended = now.filter { it.ended }.map { it.batch.name }.toSet()
      through.forEach { withContext(Dispatchers.IO) { SendToIphone.dismiss(it.batch) } }
      uploads = now - through.toSet()
      through.sumOf { it.tally.uploaded }.takeIf { it > 0 }?.let { n ->
        launch { snackbar.showSnackbar(context.resources.getQuantityString(R.plurals.photos_items_uploaded, n, n)) }
      }
      delay(if (uploads.any { !it.ended }) 1_000 else 4_000)
    }
  }
  // Photo access, as Photo Backup asks for it: with it, what is picked goes with its own name and
  // where it was taken (PickedMedia); without it, as the picker hands it over.
  val access = (if (Build.VERSION.SDK_INT >= 33) arrayOf(android.Manifest.permission.READ_MEDIA_IMAGES, android.Manifest.permission.READ_MEDIA_VIDEO)
  else arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE)) + android.Manifest.permission.ACCESS_MEDIA_LOCATION
  val allow = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
  // Android's photo picker: the person chooses what goes, and it works with no photo access too.
  val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
    if (uris.isEmpty()) return@rememberLauncherForActivityResult
    scope.launch {
      val staged = withContext(Dispatchers.IO) { SendToIphone.upload(context, uris) }
      if (staged == null) {
        snackbar.showSnackbar(context.getString(R.string.photos_upload_unreadable))
        return@launch
      }
      uploads = withContext(Dispatchers.IO) { SendToIphone.uploads(context) }
      // Said once, calmly, when the picker's copies had to go as they are; Allow is for next time.
      val without = when {
        staged.unnamed > 0 -> R.string.photos_upload_without_names
        staged.unlocated > 0 -> R.string.photos_upload_without_places
        else -> null
      } ?: return@launch
      val answer = snackbar.showSnackbar(context.getString(without), actionLabel = context.getString(R.string.action_allow), duration = SnackbarDuration.Long)
      if (answer == SnackbarResult.ActionPerformed) allow.launch(access)
    }
  }

  fun go(to: String) {
    onCollectionsChange(false)
    selected = emptySet()
    selecting = false
    filterOpen = false
    if (to == "hidden") unlock(context) { hiddenOpen = true; key = "hidden" } else key = to
  }

  // A place picked in Collections opens as a page of its own over it (Hidden once proven), and
  // Back returns to Collections as it was. It closes too when Collections is left by its tab bar.
  var placeKey by rememberSaveable { mutableStateOf<String?>(null) }
  var lastPlace by remember { mutableStateOf(placeKey ?: "library") }
  if (placeKey != null) lastPlace = placeKey!!
  fun openPlace(to: String) {
    if (to == "hidden") unlock(context) { placeKey = "hidden" } else placeKey = to
  }
  LaunchedEffect(collections) { if (!collections) placeKey = null }

  /**
   * A flag on photos: recorded and shown at once (the index is read again), then sent by a
   * Photos sync, which sends what waits before it reads. Asked for once the Undo has had its
   * moment: a change undone before it went is taken off the queue, and Apple hears nothing.
   */
  fun flag(ids: List<String>, f: PFlag, on: Boolean, @StringRes undo: Int? = null) = scope.launch {
    selected = emptySet()
    selecting = false
    val result = runCatching { withContext(Dispatchers.IO) { engine.photosSetFlag(ids, f, on) } }
    generation++
    result.exceptionOrNull()?.let { snackbar.showSnackbar((it as? EngineException.Failed)?.reason ?: context.getString(R.string.photos_not_changed)) }
    if (result.isSuccess && undo != null) {
      val back = snackbar.showSnackbar(context.getString(undo), actionLabel = context.getString(R.string.action_undo), duration = SnackbarDuration.Short)
      if (back == SnackbarResult.ActionPerformed) {
        runCatching { withContext(Dispatchers.IO) { engine.photosSetFlag(ids, f, !on) } }
        generation++
      }
    }
    if (result.isSuccess) syncPhotos(context)
  }

  BackHandler(enabled = selectingNow || collections || search || key != "library" || onClose != null) {
    when {
      selectingNow -> { selected = emptySet(); selecting = false }
      search -> onSearchChange(false)
      collections -> onCollectionsChange(false)
      onClose != null -> onClose()
      else -> key = "library"
    }
  }

  val idx = index
  // The viewer is no longer an early return that replaces the grid: it overlays the grid (below,
  // after the grid Box) and grows from / shrinks back to the tapped thumbnail's bounds.
  // Collections is a layer over the Library too (below), not a replacement for it: the grid keeps
  // its place and its state under it, so coming back is not a rebuild that flashes, and the two
  // fade into one another instead of swapping.

  val grid = rememberLazyGridState()
  val collapse = rememberCollapse(grid)
  // Xiaomi's Gallery title names the dates of the photos actually on screen, not the whole
  // library. Item 0 is the header; the remaining items are photos in the immersive Library.
  val spanRange = stringResource(R.string.photos_span)
  val screenWidthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.toFloat()
  val shaped = gridStyle == GridStyle.Fill && (heroLibrary || pageOwn)
  // Rows that keep the photos' shapes depend on how many the person has asked for across, and
  // on the width they fill (inside the page's margins on a page of its own).
  val rowWidth = if (pageOwn) screenWidthDp - 2 * Space.page.value else screenWidthDp
  val justify = if (shaped) Justify(rowWidth, rowWidth / columns) else null
  val rows = remember(idx, heroLibrary, zoom, newestBottom, shaped, if (shaped) columns else 0, screenWidthDp, pageFilter) {
    idx?.let { i ->
      if (heroLibrary) cells(i, zoom, !newestBottom, justify)
      // A page of its own keeps its own order (an album's), drawn as chosen and filtered as chosen.
      else if (pageOwn) cells(i, justify = justify, only = pageFilter.takeIf { it != PageFilter.All }?.let { f -> { at -> f.keep(i.marks[at].toInt()) } })
      else cells(i)
    }
  }
  // The photos on screen, found through the rows (headings are rows too, and are skipped).
  val visibleTimes by remember(grid, idx, rows) {
    derivedStateOf {
      val index = idx
      if (index == null || rows == null) emptyList() else grid.layoutInfo.visibleItemsInfo.flatMap { info ->
        val ats = when (val cell = rows.getOrNull(info.index - 1)) {
          is Cell.Photo -> listOf(cell.at)
          is Cell.Strip -> cell.ats
          else -> emptyList()
        }
        ats.mapNotNull { index.taken.getOrNull(it)?.takeIf { t -> t > 0 } }
      }
    }
  }
  val visibleSpan = dateSpan(visibleTimes.maxOrNull(), visibleTimes.minOrNull(), spanRange)
  // Years / Months / Days / All is not always there: it takes the tab bar's place only once the
  // grid is scrolled to the earliest photos (the far end from the newest), and the owner draws it.
  // Opening, changing the order or changing the grouping puts the grid at the newest photos.
  LaunchedEffect(idx != null, newestBottom, heroLibrary, shaped) {
    val n = rows?.size ?: return@LaunchedEffect
    // Never reposition the grid while a photo is open over it (it would shift the list behind the
    // viewer, so closing lands somewhere else).
    if (open == null && n > 0 && heroLibrary) grid.scrollToItem(if (newestBottom) n else 0)
  }
  // Changing the grouping keeps the grid at the earliest photos, where the switch is, so it
  // stays under the person's finger.
  var firstZoom by remember { mutableStateOf(true) }
  LaunchedEffect(zoom) {
    columns = zoom.columns
    val n = rows?.size
    if (open == null && !firstZoom && n != null && n > 0 && heroLibrary) grid.scrollToItem(if (newestBottom) n else 0)
    firstZoom = false
  }
  // The Photos tab tapped again, or a grouping tapped: go to the newest photos. As the iPhone
  // Photos app does it, the grid does not crawl through thousands of rows: it jumps near the
  // target, then animates the last stretch, so the move is quick but still reads as a scroll.
  var firstJump by remember { mutableStateOf(true) }
  LaunchedEffect(jumpToNewest) {
    val n = rows?.size
    if (open == null && !firstJump && n != null && n > 0 && heroLibrary) {
      val target = if (newestBottom) n else 0
      val near = if (newestBottom) (target - RUN_IN_ROWS).coerceAtLeast(grid.firstVisibleItemIndex)
                 else (target + RUN_IN_ROWS).coerceAtMost(grid.firstVisibleItemIndex)
      // Only run in from afar; if already within the run-in window, animate the whole way.
      if ((grid.firstVisibleItemIndex - near) * (if (newestBottom) 1 else -1) > 0) grid.scrollToItem(near)
      grid.animateScrollToItem(target)
    }
    firstJump = false
  }
  LaunchedEffect(grid, heroLibrary, newestBottom, selectingNow) {
    snapshotFlow {
      heroLibrary && !selectingNow &&
        (if (newestBottom) grid.canScrollForward else grid.canScrollBackward)
    }.collect { onAtEarliest(it) }
  }
  LaunchedEffect(grid) {
    snapshotFlow { grid.isScrollInProgress }.collect { if (it) onScrollStart() }
  }
  DisposableEffect(Unit) { onDispose { onAtEarliest(false) } }
  // 0 at rest, 1 once the grid has moved a bar's height: the gradient grows as photos slide under.
  val barFade by remember(grid) {
    derivedStateOf { if (grid.firstVisibleItemIndex > 0) 1f else (grid.firstVisibleItemScrollOffset / 160f).coerceIn(0f, 1f) }
  }
  val visibleYears = yearSpan(visibleTimes.maxOrNull(), visibleTimes.minOrNull())
  // The grid's bottom inset (LocalBottomBar) stays constant while a photo is open: the viewer no
  // longer collapses it to 0 (see Main.kt), so the grid never reflows on open or close -- no need
  // to freeze it here any more.
  // Outer box holds the grid and, over it, the photo viewer that grows from the tapped thumbnail.
  Box(Modifier.fillMaxSize()) {
   Box(Modifier.fillMaxSize()) {
    // A page of its own (an album, Favorites…): the photos inside the page's margins, and its
    // title and month headings starting where the first photo does, as iPadOS has them.
    val inset = !heroLibrary && !search
    val margin = if (inset) Space.page else 0.dp
    val header: @Composable () -> Unit = {
      Column {
        if (heroLibrary) {
          // Xiaomi's Gallery keeps the first row below the floating title. Scrolling then slides
          // later rows underneath it, instead of hiding one row behind it at rest.
          Spacer(Modifier.statusBarsPadding().height(LIBRARY_BAR))
        } else if (search) {
          Spacer(Modifier.statusBarsPadding().height(SEARCH_BAR))
        } else {
          Spacer(Modifier.statusBarsPadding().height(Space.bar))
          LargeTitle(
            place.title(),
            idx?.let { i ->
              val n = i.ids.size
              listOfNotNull(span(i, stringResource(R.string.photos_span)), pluralStringResource(R.plurals.photos_items, n, n)).joinToString(" · ")
            },
            start = 0.dp,
          )
        }
        if (!selectingNow && key == "library") uploads.forEach { up ->
          Box(Modifier.padding(horizontal = Space.page).padding(bottom = 12.dp)) {
            UploadPanel(
              up,
              onTryAgain = {
                scope.launch {
                  withContext(Dispatchers.IO) { SendToIphone.tryAgain(context, up.batch) }
                  uploads = withContext(Dispatchers.IO) { SendToIphone.uploads(context) }
                }
              },
              onDismiss = {
                uploads = uploads - up
                scope.launch(Dispatchers.IO) { SendToIphone.dismiss(up.batch) }
              },
            )
          }
        }
      }
    }
    when {
      idx == null -> Column(Modifier.padding(horizontal = margin)) { header(); Loading() }
      idx.ids.isEmpty() -> Column(Modifier.padding(horizontal = margin)) {
        header()
        EmptyState(
          if (key == "deleted") R.drawable.ic_trash else if (key == "favorites") R.drawable.ic_heart else if (search) R.drawable.ic_search else R.drawable.ic_photos,
          stringResource(when {
            key == "deleted" -> R.string.photos_empty_deleted
            key == "favorites" -> R.string.photos_empty_favorites
            search && query.isBlank() -> R.string.photos_search_hint
            search -> R.string.photos_search_none
            else -> R.string.photos_empty
          }),
          tint = mark(Palette.App.Photos),
        )
      }
      else -> Grid(
        engine, idx, rows ?: emptyList(), columns, selected, grid, header, thumbBounds,
        fit = gridStyle == GridStyle.Fit && (heroLibrary || pageOwn),
        onColumns = { columns = it },
        onTap = { i, b ->
          val id = idx.ids[i]
          if (selectingNow) selected = if (id in selected) selected - id else selected + id else { openBounds = b; open = i }
        },
        onHold = { i -> selecting = true; selected = selected + idx.ids[i] },
        inset = inset,
        modifier = Modifier.fillMaxSize().padding(horizontal = margin),
      )
    }
    if (search) {
      SearchField(query, { query = it }, { onSearchChange(false) })
    } else if (heroLibrary) {
      // The Gallery app's Library: photos fill the screen, a date-span title floats over them,
      // and two frosted discs sit top-right (filter, more). In selection the right is filter /
      // close, and the owner hides its bottom tab bar so the selection actions stand alone.
      // At the newest photos, as the iPhone does, the line says how many items there are; once
      // scrolled away it names the dates on screen.
      val atNewest = if (newestBottom) !grid.canScrollForward else !grid.canScrollBackward
      val total = idx?.ids?.size ?: 0
      // With something to say about syncing the count stays in the line, whatever is on screen,
      // so "1,614 items • Syncing" reads the same as the photos scroll.
      val title = if ((atNewest || syncNote != null) && total > 0) pluralStringResource(R.plurals.photos_items, total, total)
        else visibleSpan
        ?: idx?.let { dateSpan(it, spanRange) }
        ?: stringResource(R.string.photos_library)
      LibraryTopBar(
        // The span already names its years, so no separate year line.
        title, null, selectingNow,
        note = syncNote,
        onNote = { noteOpen = true },
        fade = barFade,
        onFilter = { filterOpen = true },
        onMore = { moreOpen = true },
        onSelect = { selecting = true },
        onCancel = { selected = emptySet(); selecting = false },
        onFilterPlaced = { filterAnchor = it },
        filterOpen = filterOpen,
        onUpload = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
      )
      GlassMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
        DropdownMenuItem(
          text = { Text(stringResource(R.string.photos_select)) },
          onClick = { moreOpen = false; selecting = true },
          leadingIcon = { Icon(painterResource(R.drawable.ic_check), contentDescription = null) },
        )
        DropdownMenuItem(
          text = { Text(stringResource(R.string.photos_upload)) },
          onClick = { moreOpen = false; pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
          leadingIcon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
        )
      }
    } else if (selectingNow) {
      TopBar(
        pluralStringResource(R.plurals.photos_selected, selected.size, selected.size), collapse,
        alwaysTitled = true, onBack = { selected = emptySet(); selecting = false },
        backLabel = stringResource(R.string.photos_cancel_selection),
      )
    } else {
      TopBar(
        place.title(), collapse,
        onBack = onClose ?: if (key != "library") ({ key = "library" }) else null, backLabel = stringResource(if (onClose != null) R.string.photos_collections else R.string.photos_library),
        // The page's own large title is enough: only the back button floats over the photos.
        bare = true,
      ) {
        // The filter, as on the Library: this page's own filter and the view options.
        if (pageOwn) Box(Modifier.onGloballyPositioned { filterAnchor = it.boundsInRoot() }.graphicsLayer { alpha = if (filterOpen) 0f else 1f }) {
          BarButton(R.drawable.ic_filter, stringResource(R.string.photos_filter), { filterOpen = true }, tint = if (pageFilter != PageFilter.All) mark(Palette.App.Photos) else MaterialTheme.colorScheme.onSurface)
        }
        // Upload, in the library only: what is picked goes to the library (not to an album).
        if (key == "library") BarButton(R.drawable.ic_add, stringResource(R.string.photos_upload), { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }, tint = mark(Palette.App.Photos))
        // In the standalone app Collections is a tab in the bottom bar, not a top-right button.
        if (!standalone) BarButton(R.drawable.ic_albums, stringResource(R.string.photos_collections), { onCollectionsChange(true) }, tint = mark(Palette.App.Photos))
      }
    }
    if (selectingNow) SelectionBar(
      key, selected.size, readOnly, Modifier.align(Alignment.BottomCenter),
      onShare = { val ids = selected.toList(); selected = emptySet(); scope.launch { share(context, engine, ids) } },
      onFavorite = { flag(selected.toList(), PFlag.FAVORITE, true) },
      onHide = { flag(selected.toList(), PFlag.HIDDEN, key != "hidden", if (key != "hidden") R.string.photos_hidden else R.string.photos_shown_again) },
      onDelete = {
        if (key == "deleted") flag(selected.toList(), PFlag.EXPUNGED, true)
        else flag(selected.toList(), PFlag.DELETED, true, R.string.photos_moved_to_deleted)
      },
      onRecover = { flag(selected.toList(), PFlag.DELETED, false) },
    )
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = LocalBottomBar.current + if (selectingNow) 72.dp else 8.dp))
    BackHandler(enabled = filterOpen) { filterOpen = false }
    FilterMenu(
      open = filterOpen && (heroLibrary || pageOwn) && !search,
      anchor = filterAnchor,
      onDismiss = { filterOpen = false },
    ) {
      if (pageOwn) {
        // An album's photos filtered where they are; the Library's views would leave the album.
        PageFilter.entries.forEach { f ->
          FilterMenuRow(stringResource(f.label), checked = pageFilter == f) { filterOpen = false; pageFilter = f }
        }
      } else FILTER_VIEWS.forEach { (viewKey, label) ->
        FilterMenuRow(stringResource(label), checked = viewKey == key) { go(viewKey) }
      }
      FilterMenuDivider()
      // View Options: the three ways of drawing the photos, one of them ticked.
      FilterMenuLabel(stringResource(R.string.photos_view_options))
      GridStyle.entries.forEach { style ->
        FilterMenuRow(stringResource(style.label), checked = gridStyle == style) {
          filterOpen = false
          gridStyle = style
          uiPrefs.edit().putString("grid_style", style.key).remove("aspect_grid").apply()
        }
      }
      // The Library's order; a page of its own keeps its own (an album's, as it is in iCloud).
      if (!pageOwn) {
        FilterMenuDivider()
        FilterMenuRow(stringResource(R.string.photos_newest_bottom), checked = newestBottom) {
          filterOpen = false
          newestBottom = !newestBottom
          uiPrefs.edit().putBoolean("newest_bottom", newestBottom).apply()
        }
      }
    }
   }
   // The viewer overlays the grid: it grows from the tapped thumbnail's bounds and shrinks back
   // to whichever photo is on screen at close -- scrolling the grid to it first if it is off-screen.
   val at = open
   if (at != null && idx != null && at in idx.ids.indices) {
     ZoomOverlay(
       enterBounds = openBounds,
       // The live bounds of the photo currently being viewed, or null if it is off-screen.
       exitBounds = { thumbBounds[idx.ids.getOrNull(viewingIndex ?: at)] },
       // The thumbnail of whichever photo is being viewed, for the cropped grow/shrink.
       heroBitmap = { thumbs.get(idx.ids.getOrNull(viewingIndex ?: at) ?: "") },
       // Scroll the grid so the current photo's cell is laid out, so exitBounds can resolve.
       ensureVisible = {
         val i = viewingIndex ?: at
         val r = (rows ?: emptyList()).indexOfFirst { (it is Cell.Photo && it.at == i) || (it is Cell.Strip && i in it.ats) }
         if (r >= 0) {
           grid.scrollToItem(r + 1) // +1: item 0 is the header
           withFrameNanos {}        // let the cell lay out and report its bounds
           withFrameNanos {}
         }
       },
       onClosed = { open = null; viewingIndex = null },
     ) { requestClose ->
       Viewer(engine, idx, at, readOnly, onClose = requestClose, onPage = { viewingIndex = it }, onFlag = { id, f, on, undo -> flag(listOf(id), f, on, undo) })
     }
   }
   // Collections over the Library, opaque so nothing of the grid is touched through it.
   AnimatedVisibility(
     collections,
     enter = fadeIn(androidx.compose.animation.core.tween(220)),
     exit = fadeOut(androidx.compose.animation.core.tween(180)),
   ) {
     Box(
       Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
         .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
     ) {
       Collections(
         engine, albums, shared, library, onBack = { onCollectionsChange(false) }, onOpen = ::openPlace,
         standalone = standalone,
         accountButton = accountButton,
         onLibrary = { which ->
           scope.launch {
             withContext(Dispatchers.IO) { runCatching { engine.photoSetLibrary(which) } }
             generation++
           }
         },
       )
     }
   }
   // The alert behind the Library's sync line: what it means and the one thing to do about it.
   if (noteOpen && syncNote != null) {
     val buttons = buildList {
       add(GlassButton(syncNote.action ?: stringResource(R.string.action_ok), bold = true) { noteOpen = false; syncNote.onAction?.invoke() })
       // An approval can be left to the Library's line alone from now on (Settings turns it back on).
       if (syncNote.approval) add(GlassButton(stringResource(R.string.photos_sync_dont_remind)) { noteOpen = false; ApprovalAlert.set(context, false) })
       if (syncNote.onAction != null) add(GlassButton(stringResource(R.string.action_cancel)) { noteOpen = false })
     }
     GlassAlert(syncNote.status, syncNote.message, buttons) { noteOpen = false }
   }
   // A place opened from Collections: a page of its own over it, sliding in as a pushed page does.
   AnimatedVisibility(
     placeKey != null,
     enter = slideInHorizontally(androidx.compose.animation.core.tween(260)) { it } + fadeIn(androidx.compose.animation.core.tween(200)),
     exit = slideOutHorizontally(androidx.compose.animation.core.tween(220)) { it } + fadeOut(androidx.compose.animation.core.tween(180)),
   ) {
     Box(
       Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
         .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
     ) {
       PhotosPage(
         engine, standalone = true, startKey = lastPlace, onClose = { placeKey = null },
         onSelectionChange = onSelectionChange,
       )
     }
   }
  }
}

/**
 * Swipe-down-to-close, fed from the photo page up to the overlay: the page's gesture detector
 * owns deciding a downward one-finger drag is a dismiss (not a page swipe or a pan), then reports
 * each delta and the release velocity here. Null when no viewer is open.
 */
private class PhotoDismiss(val onDelta: (Offset) -> Unit, val onEnd: (Float) -> Unit)

/**
 * Swipe up / down on the photo to open / shut the Info view: the page reports each vertical delta
 * and the release velocity; `open` says which way a swipe means.
 */
private class InfoDrag(val open: () -> Boolean, val onStart: () -> Unit, val onDelta: (Float) -> Unit, val onEnd: (Float) -> Unit)

/** How far down (fraction of screen height) a swipe must go to close; buttons fade over it. */
private const val DISMISS_FRACTION = 0.04f

private val LocalPhotoDismiss = androidx.compose.runtime.staticCompositionLocalOf<PhotoDismiss?> { null }

/**
 * The live swipe-down drag, read by the viewer: only the PHOTO follows the finger (offset and
 * scale); the buttons stay put and just fade (`bars`, 1 shown .. 0 gone) with the drag distance.
 * Lambdas so readers can sample them inside graphicsLayer without recomposing.
 */
private class PhotoDrag(val offset: () -> Offset, val scale: () -> Float, val bars: () -> Float)

private val LocalPhotoDrag = androidx.compose.runtime.staticCompositionLocalOf<PhotoDrag?> { null }

/**
 * Overlays a full-screen photo viewer that grows from the tapped thumbnail's screen bounds and
 * shrinks back into them on close (iPhone/Xiaomi style). `bounds` is the thumbnail in root pixels;
 * the content gets a `requestClose` that plays the shrink before `onClosed` fires. A swipe down on
 * the photo drags it with the finger (scaling down, scrim fading) and, past a threshold, shrinks
 * it back to the thumbnail from exactly where the finger left it.
 */
@Composable
private fun ZoomOverlay(
  enterBounds: Rect?,
  exitBounds: () -> Rect?,
  ensureVisible: suspend () -> Unit,
  // The thumbnail bitmap of the photo being grown/shrunk (kept aspect-correct, not the square
  // crop); the transition crops it to fill its animated frame. Null falls back to scaling.
  heroBitmap: () -> ImageBitmap?,
  onClosed: () -> Unit,
  content: @Composable (() -> Unit) -> Unit,
) {
  val scope = rememberCoroutineScope()
  val progress = remember { Animatable(0f) }
  var closing by remember { mutableStateOf(false) }
  // The rect the photo grows from / shrinks to. Set to the tapped thumb on open; recomputed to the
  // currently-viewed photo's live bounds just before the shrink.
  var target by remember { mutableStateOf(enterBounds) }
  // Swipe-down-to-close state. `drag` is the live finger offset while open; `closeOffset`/
  // `closeScale` freeze that transform when a drag crosses the close threshold, so the shrink
  // begins from exactly where the finger left the photo. `shRef` carries the screen height into
  // the release callback (which has no access to the constraints).
  var drag by remember { mutableStateOf(Offset.Zero) }
  var closeOffset by remember { mutableStateOf(Offset.Zero) }
  var closeScale by remember { mutableFloatStateOf(1f) }
  val shRef = remember { floatArrayOf(0f) }
  LaunchedEffect(Unit) { progress.animateTo(1f, androidx.compose.animation.core.tween(300)) }
  val requestClose: () -> Unit = {
    if (!closing) {
      closing = true
      scope.launch {
        // If the current photo is already on screen, leave the grid untouched -- only scroll it
        // into view when it has actually scrolled off, so closing never shifts the list.
        var b = exitBounds()
        if (b == null) { ensureVisible(); b = exitBounds() }
        target = b ?: target                  // shrink to where it actually is now
        progress.animateTo(0f, androidx.compose.animation.core.tween(260))
        onClosed()
      }
    }
  }
  val dismiss = remember {
    PhotoDismiss(
      onDelta = { d -> drag += d },
      onEnd = { velocityY ->
        val h = shRef[0]
        val dy = drag.y
        // A short drag (4% of the screen) or any quick downward flick closes.
        if (h > 0f && (dy > h * DISMISS_FRACTION || velocityY > 1000f)) {
          // Past the threshold: freeze the current transform and shrink to the thumbnail from it.
          val f = (dy / h).coerceIn(0f, 1f)
          closeOffset = drag
          closeScale = lerp(1f, 0.82f, f)
          requestClose()
        } else {
          // Not far enough: spring the photo back to full screen.
          scope.launch {
            val start = drag
            Animatable(1f).animateTo(0f, androidx.compose.animation.core.spring()) { drag = start * value }
          }
        }
      },
    )
  }
  // What the viewer reads to move only the photo and fade the buttons. Not tied to `closing`, so
  // the photo stays where the finger left it while the close is being set up.
  val photoDrag = remember {
    PhotoDrag(
      offset = { drag },
      scale = { val h = shRef[0]; if (h > 0f) lerp(1f, 0.82f, (drag.y / h).coerceIn(0f, 1f)) else 1f },
      bars = { val h = shRef[0]; if (h > 0f) 1f - (drag.y / (h * DISMISS_FRACTION)).coerceIn(0f, 1f) else 1f },
    )
  }
  val density = LocalDensity.current
  BoxWithConstraints(Modifier.fillMaxSize()) {
    val sw = constraints.maxWidth.toFloat()
    val sh = constraints.maxHeight.toFloat()
    shRef[0] = sh
    val p = progress.value
    // How far the open photo has been swiped down, 0..1 of the screen. Drives the scale-down and
    // the scrim fade while the finger is on it.
    val frac = if (sh > 0f) (drag.y / sh).coerceIn(0f, 1f) else 0f
    val openScale = lerp(1f, 0.82f, frac)
    // The scrim is opaque while open, fades as the photo is dragged down, and follows the grow/
    // shrink while opening or closing.
    val scrimAlpha = if (p >= 1f) 1f - 0.75f * frac else p
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = scrimAlpha }.background(Color.Black))
    val b = target
    val bmp = heroBitmap()
    val haveHero = b != null && bmp != null && sw > 0f && sh > 0f
    // Provide swipe-down only while fully open and not already closing.
    val liveDismiss = if (p >= 1f && !closing) dismiss else null
    if (haveHero) {
      // Crop a single hero image to fill a frame that morphs from the square thumbnail to the
      // photo's fitted rectangle on screen. ContentScale.Crop means: at the start the square frame
      // shows exactly the thumbnail's crop; at the end the frame has the photo's own aspect, so
      // Crop fills it with no crop at all -- identical to the fitted viewer. No black bars, no
      // squish anywhere between. The real viewer (same pixels once open) is shown only when open,
      // and follows the dismiss drag (translate + scale down).
      // The viewer itself moves only its photo with the drag (via LocalPhotoDrag); its buttons
      // stay put and fade.
      Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (p >= 1f) 1f else 0f }) {
        CompositionLocalProvider(LocalPhotoDismiss provides liveDismiss, LocalPhotoDrag provides photoDrag) { content(requestClose) }
      }
      if (p < 1f) {
        val imgAspect = bmp!!.width.toFloat() / bmp.height.toFloat()
        val screenAspect = sw / sh
        val fitW = if (imgAspect > screenAspect) sw else sh * imgAspect
        val fitH = if (imgAspect > screenAspect) sw / imgAspect else sh
        // The fitted rectangle carries any drag transform frozen when a swipe-down began the
        // close, so the shrink starts exactly where the finger released the photo.
        val endW = fitW * closeScale
        val endH = fitH * closeScale
        val endL = (sw - endW) / 2f + closeOffset.x
        val endT = (sh - endH) / 2f + closeOffset.y
        val l = lerp(b!!.left, endL, p)
        val t = lerp(b.top, endT, p)
        val w = lerp(b.width, endW, p)
        val h = lerp(b.height, endH, p)
        Image(
          bitmap = bmp,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .offset { IntOffset(l.roundToInt(), t.roundToInt()) }
            .size(with(density) { w.toDp() }, with(density) { h.toDp() })
            .clipToBounds(),
        )
      }
    } else {
      // Fallback (thumbnail bitmap not cached): the old scale of the fitted viewer.
      val mod = if (b != null && sw > 0f && sh > 0f) Modifier.graphicsLayer {
        transformOrigin = TransformOrigin(0f, 0f)
        scaleX = lerp(b.width / sw, 1f, p)
        scaleY = lerp(b.height / sh, 1f, p)
        translationX = lerp(b.left, 0f, p)
        translationY = lerp(b.top, 0f, p)
      } else Modifier.graphicsLayer { alpha = p }
      Box(mod.fillMaxSize()) {
        CompositionLocalProvider(LocalPhotoDismiss provides liveDismiss, LocalPhotoDrag provides photoDrag) { content(requestClose) }
      }
    }
  }
}

/**
 * The Library's filter menu as iOS draws it: a large rounded pane in the same glass as the
 * tab bar, that grows out of the filter button itself, the button swelling into the menu
 * with a little spring, and shrinks back into it. Its words are big and plain, the chosen one
 * ticked on the left; a tap outside it or Back puts it away.
 */
@Composable
private fun FilterMenu(
  open: Boolean,
  anchor: androidx.compose.ui.geometry.Rect?,
  onDismiss: () -> Unit,
  content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
  val density = androidx.compose.ui.platform.LocalDensity.current
  val shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp)
  // Where this layer starts in the root, so the anchor (root pixels) lands in its own space.
  var origin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
  var width by remember { mutableStateOf(0) }
  Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot(); width = it.size.width }) {
    if (open) Box(
      Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } },
    )
    // Its right edge on the button's right edge, its top on the button's top: the menu covers
    // the button it came from, as on the iPhone.
    val right = anchor?.let { with(density) { (width - (it.right - origin.x)).coerceAtLeast(0f).toDp() } } ?: Space.page
    val top = anchor?.let { with(density) { (it.top - origin.y).toDp() } } ?: 56.dp
    // 0 is the button, 1 the open menu; the spring takes it a touch past 1 and back.
    val grow = remember { androidx.compose.animation.core.Animatable(0f) }
    var shown by remember { mutableStateOf(false) }
    val reduced = io.github.yashwanthkamireddi.skykeep.ui.theme.reducedMotion()
    LaunchedEffect(open) {
      if (open) {
        shown = true
        if (reduced) grow.snapTo(1f) else grow.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.74f, stiffness = 520f))
      } else {
        if (reduced) grow.snapTo(0f) else grow.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 900f))
        shown = false
      }
    }
    var menu by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val button = anchor?.size ?: with(density) { androidx.compose.ui.geometry.Size(40.dp.toPx(), 40.dp.toPx()) }
    if (shown) Column(
      Modifier.align(Alignment.TopEnd).padding(top = top, end = right)
        .width(260.dp)
        .onSizeChanged { menu = it }
        .graphicsLayer {
          // From the button's own size, about the button's centre, out to the full menu.
          val g = grow.value
          val mw = menu.width.coerceAtLeast(1).toFloat()
          val mh = menu.height.coerceAtLeast(1).toFloat()
          scaleX = androidx.compose.ui.util.lerp(button.width / mw, 1f, g)
          scaleY = androidx.compose.ui.util.lerp(button.height / mh, 1f, g)
          transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f - button.width / 2f / mw, button.height / 2f / mh)
          alpha = (g * 4f).coerceIn(0f, 1f)
        }
        // The tab bar's glass, misted a little whiter, and with no shadow, which showed through
        // the glass as a dark band down its side.
        .glass(shape, io.github.yashwanthkamireddi.skykeep.ui.theme.LocalExtras.current, mist = 0.10f, lifted = false)
        .clip(shape)
        .heightIn(max = 560.dp)
        .verticalScroll(rememberScrollState())
        .padding(vertical = 4.dp),
    ) {
      // The words come in once the glass has mostly grown, so they never squash with it.
      Column(Modifier.graphicsLayer { alpha = ((grow.value - 0.45f) / 0.55f).coerceIn(0f, 1f) }, content = content)
    }
  }
}

/** One line of the filter menu: the tick (or its empty place), the words, an optional mark. */
@Composable
private fun FilterMenuRow(text: String, checked: Boolean, trailing: Int? = null, onClick: () -> Unit) {
  // The tab bar's ink, on the tab bar's glass.
  val ink = MaterialTheme.colorScheme.onSurface
  Row(
    Modifier.fillMaxWidth()
      .selectable(selected = checked, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
      .padding(start = 16.dp, end = 20.dp, top = 6.5.dp, bottom = 6.5.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.width(26.dp), contentAlignment = Alignment.CenterStart) {
      if (checked) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = ink, modifier = Modifier.size(16.dp))
    }
    Text(
      text, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
      style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
      modifier = Modifier.weight(1f),
    )
    if (trailing != null) Icon(painterResource(trailing), contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
  }
}

/** A small grey heading over a group of the filter menu's lines, as iOS menus name a section. */
@Composable
private fun FilterMenuLabel(text: String) {
  Text(
    text, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f), maxLines = 1, overflow = TextOverflow.Ellipsis,
    style = MaterialTheme.typography.labelMedium,
    modifier = Modifier.padding(start = 42.dp, end = 20.dp, top = 6.dp, bottom = 2.dp),
  )
}

/** The filter menu's break between groups: a faint inset line, as iOS menus have. */
@Composable
private fun FilterMenuDivider() {
  Box(
    Modifier.padding(horizontal = 20.dp, vertical = 3.dp).fillMaxWidth().height(1.dp)
      .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)),
  )
}

/**
 * The iCloud Photos app's Library bar: the oversized title and its date line on the left, with
 * the frosted filter and Select controls on the right, all on one row over the photos. In
 * selection the right-hand controls become filter and close, as in the Photos app.
 */
@Composable
private fun LibraryTopBar(
  title: String,
  years: String?,
  selecting: Boolean,
  note: PhotoSyncNote?,
  onNote: () -> Unit,
  fade: Float,
  onFilter: () -> Unit,
  onMore: () -> Unit,
  onSelect: () -> Unit,
  onCancel: () -> Unit,
  onFilterPlaced: (androidx.compose.ui.geometry.Rect) -> Unit,
  filterOpen: Boolean,
  onUpload: () -> Unit,
) {
  // Xiaomi's Library floats the title over a soft gradient that starts at the very top of the
  // screen (status bar included, so there is no seam) and melts away below the title. It only
  // shows once photos slide under it (`fade`, 0 at rest to 1 scrolled); at rest the page is bare.
  val ink = androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.onSurface, Color.White, fade)
  val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  // Like Xiaomi's, the scrim reaches well past the text and eases out over many stops, so its
  // lower edge is never seen. The text also carries a faint shadow for bright photos.
  val shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.45f * fade), blurRadius = 8f)
  Box(Modifier.fillMaxWidth().height(top + LIBRARY_BAR + 72.dp)) {
    Canvas(Modifier.fillMaxSize()) {
      drawRect(
        Brush.verticalGradient(
          0f to Color.Black.copy(alpha = 0.70f * fade),
          0.30f to Color.Black.copy(alpha = 0.60f * fade),
          0.55f to Color.Black.copy(alpha = 0.42f * fade),
          0.72f to Color.Black.copy(alpha = 0.24f * fade),
          0.86f to Color.Black.copy(alpha = 0.09f * fade),
          1f to Color.Transparent,
        ),
      )
    }
    Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)) {
      Row(
        Modifier.fillMaxWidth().padding(start = Space.page + 4.dp, end = Space.page),
        verticalAlignment = Alignment.Top,
      ) {
        // The iPhone's Photos header: a big bold "Library", the dates on screen in small grey
        // beneath it, and on the right a round filter button and a Select capsule.
        Column(Modifier.weight(1f).padding(top = 8.dp, end = 12.dp)) {
          Text(
            stringResource(R.string.photos_library),
            style = MaterialTheme.typography.headlineLarge.copy(shadow = shadow),
            fontWeight = FontWeight.Bold,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
          )
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(top = 8.dp),
        ) {
          // Upload stands on its own, left of the filter, rather than inside its menu.
          // The open filter menu covers it; through that glass it would show as a stray mark.
          Box(Modifier.graphicsLayer { alpha = if (filterOpen) 0f else 1f }) {
            LibraryGlassCircle(R.drawable.ic_add, stringResource(R.string.photos_upload), onUpload, tint = Color.White)
          }
          // Its place is reported so the filter menu can open from it, as iOS menus grow out of
          // the button that opens them.
          // While its menu is open the button has become the menu, so it is not drawn beneath it.
          Box(Modifier.onGloballyPositioned { onFilterPlaced(it.boundsInRoot()) }.graphicsLayer { alpha = if (filterOpen) 0f else 1f }) {
            LibraryGlassCircle(R.drawable.ic_filter, stringResource(R.string.photos_filter), onFilter, tint = Color.White)
          }
          LibraryGlassPill(stringResource(if (selecting) R.string.action_cancel else R.string.photos_select), if (selecting) onCancel else onSelect)
        }
      }
      // The second line, under the title and the controls so it has the whole width: the count
      // (or the dates on screen), then, when there is something about syncing, a bullet and it,
      // with a chevron that says there is more (touched, it opens the alert), as the iPhone's does.
      val line = listOfNotNull(title.takeIf { it.isNotBlank() }, years).joinToString(" · ")
      Box(Modifier.fillMaxWidth().padding(start = Space.page + 4.dp, end = Space.page)) {
        if (note != null) {
          val said = listOfNotNull(title.takeIf { it.isNotBlank() }, note.status).joinToString(" • ")
          Row(
            Modifier.clip(MaterialTheme.shapes.small).clickable(onClick = onNote).padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (note.syncing) Icon(painterResource(R.drawable.ic_sync), contentDescription = null, tint = ink.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
            Text(
              said, style = MaterialTheme.typography.bodyMedium.copy(shadow = shadow),
              color = ink.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            )
            Icon(painterResource(R.drawable.ic_chevron_right_bold), contentDescription = null, tint = ink.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
          }
        } else if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodyMedium.copy(shadow = shadow), color = ink.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
  }
}

/**
 * The iCloud Photos top bar's filter control: a frosted glass disc with the filter glyph,
 * the material the Photos app uses for its floating controls. Named for TalkBack.
 */
@Composable
private fun LibraryGlassCircle(icon: Int, label: String, onClick: () -> Unit, tint: androidx.compose.ui.graphics.Color? = null) {
  val extras = io.github.yashwanthkamireddi.skykeep.ui.theme.LocalExtras.current
  Box(
    Modifier.size(40.dp).clip(CircleShape).glass(CircleShape, extras)
      .clickable(onClick = onClick, role = androidx.compose.ui.semantics.Role.Button)
      .semantics { contentDescription = label },
    contentAlignment = Alignment.Center,
  ) {
    Icon(painterResource(icon), contentDescription = null, tint = tint ?: MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
  }
}

/** The Select pill: a frosted capsule with a word, as the Photos app's Select control. */
@Composable
private fun LibraryGlassPill(text: String, onClick: () -> Unit) {
  val extras = io.github.yashwanthkamireddi.skykeep.ui.theme.LocalExtras.current
  val shape = CircleShape
  Box(
    Modifier.clip(shape).glass(shape, extras)
      .clickable(onClick = onClick, role = androidx.compose.ui.semantics.Role.Button)
      .padding(horizontal = 16.dp, vertical = 9.dp)
      .semantics { contentDescription = text },
    contentAlignment = Alignment.Center,
  ) {
    // The iPhone's Select: plain white words on glass, no accent.
    Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
  }
}

/**
 * An upload from the Upload button as it stands: "Uploading 2 of 5" with a bar while it goes;
 * once through with some that couldn't go, which and why, with Try Again for those that may go
 * yet, until the person says OK.
 */
@Composable
private fun UploadPanel(up: SendToIphone.Upload, onTryAgain: () -> Unit, onDismiss: () -> Unit) {
  val t = up.tally
  Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      if (!up.ended) {
        Text(
          if (t.total <= 1) stringResource(R.string.photos_uploading_one) else stringResource(R.string.photos_uploading_progress, minOf(t.through + 1, t.total), t.total),
          style = MaterialTheme.typography.bodyLarge,
        )
        LinearProgressIndicator(
          progress = { if (t.total == 0) 0f else t.through / t.total.toFloat() }, modifier = Modifier.fillMaxWidth(),
          color = mark(Palette.App.Photos), trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {},
        )
      } else {
        val n = t.failed.size
        val notUploaded = pluralStringResource(R.plurals.photos_not_uploaded, n, n)
        Text(
          if (t.uploaded > 0) stringResource(R.string.photos_upload_result, pluralStringResource(R.plurals.photos_uploaded, t.uploaded, t.uploaded), notUploaded)
          else notUploaded,
          style = MaterialTheme.typography.bodyLarge,
        )
        for (why in t.failed.take(3)) {
          Text(why, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (n > 3) Text(pluralStringResource(R.plurals.photos_and_more, n - 3, n - 3), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.align(Alignment.End)) {
          TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) }
          if (t.again > 0) TextButton(onClick = onTryAgain) { Text(stringResource(R.string.action_try_again)) }
        }
      }
    }
  }
}

/**
 * The grid: months headed, photos square and edge to edge with a hairline between, as the
 * desktop draws them. Two fingers change how many a row holds (3 to 8); a long library gets a
 * scrubber on the right edge that names the month under the thumb.
 */
@Composable
private fun Grid(
  engine: AccountInterface, idx: PIndex, rows: List<Cell>, columns: Int, selected: Set<String>,
  state: androidx.compose.foundation.lazy.grid.LazyGridState, header: @Composable () -> Unit,
  thumbBounds: androidx.compose.runtime.snapshots.SnapshotStateMap<String, Rect>,
  fit: Boolean = false,
  // Inside the page's margins: the month headings start where the photos do.
  inset: Boolean = false,
  onColumns: (Int) -> Unit, onTap: (Int, Rect) -> Unit, onHold: (Int) -> Unit, modifier: Modifier,
) {
  val months = remember(rows) { rows.withIndex().filter { it.value is Cell.Month }.map { it.index to (it.value as Cell.Month).label } }
  val scope = rememberCoroutineScope()
  var scrubbing by remember { mutableStateOf<String?>(null) }
  var scrubY by remember { mutableFloatStateOf(0f) }
  val density = LocalDensity.current
  val scrollLabel = stringResource(R.string.photos_scroll_by_date)
  BoxWithConstraints(modifier.fillMaxWidth()) {
    val px = with(density) { (maxWidth / columns).roundToPx() }
    LazyVerticalGrid(
      GridCells.Fixed(columns), state = state,
      horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp),
      contentPadding = PaddingValues(bottom = LocalBottomBar.current + 16.dp),
      modifier = Modifier.fillMaxSize().pointerInput(columns) {
        // Two fingers only: one finger still scrolls the grid.
        awaitEachGesture {
          awaitFirstDown(requireUnconsumed = false)
          var zoom = 1f
          while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.none { it.pressed }) break
            if (event.changes.count { it.pressed } >= 2) {
              zoom *= event.calculateZoom()
              event.changes.forEach { it.consume() }
            }
          }
          val next = when {
            zoom > 1.25f -> (columns - if (columns > 5) 2 else 1).coerceAtLeast(3)
            zoom < 0.8f -> (columns + if (columns >= 5) 2 else 1).coerceAtMost(8)
            else -> columns
          }
          if (next != columns) onColumns(next)
        }
      },
    ) {
      item(key = "header", span = { GridItemSpan(maxLineSpan) }, contentType = "header") { header() }
      items(
        rows.size,
        key = { i -> when (val c = rows[i]) { is Cell.Month -> "m${c.first}"; is Cell.Photo -> idx.ids[c.at]; is Cell.Strip -> "r${idx.ids[c.ats.first()]}" } },
        span = { i -> if (rows[i] is Cell.Photo) GridItemSpan(1) else GridItemSpan(maxLineSpan) },
        contentType = { i -> when (rows[i]) { is Cell.Month -> 0; is Cell.Photo -> 1; is Cell.Strip -> 2 } },
      ) { i ->
        when (val c = rows[i]) {
          is Cell.Month -> Text(
            c.label, style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = if (inset) 0.dp else Space.page + 4.dp, top = if (c.first == 0) 4.dp else 24.dp, bottom = 10.dp),
          )
          is Cell.Photo -> {
            val id = idx.ids[c.at]
            val m = idx.marks[c.at].toInt()
            Thumb(
              engine, id, px, video = (m and 3) == 1, favorite = (m and 4) != 0, picked = id in selected, boundsReg = thumbBounds,
              onTap = { b -> onTap(c.at, b) }, onHold = { onHold(c.at) },
              // The Aspect Ratio Grid: the whole photo inside its square, the rest of the cell left bare.
              fit = if (fit) aspectOf(idx, c.at) else null,
            )
          }
          // Photos side by side in their own shapes, all as tall as the row.
          is Cell.Strip -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            c.ats.forEachIndexed { k, at ->
              val id = idx.ids[at]
              val m = idx.marks[at].toInt()
              Thumb(
                engine, id, px * 2, video = (m and 3) == 1, favorite = (m and 4) != 0, picked = id in selected, boundsReg = thumbBounds,
                onTap = { b -> onTap(at, b) }, onHold = { onHold(at) },
                modifier = Modifier.size(width = (c.ratios[k] * c.height).dp, height = c.height.dp),
              )
            }
          }
        }
      }
    }
    if (idx.ids.size > 300) {
      // The scrubber: drag the right edge to move through the years; the month shows beside it.
      Box(
        Modifier.align(Alignment.CenterEnd).width(36.dp).fillMaxHeight()
          .semantics { contentDescription = scrollLabel }
          .pointerInput(rows) {
            detectVerticalDragGestures(
              onDragStart = { scrubY = it.y },
              onDragEnd = { scrubbing = null },
              onDragCancel = { scrubbing = null },
            ) { change, _ ->
              scrubY = change.position.y.coerceIn(0f, size.height.toFloat())
              val target = ((scrubY / size.height) * (rows.size - 1)).roundToInt()
              scrubbing = months.lastOrNull { it.first <= target }?.second
              scope.launch { state.scrollToItem(target + 1) }
            }
          },
      )
      scrubbing?.let { label ->
        Surface(
          color = MaterialTheme.colorScheme.inverseSurface, contentColor = MaterialTheme.colorScheme.inverseOnSurface,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.align(Alignment.TopEnd).offset { IntOffset(-with(density) { 48.dp.roundToPx() }, scrubY.roundToInt() - 40) },
        ) { Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Thumb(engine: AccountInterface, id: String, px: Int, video: Boolean, favorite: Boolean, picked: Boolean, boundsReg: androidx.compose.runtime.snapshots.SnapshotStateMap<String, Rect>, onTap: (Rect) -> Unit, onHold: () -> Unit, modifier: Modifier = Modifier.aspectRatio(1f), fit: Float? = null) {
  val context = LocalContext.current
  val picture by produceState(thumbs.get(id), id) { if (value == null) value = thumbnail(context, engine, id, px) }
  // Report this cell's live screen bounds into the registry, so opening grows from it and closing
  // shrinks back to it even after the grid has scrolled; drop the entry when the cell leaves.
  var bounds by remember { mutableStateOf(Rect.Zero) }
  DisposableEffect(id) { onDispose { boundsReg.remove(id) } }
  // Fitted (`fit`, its width over height): the photo is as large as its square lets it be, centred,
  // and only it is touched, framed and marked; otherwise it fills the cell.
  val photo = if (fit != null) Modifier.aspectRatio(fit, matchHeightConstraintsFirst = fit < 1f) else Modifier.fillMaxSize()
  Box(modifier, contentAlignment = Alignment.Center) {
  Box(
    photo.background(MaterialTheme.colorScheme.surfaceContainerHigh)
      .onGloballyPositioned { bounds = it.boundsInRoot(); boundsReg[id] = bounds }
      .combinedClickable(onClick = { onTap(bounds) }, onLongClick = onHold, onLongClickLabel = stringResource(R.string.photos_select)),
  ) {
    picture?.let { Image(it, contentDescription = stringResource(if (video) R.string.photos_video else R.string.photos_photo), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    if (favorite) Icon(painterResource(R.drawable.ic_heart_fill), contentDescription = stringResource(R.string.photos_favorite), tint = Color.White, modifier = Modifier.align(Alignment.BottomStart).padding(5.dp).size(14.dp))
    if (video) Icon(painterResource(R.drawable.ic_play), contentDescription = null, tint = Color.White, modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp).size(14.dp))
    if (picked) {
      Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.18f)))
      Box(
        Modifier.align(Alignment.BottomEnd).padding(6.dp).size(22.dp).background(MaterialTheme.colorScheme.primary, CircleShape).border(1.5.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center,
      ) { Icon(painterResource(R.drawable.ic_check), contentDescription = stringResource(R.string.photos_selected_mark), tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp)) }
    }
  }
  }
}

/** What a selection can do, at the bottom: Share, Favorite, Hide (Show), Delete; Recover in Recently Deleted. */
@Composable
private fun SelectionBar(key: String, n: Int, readOnly: Boolean, modifier: Modifier, onShare: () -> Unit, onFavorite: () -> Unit, onHide: () -> Unit, onDelete: () -> Unit, onRecover: () -> Unit) {
  val shape = RoundedCornerShape(28.dp)
  Box(modifier.padding(horizontal = 14.dp).padding(bottom = LocalBottomBar.current + 4.dp).fillMaxWidth().frost(shape, io.github.yashwanthkamireddi.skykeep.ui.theme.LocalExtras.current)) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
      if (readOnly) {
        // A shared album's photos are shared from here, never changed.
        IconButton(onClick = onShare) { Icon(painterResource(R.drawable.ic_share), contentDescription = stringResource(R.string.action_share)) }
      } else if (key == "deleted") {
        TextButton(onClick = onRecover) { Text(stringResource(R.string.photos_recover)) }
        TextButton(onClick = onDelete) {
          Text(if (n == 1) stringResource(R.string.photos_delete_now) else pluralStringResource(R.plurals.photos_delete_n_now, n, n), color = MaterialTheme.colorScheme.error)
        }
      } else {
        IconButton(onClick = onShare) { Icon(painterResource(R.drawable.ic_share), contentDescription = stringResource(R.string.action_share)) }
        IconButton(onClick = onFavorite) { Icon(painterResource(R.drawable.ic_heart), contentDescription = stringResource(R.string.photos_favorite)) }
        IconButton(onClick = onHide) { Icon(painterResource(R.drawable.ic_eye_off), contentDescription = stringResource(if (key == "hidden") R.string.photos_show else R.string.photos_hide)) }
        IconButton(onClick = onDelete) { Icon(painterResource(R.drawable.ic_trash), contentDescription = stringResource(R.string.action_delete), tint = MaterialTheme.colorScheme.error) }
      }
    }
  }
}

/**
 * Collections: the places the desktop's sidebar lists, then the albums and the shared albums, each
 * with its newest photo. With a Shared Library, which library the views show is chosen here, as
 * the desktop's switcher chooses it.
 */
@Composable
private fun Collections(
  engine: AccountInterface, albums: List<PAlbum>, shared: List<PSharedAlbum>, library: PLibraryChoice?,
  onBack: () -> Unit, onOpen: (String) -> Unit, onLibrary: (PLibrary) -> Unit, standalone: Boolean = false,
  accountButton: (@Composable () -> Unit)? = null,
) {
  // In the standalone Photos app the two-tab bar is the way back; the system back is handled by
  // PhotosPage, and this page has no separate back arrow.
  BackHandler(enabled = !standalone, onBack = onBack)
  val pairs = albums.chunked(3)
  val sharedPairs = shared.chunked(3)
  TitledList(
    stringResource(R.string.photos_collections),
    onBack = if (standalone) null else onBack,
    backLabel = stringResource(R.string.photos_library),
    // The account, top right, as the iPhone's Photos has it: where the settings are opened from.
    actions = { accountButton?.invoke() },
    // The photo-only app's pages put their title at the very top, on the controls' row, as its
    // Library does.
    titleInBar = standalone,
  ) {
    if (library?.hasShared == true) item {
      SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = Space.page).padding(bottom = 16.dp)) {
        LIBRARIES.forEachIndexed { i, (which, label) ->
          SegmentedButton(
            selected = library.showing == which, onClick = { onLibrary(which) },
            shape = SegmentedButtonDefaults.itemShape(i, LIBRARIES.size),
          ) { Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
      }
    }
    item { SectionHeader(stringResource(R.string.photos_types)) }
    item {
      GroupCard(PLACES.drop(1), inset = 56, modifier = Modifier.padding(horizontal = Space.page)) { p ->
        ListRow(
          p.title(), chevron = true, onClick = { onOpen(p.key) },
          leading = { Icon(painterResource(p.icon), contentDescription = null, tint = mark(Palette.App.Photos), modifier = Modifier.size(24.dp)) },
          trailing = if (p.key == "hidden") ({ Icon(painterResource(R.drawable.ic_lock), contentDescription = stringResource(R.string.photos_locked), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp)) }) else null,
        )
      }
    }
    if (albums.isNotEmpty()) {
      item { SectionHeader(stringResource(R.string.photos_albums)) }
      items(pairs.size) { r ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = Space.page).padding(bottom = 14.dp)) {
          for (a in pairs[r]) AlbumTile(engine, a, Modifier.weight(1f)) { onOpen("album:${a.id}") }
          repeat(3 - pairs[r].size) { Spacer(Modifier.weight(1f)) }
        }
      }
    }
    if (shared.isNotEmpty()) {
      item { SectionHeader(stringResource(R.string.photos_shared_albums)) }
      items(sharedPairs.size) { r ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = Space.page).padding(bottom = 14.dp)) {
          for (a in sharedPairs[r]) SharedAlbumTile(engine, a, Modifier.weight(1f)) { onOpen("$SHARED${a.zone}") }
          repeat(3 - sharedPairs[r].size) { Spacer(Modifier.weight(1f)) }
        }
      }
    }
  }
}

/** A shared album: its newest photo, its name and how many it holds, as icloud.com lists them. */
@Composable
private fun SharedAlbumTile(engine: AccountInterface, a: PSharedAlbum, modifier: Modifier, onClick: () -> Unit) {
  val context = LocalContext.current
  val cover by produceState<ImageBitmap?>(null, a.zone, a.cover) { value = a.cover?.let { thumbnail(context, engine, it, 360) } }
  Column(modifier.clickable(onClick = onClick).semantics(mergeDescendants = true) {}) {
    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
      cover?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
    Text(a.title ?: stringResource(R.string.photos_shared_album), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
    Text(
      pluralStringResource(R.plurals.photos_items, a.count.toInt(), a.count.toInt()),
      style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun AlbumTile(engine: AccountInterface, a: PAlbum, modifier: Modifier, onClick: () -> Unit) {
  val context = LocalContext.current
  val cover by produceState<Pair<ImageBitmap?, Int>>(null to -1, a.id) {
    val idx = withContext(Dispatchers.IO) { runCatching { engine.photoIndex(PView.Album(a.id)) }.getOrNull() }
    value = (idx?.ids?.firstOrNull()?.let { thumbnail(context, engine, it, 360) }) to (idx?.ids?.size ?: 0)
  }
  Column(modifier.clickable(onClick = onClick).semantics(mergeDescendants = true) {}) {
    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
      cover.first?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
    Text(a.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
    if (cover.second >= 0) Text("${cover.second}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

/**
 * A photo full screen: swipe for the next, pinch or double-tap to zoom, tap to show or hide the
 * bars; Share, Favorite and Delete (with Undo) at the bottom; a film plays where it is.
 */
@Composable
private fun Viewer(engine: AccountInterface, idx: PIndex, start: Int, readOnly: Boolean, onClose: () -> Unit, onPage: (Int) -> Unit = {}, onFlag: (String, PFlag, Boolean, Int?) -> Unit) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val extras = io.github.yashwanthkamireddi.skykeep.ui.theme.LocalExtras.current
  val photoDrag = LocalPhotoDrag.current
  BackHandler(onBack = onClose)
  FullScreen()
  val pager = rememberPagerState(initialPage = start) { idx.ids.size }
  var bars by remember { mutableStateOf(true) }
  // Whether the current Live photo's clip is on screen, reported by its page (hides the badge).
  var livePlaying by remember { mutableStateOf(false) }
  // The Info view, as the iPhone has it: the photo slides up and its details show below it.
  // `infoP` runs 0 (closed) .. 1 (open); a swipe up on the photo drags it open with the finger, a
  // swipe down drags it shut, and the "i" button opens or shuts it.
  var infoP by remember { mutableFloatStateOf(0f) }
  // How far the photo rises when Info is open, in pixels (set from the photo's fitted height).
  var infoShift by remember { mutableFloatStateOf(1f) }
  val settleJob = remember { arrayOfNulls<kotlinx.coroutines.Job>(1) }
  fun animateInfo(to: Float) {
    settleJob[0]?.cancel()
    settleJob[0] = scope.launch {
      Animatable(infoP).animateTo(to, androidx.compose.animation.core.spring(dampingRatio = 0.9f, stiffness = 380f)) { infoP = value }
    }
  }
  val info = infoP > 0.5f
  // Where the current Info swipe began (0 closed, 1 open), and the screen height for its 4% rule.
  val infoStart = remember { floatArrayOf(0f) }
  val screenH = remember { floatArrayOf(0f) }
  val infoDrag = remember {
    InfoDrag(
      open = { infoP > 0.5f },
      onStart = { settleJob[0]?.cancel(); infoStart[0] = if (infoP > 0.5f) 1f else 0f },
      onDelta = { dy -> settleJob[0]?.cancel(); infoP = (infoP - dy / infoShift).coerceIn(0f, 1f) },
      onEnd = { vy ->
        // Like the swipe-down close: moving 4% of the screen (or a quick flick) is enough.
        val moved = kotlin.math.abs(infoP - infoStart[0]) * infoShift
        val far = screenH[0] > 0f && moved > screenH[0] * DISMISS_FRACTION
        val opening = infoStart[0] < 0.5f
        val toOpen = if (opening) far || vy < -600f else !(far || vy > 600f)
        animateInfo(if (toOpen) 1f else 0f)
      },
    )
  }
  // Back closes the Info view first, as on the iPhone; registered after the close handler so it wins.
  BackHandler(enabled = info) { animateInfo(0f) }
  // Report the photo on screen so the overlay can shrink back to the right thumbnail.
  LaunchedEffect(pager.currentPage) { onPage(pager.currentPage) }
  var viewW by remember { mutableIntStateOf(0) }
  var viewH by remember { mutableIntStateOf(0) }
  Box(Modifier.fillMaxSize().background(Color.Black).onSizeChanged { viewW = it.width; viewH = it.height }) {
    // Where the current photo's fitted picture ends, and how far it must rise so its foot sits at
    // 40% of the screen with Info open (a tall photo rises further, its top leaving the screen).
    val curId = idx.ids[pager.currentPage]
    val aspect = thumbs.get(curId)?.let { if (it.height > 0) it.width.toFloat() / it.height else null } ?: 0.75f
    val fitH = if (viewW > 0) minOf(viewH.toFloat(), viewW / aspect) else 0f
    val photoBottom = (viewH + fitH) / 2f
    val shift = (photoBottom - viewH * 0.40f).coerceAtLeast(1f)
    SideEffect { infoShift = shift; screenH[0] = viewH.toFloat() }
    // Newest-on-the-right, to match the filmstrip: page 0 (newest, taken_at DESC) renders at the
    // right end, and swiping right-to-left walks back in time.
    HorizontalPager(
      pager, key = { idx.ids[it] }, beyondViewportPageCount = 1, reverseLayout = true,
      // Swipe-down moves only the photo: it follows the finger and shrinks a little.
      // With Info open the photo rises to make room for its details below.
      modifier = Modifier.fillMaxSize().graphicsLayer {
        val d = photoDrag
        val o = d?.offset() ?: Offset.Zero
        val s = d?.scale() ?: 1f
        translationX = o.x; translationY = o.y - infoP * infoShift; scaleX = s; scaleY = s
      },
    ) { page ->
      Page(engine, idx.ids[page], kind = idx.marks[page].toInt() and 3, current = pager.currentPage == page, onPlaying = { livePlaying = it }, infoDrag = infoDrag) { bars = !bars }
    }
    // The details, below the risen photo; they rise with it and fade in.
    if (infoP > 0f && viewH > 0) {
      val density = LocalDensity.current
      val top = photoBottom - shift * infoP + with(density) { 12.dp.toPx() }
      PhotoInfo(
        engine, curId, idx.taken[pager.currentPage],
        Modifier.fillMaxWidth()
          .offset { IntOffset(0, top.roundToInt()) }
          .height(with(density) { (viewH - top).coerceAtLeast(0f).toDp() })
          .graphicsLayer { alpha = infoP * (photoDrag?.bars?.invoke() ?: 1f) },
        infoDrag = infoDrag,
      )
    }
    // The current Live photo's "LIVE" badge: fixed on screen (it does not ride the photo during a
    // swipe-down), fading with the drag like the buttons, and fading out while the clip plays.
    val currentLive = (idx.marks.getOrNull(pager.currentPage)?.toInt()?.and(3)) == 2
    AnimatedVisibility(
      currentLive && !livePlaying, enter = fadeIn(), exit = fadeOut(),
      modifier = Modifier.align(Alignment.TopStart).graphicsLayer { alpha = (photoDrag?.bars?.invoke() ?: 1f) * (1f - infoP) },
    ) {
      Box(
        // The same frosted glass as the tab bar and the viewer's buttons.
        Modifier.statusBarsPadding().padding(start = 16.dp, top = 74.dp)
          .clip(RoundedCornerShape(50)).glass(RoundedCornerShape(50), extras).padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(painterResource(R.drawable.ic_live), contentDescription = stringResource(R.string.photos_live), tint = Color.White, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text(stringResource(R.string.photos_live), style = MaterialTheme.typography.labelMedium, color = Color.White)
        }
      }
    }
    val at = pager.currentPage
    val id = idx.ids[at]
    val favorite = (idx.marks[at].toInt() and 4) != 0
    // Top: round back, a centred date pill, and round "more" -- the iPhone Photos layout.
    // The buttons stay where they are during a swipe-down and only fade with its distance.
    // With Info open the top bar steps aside, as the iPhone's does.
    AnimatedVisibility(bars && infoP < 0.99f, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopStart).graphicsLayer { alpha = (photoDrag?.bars?.invoke() ?: 1f) * (1f - infoP) }) {
      Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ViewerButton(R.drawable.ic_back, stringResource(R.string.action_back), onClose)
        // The title pill sits centred, as tall as the round buttons, in two lines (big over small),
        // as the iPhone has it: with a place, the place over the date and time; without one, the
        // date over the time. The year shows only when it is not this one.
        val taken = Instant.ofEpochSecond(idx.taken[at]).atZone(ZoneId.systemDefault())
        val item = rememberItem(engine, id)
        val address = rememberAddress(item?.latitude, item?.longitude)
        val placeName = address?.let { a -> landmark(a) ?: a.subLocality ?: a.locality ?: a.subAdminArea ?: a.adminArea }
        val locale = java.util.Locale.getDefault()
        fun fmt(skeleton: String) = java.time.format.DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton), locale)
        val date = taken.format(fmt(if (taken.year == java.time.LocalDate.now().year) "MMMd" else "yMMMd"))
        val time = taken.format(fmt(if (android.text.format.DateFormat.is24HourFormat(context)) "Hm" else "hm"))
        val (big, small) = if (placeName != null) placeName to "$date  $time" else date to time
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
          Column(
            Modifier.height(48.dp).widthIn(min = 120.dp).clip(RoundedCornerShape(50)).glass(RoundedCornerShape(50), extras)
              .padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
          ) {
            Text(
              big, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, lineHeight = 18.sp),
            )
            Text(
              small, color = Color.White.copy(alpha = 0.85f), maxLines = 1,
              style = MaterialTheme.typography.labelSmall.copy(lineHeight = 14.sp),
            )
          }
        }
        ViewerButton(R.drawable.ic_more_horizontal, stringResource(R.string.photos_more), { /* TODO: viewer more menu */ })
      }
    }
    // Bottom: the filmstrip of thumbnails, then a centred action pill flanked by share and delete.
    AnimatedVisibility(bars, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = photoDrag?.bars?.invoke() ?: 1f }) {
      Column(
        Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)))).navigationBarsPadding().padding(top = 16.dp, bottom = 8.dp),
      ) {
        // The filmstrip fades away while Info is open; the buttons stay.
        Filmstrip(engine, idx, pager, Modifier.fillMaxWidth().padding(bottom = 12.dp).graphicsLayer { alpha = 1f - infoP })
        Row(
          Modifier.fillMaxWidth().padding(horizontal = 20.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ViewerButton(R.drawable.ic_share, stringResource(R.string.action_share), { scope.launch { share(context, engine, listOf(id)) } })
          // The middle actions ride one glass pill, as the iPhone groups them.
          Row(
            Modifier.clip(RoundedCornerShape(50)).glass(RoundedCornerShape(50), extras).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (!readOnly) ViewerButton(if (favorite) R.drawable.ic_heart_fill else R.drawable.ic_heart, stringResource(if (favorite) R.string.photos_unfavorite else R.string.photos_favorite), { onFlag(id, PFlag.FAVORITE, !favorite, null) }, bare = true)
            ViewerButton(R.drawable.ic_info, stringResource(R.string.photos_info), { animateInfo(if (info) 0f else 1f) }, bare = true, on = info)
            ViewerButton(R.drawable.ic_filter, stringResource(R.string.photos_adjust), { /* TODO: adjust */ }, bare = true)
          }
          // A shared album's photo is only looked at and shared, never deleted from here.
          if (!readOnly) ViewerButton(R.drawable.ic_trash, stringResource(R.string.action_delete), { onFlag(id, PFlag.DELETED, true, R.string.photos_moved_to_deleted); if (idx.ids.size <= 1) onClose() })
          else Spacer(Modifier.size(48.dp))
        }
      }
    }
  }
}

/** Places already named, by rounded coordinates, so paging back and forth asks only once. */
private val places = LruCache<String, android.location.Address>(256)

/** One photo's details from the library, or null while loading. */
@Composable
private fun rememberItem(engine: AccountInterface, id: String): uniffi.quince_mobile.PItem? {
  val item by produceState<uniffi.quince_mobile.PItem?>(null, id) {
    value = withContext(Dispatchers.IO) { runCatching { engine.photoItem(id) }.getOrNull() }
  }
  // produceState keeps its last value when the key changes, so while the next photo loads (or if
  // it has no record) the previous photo's details would still show: only hand back this one's.
  return item?.takeIf { it.id == id }
}

/**
 * The place at a photo's coordinates, from Android's geocoder (it asks the phone's location
 * service, online), or null when it has none or cannot name it.
 */
@Composable
private fun rememberAddress(lat: Double?, lon: Double?): android.location.Address? {
  val context = LocalContext.current
  val key = if (lat != null && lon != null) "%.4f,%.4f".format(java.util.Locale.ROOT, lat, lon) else null
  val address by produceState(key?.let { places.get(it) }, key) {
    // Start from this photo's place (or none): produceState would otherwise keep the previous
    // photo's place when this one has no coordinates.
    value = key?.let { places.get(it) }
    if (key == null || lat == null || lon == null || value != null || !android.location.Geocoder.isPresent()) return@produceState
    value = withContext(Dispatchers.IO) {
      runCatching {
        @Suppress("DEPRECATION")
        android.location.Geocoder(context).getFromLocation(lat, lon, 1)?.firstOrNull()
      }.getOrNull()
    }?.also { places.put(key, it) }
  }
  return address
}

/**
 * The place's name as the geocoder gives it (its `featureName`), always used when it has one --
 * a landmark, a block, or a house number, whatever the phone's service returns.
 */
private fun landmark(a: android.location.Address): String? = a.featureName?.trim()?.takeIf { it.isNotEmpty() }

/** Which way a vertical one-finger swipe on the photo goes: 5 Info, 2 dismiss, 3 not ours. */
private fun verticalMode(dx: Float, dy: Float, infoDrag: InfoDrag?, dismiss: PhotoDismiss?): Int {
  if (abs(dy) <= abs(dx)) return 3
  val open = infoDrag?.open() == true
  return when {
    infoDrag != null && dy < 0f && !open -> 5 // up: open Info
    infoDrag != null && dy > 0f && open -> 5  // down with Info open: shut it
    dismiss != null && dy > 0f && !open -> 2  // down: close the viewer
    else -> 3
  }
}

/** What a photo's own file says of how it was shot (its EXIF), where it says it. */
private class Exif(
  val camera: String?, val lens: String?, val mm35: Int?, val mm: Double?,
  val iso: Int?, val ev: Double?, val fNumber: Double?, val exposure: Double?,
)

private fun readExif(file: File): Exif? = runCatching {
  val e = android.media.ExifInterface(file.path)
  fun s(tag: String) = e.getAttribute(tag)?.trim()?.takeIf { it.isNotEmpty() }
  fun d(tag: String) = e.getAttributeDouble(tag, Double.NaN).takeIf { !it.isNaN() }
  val make = s(android.media.ExifInterface.TAG_MAKE)
  val model = s(android.media.ExifInterface.TAG_MODEL)
  // "Apple" + "iPhone 14" reads "Apple iPhone 14"; a model that already names its maker stays as is.
  val camera = when {
    model == null -> make
    make == null || model.startsWith(make, ignoreCase = true) -> model
    else -> "$make $model"
  }
  Exif(
    camera = camera,
    // The platform ExifInterface knows these tags but keeps their constants hidden.
    lens = s("LensModel"),
    mm35 = e.getAttributeInt(android.media.ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, 0).takeIf { it > 0 },
    mm = d(android.media.ExifInterface.TAG_FOCAL_LENGTH)?.takeIf { it > 0 },
    iso = (e.getAttributeInt("PhotographicSensitivity", 0).takeIf { it > 0 }
      ?: e.getAttributeInt(android.media.ExifInterface.TAG_ISO_SPEED_RATINGS, 0).takeIf { it > 0 }),
    ev = d(android.media.ExifInterface.TAG_EXPOSURE_BIAS_VALUE),
    fNumber = d(android.media.ExifInterface.TAG_F_NUMBER)?.takeIf { it > 0 },
    exposure = d(android.media.ExifInterface.TAG_EXPOSURE_TIME)?.takeIf { it > 0 },
  )
}.getOrNull()

/**
 * The Info view's details, as the iPhone lays them out below the risen photo: the title and
 * caption; a card with when it was taken and its file name, the camera and file type, the lens
 * and the picture's size, then ISO / focal length / exposure bias / aperture / shutter; and where
 * it was taken. The shooting details come from the photo's own file: the viewer's copy when it
 * kept them, else the original, fetched once.
 */
@Composable
private fun PhotoInfo(engine: AccountInterface, id: String, taken: Long, modifier: Modifier = Modifier, infoDrag: InfoDrag? = null) {
  val context = LocalContext.current
  val p = rememberItem(engine, id)
  // Swipe down on the details, once they are scrolled to the top, pulls the photo back down and
  // shuts Info -- the same drag as on the photo itself, with the same 4% rule on release. What the
  // list cannot scroll (it is at its top) is handed to the Info drag; pushing back up while
  // dragging undoes it first.
  val pullBack = remember(infoDrag) {
    object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
      var active = false
      override fun onPreScroll(available: Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): Offset {
        val d = infoDrag ?: return Offset.Zero
        if (active && available.y < 0f) { d.onDelta(available.y); return Offset(0f, available.y) }
        return Offset.Zero
      }
      override fun onPostScroll(consumed: Offset, available: Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): Offset {
        val d = infoDrag ?: return Offset.Zero
        if (source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput && available.y > 0f) {
          if (!active) { active = true; d.onStart() }
          d.onDelta(available.y)
          return Offset(0f, available.y)
        }
        return Offset.Zero
      }
      override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
        if (!active) return androidx.compose.ui.unit.Velocity.Zero
        active = false
        infoDrag?.onEnd(available.y)
        return available
      }
    }
  }
  val lat = p?.latitude
  val lon = p?.longitude
  // The place's full name: area, city, province, country.
  val place = rememberAddress(lat, lon)?.let { a ->
    listOfNotNull(landmark(a), a.subLocality ?: a.locality, a.locality, a.adminArea, a.countryName).distinct().joinToString(", ").ifBlank { null }
  }
  // How it was shot, from the photo's own file. Not for a video (its file is not a picture).
  val exif by produceState<Exif?>(null, p?.id, p?.video) {
    // Drop the previous photo's details first, so a video or a photo without them shows none.
    value = null
    val it = p ?: return@produceState
    if (it.video) return@produceState
    value = withContext(Dispatchers.IO) {
      val medium = cached(context, id, "medium")
      (if (medium.exists()) readExif(medium) else null)?.takeIf { x -> x.camera != null } ?: run {
        val full = cached(context, id, "full").also { f -> f.parentFile?.mkdirs() }
        val ok = full.exists() || runCatching { engine.photoFile(id, PSize.FULL, full.path) }.getOrDefault(false)
        if (ok) readExif(full) else null
      }
    }
  }
  val card = RoundedCornerShape(20.dp)
  val cardBg = Color.White.copy(alpha = 0.13f)
  val line = Color.White.copy(alpha = 0.12f)
  val dim = Color.White.copy(alpha = 0.62f)
  val pad = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
  Column(
    modifier.nestedScroll(pullBack).verticalScroll(rememberScrollState())
      .padding(horizontal = 14.dp)
      // Clear of the buttons that stay at the foot.
      .navigationBarsPadding().padding(bottom = 88.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // What the person wrote in Photos' Info.
    val title = p?.title?.takeIf { it.isNotBlank() }
    val caption = p?.caption?.takeIf { it.isNotBlank() }
    if (title != null || caption != null) Column(Modifier.fillMaxWidth().clip(card).background(cardBg).then(pad)) {
      title?.let { Text(it, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = Color.White) }
      caption?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = Color.White) }
    }
    Column(Modifier.fillMaxWidth().clip(card).background(cardBg)) {
      // When it was taken, as the iPhone writes it: "Friday · Dec 11, 2026 · 9:08 PM", then the file.
      val zoned = Instant.ofEpochSecond(p?.takenAt ?: taken).atZone(ZoneId.systemDefault())
      val locale = java.util.Locale.getDefault()
      fun fmt(skeleton: String) = java.time.format.DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton), locale)
      val clock = if (android.text.format.DateFormat.is24HourFormat(context)) "Hm" else "hm"
      Column(pad) {
        Text(
          listOf(zoned.format(fmt("EEEE")), zoned.format(fmt("yMMMd")), zoned.format(fmt(clock))).joinToString(" · "),
          style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = Color.White,
        )
        p?.filename?.let { Text(it.substringBeforeLast('.'), style = MaterialTheme.typography.bodyMedium, color = dim) }
      }
      if (p == null) return@Column
      // The camera, with the file's type in a chip at the right.
      val type = p.uti?.let { u ->
        when {
          u.contains("quicktime") -> "MOV"
          u.contains("mpeg-4") -> "MP4"
          else -> u.substringAfterLast('.').uppercase()
        }
      }
      Box(Modifier.fillMaxWidth().height(1.dp).background(line))
      Row(pad.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
          exif?.camera ?: "-", style = MaterialTheme.typography.bodyLarge, color = Color.White,
          maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        type?.let {
          Text(
            it, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Color.White,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }
      // The lens ("Main Camera — 26 mm"), then the picture: megapixels, pixels, bytes, length, kind.
      Box(Modifier.fillMaxWidth().height(1.dp).background(line))
      Column(pad) {
        exif?.let { x ->
          val l = x.lens?.lowercase()
          val role = when {
            l == null -> null
            "front" in l -> R.string.photos_info_cam_front
            "ultra" in l -> R.string.photos_info_cam_ultra
            "telephoto" in l -> R.string.photos_info_cam_tele
            "wide" in l || "back" in l -> R.string.photos_info_cam_main
            else -> null
          }
          val name = if (role != null) stringResource(role) else x.lens
          val mm = x.mm35 ?: x.mm?.roundToInt()
          listOfNotNull(name, mm?.let { "$it mm" }).joinToString(" — ").takeIf { it.isNotEmpty() }?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
        val mp = if (p.width > 0 && p.height > 0) (p.width * p.height / 1_000_000.0).let { if (it >= 10) "${it.roundToInt()} MP" else "%.1f MP".format(it) } else null
        val dims = if (p.width > 0 && p.height > 0) "${p.width} × ${p.height}" else null
        val bytes = p.size?.let { android.text.format.Formatter.formatShortFileSize(context, it) }
        val length = p.duration?.takeIf { p.video }?.let { val s = it.roundToInt(); "%d:%02d".format(s / 60, s % 60) }
        val kind = when {
          p.live -> stringResource(R.string.photos_live)
          p.portrait -> stringResource(R.string.photos_info_portrait)
          else -> null
        }
        listOfNotNull(mp, dims, bytes, length, kind).joinToString(" · ").takeIf { it.isNotEmpty() }?.let {
          Text(it, style = MaterialTheme.typography.bodyMedium, color = dim)
        }
      }
      // ISO · focal length · exposure bias · aperture · shutter, "-" where the file does not say.
      if (!p.video) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(line))
        val x = exif
        val ev = x?.ev?.let { v -> if (kotlin.math.abs(v) < 0.05) "0 ev" else "%+.1f ev".format(v) }
        val shutter = x?.exposure?.let { t -> if (t >= 1.0) "${t.roundToInt()} s" else "1/${(1.0 / t).roundToInt()} s" }
        val cells = listOf(
          x?.iso?.let { "ISO $it" },
          (x?.mm35 ?: x?.mm?.roundToInt())?.let { "$it mm" },
          ev,
          x?.fNumber?.let { "ƒ%.1f".format(it) },
          shutter,
        )
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
          cells.forEachIndexed { i, c ->
            if (i > 0) Box(Modifier.width(1.dp).height(22.dp).background(line))
            Text(
              c ?: "-", style = MaterialTheme.typography.bodySmall, color = dim, maxLines = 1,
              textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }
    // Where it was taken: the place's name and the coordinates, or that Apple has no place for it.
    Column(Modifier.fillMaxWidth().clip(card).background(cardBg).then(pad)) {
      if (lat != null && lon != null) {
        place?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = Color.White) }
        val ns = if (lat >= 0) "N" else "S"
        val ew = if (lon >= 0) "E" else "W"
        Text("%.4f° %s, %.4f° %s".format(kotlin.math.abs(lat), ns, kotlin.math.abs(lon), ew), style = MaterialTheme.typography.bodySmall, color = dim)
      } else {
        Text(stringResource(R.string.photos_info_no_place), style = MaterialTheme.typography.bodyLarge, color = dim)
      }
    }
  }
}

/**
 * The strip of thumbnails under a full-screen photo, as the iPhone Photos app has it: a row that
 * scrolls, the current photo a wider framed cell. Dragging the strip scrubs the pager, and paging
 * the photo scrolls the strip to keep the current cell centred.
 */
@Composable
private fun Filmstrip(
  engine: AccountInterface,
  idx: PIndex,
  pager: androidx.compose.foundation.pager.PagerState,
  modifier: Modifier = Modifier,
) {
  val scope = rememberCoroutineScope()
  val listState = androidx.compose.foundation.lazy.rememberLazyListState()
  val tall = 36.dp           // every cell's height
  val narrow = tall * 9 / 16 // an unselected cell: an upright 16:9 crop (height:width)
  val square = tall          // the current cell: a square (width == height)
  val gap = 3.dp

  // Tell a USER drag apart from a programmatic scroll: isScrollInProgress is true for both, which
  // made the two sides feed each other and judder. interactionSource only fires on a real finger.
  val stripDragged by listState.interactionSource.collectIsDraggedAsState()
  // The finger owns the strip from the drag's start until its fling has coasted to a stop, as on
  // the iPhone: a quick swipe keeps gliding after release instead of stopping dead. Only once the
  // strip is still does it snap to the nearest cell and hand control back to the pager.
  var stripDriving by remember { mutableStateOf(false) }
  // While the strip is driven, EVERY cell shrinks to a plain strip and stays there (the iPhone
  // does not grow cells as they fly past). This factor eases the whole strip's growth off as the
  // drag starts (the current square shrinks animatedly) and back on when it settles (the centred
  // cell grows). It multiplies each cell's per-position nearness.
  val growFactor by androidx.compose.animation.core.animateFloatAsState(
    targetValue = if (stripDriving) 0f else 1f,
    animationSpec = androidx.compose.animation.core.tween(durationMillis = 220),
    label = "strip-grow",
  )
  // The continuous photo position: whole page plus in-flight swipe fraction. A half-swipe (or a
  // half-swipe pulled back) deforms by half.
  val pagerPos by remember { derivedStateOf { pager.currentPage + pager.currentPageOffsetFraction } }

  val density = LocalDensity.current
  val stepPx = with(density) { (narrow + gap).roundToPx() }
  // The strip follows the pager's CONTINUOUS position whenever the pager is the driver -- while
  // swiping AND during the settle/fling after release -- so the cell that is growing slides to
  // the centre in step with its growth. Only skipped while the strip itself is being dragged, to
  // avoid a feedback loop.
  LaunchedEffect(Unit) {
    snapshotFlow { pagerPos }.collect { pos ->
      if (!stripDriving) {
        val whole = pos.toInt().coerceIn(0, (idx.ids.size - 1).coerceAtLeast(0))
        val frac = pos - whole
        listState.scrollToItem(whole, (frac * stepPx).toInt())
      }
    }
  }
  // Strip dragged by the finger -> the big image follows live. Guarded on stripDragged so the
  // pager's own scrolls do not loop back.
  LaunchedEffect(Unit) {
    snapshotFlow { if (stripDriving) centreIndexOf(listState) else -1 }
      .collect { centre -> if (centre >= 0 && centre != pager.currentPage) runCatching { pager.scrollToPage(centre) } }
  }
  // Start the strip centred on the opened photo.
  LaunchedEffect(Unit) { listState.scrollToItem(pager.currentPage.coerceAtLeast(0)) }
  // A finger on the strip takes it over.
  LaunchedEffect(stripDragged) { if (stripDragged) stripDriving = true }
  // When the strip has stopped moving after a drag (its fling included), snap the nearest cell to
  // centre, let it grow, and give the strip back to the pager. Waiting for the fling to end is
  // what lets a fast swipe coast on.
  LaunchedEffect(Unit) {
    snapshotFlow { listState.isScrollInProgress to stripDragged }.collect { (scrolling, dragged) ->
      if (stripDriving && !scrolling && !dragged) {
        val centre = centreIndexOf(listState)
        if (centre >= 0) {
          if (centre != pager.currentPage) runCatching { pager.animateScrollToPage(centre) }
          runCatching { listState.animateScrollToItem(centre) }
        }
        stripDriving = false
      }
    }
  }
  // No separate settle-tidy needed: the continuous follow above already lands the strip exactly
  // centred when the pager position reaches a whole number.

  BoxWithConstraints(modifier) {
    val side = (maxWidth - square) / 2
    androidx.compose.foundation.lazy.LazyRow(
      state = listState,
      horizontalArrangement = Arrangement.spacedBy(gap),
      contentPadding = PaddingValues(horizontal = side),
      verticalAlignment = Alignment.CenterVertically,
      // `idx.ids` runs newest -> oldest (taken_at DESC); reverseLayout puts the newest at the right.
      reverseLayout = true,
      modifier = Modifier.fillMaxWidth().height(tall + 8.dp),
    ) {
      items(idx.ids.size, key = { idx.ids[it] }) { i ->
        // A cell's width tracks how close it is to the continuous position (1 at centre, 0 a cell
        // away), so a half-swipe of the big image grows it halfway. `growFactor` eases the whole
        // strip flat while it is being dragged, so during a drag every cell is a plain strip and
        // only the settled centre grows back.
        val base = (1f - kotlin.math.abs(i - pagerPos).toFloat()).coerceIn(0f, 1f)
        val nearness = base * growFactor
        val w = narrow + (square - narrow) * nearness
        FilmstripCell(engine, idx.ids[i], w, tall, nearness) {
          scope.launch { pager.animateScrollToPage(i) }
        }
      }
    }
  }
}

/** The index of the cell nearest the strip's horizontal centre, or -1 if none is laid out. */
private fun centreIndexOf(listState: androidx.compose.foundation.lazy.LazyListState): Int {
  val info = listState.layoutInfo
  if (info.visibleItemsInfo.isEmpty()) return -1
  val centre = info.viewportStartOffset + (info.viewportEndOffset - info.viewportStartOffset) / 2
  return info.visibleItemsInfo.minByOrNull { kotlin.math.abs((it.offset + it.size / 2) - centre) }?.index ?: -1
}

/** One thumbnail in the filmstrip: a slim strip, widening toward a square as it nears the centre. */
@Composable
private fun FilmstripCell(engine: AccountInterface, id: String, width: Dp, height: Dp, @Suppress("UNUSED_PARAMETER") nearness: Float, onClick: () -> Unit) {
  val context = LocalContext.current
  val px = with(LocalDensity.current) { height.roundToPx() }
  val pic by produceState(thumbs.get(id), id) { if (value == null) value = thumbnail(context, engine, id, px) }
  Box(
    Modifier.width(width).height(height).clip(RoundedCornerShape(4.dp))
      .background(Color.White.copy(alpha = 0.12f))
      .clickable(onClick = onClick),
  ) {
    pic?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
  }
}

@Composable
private fun Page(engine: AccountInterface, id: String, kind: Int, current: Boolean, onPlaying: (Boolean) -> Unit = {}, infoDrag: InfoDrag? = null, onTap: () -> Unit) {
  // kind: 0 image, 1 video, 2 Live. A video plays from a tap on its play button; a Live photo
  // plays its short clip while held, as the iPhone does, and rests on the still otherwise.
  val video = kind == 1
  val live = kind == 2
  val context = LocalContext.current
  val picture by produceState<ImageBitmap?>(thumbs.get(id), id) {
    val big = withContext(Dispatchers.IO) {
      val file = cached(context, id, "medium")
      runCatching {
        if (file.exists()) decode(file, 2048)
        // The original kept inside the app, when there is one: read here, not fetched (a film's
        // original is no still, so its picture is still Apple's).
        else (if (!video) io.github.yashwanthkamireddi.skykeep.sync.KeepCopies.kept(context, id)?.let { decode(it, 2048) } else null)
          ?: if (engine.photoFile(id, PSize.MEDIUM, file.path)) decode(file, 2048) else null
      }.getOrNull()
    }
    if (big != null) value = big
  }
  var film by remember { mutableStateOf<File?>(null) }
  // A film's own original when kept inside the app, else Apple's playable version, fetched once.
  fun filmFile(): File? {
    val file = cached(context, id, "video")
    return runCatching {
      if (file.exists()) file
      else (if (video) io.github.yashwanthkamireddi.skykeep.sync.KeepCopies.kept(context, id) else null)
        ?: if (engine.photoFile(id, PSize.VIDEO, file.path)) file else null
    }.getOrNull()
  }
  var playing by remember { mutableStateOf(false) }
  // One ExoPlayer per page, released on dispose. Unlike VideoView it replays cleanly: a Live
  // photo can be held again and again. `videoShown` tracks the first rendered frame, so the
  // still underneath is only hidden once the clip is actually on screen (no black flash).
  val player = remember(id) {
    androidx.media3.exoplayer.ExoPlayer.Builder(context).build().apply { volume = 0f }
  }
  var videoShown by remember(id) { mutableStateOf(false) }
  var ended by remember(id) { mutableStateOf(false) }
  // The clip's display aspect (width / height), so its TextureView is fitted like the still.
  var videoAspect by remember(id) { mutableFloatStateOf(0f) }
  DisposableEffect(player) {
    val listener = object : androidx.media3.common.Player.Listener {
      override fun onRenderedFirstFrame() { videoShown = true }
      override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
        if (videoSize.width > 0 && videoSize.height > 0) videoAspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
      }
      override fun onPlaybackStateChanged(state: Int) {
        // The iPhone holds the last frame until release: a Live clip plays once and stops there.
        if (state == androidx.media3.common.Player.STATE_ENDED) ended = true
      }
    }
    player.addListener(listener)
    onDispose { player.removeListener(listener); player.release() }
  }
  LaunchedEffect(current, live) {
    if (!current) playing = false
    if ((live || current) && film == null) film = withContext(Dispatchers.IO) { filmFile() }
  }
  LaunchedEffect(playing) {
    if (playing && film == null) film = withContext(Dispatchers.IO) { filmFile() }
  }
  // Drive the player from `playing`: load and start on press, stop and rewind on release.
  LaunchedEffect(playing, film) {
    val file = film
    if (playing && file != null) {
      player.setMediaItem(androidx.media3.common.MediaItem.fromUri(android.net.Uri.fromFile(file)))
      // The iPhone plays a Live photo's clip once per hold, not on a loop.
      player.repeatMode = androidx.media3.common.Player.REPEAT_MODE_OFF
      player.prepare()
      player.playWhenReady = true
    } else {
      // Pause but hold the current frame so the fade-out shows video, not a jump to frame 0.
      // The next press sets a fresh media item and resets these flags.
      player.playWhenReady = false
    }
  }
  // On release (playing false) reset for the next hold, after the fade-out.
  LaunchedEffect(playing) {
    if (!playing) {
      // Wait out the 500ms fade-out before rewinding, so the clip never jumps mid-fade.
      kotlinx.coroutines.delay(520)
      if (!playing) { player.pause(); player.seekTo(0); videoShown = false; ended = false }
    }
  }
  var scale by remember { mutableFloatStateOf(1f) }
  var offset by remember { mutableStateOf(Offset.Zero) }
  LaunchedEffect(current) { if (!current) { scale = 1f; offset = Offset.Zero } }
  // Swipe-down-to-close: the overlay supplies the handler while this photo is the open one.
  val dismiss = LocalPhotoDismiss.current
  Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    val f = film
    // Show the clip while held; a Live clip plays once and holds its last frame until release,
    // as the iPhone does. `ended` is no longer used to hide it.
    val showVideo = playing && f != null
    // The iPhone's Live-photo feel: the clip fades in over the still and the frame swells a hair
    // as it comes alive, then settles back as it fades out. Only for Live; a full video hard-cuts.
    val liveAnim by androidx.compose.animation.core.animateFloatAsState(
      targetValue = if (live && showVideo && videoShown) 1f else 0f,
      // Fade in and out over the same 500ms: long enough to see the still grow into the clip and back.
      animationSpec = androidx.compose.animation.core.tween(durationMillis = 500),
      label = "live-play",
    )
    val liveSwell = 1f + 0.10f * liveAnim
    // The still is always drawn underneath; the player sits on top and the still stays visible
    // until the first video frame actually renders (videoShown), so there is never a black flash.
    run {
      picture?.let {
        Image(
          it, contentDescription = stringResource(if (video) R.string.photos_video else R.string.photos_photo), contentScale = ContentScale.Fit,
          // clipToBounds keeps the display frame fixed: zoom scales the CONTENT and crops at the
          // screen edge, instead of letting the enlarged image spill past its area.
          modifier = Modifier.fillMaxSize().clipToBounds()
            .pointerInput(id, live, scale > 1f) {
              if (live) return@pointerInput // Live photos use the overlay gesture below.
              detectTapGestures(
                onTap = { onTap() },
                onDoubleTap = { if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f },
              )
            }
            .pointerInput(id, live, scale > 1f) {
              if (live) return@pointerInput
              // Pinch zooms; once zoomed a drag pans. At 1x a swipe still turns the page.
              if (scale > 1f) detectTransformGestures { _, pan, zoom, _ ->
                scale = (scale * zoom).coerceIn(1f, 5f)
                offset = if (scale > 1f) offset + pan else Offset.Zero
              } else awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var zoom = 1f
                // 0 undecided, 1 pinch, 2 swipe-down-to-close, 3 horizontal (left to the pager).
                var mode = 0
                val slop = viewConfiguration.touchSlop
                val tracker = VelocityTracker()
                while (true) {
                  val event = awaitPointerEvent()
                  val pressed = event.changes.count { it.pressed }
                  if (pressed == 0) break
                  if (pressed >= 2) {
                    mode = 1
                    zoom *= event.calculateZoom()
                    scale = zoom.coerceIn(1f, 5f)
                    event.changes.forEach { it.consume() }
                    continue
                  }
                  val change = event.changes.first()
                  if (mode == 0) {
                    val dx = change.position.x - down.position.x
                    val dy = change.position.y - down.position.y
                    if (abs(dx) > slop || abs(dy) > slop) {
                      // Vertical: up opens Info, down shuts it when open, else down dismisses.
                      // Sideways is left unconsumed so the pager turns the page.
                      mode = verticalMode(dx, dy, infoDrag, dismiss)
                      if (mode == 5) infoDrag?.onStart()
                    }
                  }
                  when (mode) {
                    2 -> {
                      tracker.addPosition(change.uptimeMillis, change.position)
                      dismiss?.onDelta(change.positionChange())
                      change.consume()
                    }
                    5 -> {
                      tracker.addPosition(change.uptimeMillis, change.position)
                      infoDrag?.onDelta(change.positionChange().y)
                      change.consume()
                    }
                    3 -> break // hand the horizontal swipe to the pager
                  }
                }
                if (mode == 2) dismiss?.onEnd(tracker.calculateVelocity().y)
                if (mode == 5) infoDrag?.onEnd(tracker.calculateVelocity().y)
              }
            }
            .graphicsLayer {
              scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y
              // Live: as the clip comes alive the still grows (below) and fades out, while the
              // video fades in over it; on release the still fades back in and settles.
              if (live) alpha = 1f - liveAnim
            }
            .drawWithContent {
              // A Live photo's still swells a hair as the clip comes alive, but only INSIDE the
              // photo's own fitted frame: the frame stays put, the picture grows within it.
              val pic = picture
              if (!live || liveSwell <= 1f || pic == null || pic.height == 0) { drawContent(); return@drawWithContent }
              val ia = pic.width.toFloat() / pic.height
              val wide = ia > size.width / size.height
              val fw = if (wide) size.width else size.height * ia
              val fh = if (wide) size.width / ia else size.height
              val l = (size.width - fw) / 2f
              val t = (size.height - fh) / 2f
              clipRect(l, t, l + fw, t + fh) {
                drawScale(liveSwell, liveSwell, center) {
                  this@drawWithContent.drawContent()
                }
              }
            },
        )
      }
    }
    // One PlayerView, shown only once a frame has rendered. ExoPlayer replays cleanly, so holding
    // a Live photo again and again works; a full video plays the same way from its play button.
    // Keep the player mounted through the fade-out: for Live, until the fade animation reaches 0.
    if (showVideo || (live && liveAnim > 0f)) {
      // Live fades the clip in/out (liveAnim) at its normal size -- the video is never enlarged;
      // a full video hard-cuts once its first frame renders.
      val vidAlpha = if (live) liveAnim else if (videoShown) 1f else 0f
      // A TextureView, not PlayerView's default SurfaceView: a SurfaceView is its own window layer
      // and ignores Compose alpha, so the clip popped in at full strength and hid the still's
      // swell. A TextureView draws inside the layer, so the crossfade really shows. It is sized to
      // the clip's own aspect (the still's until the clip reports one), as the still is fitted.
      val pic = picture
      val aspect = if (videoAspect > 0f) videoAspect else if (pic != null && pic.height > 0) pic.width.toFloat() / pic.height else 0f
      AndroidView(
        factory = { c -> android.view.TextureView(c).also { player.setVideoTextureView(it) } },
        onRelease = { player.clearVideoTextureView(it) },
        modifier = (if (aspect > 0f) Modifier.aspectRatio(aspect) else Modifier.fillMaxSize()).graphicsLayer { alpha = vidAlpha },
      )
    }
    // Live photo gestures, on a transparent layer ABOVE the VideoView (which would otherwise
    // swallow the touch once it mounts). One detector owns the press: a quick tap toggles the bars,
    // a downward swipe closes the viewer, and a hold plays the clip until release. Playback waits
    // ~100ms before starting, so a swipe-to-close gets the first say instead of being eaten by an
    // instant play; a horizontal swipe is left for the pager.
    if (live) Box(
      Modifier.fillMaxSize().pointerInput(id) {
        // PointerInputScope is a normal coroutine scope, so withTimeoutOrNull can race the 100ms
        // delay against a nested restricted awaitPointerEventScope that reads the pointer events.
        while (true) {
          val down = awaitPointerEventScope { awaitFirstDown(requireUnconsumed = false) }
          val slop = viewConfiguration.touchSlop
          val tracker = VelocityTracker()
          var mode = 0 // 0 undecided, 2 dismiss, 3 horizontal (pager), 4 hold-to-play, 10 tap
          // Phase 1: for up to 100ms, see what the finger does before committing to playback.
          kotlinx.coroutines.withTimeoutOrNull(100L) {
            awaitPointerEventScope {
              while (true) {
                val event = awaitPointerEvent()
                if (event.changes.none { it.pressed }) { mode = 10; return@awaitPointerEventScope }
                val change = event.changes.first()
                val dx = change.position.x - down.position.x
                val dy = change.position.y - down.position.y
                if (abs(dx) > slop || abs(dy) > slop) {
                  mode = verticalMode(dx, dy, infoDrag, dismiss)
                  return@awaitPointerEventScope
                }
              }
            }
          }
          if (mode == 0) { mode = 4; playing = true } // held still for 100ms: start playing
          when (mode) {
            2 -> {
              awaitPointerEventScope {
                while (true) {
                  val event = awaitPointerEvent()
                  if (event.changes.none { it.pressed }) break
                  val change = event.changes.first()
                  tracker.addPosition(change.uptimeMillis, change.position)
                  dismiss?.onDelta(change.positionChange())
                  change.consume()
                }
              }
              dismiss?.onEnd(tracker.calculateVelocity().y)
            }
            5 -> {
              infoDrag?.onStart()
              awaitPointerEventScope {
                while (true) {
                  val event = awaitPointerEvent()
                  if (event.changes.none { it.pressed }) break
                  val change = event.changes.first()
                  tracker.addPosition(change.uptimeMillis, change.position)
                  infoDrag?.onDelta(change.positionChange().y)
                  change.consume()
                }
              }
              infoDrag?.onEnd(tracker.calculateVelocity().y)
            }
            4 -> {
              awaitPointerEventScope {
                while (true) { val event = awaitPointerEvent(); if (event.changes.none { it.pressed }) break }
              }
              playing = false
            }
            10 -> onTap()
          }
        }
      },
    )
    // The "LIVE" badge is drawn by the Viewer, not here, so it stays put during a swipe-down and
    // just fades; this page only reports whether its clip is playing.
    LaunchedEffect(current, showVideo) { if (current) onPlaying(live && showVideo) }
    if (video && !showVideo) IconButton(onClick = { playing = true }, modifier = Modifier.size(72.dp).background(Color.Black.copy(alpha = 0.4f), CircleShape)) {
      Icon(painterResource(R.drawable.ic_play), contentDescription = stringResource(R.string.photos_play), tint = Color.White, modifier = Modifier.size(36.dp))
    }
  }
}

/**
 * A control over a photo: a white glyph. On its own it wears a sheer dark disc, legible on any
 * picture; `bare` drops the disc for use inside a shared pill.
 */
@Composable
private fun ViewerButton(icon: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, bare: Boolean = false, on: Boolean = false) {
  val extras = io.github.yashwanthkamireddi.skykeep.ui.theme.LocalExtras.current
  if (bare) {
    // Inside the action pill: a tight box so the pill's height equals the round buttons beside it
    // (iPhone proportion). No glass of its own -- it rides the pill's glass. `on` (Info open)
    // lights it as the iPhone does: a white disc with the glyph in black.
    Box(
      modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClick, role = androidx.compose.ui.semantics.Role.Button)
        .semantics { contentDescription = label; selected = on },
      contentAlignment = Alignment.Center,
    ) {
      if (on) Box(Modifier.size(34.dp).background(Color.White, CircleShape))
      Icon(painterResource(icon), contentDescription = null, tint = if (on) Color.Black else Color.White, modifier = Modifier.size(26.dp))
    }
  } else {
    // A round glass button, matching the tab bar / Library controls: a 48dp disc in a 54dp target.
    Box(
      modifier.size(54.dp).clip(CircleShape).clickable(onClick = onClick, role = androidx.compose.ui.semantics.Role.Button).semantics { contentDescription = label },
      contentAlignment = Alignment.Center,
    ) {
      Box(Modifier.size(48.dp).clip(CircleShape).glass(CircleShape, extras), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
      }
    }
  }
}

/**
 * The Library's time switch, as the iOS Photos app has it: Years, Months, Days, All. A small
 * frosted capsule above the bottom bar; the chosen one is lit in the Photos colour.
 */
@Composable
internal fun ZoomBar(selected: Zoom, modifier: Modifier, onSelect: (Zoom) -> Unit) {
  val extras = io.github.yashwanthkamireddi.skykeep.ui.theme.LocalExtras.current
  // The iPhone's switch: no accent, the chosen one bold on a faint lit capsule.
  val colour = MaterialTheme.colorScheme.onSurface
  // One lens slides from step to step, as the tab bar's does.
  SlidingPickRow(
    selected, colour, 100.dp,
    modifier.glass(CircleShape, extras).padding(3.dp)
      .selectableGroup(),
  ) {
    for (z in Zoom.entries) {
      val on = z == selected
      Text(
        stringResource(z.label),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
        color = if (on) colour else colour.copy(alpha = 0.7f),
        maxLines = 1,
        modifier = Modifier.spot(z).clip(CircleShape)
          .selectable(selected = on, role = androidx.compose.ui.semantics.Role.Tab, onClick = { onSelect(z) })
          .padding(horizontal = 14.dp, vertical = 7.dp),
      )
    }
  }
}

/**
 * Search's field, as the Photos app has it: a rounded field with a magnifier and a clear
 * button, and Cancel beside it. It opens with the keyboard up; Search on the keyboard just
 * puts the keyboard away (the results follow the typing).
 */
@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, onCancel: () -> Unit) {
  val focus = remember { androidx.compose.ui.focus.FocusRequester() }
  val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
  val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
  LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
  Row(
    // Solid behind the status bar and the field, so results scrolling up never show through.
    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).statusBarsPadding().height(SEARCH_BAR).padding(horizontal = Space.page),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    androidx.compose.material3.TextField(
      value = query, onValueChange = onQuery, singleLine = true,
      placeholder = { Text(stringResource(R.string.photos_search_hint_short)) },
      leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null, modifier = Modifier.size(20.dp)) },
      trailingIcon = if (query.isNotEmpty()) ({
        IconButton(onClick = { onQuery("") }) {
          Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_close), modifier = Modifier.size(18.dp))
        }
      }) else null,
      shape = CircleShape,
      colors = androidx.compose.material3.TextFieldDefaults.colors(
        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent,
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      ),
      keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
      keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { keyboard?.hide(); focusManager.clearFocus() }),
      modifier = Modifier.weight(1f).focusRequester(focus),
    )
    TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
  }
}

/** One button of a [GlassAlert]: its words, whether it is the one to take (bold), and what it does. */
internal class GlassButton(val label: String, val bold: Boolean = false, val onClick: () -> Unit)

/**
 * An alert as iPadOS 26 draws one: a pane of dark (or light) glass with large rounded corners over
 * the screen dimmed behind it, the title and message read from the left, and the buttons below as
 * capsules: the one to take filled in the accent, the others a faint fill. Two sit side by side,
 * more are stacked with the one to take first.
 */
@Composable
internal fun GlassAlert(title: String, message: String, buttons: List<GlassButton>, onDismiss: () -> Unit) {
  androidx.compose.ui.window.Dialog(
    onDismissRequest = onDismiss,
    properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
  ) {
    val view = androidx.compose.ui.platform.LocalView.current
    // The screen behind is dimmed, not blurred, as iPadOS has it.
    androidx.compose.runtime.SideEffect {
      (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window?.setDimAmount(0.45f)
    }
    val extras = io.github.yashwanthkamireddi.skykeep.ui.theme.LocalExtras.current
    val colours = MaterialTheme.colorScheme
    val ink = colours.onSurface
    val shape = RoundedCornerShape(34.dp)
    Column(
      Modifier.padding(horizontal = 32.dp).widthIn(max = 360.dp).fillMaxWidth()
        // The pane's glass: the frost, nearly whole so the words read over any photo, and the lit rim.
        .shadow(24.dp, shape, ambientColor = extras.shadow, spotColor = extras.shadow)
        .background(extras.frost.copy(alpha = 0.94f), shape)
        .background(Color.White.copy(alpha = 0.04f), shape)
        .border(1.dp, extras.rim, shape)
        .clip(shape)
        .padding(14.dp),
    ) {
      Column(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 18.dp)) {
        Text(
          title, color = ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
          modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(6.dp))
        Text(message, color = ink.copy(alpha = 0.82f), style = MaterialTheme.typography.bodyLarge)
      }
      // The one to take first in a stack; on the right when two sit side by side, as iPadOS puts it.
      val first = buttons.filter { it.bold } + buttons.filterNot { it.bold }
      @Composable
      fun Capsule(b: GlassButton, modifier: Modifier) {
        Box(
          modifier.heightIn(min = 50.dp).clip(CircleShape)
            .background(if (b.bold) colours.primary else ink.copy(alpha = 0.10f))
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = b.onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            b.label, color = if (b.bold) Color.White else ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
          )
        }
      }
      if (buttons.size == 2) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          for (b in first.reversed()) Capsule(b, Modifier.weight(1f))
        }
      } else {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          for (b in first) Capsule(b, Modifier.fillMaxWidth())
        }
      }
    }
  }
}
