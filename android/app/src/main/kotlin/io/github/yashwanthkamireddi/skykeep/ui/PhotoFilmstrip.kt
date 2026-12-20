package io.github.yashwanthkamireddi.skykeep.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.launch
import uniffi.quince_mobile.AccountInterface
import uniffi.quince_mobile.PIndex

// The strip of photos under the viewer.
/**
 * The strip of thumbnails under a full-screen photo, as the iPhone Photos app has it: a row that
 * scrolls, the current photo a wider framed cell. Dragging the strip scrubs the pager, and paging
 * the photo scrolls the strip to keep the current cell centred.
 */
@Composable
internal fun Filmstrip(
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
