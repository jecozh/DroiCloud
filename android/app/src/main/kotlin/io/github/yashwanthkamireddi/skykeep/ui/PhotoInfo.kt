package io.github.yashwanthkamireddi.skykeep.ui

import android.text.format.DateFormat
import android.util.LruCache
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.yashwanthkamireddi.skykeep.R
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.quince_mobile.AccountInterface
import uniffi.quince_mobile.PSize

// The Info view under an opened photo: what the file says of how it was shot, and where.
/** Places already named, by rounded coordinates, so paging back and forth asks only once. */
internal val places = LruCache<String, android.location.Address>(256)

/** One photo's details from the library, or null while loading. */
@Composable
internal fun rememberItem(engine: AccountInterface, id: String): uniffi.quince_mobile.PItem? {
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
internal fun rememberAddress(lat: Double?, lon: Double?): android.location.Address? {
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
internal fun landmark(a: android.location.Address): String? = a.featureName?.trim()?.takeIf { it.isNotEmpty() }

/** Which way a vertical one-finger swipe on the photo goes: 5 Info, 2 dismiss, 3 not ours. */
internal fun verticalMode(dx: Float, dy: Float, infoDrag: InfoDrag?, dismiss: PhotoDismiss?): Int {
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
internal class Exif(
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
internal fun PhotoInfo(engine: AccountInterface, id: String, taken: Long, modifier: Modifier = Modifier, infoDrag: InfoDrag? = null) {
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
