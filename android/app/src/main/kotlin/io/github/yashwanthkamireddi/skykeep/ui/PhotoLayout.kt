package io.github.yashwanthkamireddi.skykeep.ui

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.dp
import io.github.yashwanthkamireddi.skykeep.R
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import uniffi.quince_mobile.PIndex
import kotlin.math.roundToInt

// How photos are laid out in rows: groups by date, strips that keep each photo's shape, and the date spans that name them.
/** A shared album's key: other people's photos too, looked at and shared from here, never changed. */
// How many rows from the target the "back to newest" jump animates through, rather than crawling
// the whole library. Enough to read as a quick scroll, few enough to stay fast on thousands.
internal const val RUN_IN_ROWS = 24

/** One row of the grid: a month's heading, or a photo by its place in the index. */
internal sealed interface Cell {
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
internal class Justify(val widthDp: Float, val targetDp: Float)

/** A photo's width over its height, from the index (thousandths), held to shapes a cell can still show. */
internal fun aspectOf(idx: PIndex, at: Int): Float = ((idx.aspects.getOrNull(at)?.toInt() ?: 1000) / 1000f).coerceIn(0.25f, 4f)

/** A month as the person's language writes it with its year: "October 2026", "Oktober 2026", "2026年10月". */
private fun monthYear(): DateTimeFormatter =
  DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMMy"), Locale.getDefault())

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
internal fun cells(idx: PIndex, zoom: Zoom? = Zoom.Months, newestFirst: Boolean = true, justify: Justify? = null, only: ((Int) -> Boolean)? = null): List<Cell> {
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
internal fun yearSpan(newest: Long?, oldest: Long?): String? {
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
internal fun span(idx: PIndex, range: String): String? {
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
internal fun dateSpan(idx: PIndex, range: String): String? =
  dateSpan(idx.taken.maxOrNull(), idx.taken.minOrNull(), range)

/**
 * Same span, but from whatever photos are currently on screen. The Library title follows the
 * viewport while scrolling instead of staying pinned to the whole library's first/last date.
 */
internal fun dateSpan(newest: Long?, oldest: Long?, range: String): String? {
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

/**
 * How much wider than a phone the screen is (1 on a phone's 412dp and narrower): the number of
 * photos a row, and the range pinching moves it in, grow with it so a photo stays about as big.
 */
internal fun widthScale(widthDp: Float): Float = maxOf(1f, widthDp / 412f)

/** [base] photos a row on a phone, as many more as the width allows. */
internal fun gridColumns(base: Int, widthDp: Float): Int = (base * widthScale(widthDp)).roundToInt()
