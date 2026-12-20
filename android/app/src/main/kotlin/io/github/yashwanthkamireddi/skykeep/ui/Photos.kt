package io.github.yashwanthkamireddi.skykeep.ui

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import io.github.yashwanthkamireddi.skykeep.R
import io.github.yashwanthkamireddi.skykeep.sync.Outcome
import io.github.yashwanthkamireddi.skykeep.sync.PHOTOS_AUTHORITY
import io.github.yashwanthkamireddi.skykeep.sync.SendToIphone
import io.github.yashwanthkamireddi.skykeep.ui.theme.Palette
import io.github.yashwanthkamireddi.skykeep.ui.theme.mark
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.quince_mobile.AccountInterface
import uniffi.quince_mobile.EngineException
import uniffi.quince_mobile.PAlbum
import uniffi.quince_mobile.PFlag
import uniffi.quince_mobile.PIndex
import uniffi.quince_mobile.PLibraryChoice
import uniffi.quince_mobile.PSharedAlbum
import uniffi.quince_mobile.PSize
private fun syncPhotos(context: Context) {
  phoneAccount(context)?.let {
    ContentResolver.requestSync(it, PHOTOS_AUTHORITY, Bundle().apply {
      putBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, true)
      putBoolean(ContentResolver.SYNC_EXTRAS_EXPEDITED, true)
    })
  }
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
internal suspend fun share(context: Context, engine: AccountInterface, ids: List<String>) {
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
         .blockTouchesBelow(),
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
         .blockTouchesBelow(),
     ) {
       PhotosPage(
         engine, standalone = true, startKey = lastPlace, onClose = { placeKey = null },
         onSelectionChange = onSelectionChange,
       )
     }
   }
  }
}
