package io.github.yashwanthkamireddi.skykeep.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.yashwanthkamireddi.skykeep.R
import io.github.yashwanthkamireddi.skykeep.ui.theme.Palette
import io.github.yashwanthkamireddi.skykeep.ui.theme.mark
import uniffi.quince_mobile.AccountInterface
import uniffi.quince_mobile.PAlbum
import uniffi.quince_mobile.PSharedAlbum

/**
 * A place of its own: an album, Favorites, Hidden, Recently Deleted. A page pushed over the one it
 * was opened from, with a back button, a large title and its own filter, drawn from the same
 * [PhotoBrowser] as the Library (the same grid, viewer, selection and flags). [backLabel] names
 * the page Back returns to.
 */
@Composable
internal fun PlacePage(
  engine: AccountInterface,
  startKey: String,
  albums: List<PAlbum>,
  shared: List<PSharedAlbum>,
  @StringRes backLabel: Int,
  onClose: () -> Unit,
  onSelectionChange: (Boolean) -> Unit,
  // False in the sidebar's page, where the sidebar is the way back.
  showBack: Boolean = true,
) {
  val browser = rememberPhotoBrowser(engine, startKey)
  val key = browser.key
  val place = placeOf(key, albums, shared)
  val idx = browser.index
  val selectingNow = browser.selectingNow
  val snackbar = browser.snackbar
  // This page's own filter, as the iPhone's album filter; the Library's views would leave the place.
  var pageFilter by remember { mutableStateOf(PageFilter.All) }
  // How its photos are grouped (Years, Months, Days, All), chosen in the filter menu; All by default.
  var zoom by rememberSaveable { mutableStateOf(Zoom.All) }
  // The owner hides its tab bar while photos are picked.
  LaunchedEffect(selectingNow) { onSelectionChange(selectingNow) }
  DisposableEffect(Unit) { onDispose { onSelectionChange(false) } }
  // Back, as the system draws it: the page slides and shrinks under the swipe, and leaves when it is
  // let go; a swipe taken back springs it up again. Selection ends first, by the plain handler.
  var backP by remember { mutableFloatStateOf(0f) }
  androidx.activity.compose.PredictiveBackHandler(enabled = !selectingNow) { events ->
    try {
      events.collect { backP = it.progress }
      onClose()
    } catch (e: kotlin.coroutines.cancellation.CancellationException) {
      androidx.compose.animation.core.animate(backP, 0f) { v, _ -> backP = v }
      throw e
    }
  }
  BackHandler(enabled = selectingNow) { browser.clearSelection() }

  val grid = rememberLazyGridState()
  val collapse = rememberCollapse(grid)
  val columns = browser.columns
  val gridStyle = browser.gridStyle
  val screenWidthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.toFloat()
  val shaped = gridStyle == GridStyle.Fill
  // Rows that keep the photos' shapes depend on how many the person has asked for across, and on
  // the width they fill, inside the page's margins.
  val rowWidth = screenWidthDp - 2 * Space.page.value
  val justify = if (shaped) Justify(rowWidth, rowWidth / columns) else null
  // Each grouping has its own number a row, as the Library's has.
  var firstZoom by remember { mutableStateOf(true) }
  LaunchedEffect(zoom) {
    if (!firstZoom) browser.columns = gridColumns(zoom.columns, screenWidthDp)
    firstZoom = false
  }
  val rows = remember(idx, shaped, if (shaped) columns else 0, screenWidthDp, pageFilter, zoom) {
    // A page keeps its own order (an album's), drawn as chosen and filtered as chosen.
    idx?.let { i ->
      cells(i, zoom, justify = justify, only = pageFilter.takeIf { it != PageFilter.All }?.let { f -> { at -> f.keep(i.marks[at].toInt()) } })
    }
  }

  Box(Modifier.fillMaxSize().graphicsLayer { val s = 1f - 0.08f * backP; scaleX = s; scaleY = s; translationX = backP * size.width * 0.12f }) {
    Box(Modifier.fillMaxSize()) {
      val header: @Composable () -> Unit = {
        Column {
          Spacer(Modifier.statusBarsPadding().height(Space.bar))
          LargeTitle(
            place.title(),
            // Only how many there are, after the place's own mark; no span of dates.
            idx?.let { i -> pluralStringResource(R.plurals.photos_items, i.ids.size, i.ids.size) },
            start = 0.dp,
            subtitleIcon = place.icon,
          )
        }
      }
      when {
        idx == null -> Column(Modifier.padding(horizontal = Space.page)) { header(); Loading() }
        idx.ids.isEmpty() -> Column(Modifier.padding(horizontal = Space.page)) {
          header()
          EmptyState(
            if (key == "deleted") R.drawable.ic_trash else if (key == "favorites") R.drawable.ic_heart else R.drawable.ic_photos,
            stringResource(when (key) {
              "deleted" -> R.string.photos_empty_deleted
              "favorites" -> R.string.photos_empty_favorites
              else -> R.string.photos_empty
            }),
            tint = mark(Palette.App.Photos),
          )
        }
        else -> Grid(
          engine, idx, rows ?: emptyList(), columns, browser.selected, grid, header, browser.thumbBounds,
          fit = gridStyle == GridStyle.Fit,
          onColumns = { browser.columns = it },
          onTap = browser::tap,
          onHold = browser::hold,
          inset = true,
          modifier = Modifier.fillMaxSize().padding(horizontal = Space.page),
        )
      }
      if (selectingNow) {
        TopBar(
          pluralStringResource(R.plurals.photos_selected, browser.selected.size, browser.selected.size), collapse,
          alwaysTitled = true, onBack = browser::clearSelection,
          backLabel = stringResource(R.string.photos_cancel_selection),
        )
      } else {
        TopBar(
          place.title(), collapse, onBack = if (showBack) onClose else null, backLabel = stringResource(backLabel),
          // The page's own large title is enough: only the back button floats over the photos.
          bare = true,
        ) {
          // The filter: this page's own, and the Library's view options.
          Box(Modifier.onGloballyPositioned { browser.filterAnchor = it.boundsInRoot() }.graphicsLayer { alpha = if (browser.filterOpen) 0f else 1f }) {
            BarButton(
              R.drawable.ic_filter, stringResource(R.string.photos_filter), { browser.filterOpen = true },
              tint = if (pageFilter != PageFilter.All) mark(Palette.App.Photos) else MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
      if (selectingNow) BrowserSelectionBar(browser, Modifier.align(Alignment.BottomCenter))
      SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = LocalBottomBar.current + if (selectingNow) 72.dp else 8.dp))
      BackHandler(enabled = browser.filterOpen) { browser.filterOpen = false }
      FilterMenu(open = browser.filterOpen, anchor = browser.filterAnchor, onDismiss = { browser.filterOpen = false }) {
        PageFilter.entries.forEach { f ->
          FilterMenuRow(stringResource(f.label), checked = pageFilter == f) { browser.filterOpen = false; pageFilter = f }
        }
        FilterMenuDivider()
        FilterMenuLabel(stringResource(R.string.photos_group_by))
        Zoom.entries.forEach { z ->
          FilterMenuRow(stringResource(z.label), checked = zoom == z) { browser.filterOpen = false; zoom = z }
        }
        FilterMenuDivider()
        // View Options: the three ways of drawing the photos, one of them ticked.
        FilterMenuLabel(stringResource(R.string.photos_view_options))
        GridStyle.entries.forEach { style ->
          FilterMenuRow(stringResource(style.label), checked = gridStyle == style) {
            browser.filterOpen = false
            browser.chooseStyle(style)
          }
        }
      }
    }
    BrowserViewer(browser, grid, rows)
  }
}
