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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
internal fun syncPhotos(context: Context) {
  phoneAccount(context)?.let {
    ContentResolver.requestSync(it, PHOTOS_AUTHORITY, Bundle().apply {
      putBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, true)
      putBoolean(ContentResolver.SYNC_EXTRAS_EXPEDITED, true)
    })
  }
}

/** The person proves it is them (fingerprint, face, or the phone's screen lock) before Hidden opens. */
internal fun unlock(context: Context, onOk: () -> Unit) {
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
  // Raised each time the tab already shown is tapped again: whatever is open over its root
  // page (an album, a place from the filter) closes.
  popToRoot: Int = 0,
  accountButton: (@Composable () -> Unit)? = null,
  syncNote: PhotoSyncNote? = null,
  // Photos has never been read from iCloud on this phone: an empty library is then one still on its way.
  neverSynced: Boolean = false,
  // A wide screen: the sidebar stands where the bottom bar was, and a place opens in the page's own area.
  sidebar: Boolean = false,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  // The Library, or the words of a search; every other place is a page of its own (PlacePage).
  val browser = rememberPhotoBrowser(engine, "library")
  val key = browser.key
  var albums by remember { mutableStateOf<List<PAlbum>>(emptyList()) }
  var shared by remember { mutableStateOf<List<PSharedAlbum>>(emptyList()) }
  var library by remember { mutableStateOf<PLibraryChoice?>(null) }
  val idx = browser.index
  val selectingNow = browser.selectingNow
  var noteOpen by remember { mutableStateOf(false) }
  // Waiting on an approval: the Library says so once by itself.
  val approval = syncNote?.approval == true
  LaunchedEffect(approval) {
    if (approval && !ApprovalAlert.raised && ApprovalAlert.on(context)) {
      ApprovalAlert.raised = true
      noteOpen = true
    }
  }
  var moreOpen by remember { mutableStateOf(false) }
  val snackbar = browser.snackbar
  val place = placeOf(key, albums, shared)
  // The iCloud Photos app's Library, in its own task, uses the immersive header. It stays in
  // selection too, so the title and the filter/Select controls share one row as in Photos.
  val heroLibrary = standalone && key == "library" && !search
  // Let the owner hide its bottom tab bar while photos are being selected (the Photos app does).
  // Searching hides the owner's tab bar too, so the keyboard and results have the screen.
  LaunchedEffect(selectingNow, search) { onSelectionChange(selectingNow || search) }
  var query by rememberSaveable { mutableStateOf("") }
  // The typed words become the place shown, a moment after typing stops; closing Search
  // returns to the Library.
  LaunchedEffect(search, query) {
    if (search) { delay(250); browser.key = QUERY + query.trim() }
    else if (browser.key.startsWith(QUERY)) browser.key = "library"
  }
  DisposableEffect(Unit) { onDispose { onSelectionChange(false) } }

  // A place picked in Collections (or in the Library's filter) opens as a page of its own over
  // it (Hidden once proven), and Back returns as it was.
  var placeKey by rememberSaveable { mutableStateOf<String?>(null) }
  fun openPlace(to: String) {
    if (to == "hidden") unlock(context) { placeKey = "hidden" } else placeKey = to
  }
  // Hidden locks again whenever Skykeep leaves the screen: unlocking holds for this sitting only.
  val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
  DisposableEffect(lifecycle) {
    val watch = androidx.lifecycle.LifecycleEventObserver { _, event ->
      if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP && placeKey == "hidden") placeKey = null
    }
    lifecycle.addObserver(watch)
    onDispose { lifecycle.removeObserver(watch) }
  }
  // Leaving Collections by its tab bar closes the place opened from it; tapping the tab already
  // shown goes to its root page.
  var wasCollections by remember { mutableStateOf(collections) }
  LaunchedEffect(collections) { if (wasCollections && !collections) placeKey = null; wasCollections = collections }
  var firstRoot by remember { mutableStateOf(true) }
  LaunchedEffect(popToRoot) { if (!firstRoot) placeKey = null; firstRoot = false }

  // Asking Apple whether anything is new, and the upload banners, belong to the Library page.
  LaunchedEffect(Unit) { syncPhotos(context) }
  LaunchedEffect(browser.generation) {
    withContext(Dispatchers.IO) {
      runCatching { engine.photoAlbums() }.getOrNull()?.let { albums = it.filter { a -> !a.folder } }
      runCatching { engine.photoSharedAlbums() }.getOrNull()?.let { shared = it }
      runCatching { engine.photoLibrary() }.getOrNull()?.let { library = it }
    }
  }

  // Uploads from the Upload button, read from their own folders (so they are right after the
  // app was closed mid-way): each second while one goes, every few seconds otherwise. One that
  // ended with everything gone is said once and let go of; one with failures stays until OK.
  var uploads by remember { mutableStateOf<List<SendToIphone.Upload>>(emptyList()) }
  LaunchedEffect(Unit) {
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

  BackHandler(enabled = selectingNow || collections || search) {
    when {
      selectingNow -> browser.clearSelection()
      search -> onSearchChange(false)
      else -> onCollectionsChange(false)
    }
  }

  // The viewer is no longer an early return that replaces the grid: it overlays the grid (below,
  // after the grid Box) and grows from / shrinks back to the tapped thumbnail's bounds.
  // Collections is a layer over the Library too (below), not a replacement for it: the grid keeps
  // its place and its state under it, so coming back is not a rebuild that flashes, and the two
  // fade into one another instead of swapping.

  val grid = rememberLazyGridState()
  val collapse = rememberCollapse(grid)
  val columns = browser.columns
  val newestBottom = browser.newestBottom
  val gridStyle = browser.gridStyle
  // Xiaomi's Gallery title names the dates of the photos actually on screen, not the whole
  // library. Item 0 is the header; the remaining items are photos in the immersive Library.
  val spanRange = stringResource(R.string.photos_span)
  val screenWidthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.toFloat()
  val shaped = gridStyle == GridStyle.Fill && heroLibrary
  // Rows that keep the photos' shapes depend on how many the person has asked for across, and
  // on the width they fill.
  val justify = if (shaped) Justify(screenWidthDp, screenWidthDp / columns) else null
  val rows = remember(idx, heroLibrary, zoom, newestBottom, shaped, if (shaped) columns else 0, screenWidthDp) {
    idx?.let { i -> if (heroLibrary) cells(i, zoom, !newestBottom, justify) else cells(i) }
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
    if (browser.open == null && n > 0 && heroLibrary) grid.scrollToItem(if (newestBottom) n else 0)
  }
  // Changing the grouping keeps the grid at the earliest photos, where the switch is, so it
  // stays under the person's finger.
  var firstZoom by remember { mutableStateOf(true) }
  LaunchedEffect(zoom) {
    browser.columns = gridColumns(zoom.columns, screenWidthDp)
    val n = rows?.size
    if (browser.open == null && !firstZoom && n != null && n > 0 && heroLibrary) grid.scrollToItem(if (newestBottom) n else 0)
    firstZoom = false
  }
  // The Photos tab tapped again, or a grouping tapped: go to the newest photos. As the iPhone
  // Photos app does it, the grid does not crawl through thousands of rows: it jumps near the
  // target, then animates the last stretch, so the move is quick but still reads as a scroll.
  var firstJump by remember { mutableStateOf(true) }
  LaunchedEffect(jumpToNewest) {
    val n = rows?.size
    if (browser.open == null && !firstJump && n != null && n > 0 && heroLibrary) {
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
  // The grid's bottom inset (LocalBottomBar) stays constant while a photo is open: the viewer no
  // longer collapses it to 0 (see Main.kt), so the grid never reflows on open or close.
  // Outer box holds the grid and, over it, the photo viewer that grows from the tapped thumbnail.
  Row(Modifier.fillMaxSize()) {
  if (sidebar) PhotoSidebar(
    selected = placeKey ?: if (collections) "collections" else "library",
    albums = albums, shared = shared, zoom = zoom, onZoom = onZoomChange,
    onSearch = { onCollectionsChange(false); placeKey = null; onSearchChange(true) },
    onLibrary = { placeKey = null; onSearchChange(false); onCollectionsChange(false) },
    onCollections = { placeKey = null; onSearchChange(false); onCollectionsChange(true) },
    onPlace = { onSearchChange(false); openPlace(it) },
  )
  Box(Modifier.weight(1f).fillMaxHeight()) {
   Box(Modifier.fillMaxSize()) {
    // Photos inside the page's margins unless this is the immersive Library.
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
        // An empty Library is one still on its way while it syncs (or never has); when sync is
        // stuck (approval, sign-in, failure) it says why, with the button; only a finished sync
        // that found nothing says "No photos".
        val ofLibrary = !search && key == "library"
        when {
          ofLibrary && (syncNote?.syncing == true || (syncNote == null && neverSynced)) -> Column(
            Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
          ) {
            androidx.compose.material3.CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.5.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.photos_syncing_library), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          ofLibrary && syncNote != null -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            EmptyState(R.drawable.ic_photos, syncNote.message, tint = mark(Palette.App.Photos))
            androidx.compose.material3.TextButton(onClick = { noteOpen = true }) { Text(syncNote.action ?: stringResource(R.string.action_ok)) }
          }
          else -> EmptyState(
            if (search) R.drawable.ic_search else R.drawable.ic_photos,
            stringResource(when {
              search && query.isBlank() -> R.string.photos_search_hint
              search -> R.string.photos_search_none
              else -> R.string.photos_empty
            }),
            tint = mark(Palette.App.Photos),
          )
        }
      }
      else -> Grid(
        engine, idx, rows ?: emptyList(), columns, browser.selected, grid, header, browser.thumbBounds,
        fit = gridStyle == GridStyle.Fit && heroLibrary,
        onColumns = { browser.columns = it },
        onTap = browser::tap,
        onHold = browser::hold,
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
      // Nothing yet: the line is the sync word alone (no count, no repeated "Library"), or the title.
      val title = if (idx != null && total == 0) (if (syncNote != null) "" else stringResource(R.string.photos_library))
        else if ((atNewest || syncNote != null) && total > 0) pluralStringResource(R.plurals.photos_items, total, total)
        else visibleSpan
        ?: idx?.let { dateSpan(it, spanRange) }
        ?: stringResource(R.string.photos_library)
      LibraryTopBar(
        // The span already names its years, so no separate year line.
        title, null, selectingNow,
        note = syncNote,
        onNote = { noteOpen = true },
        fade = barFade,
        onFilter = { browser.filterOpen = true },
        onMore = { moreOpen = true },
        onSelect = { browser.selecting = true },
        onCancel = browser::clearSelection,
        onFilterPlaced = { browser.filterAnchor = it },
        filterOpen = browser.filterOpen,
        onUpload = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
      )
      GlassMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
        DropdownMenuItem(
          text = { Text(stringResource(R.string.photos_select)) },
          onClick = { moreOpen = false; browser.selecting = true },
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
        pluralStringResource(R.plurals.photos_selected, browser.selected.size, browser.selected.size), collapse,
        alwaysTitled = true, onBack = browser::clearSelection,
        backLabel = stringResource(R.string.photos_cancel_selection),
      )
    } else {
      TopBar(place.title(), collapse, onBack = null, backLabel = stringResource(R.string.photos_library), bare = true) {
        // Upload, in the library only: what is picked goes to the library (not to an album).
        if (key == "library") BarButton(R.drawable.ic_add, stringResource(R.string.photos_upload), { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }, tint = mark(Palette.App.Photos))
        // In the standalone app Collections is a tab in the bottom bar, not a top-right button.
        if (!standalone) BarButton(R.drawable.ic_albums, stringResource(R.string.photos_collections), { onCollectionsChange(true) }, tint = mark(Palette.App.Photos))
      }
    }
    if (selectingNow) BrowserSelectionBar(browser, Modifier.align(Alignment.BottomCenter))
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = LocalBottomBar.current + if (selectingNow) 72.dp else 8.dp))
    BackHandler(enabled = browser.filterOpen) { browser.filterOpen = false }
    FilterMenu(
      open = browser.filterOpen && heroLibrary && !search,
      anchor = browser.filterAnchor,
      onDismiss = { browser.filterOpen = false },
    ) {
      // The Library's views: each other one opens as a page of its own, with Back to the Library.
      FILTER_VIEWS.forEach { (viewKey, label) ->
        FilterMenuRow(stringResource(label), checked = viewKey == key) {
          browser.filterOpen = false
          if (viewKey != "library") openPlace(viewKey)
        }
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
      FilterMenuDivider()
      FilterMenuRow(stringResource(R.string.photos_newest_bottom), checked = newestBottom) {
        browser.filterOpen = false
        browser.toggleNewestBottom()
      }
    }
   }
   // The viewer overlays the grid: it grows from the tapped thumbnail's bounds and shrinks back
   // to whichever photo is on screen at close -- scrolling the grid to it first if it is off-screen.
   BrowserViewer(browser, grid, rows)
   // Collections over the Library, opaque so nothing of the grid is touched through it.
   androidx.compose.animation.AnimatedVisibility(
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
             browser.generation++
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
   // It keeps the last place while it slides out.
   var lastPlace by remember { mutableStateOf("library") }
   placeKey?.let { lastPlace = it }
   androidx.compose.animation.AnimatedVisibility(
     placeKey != null,
     enter = slideInHorizontally(androidx.compose.animation.core.tween(260)) { it } + fadeIn(androidx.compose.animation.core.tween(200)),
     exit = slideOutHorizontally(androidx.compose.animation.core.tween(220)) { it } + fadeOut(androidx.compose.animation.core.tween(180)),
   ) {
     Box(
       Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
         .blockTouchesBelow(),
     ) {
       // Each place its own page: picking another in the sidebar starts it afresh.
       androidx.compose.runtime.key(lastPlace) { PlacePage(
         engine, lastPlace, albums, shared, backLabel = R.string.photos_collections.takeIf { collections } ?: R.string.photos_library,
         onClose = { placeKey = null },
         onSelectionChange = onSelectionChange,
         showBack = !sidebar,
       ) }
     }
   }
  }
  }
}
