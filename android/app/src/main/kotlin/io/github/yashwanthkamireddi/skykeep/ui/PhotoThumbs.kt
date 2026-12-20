package io.github.yashwanthkamireddi.skykeep.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import uniffi.quince_mobile.AccountInterface
import uniffi.quince_mobile.PSize

// Photo thumbnails: the memory cache, where a picture is kept on the phone, and how one is fetched and decoded.
/**
 * Thumbnails decoded, the most recently shown kept: a grid scrolls back without decoding again.
 * A sixth of what the app may hold (64 to 256 MB): 48 MB was a few screens, so a fast fling
 * pushed out what it had just shown and scrolling back decoded it all again.
 */
internal val thumbs = object : LruCache<String, ImageBitmap>(
  (Runtime.getRuntime().maxMemory() / 6).coerceIn(64L * 1024 * 1024, 256L * 1024 * 1024).toInt(),
) {
  // What the picture really holds: a compact thumbnail is half a full one.
  override fun sizeOf(key: String, value: ImageBitmap) = value.asAndroidBitmap().allocationByteCount
}

/** A few pictures fetched at once: a grid flung fast asks for hundreds. */
private val fetching = Semaphore(6)

/** Where a photo's picture of a size is kept on the phone. */
internal fun cached(context: Context, id: String, size: String): File =
  File(context.cacheDir, "photos/$size/${io.github.yashwanthkamireddi.skykeep.sync.DriveFiles.keyOf(id)}")

/**
 * A picture decoded no larger than `long` pixels on its long side. `compact` decodes it at two
 * bytes a pixel, not four: a thumbnail has no see-through parts and is too small to band, and
 * twice as many then fit in memory.
 */
internal fun decode(file: File, long: Int, compact: Boolean = false): ImageBitmap? {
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
internal suspend fun thumbnail(context: Context, engine: AccountInterface, id: String, px: Int): ImageBitmap? {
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
