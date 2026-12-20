package io.github.yashwanthkamireddi.skykeep.ui

import android.content.Context
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.annotation.StringRes
import io.github.yashwanthkamireddi.skykeep.R
import io.github.yashwanthkamireddi.skykeep.sync.Outcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.quince_mobile.AccountInterface
import uniffi.quince_mobile.EngineException
import uniffi.quince_mobile.PFlag
import uniffi.quince_mobile.PIndex

/**
 * What a page of photos does, shared by the Library and by a place opened from Collections: the
 * view it shows ([key]) and its index, the photo open in the viewer and where it grew from, the
 * selection, the grid's look, and the flags (favorite, hide, delete, with Undo). The pages draw
 * it differently; the state and the work are the same.
 */
internal class PhotoBrowser(
  val engine: AccountInterface,
  private val context: Context,
  private val scope: CoroutineScope,
  startKey: String,
  start: Start? = null,
  columns: Int = Zoom.All.columns,
) {
  /** What survives the process being recreated: the view, the open photo and the grid's look. */
  data class Start(val open: Int?, val columns: Int, val newestBottom: Boolean, val gridStyle: GridStyle)

  val snackbar = SnackbarHostState()

  /** Where the person's choices about the grid are kept across launches. */
  val prefs = context.getSharedPreferences("photos_ui", Context.MODE_PRIVATE)

  var key by mutableStateOf(startKey)
  var index by mutableStateOf<PIndex?>(null)
  var open by mutableStateOf(start?.open)
  /** The screen bounds of the tapped thumbnail, so the viewer can grow from it and shrink back. */
  var openBounds by mutableStateOf<Rect?>(null)
  /** The photo the viewer is showing right now (updates as the user pages); null when closed. */
  var viewingIndex by mutableStateOf<Int?>(null)
  /**
   * Live screen bounds of every laid-out thumbnail, keyed by photo id, so closing shrinks back to
   * the photo currently viewed (which may differ after paging) at its current grid position.
   */
  val thumbBounds = mutableStateMapOf<String, Rect>()

  var columns by mutableIntStateOf(start?.columns ?: columns)
  // Where the newest photos sit: at the foot (the default), as the iPhone has it, or at the top.
  var newestBottom by mutableStateOf(start?.newestBottom ?: prefs.getBoolean("newest_bottom", true))
  // Square, the iPhone's Aspect Ratio Grid, or Fill. "aspect_grid" was Fill before it had a name.
  var gridStyle by mutableStateOf(
    start?.gridStyle
      ?: prefs.getString("grid_style", null)?.let { k -> GridStyle.entries.firstOrNull { it.key == k } }
      ?: if (prefs.getBoolean("aspect_grid", false)) GridStyle.Fill else GridStyle.Square,
  )

  var selected by mutableStateOf<Set<String>>(emptySet())
  // Select enters this mode with nothing picked yet; long-press does too. It ends on Cancel,
  // Back, or leaving the view. Distinct from `selected` so the bar can show before a first tap.
  var selecting by mutableStateOf(false)
  val selectingNow: Boolean get() = selecting || selected.isNotEmpty()

  var filterOpen by mutableStateOf(false)
  // Where the filter button sits (in root pixels), so its menu opens from it.
  var filterAnchor by mutableStateOf<Rect?>(null)

  /** Raised whenever the library changed under the page (a sync, a flag), so the index is read again. */
  var generation by mutableIntStateOf(0)

  val readOnly: Boolean get() = key.startsWith(SHARED)

  fun clearSelection() { selected = emptySet(); selecting = false }

  fun chooseStyle(style: GridStyle) {
    gridStyle = style
    prefs.edit().putString("grid_style", style.key).remove("aspect_grid").apply()
  }

  fun toggleNewestBottom() {
    newestBottom = !newestBottom
    prefs.edit().putBoolean("newest_bottom", newestBottom).apply()
  }

  /** A tap on a photo: picks it while selecting, opens the viewer otherwise. */
  fun tap(i: Int, bounds: Rect?) {
    val idx = index ?: return
    val id = idx.ids[i]
    if (selectingNow) selected = if (id in selected) selected - id else selected + id
    else { openBounds = bounds; open = i }
  }

  fun hold(i: Int) {
    val idx = index ?: return
    selecting = true
    selected = selected + idx.ids[i]
  }

  /**
   * A flag on photos: recorded and shown at once (the index is read again), then sent by a
   * Photos sync, which sends what waits before it reads. Asked for once the Undo has had its
   * moment: a change undone before it went is taken off the queue, and Apple hears nothing.
   */
  fun flag(ids: List<String>, f: PFlag, on: Boolean, @StringRes undo: Int? = null) = scope.launch {
    clearSelection()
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
}

private fun browserSaver(make: (PhotoBrowser.Start, String) -> PhotoBrowser) =
  listSaver<PhotoBrowser, Any>(
    save = { listOf(it.key, it.open ?: -1, it.columns, it.newestBottom, it.gridStyle.key) },
    restore = {
      make(
        PhotoBrowser.Start(
          open = (it[1] as Int).takeIf { n -> n >= 0 },
          columns = it[2] as Int,
          newestBottom = it[3] as Boolean,
          gridStyle = GridStyle.entries.first { s -> s.key == it[4] as String },
        ),
        it[0] as String,
      )
    },
  )

/**
 * A [PhotoBrowser] for the view [startKey], with the work every page of photos needs: the index
 * read again when the view or the library changes, a selection that ends with the view, and the
 * screen kept out of screenshots while Hidden or Recently Deleted is shown.
 */
@Composable
internal fun rememberPhotoBrowser(engine: AccountInterface, startKey: String): PhotoBrowser {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val width = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.toFloat()
  val browser = rememberSaveable(saver = browserSaver { start, key -> PhotoBrowser(engine, context, scope, key, start) }) {
    PhotoBrowser(engine, context, scope, startKey, columns = gridColumns(Zoom.All.columns, width))
  }
  DisposableEffect(Unit) {
    val stop = Outcome.watch(context) { browser.generation++ }
    onDispose { stop() }
  }
  LaunchedEffect(browser.key, browser.generation) {
    val view = placeOf(browser.key, emptyList(), emptyList()).view
    withContext(Dispatchers.IO) { runCatching { engine.photoIndex(view) }.getOrNull() }?.let { browser.index = it }
  }
  LaunchedEffect(browser.key) { browser.clearSelection(); browser.filterOpen = false }
  // Hidden, and Recently Deleted (which can hold hidden photos), stay out of the Recents
  // thumbnail and of screenshots while shown, a photo opened from them included.
  val window = remember(context) {
    generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }
      .filterIsInstance<android.app.Activity>().firstOrNull()?.window
  }
  val sensitive = browser.key == "hidden" || browser.key == "deleted"
  DisposableEffect(sensitive, window) {
    if (sensitive) window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
    onDispose { window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE) }
  }
  return browser
}

