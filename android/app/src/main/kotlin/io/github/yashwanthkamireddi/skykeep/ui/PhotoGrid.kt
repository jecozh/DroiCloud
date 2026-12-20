package io.github.yashwanthkamireddi.skykeep.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.yashwanthkamireddi.skykeep.R
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import uniffi.quince_mobile.AccountInterface
import uniffi.quince_mobile.PIndex

// The grid of thumbnails, one thumbnail, and the bar of actions a selection offers.
/**
 * The grid: months headed, photos square and edge to edge with a hairline between, as the
 * desktop draws them. Two fingers change how many a row holds (3 to 8); a long library gets a
 * scrubber on the right edge that names the month under the thumb.
 */
@Composable
internal fun Grid(
  engine: AccountInterface, idx: PIndex, rows: List<Cell>, columns: Int, selected: Set<String>,
  state: androidx.compose.foundation.lazy.grid.LazyGridState, header: @Composable () -> Unit,
  thumbBounds: androidx.compose.runtime.snapshots.SnapshotStateMap<String, Rect>,
  fit: Boolean = false,
  // Inside the page's margins: the month headings start where the photos do.
  inset: Boolean = false,
  onColumns: (Int) -> Unit, onTap: (Int, Rect) -> Unit, onHold: (Int) -> Unit, modifier: Modifier,
) {
  val widthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.toFloat()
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
          // On a wide screen the range grows with it (a phone's 3 to 8 a row).
          val wide = widthScale(widthDp)
          val next = when {
            zoom > 1.25f -> (columns - if (columns > 5 * wide) 2 else 1).coerceAtLeast((3 * wide).roundToInt())
            zoom < 0.8f -> (columns + if (columns >= 5 * wide) 2 else 1).coerceAtMost((8 * wide).roundToInt())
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
internal fun SelectionBar(key: String, n: Int, readOnly: Boolean, modifier: Modifier, onShare: () -> Unit, onFavorite: () -> Unit, onHide: () -> Unit, onDelete: () -> Unit, onRecover: () -> Unit) {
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