/**
 * The viewer over a page's grid: it grows from the tapped thumbnail and shrinks back to whichever
 * photo is on screen at close, scrolling the grid to it first if it is off-screen.
 */
@Composable
internal fun BrowserViewer(b: PhotoBrowser, grid: androidx.compose.foundation.lazy.grid.LazyGridState, rows: List<Cell>?) {
  val idx = b.index
  val at = b.open
  if (at == null || idx == null || at !in idx.ids.indices) return
  ZoomOverlay(
    enterBounds = b.openBounds,
    // The live bounds of the photo currently being viewed, or null if it is off-screen.
    exitBounds = { b.thumbBounds[idx.ids.getOrNull(b.viewingIndex ?: at)] },
    // The thumbnail of whichever photo is being viewed, for the cropped grow/shrink.
    heroBitmap = { thumbs.get(idx.ids.getOrNull(b.viewingIndex ?: at) ?: "") },
    // Scroll the grid so the current photo's cell is laid out, so exitBounds can resolve.
    ensureVisible = {
      val i = b.viewingIndex ?: at
      val r = (rows ?: emptyList()).indexOfFirst { (it is Cell.Photo && it.at == i) || (it is Cell.Strip && i in it.ats) }
      if (r >= 0) {
        grid.scrollToItem(r + 1) // +1: item 0 is the header
        androidx.compose.runtime.withFrameNanos {} // let the cell lay out and report its bounds
        androidx.compose.runtime.withFrameNanos {}
      }
    },
    onClosed = { b.open = null; b.viewingIndex = null },
  ) { requestClose ->
    Viewer(b.engine, idx, at, b.readOnly, onClose = requestClose, onPage = { b.viewingIndex = it }, onFlag = { id, f, on, undo -> b.flag(listOf(id), f, on, undo) })
  }
}

/** What a selection can do, at the foot of the page: Share, Favorite, Hide, Delete (Recover in Recently Deleted). */
@Composable
internal fun BrowserSelectionBar(b: PhotoBrowser, modifier: Modifier) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val key = b.key
  SelectionBar(
    key, b.selected.size, b.readOnly, modifier,
    onShare = { val ids = b.selected.toList(); b.selected = emptySet(); scope.launch { share(context, b.engine, ids) } },
    onFavorite = { b.flag(b.selected.toList(), PFlag.FAVORITE, true) },
    onHide = { b.flag(b.selected.toList(), PFlag.HIDDEN, key != "hidden", if (key != "hidden") R.string.photos_hidden else R.string.photos_shown_again) },
    onDelete = {
      if (key == "deleted") b.flag(b.selected.toList(), PFlag.EXPUNGED, true)
      else b.flag(b.selected.toList(), PFlag.DELETED, true, R.string.photos_moved_to_deleted)
    },
    onRecover = { b.flag(b.selected.toList(), PFlag.DELETED, false) },
  )
}
