package io.github.yashwanthkamireddi.skykeep.ui

import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.selection.toggleable
import io.github.yashwanthkamireddi.skykeep.ui.theme.mark
import io.github.yashwanthkamireddi.skykeep.ui.theme.AppTheme
import androidx.compose.foundation.Image
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.runtime.produceState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.IconButton
import androidx.compose.ui.text.style.TextOverflow
import io.github.yashwanthkamireddi.skykeep.ui.theme.Palette
import android.accounts.Account
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.ContactsContract
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.yashwanthkamireddi.skykeep.R
import io.github.yashwanthkamireddi.skykeep.sync.Outcome
import io.github.yashwanthkamireddi.skykeep.sync.SignOut
import io.github.yashwanthkamireddi.skykeep.sync.setSyncEvery
import io.github.yashwanthkamireddi.skykeep.sync.syncEvery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The tab bar: five places, as iOS's and Material's bars hold (three to five). Contacts and
 * Calendar live in the phone's own apps; their settings open from their rows on Home.
 */
internal enum class Tab(@androidx.annotation.StringRes val label: Int, val icon: Int, val app: Palette.App?) {
  Home(R.string.home, R.drawable.ic_home, null),
  Reminders(R.string.app_reminders, R.drawable.ic_reminders, Palette.App.Reminders),
  Notes(R.string.app_notes, R.drawable.ic_notes, Palette.App.Notes),
  Photos(R.string.app_photos, R.drawable.ic_photos, Palette.App.Photos),
  Drive(R.string.app_drive, R.drawable.ic_drive, Palette.App.Drive),
}

/** A page opened from Home rather than the bar: Contacts' or Calendar's settings. */
private enum class Page { Contacts, Calendar, Settings, Licences, Report }

/** How deep a page sits under Home, for the direction a change slides. */
private fun Page?.depth() = when (this) { null -> 0; Page.Licences, Page.Report -> 2; else -> 1 }

/**
 * Skykeep once set up. The using happens in the phone's own Contacts and Calendar apps and in the
 * four apps on the tab bar; Home has the account, how syncing is going, and what syncs.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MainScreens(
  engine: uniffi.quince_mobile.AccountInterface,
  widgetLaunch: io.github.yashwanthkamireddi.skykeep.widgets.WidgetLaunchTarget? = null,
  onWidgetLaunchConsumed: () -> Unit = {},
  appLaunch: AppLaunch? = null,
  onAppLaunchConsumed: () -> Unit = {},
  onSignedOut: () -> Unit,
) {
  val context = LocalContext.current
  // Kept through a rotation or a light/dark switch (Android rebuilds the screen for both).
  var tab by rememberSaveable { mutableStateOf(Tab.Home) }
  var page by rememberSaveable { mutableStateOf<Page?>(null) }
  // The iCloud Photos icon opens a photo-only task: just the Photos and Collections tabs, no
  // Home or the other apps. photoCollections is the tab shown in that task.
  var photoOnly by rememberSaveable { mutableStateOf(false) }
  var photoCollections by rememberSaveable { mutableStateOf(false) }
  // While photos are selected the photo-only app hides its tab bar, as the Photos app does.
  var photoSelecting by remember { mutableStateOf(false) }
  // Raised when the tab already shown is tapped again: its page goes back to the root.
  var photoRoot by remember { mutableIntStateOf(0) }
  var photoSearch by rememberSaveable { mutableStateOf(false) }
  // The photo-only app's settings sheet, opened from the account button.
  var photoSettings by rememberSaveable { mutableStateOf(false) }
  var photoZoom by rememberSaveable { mutableStateOf(Zoom.All) }
  var photoAtEarliest by remember { mutableStateOf(false) }
  // Away from the newest photos the tabs fold into a round button; a tap opens them again.
  var photoTabsOpen by remember { mutableStateOf(false) }
  // Counts requests to jump to the newest photos (Photos tab tapped again, a grouping tapped);
  // `photoZoomHold` keeps the grouping bar up after such a jump until the next scroll.
  var photoJump by remember { mutableStateOf(0) }
  var photoZoomHold by remember { mutableStateOf(false) }
  var pendingReminderTarget by remember { mutableStateOf<io.github.yashwanthkamireddi.skykeep.widgets.WidgetLaunchTarget?>(null) }
  LaunchedEffect(tab) { if (tab != Tab.Photos) { photoCollections = false; photoSelecting = false; photoSearch = false } }
  LaunchedEffect(widgetLaunch?.id) {
    val target = widgetLaunch ?: return@LaunchedEffect
    tab = Tab.Reminders
    page = null
    pendingReminderTarget = target
    onWidgetLaunchConsumed()
  }
  // What a launcher shortcut asked of Notes, until Notes has done it.
  var notesAsk by remember { mutableStateOf<AppLaunch?>(null) }
  // Opened from an app's own launcher entry: that app, whatever was open before. The iCloud
  // Photos entry gets its own two-tab app, open at the library.
  LaunchedEffect(appLaunch?.id) {
    val launch = appLaunch ?: return@LaunchedEffect
    when (launch.app) {
      "photos" -> { tab = Tab.Photos; photoOnly = true; photoCollections = false; page = null }
      else -> {
        tabFor(launch.app)?.let { tab = it; page = null }
        photoOnly = false; photoCollections = false
      }
    }
    if (launch.ask != null) notesAsk = launch
    onAppLaunchConsumed()
  }
  // Back goes up one level: a page to Home, another tab to Home, then out of the app. In the
  // photo-only task there is no Home: PhotosPage handles its own subpages, then back exits.
  androidx.activity.compose.BackHandler(enabled = !photoOnly && (page != null || tab != Tab.Home)) { if (page != null) page = null else tab = Tab.Home }
  var asked by remember { mutableLongStateOf(0L) }
  val account = remember { phoneAccount(context) }
  val sync = rememberSyncView(account, asked)
  fun now() { account?.let { asked = System.currentTimeMillis(); syncNow(it) } }
  val full = remember { mutableStateOf(false) }
  // What the Photos Library's second line says about syncing (and, in blue, what needs the
  // person). Syncing is said only once it has taken a moment: opening Photos always asks Apple
  // whether anything is new, and that is over before it would be read.
  val syncScope = rememberCoroutineScope()
  val photosActive = io.github.yashwanthkamireddi.skykeep.sync.PHOTOS_AUTHORITY in sync.active
  val photosSyncing by androidx.compose.runtime.produceState(false, photosActive) {
    if (photosActive) { kotlinx.coroutines.delay(1_200); value = true } else value = false
  }
  val photosLast = sync.last[io.github.yashwanthkamireddi.skykeep.sync.PHOTOS_AUTHORITY]
  val syncNote: PhotoSyncNote? = when {
    photosLast?.asksSignIn() == true -> PhotoSyncNote(
      stringResource(R.string.photos_sync_sign_in), false, stringResource(R.string.photos_sync_sign_in_detail),
      stringResource(R.string.photos_sync_do_sign_in), onSignedOut,
    )
    photosLast?.paused == true -> PhotoSyncNote(
      stringResource(R.string.photos_sync_approve), false, stringResource(R.string.photos_sync_approve_detail),
      stringResource(R.string.photos_sync_do_approve),
    ) {
      // One approval on an iPhone covers every service; the sync is asked for again once it lands.
      syncScope.launch {
        withContext(Dispatchers.IO) {
          var step = engine.dataAccessAsk()
          if (step.state == uniffi.quince_mobile.DataState.WAITING) step = engine.dataAccessFollow()
        }
        now()
      }
    }.apply { approval = true }
    photosSyncing -> PhotoSyncNote(stringResource(R.string.photos_sync_syncing), true, stringResource(R.string.photos_sync_syncing_detail))
    photosLast != null && !photosLast.ok -> PhotoSyncNote(
      stringResource(R.string.photos_sync_failed), false, stringResource(R.string.photos_sync_failed_detail),
      stringResource(R.string.action_try_again),
    ) { now() }
    else -> null
  }
  val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
  androidx.compose.runtime.CompositionLocalProvider(LocalFullScreen provides full) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
      // What the floating bar covers at the foot: lists scroll their last rows clear of it.
      val nav = androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
      // A wide screen has the sidebar in place of the bottom bar.
      val sidebar = photoOnly && androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= SIDEBAR_FROM_DP
      val tabsHidden = photoOnly && (photoSelecting || sidebar)
      // The bottom inset the lists reserve. It does NOT drop to 0 when a photo is open full-screen:
      // the grid sits behind the viewer's black scrim, so its reserved space is invisible anyway,
      // and keeping the inset constant means the grid never reflows as the viewer opens or closes.
      // Full-screen only hides the tab bar's *drawing* (below), so it never floats over the photo.
      val barSpace = if (tabsHidden) nav else TAB_BAR_HEIGHT + 12.dp + nav
      androidx.compose.runtime.CompositionLocalProvider(LocalBottomBar provides barSpace) {
        // Tabs change in place, with a short fade (each keeps where it was, as iOS's tabs do);
        // a page from Home slides over it and back.
        androidx.compose.animation.Crossfade(tab, animationSpec = io.github.yashwanthkamireddi.skykeep.ui.theme.finite(io.github.yashwanthkamireddi.skykeep.ui.theme.Motion.fade()), label = "tab") { shown ->
          when (shown) {
            Tab.Notes -> AppTheme(Palette.App.Notes) { NotesPage(engine, notesAsk) { notesAsk = null } }
            Tab.Photos -> PhotosPage(
              engine,
              collections = photoCollections,
              onCollectionsChange = { photoCollections = it },
              standalone = photoOnly,
              // The photo-only app has no Home, where the account and Settings are: its
              // Collections page carries the account, top right, and it opens the photo settings.
              accountButton = if (photoOnly) ({
                AccountAvatarButton(
                  engine, account, stringResource(R.string.settings),
                  key = sync.last.values.maxOfOrNull { it?.at ?: 0L },
                ) { photoSettings = true }
              }) else null,
              onSelectionChange = { photoSelecting = it },
              search = photoSearch,
              onSearchChange = { photoSearch = it },
              zoom = photoZoom,
              onZoomChange = { photoZoom = it },
              onAtEarliest = { photoAtEarliest = it; photoTabsOpen = false }, onScrollStart = { photoTabsOpen = false; photoZoomHold = false },
              jumpToNewest = photoJump,
              popToRoot = photoRoot,
              syncNote = syncNote,
              neverSynced = photosLast == null,
              sidebar = photoOnly && androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= SIDEBAR_FROM_DP,
            )
            Tab.Drive -> DrivePage(engine)
            Tab.Reminders -> RemindersPage(
              engine = engine,
              widgetTarget = pendingReminderTarget,
              onWidgetTargetConsumed = { pendingReminderTarget = null },
            )
            Tab.Home -> Pushed(page, depth = { it.depth() }) { p ->
              when (p) {
                Page.Licences -> LicencesPage { page = Page.Settings }
                Page.Report -> ReportPage { page = Page.Settings }
                Page.Contacts -> ContactsPage(account) { page = null }
                Page.Calendar -> AppTheme(Palette.App.Calendar) { CalendarPage(account) { page = null } }
                Page.Settings -> SettingsPage(engine, account, onSignedOut, onBack = { page = null }, onReport = { page = Page.Report }) { page = Page.Licences }
                null -> Home(engine, account, sync, asked, onSync = ::now, onOpen = { page = it }, onTab = { tab = it; page = null }, onSignIn = onSignedOut)
              }
            }
          }
        }
      }
      // The photo-only app's settings, about photos alone: a sheet over the Collections page.
      if (photoSettings) PhotoSettingsSheet(engine) { photoSettings = false }
      if (!full.value && !tabsHidden) {
        if (photoOnly) PhotoTabBar(
          photoCollections, Modifier.align(Alignment.BottomCenter),
          atEarliest = (photoAtEarliest || photoZoomHold) && !photoTabsOpen, zoom = photoZoom,
          onZoom = { photoZoom = it; photoZoomHold = true; photoJump++ },
          onExpand = { photoTabsOpen = true },
          onSearch = { photoCollections = false; photoSearch = true },
        ) { toCollections ->
          if (toCollections != photoCollections) haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentTick)
          // A tab tapped while it is already showing: back to its root page; the Library too goes to the newest photos.
          if (toCollections == photoCollections) photoRoot++
          if (!toCollections && !photoCollections) { photoJump++; photoZoomHold = false }
          photoCollections = toCollections
        } else TabBar(tab, Modifier.align(Alignment.BottomCenter)) { t ->
          if (t != tab) haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentTick)
          if (t == tab && t == Tab.Photos && !photoCollections) photoJump++
          tab = t; page = null
        }
      }
    }
  }
}

private val TAB_BAR_HEIGHT = 64.dp

/**
 * The floating tab bar: a frosted capsule above the gesture bar, each app's mark in its own
 * colour, the one shown on a soft lozenge of that colour, its name under it.
 */
@Composable
private fun TabBar(selected: Tab, modifier: Modifier, onSelect: (Tab) -> Unit) {
  val extras = io.github.yashwanthkamireddi.skykeep.ui.theme.LocalExtras.current
  val shape = androidx.compose.foundation.shape.RoundedCornerShape(32.dp)
  Row(
    modifier.navigationBarsPadding().padding(horizontal = 14.dp).padding(bottom = 8.dp)
      .fillMaxWidth().height(TAB_BAR_HEIGHT).frost(shape, extras).padding(horizontal = 6.dp)
      .selectableGroup(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    for (t in Tab.entries) {
      val on = t == selected
      val colour = t.app?.let { mark(it) } ?: MaterialTheme.colorScheme.primary
      val lozenge by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, io.github.yashwanthkamireddi.skykeep.ui.theme.motion(io.github.yashwanthkamireddi.skykeep.ui.theme.Motion.effect()), label = "tab-on")
      Column(
        Modifier.weight(1f).height(54.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(27.dp))
          .background(colour.copy(alpha = 0.13f * lozenge))
          .selectable(selected = on, role = Role.Tab, onClick = { onSelect(t) }),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
      ) {
        Icon(
          painterResource(t.icon), contentDescription = null,
          tint = if (on) colour else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(
          stringResource(t.label), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
          color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

/**
 * The photo-only app's bar: exactly the two tabs the Photos launcher has, Library and
 * Collections, in the same frosted capsule as the full bar. `selected` is whether Collections
 * is showing.
 */
@Composable
private fun PhotoTabBar(
  selected: Boolean, modifier: Modifier, atEarliest: Boolean, zoom: Zoom,
  onZoom: (Zoom) -> Unit, onExpand: () -> Unit, onSearch: () -> Unit, onSelect: (Boolean) -> Unit,
) {
  // The Gallery app's floating bar: a compact frosted capsule "Photos | Albums" and, apart from
  // it, a round search button. Both float over the photos rather than filling the width.
  val extras = io.github.yashwanthkamireddi.skykeep.ui.theme.LocalExtras.current
  // No accent colour, as the iPhone and Xiaomi's Gallery: the chosen tab is the plain ink on a
  // faint lit lozenge, the others the same ink dimmed.
  val colour = MaterialTheme.colorScheme.onSurface
  val shape = androidx.compose.foundation.shape.RoundedCornerShape(32.dp)
  val context = LocalContext.current
  Box(modifier, contentAlignment = Alignment.BottomCenter) {
    // A soft dark fade under the bar, so photos never run into its edge.
    Box(
      Modifier.fillMaxWidth().height(120.dp).background(
        androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color.Transparent, androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f))),
      ),
    )
    Row(Modifier.navigationBarsPadding().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
      // At the earliest photos the switch takes the tab capsule's place, as on the iPhone: the
      // albums button on its left, search on its right.
      val zooming = atEarliest && !selected
      if (zooming) {
        Box(
          Modifier.size(48.dp).clip(androidx.compose.foundation.shape.CircleShape).glass(androidx.compose.foundation.shape.CircleShape, extras)
            .clickable(onClick = onExpand)
            .semantics { contentDescription = context.getString(R.string.photos_library) },
          contentAlignment = Alignment.Center,
        ) {
          // The tabs folded up: the Photos tab's mark; a tap unfolds "Photos | Albums".
          Icon(painterResource(R.drawable.ic_photos), contentDescription = null, tint = colour, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        ZoomBar(zoom, Modifier, onZoom)
      } else SlidingPickRow(
        // One lens slides between the tabs rather than each lighting on its own.
        selected, colour, 26.dp,
        Modifier.glass(shape, extras).padding(horizontal = 6.dp, vertical = 4.dp)
          .selectableGroup(),
      ) {
        for (collections in listOf(false, true)) {
          val on = collections == selected
          val lozenge by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, io.github.yashwanthkamireddi.skykeep.ui.theme.motion(io.github.yashwanthkamireddi.skykeep.ui.theme.Motion.effect()), label = "photo-tab-on")
          // Xiaomi's Gallery tab: the icon over a small label, centred, in a tall lozenge.
          val ink = colour.copy(alpha = 0.6f + 0.4f * lozenge)
          androidx.compose.foundation.layout.Column(
            Modifier.spot(collections).widthIn(min = 72.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(26.dp))
              .selectable(selected = on, role = Role.Tab, onClick = { onSelect(collections) })
              .padding(horizontal = 18.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              painterResource(if (collections) R.drawable.ic_albums_star else R.drawable.ic_photos), contentDescription = null,
              tint = ink, modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.height(2.dp))
            Text(
              stringResource(if (collections) R.string.photos_collections else R.string.photos_library),
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
              fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
              maxLines = 1, overflow = TextOverflow.Ellipsis, color = ink,
            )
          }
        }
      }
      Spacer(Modifier.width(12.dp))
      Box(
        // As tall as the tab capsule beside it, as in Xiaomi's Gallery.
        Modifier.size(if (zooming) 48.dp else 56.dp).clip(androidx.compose.foundation.shape.CircleShape).glass(androidx.compose.foundation.shape.CircleShape, extras)
          .clickable(onClick = onSearch)
          .semantics { contentDescription = context.getString(R.string.action_search) },
        contentAlignment = Alignment.Center,
      ) {
        Icon(painterResource(R.drawable.ic_search), contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
      }
    }
  }
}

/** One service as Home lists it: its sync authority, name, mark and colour. */
private data class Service(val authority: String, @androidx.annotation.StringRes val name: Int, val icon: Int)

private val SERVICES = listOf(
  Service(io.github.yashwanthkamireddi.skykeep.sync.REMINDERS_AUTHORITY, R.string.app_reminders, R.drawable.app_reminders),
  Service(io.github.yashwanthkamireddi.skykeep.sync.NOTES_AUTHORITY, R.string.app_notes, R.drawable.app_notes),
  Service(io.github.yashwanthkamireddi.skykeep.sync.PHOTOS_AUTHORITY, R.string.app_photos, R.drawable.app_photos),
  Service(ContactsContract.AUTHORITY, R.string.app_contacts, R.drawable.app_contacts),
  Service(CalendarContract.AUTHORITY, R.string.app_calendar, R.drawable.app_calendar),
)

/** Something on a card the person should act on or know: a failed sync, or items only here. */
private fun Outcome.Last?.needsYou() = this != null && (!ok || paused || onlyHere > 0)

/**
 * Home: the account, anything that needs the person, then one row per service in one group (the
 * ones that need the person first) and iCloud's storage. Each row says its own state in the same
 * few calm words (Up to date, Syncing, Will try again, Sign in again); nothing spins for the whole
 * screen. Sync is in the bar and on a pull. A row that says Sign in again opens sign-in.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun Home(
  engine: uniffi.quince_mobile.AccountInterface, account: Account?, sync: SyncView, asked: Long,
  onSync: () -> Unit, onOpen: (Page) -> Unit, onTab: (Tab) -> Unit, onSignIn: () -> Unit,
) {
  val context = LocalContext.current
  val online = rememberOnline()
  // "2 minutes ago" stays true while Home is open: the time moves on each minute.
  val now by produceState(System.currentTimeMillis()) {
    while (true) { kotlinx.coroutines.delay(60_000); value = System.currentTimeMillis() }
  }
  val pull = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
  val refreshing = asked > 0 && sync.busy
  // Home pulls down to sync (the same as its Sync button); the indicator shows only for a sync
  // asked for here, until each service has answered.
  PullToRefreshBox(
    isRefreshing = refreshing, onRefresh = onSync, state = pull, modifier = Modifier.fillMaxSize(),
    indicator = {
      androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator(
        state = pull, isRefreshing = refreshing,
        modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = Space.bar),
      )
    },
  ) {
    TitledList(
      title = stringResource(R.string.app_name),
      actions = {
        BarButton(R.drawable.ic_sync, stringResource(R.string.action_sync_now), onSync, enabled = account != null && !sync.busy && online)
        BarButton(R.drawable.ic_settings, stringResource(R.string.settings), { onOpen(Page.Settings) })
      },
    ) {
      // The account, as iOS's Settings opens with it: a tap opens Settings.
      item(key = "account") {
        Group {
          Box(Modifier.fillMaxWidth().clickable { onOpen(Page.Settings) }.padding(16.dp)) {
            // Read again after each sync: the session (name, address) is open by then, and
            // Contacts brings the person's own card and its picture.
            AccountRow(engine, account, key = sync.last.values.maxOfOrNull { it?.at ?: 0L }, size = 56) {
              Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(18.dp))
            }
          }
        }
      }
      item(key = "notices") {
        Column(Modifier.padding(horizontal = Space.page).padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          if (!online) {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Icon(painterResource(R.drawable.ic_cloud_off), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
              Text(stringResource(R.string.main_offline), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
          if (!allowed(context)) {
            val ask = androidx.activity.compose.rememberLauncherForActivityResult(
              androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(),
            ) { granted -> if (granted.values.all { it }) onSync() }
            Notice(stringResource(R.string.main_allow_access)) {
              SecondaryButton(stringResource(R.string.action_allow), { ask.launch(NEEDED) })
            }
          }
          if (sync.held > 0 && !sync.busy) {
            Notice(pluralStringResource(R.plurals.main_held, sync.held, sync.held)) {
              SecondaryButton(stringResource(R.string.main_apply_them), {
                AUTHORITIES.forEach { Outcome.confirmMassRemoval(context, it) }
                onSync()
              })
            }
          }
          DataProtection(engine, sync.last, onApproved = onSync)
          // Changes iCloud didn't accept wait in Settings for the person to decide; said here once,
          // calmly, and read again after each sync.
          val notSent = rememberNotSent(engine, sync.last.values.maxOfOrNull { it?.at ?: 0L })
          if (notSent.isNotEmpty()) {
            Notice(pluralStringResource(R.plurals.main_not_sent, notSent.size, notSent.size)) {
              SecondaryButton(stringResource(R.string.main_review), { onOpen(Page.Settings) })
            }
          }
          UpdateNotice()
          // Phone makers' battery savers pause apps that aren't opened often, and a sync with them.
          // Said only when it has happened: nothing synced cleanly for two days, though Skykeep has
          // synced before, and not because Apple ended the session (Outcome.pausedByPhone).
          if (Outcome.pausedByPhone(sync.last.values, System.currentTimeMillis())) {
            val brand = android.os.Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
            Notice(stringResource(R.string.main_battery_notice, brand), warning = true) {
              SecondaryButton(stringResource(R.string.main_battery_settings), {
                runCatching {
                  context.startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
              })
              TextButton(onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://dontkillmyapp.com/${android.os.Build.MANUFACTURER.lowercase()}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
              }) { Text(stringResource(R.string.main_how_on, brand), style = MaterialTheme.typography.labelLarge) }
            }
          }
        }
      }
      item(key = "services") {
        Spacer(Modifier.height(20.dp))
        // Problems float up; otherwise the order people use them in.
        val shown = SERVICES.sortedBy { if (sync.last[it.authority].needsYou()) 0 else 1 }
        Group {
          shown.forEachIndexed { i, s ->
            val open: () -> Unit = when (s.authority) {
              ContactsContract.AUTHORITY -> { { onOpen(Page.Contacts) } }
              CalendarContract.AUTHORITY -> { { onOpen(Page.Calendar) } }
              io.github.yashwanthkamireddi.skykeep.sync.REMINDERS_AUTHORITY -> { { onTab(Tab.Reminders) } }
              io.github.yashwanthkamireddi.skykeep.sync.NOTES_AUTHORITY -> { { onTab(Tab.Notes) } }
              else -> { { onTab(Tab.Photos) } }
            }
            val last = sync.last[s.authority]
            Health(s, last, syncing = s.authority in sync.active, firstRun = sync.busy, now = now, onClick = if (last?.asksSignIn() == true) onSignIn else open)
            if (i < shown.lastIndex) RowDivider(70.dp)
          }
        }
      }
      item(key = "drive") {
        Spacer(Modifier.height(20.dp))
        DriveCard(engine, online) { onTab(Tab.Drive) }
      }
      // Which apps have an icon of their own on the home screen: Photos alone unless chosen.
      item(key = "icons") {
        Spacer(Modifier.height(8.dp))
        GroupLabel(stringResource(R.string.main_icons_section))
        Group {
          val entries = listOf(
            Triple(io.github.yashwanthkamireddi.skykeep.LauncherIcons.Entry.Photos, R.string.app_photos, R.drawable.app_photos),
            Triple(io.github.yashwanthkamireddi.skykeep.LauncherIcons.Entry.Reminders, R.string.app_reminders, R.drawable.app_reminders),
            Triple(io.github.yashwanthkamireddi.skykeep.LauncherIcons.Entry.Notes, R.string.app_notes, R.drawable.app_notes),
            Triple(io.github.yashwanthkamireddi.skykeep.LauncherIcons.Entry.Drive, R.string.icloud_drive, R.drawable.app_drive),
          )
          entries.forEachIndexed { i, (entry, name, icon) ->
            var shown by remember(entry) { mutableStateOf(io.github.yashwanthkamireddi.skykeep.LauncherIcons.shown(context, entry)) }
            IconSwitchRow(icon, stringResource(name), shown) {
              shown = it; io.github.yashwanthkamireddi.skykeep.LauncherIcons.set(context, entry, it)
            }
            if (i < entries.lastIndex) RowDivider(70.dp)
          }
        }
        GroupFooter(stringResource(R.string.main_icons_footer))
      }
    }
  }
}

/**
 * Drive on Home: it has no sync of its own (folders are read as they're opened, files fetched as
 * they're used), so its card says how much of iCloud is used, the one number that matters here,
 * as a bar the way iCloud's own storage meter shows it.
 */
@Composable
private fun DriveCard(engine: uniffi.quince_mobile.AccountInterface, online: Boolean, onClick: () -> Unit) {
  val context = LocalContext.current
  // Asked again when the phone comes back online: offline, Apple can't say.
  val space by produceState<List<ULong>?>(null, online) {
    if (online) value = runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { engine.driveSpace() } }.getOrNull()
  }
  Group {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).semantics(mergeDescendants = true) {}.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Image(painterResource(R.drawable.app_drive), contentDescription = null, modifier = Modifier.size(40.dp))
        Column(Modifier.weight(1f)) {
          Text(stringResource(R.string.app_drive), style = MaterialTheme.typography.titleMedium)
          Text(
            space?.let { (used, total) ->
              stringResource(
                R.string.main_drive_used,
                android.text.format.Formatter.formatShortFileSize(context, used.toLong()),
                android.text.format.Formatter.formatShortFileSize(context, total.toLong()),
              )
            } ?: stringResource(R.string.main_drive_files_open),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(18.dp))
      }
      space?.let { (used, total) ->
        val fraction = if (total > 0u) (used.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
        StorageBar(fraction, mark(Palette.App.Drive))
      }
      Text(stringResource(R.string.main_drive_files_app), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

/** iCloud's storage meter: a rounded track, the used part filled, no stop mark. */
@Composable
internal fun StorageBar(fraction: Float, colour: Color) {
  val track = io.github.yashwanthkamireddi.skykeep.ui.theme.LocalExtras.current.fill
  Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(track)) {
    Box(Modifier.fillMaxWidth(fraction).height(8.dp).clip(CircleShape).background(colour))
  }
}

/** The app's names for the services Advanced Data Protection holds, by the engine's. */
private val PROTECTED = mapOf("notes" to R.string.app_notes, "reminders" to R.string.app_reminders, "photos" to R.string.app_photos, "drive" to R.string.app_drive)

/**
 * "Notes", "Notes and Photos", "Notes, Reminders and Photos": joined the way the language joins a
 * list (ICU's, as the desktop's Intl.ListFormat), never an English "and" in another language.
 */
@Composable
private fun spoken(names: List<String>): String {
  if (names.size <= 1) return names.firstOrNull() ?: stringResource(R.string.main_your_data)
  return android.icu.text.ListFormatter.getInstance(LocalConfiguration.current.locales[0]).format(names)
}

/**
 * Advanced Data Protection, as the desktop asks for it (data_access.rs): with it on, Apple lets
 * this phone read Notes, Reminders, Photos and Drive only once the person approves on one of
 * their own devices, for about an hour at a time. Background syncs never ask (each request
 * shows a notice on their devices), and while it waits those services aren't asked of Apple at
 * all; this is the one place it is asked for, when the person presses the button. One approval
 * covers every service; once it lands, they sync.
 */
@Composable
private fun DataProtection(engine: uniffi.quince_mobile.AccountInterface, last: Map<String, Outcome.Last?>, onApproved: () -> Unit) {
  val scope = rememberCoroutineScope()
  var now by remember { mutableStateOf<uniffi.quince_mobile.DataAccessNow?>(null) }
  var asking by remember { mutableStateOf(false) }
  // From what the phone holds alone, read again whenever a sync says something new.
  LaunchedEffect(last) { now = withContext(Dispatchers.IO) { runCatching { engine.dataAccessStanding() }.getOrNull() } }
  val n = now ?: return
  if (n.state == uniffi.quince_mobile.DataState.OPEN && !asking) return
  val what = spoken(n.services.mapNotNull { PROTECTED[it] }.map { stringResource(it) })
  val said = when {
    asking || n.state == uniffi.quince_mobile.DataState.WAITING -> stringResource(R.string.main_adp_waiting, what)
    n.state == uniffi.quince_mobile.DataState.WEB_ACCESS_OFF -> stringResource(R.string.main_adp_web_off)
    // Apple holding the account at icloud.com: every service fails until it is done there (#374).
    n.state == uniffi.quince_mobile.DataState.TERMS -> stringResource(R.string.main_icloud_terms)
    n.state == uniffi.quince_mobile.DataState.REPAIR -> stringResource(R.string.main_icloud_repair)
    n.state == uniffi.quince_mobile.DataState.NOT_SENT -> stringResource(R.string.main_adp_not_sent)
    else -> stringResource(R.string.main_adp_held, what)
  }
  // Apple's own reason, when it gave one, follows as its own sentence.
  val text = n.problem?.let { stringResource(R.string.main_sentences, said, it) } ?: said
  Notice(text) {
    if (n.state !in setOf(
        uniffi.quince_mobile.DataState.WEB_ACCESS_OFF, uniffi.quince_mobile.DataState.TERMS, uniffi.quince_mobile.DataState.REPAIR,
      )
    ) {
      SecondaryButton(enabled = !asking, text = stringResource(if (asking) R.string.main_waiting_for_approval else R.string.main_approve_on_iphone), onClick = {
        scope.launch {
          asking = true
          var step = withContext(Dispatchers.IO) { engine.dataAccessAsk() }
          now = step
          // Approved on a device: followed until the keys are here (five minutes at most).
          if (step.state == uniffi.quince_mobile.DataState.WAITING) {
            step = withContext(Dispatchers.IO) { engine.dataAccessFollow() }
            now = step
          }
          asking = false
          if (step.state == uniffi.quince_mobile.DataState.OPEN) onApproved()
        }
      })
    }
  }
}

/** One service's sync health, in the design's words, as one stop for TalkBack: a row of Home's group. */
@Composable
private fun Health(s: Service, last: Outcome.Last?, syncing: Boolean, firstRun: Boolean, now: Long, onClick: () -> Unit) {
  val colours = MaterialTheme.colorScheme
  val context = LocalContext.current
  val signIn = last?.asksSignIn() == true
  val (status, trouble) = when {
    syncing -> stringResource(R.string.main_syncing) to false
    last == null && firstRun -> stringResource(R.string.main_setting_up) to false
    last == null -> stringResource(R.string.main_not_synced_yet) to false
    // Advanced Data Protection: waiting on the person, not failing (the approval is above).
    last.paused -> stringResource(R.string.main_waiting_for_your_approval) to false
    last.ok -> stringResource(R.string.main_up_to_date, ago(context, last.at, now)) to false
    signIn -> stringResource(R.string.main_sign_in_again) to true
    else -> stringResource(R.string.main_will_try_again) to true
  }
  val detail = when {
    last == null && firstRun -> stringResource(R.string.main_first_sync)
    last == null -> null
    last.paused ->
      if (last.okAt > 0) stringResource(R.string.main_paused_detail_last, ago(context, last.okAt, now))
      else stringResource(R.string.main_paused_detail)
    last.ok -> null
    signIn -> stringResource(R.string.main_sign_in_expired)
    // What failed, as the engine said it (#374: every failure read "Apple didn't answer", whatever
    // it was, so a report could never say which); Apple's own silence only when there are no words.
    else -> Outcome.readable(last.said)?.let { why ->
      val again =
        if (last.okAt > 0) stringResource(R.string.main_try_again_own_last, ago(context, last.okAt, now))
        else stringResource(R.string.main_try_again_own)
      stringResource(R.string.main_sentences, Outcome.sentence(why), again)
    } ?: if (last.okAt > 0) stringResource(R.string.main_no_answer_last, ago(context, last.okAt, now))
    else stringResource(R.string.main_no_answer)
  }
  // What the adapter counted ("124 contacts"), without its per-sync change tally.
  val counts = last?.takeIf { it.ok && !it.paused }?.said?.substringBefore(" · ")
  Column(
    Modifier.fillMaxWidth().clickable(onClick = onClick).semantics(mergeDescendants = true) {}
      .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
      Image(painterResource(s.icon), contentDescription = null, modifier = Modifier.size(40.dp))
      Column(Modifier.weight(1f)) {
        Text(stringResource(s.name), style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          if (trouble) Icon(painterResource(R.drawable.ic_warning), contentDescription = null, tint = colours.error, modifier = Modifier.size(14.dp))
          else if (syncing) CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 1.5.dp, color = colours.onSurfaceVariant)
          Text(
            status, style = MaterialTheme.typography.bodyMedium,
            color = if (trouble) colours.error else colours.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
          )
        }
        counts?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colours.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
      }
      Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = colours.outline, modifier = Modifier.size(18.dp))
    }
    detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colours.onSurfaceVariant, modifier = Modifier.padding(start = 54.dp)) }
    if (last != null && last.onlyHere > 0) {
      val only = pluralStringResource(
        if (s.authority == ContactsContract.AUTHORITY) R.plurals.main_only_here_contacts else R.plurals.main_only_here_events,
        last.onlyHere, last.onlyHere,
      )
      Row(Modifier.padding(start = 54.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(painterResource(R.drawable.ic_warning), contentDescription = null, tint = colours.error, modifier = Modifier.padding(top = 2.dp).size(14.dp))
        Text(
          last.why?.let { stringResource(R.string.main_sentences, only, it) } ?: only,
          style = MaterialTheme.typography.bodySmall, color = colours.error,
        )
      }
    }
  }
}

/** A page under Home's: its bar with back, its name large, then what it holds. */
@Composable
private fun SubPage(title: String, onBack: () -> Unit, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
  androidx.activity.compose.BackHandler(onBack = onBack)
  TitledList(title = title, onBack = onBack, backLabel = stringResource(R.string.home), content = content)
}

/** A page's opening paragraph, under its title. */
private fun androidx.compose.foundation.lazy.LazyListScope.lede(text: @Composable () -> String) = item(key = "lede") {
  Text(
    text(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(start = Space.page + 4.dp, end = Space.page + 4.dp, bottom = 20.dp),
  )
}

@Composable
private fun ContactsPage(account: Account?, onBack: () -> Unit) {
  val context = LocalContext.current
  val count = remember {
    account?.let {
      context.contentResolver.query(
        ContactsContract.RawContacts.CONTENT_URI, arrayOf(ContactsContract.RawContacts._ID),
        "${ContactsContract.RawContacts.ACCOUNT_TYPE}=? AND ${ContactsContract.RawContacts.ACCOUNT_NAME}=? AND ${ContactsContract.RawContacts.DELETED}=0",
        arrayOf(it.type, it.name), null,
      )?.use { c -> c.count }
    } ?: 0
  }
  SubPage(stringResource(R.string.app_contacts), onBack) {
    lede { stringResource(R.string.main_contacts_lede) }
    item {
      Group {
        SyncSwitch(account, ContactsContract.AUTHORITY, stringResource(R.string.main_sync_contacts), pluralStringResource(R.plurals.main_contacts_on_phone, count, count))
        RowDivider()
        ListRow(stringResource(R.string.main_open_contacts), titleColor = MaterialTheme.colorScheme.primary, chevron = true, onClick = { openApp(context, contacts = true) })
      }
      GroupFooter(stringResource(R.string.main_contacts_new_account))
    }
  }
}

private data class PhoneCalendar(val id: Long, val name: String, val colour: Int, val visible: Boolean, val readOnly: Boolean)

@Composable
private fun CalendarPage(account: Account?, onBack: () -> Unit) {
  val context = LocalContext.current
  val calendars = remember { mutableStateListOf<PhoneCalendar>() }
  LaunchedEffect(account) {
    calendars.clear()
    calendars += withContext(Dispatchers.IO) { account?.let { phoneCalendars(context, it) } ?: emptyList() }
  }
  SubPage(stringResource(R.string.app_calendar), onBack) {
    lede { stringResource(R.string.main_calendar_lede) }
    item {
      Group {
        SyncSwitch(account, CalendarContract.AUTHORITY, stringResource(R.string.main_sync_calendars), stringResource(R.string.main_calendar_range))
        RowDivider()
        ListRow(stringResource(R.string.main_open_calendar), titleColor = MaterialTheme.colorScheme.primary, chevron = true, onClick = { openApp(context, contacts = false) })
      }
    }
    if (calendars.isNotEmpty()) item {
      GroupLabel(stringResource(R.string.main_shown_on_phone))
      Group {
        for ((i, k) in calendars.withIndex()) {
          ListRow(
            k.name,
            detail = if (k.readOnly) stringResource(R.string.main_read_only) else null,
            leading = { Box(Modifier.size(12.dp).background(Color(k.colour), CircleShape)) },
            modifier = Modifier.toggleable(k.visible, role = Role.Switch) { on ->
              calendars[i] = k.copy(visible = on)
              showCalendar(context, account!!, k.id, on)
              io.github.yashwanthkamireddi.skykeep.widgets.WidgetUpdates.scheduleAgenda(context)
            },
          ) { Switch(checked = k.visible, onCheckedChange = null) }
          if (i < calendars.lastIndex) RowDivider(42.dp)
        }
      }
      GroupFooter(stringResource(R.string.main_calendar_footer))
    }
  }
}

/** Whether Android syncs this authority on its own (and on a change made on the phone). */
@Composable
private fun SyncSwitch(account: Account?, authority: String, title: String, detail: String) {
  var on by remember { mutableStateOf(account?.let { ContentResolver.getSyncAutomatically(it, authority) } ?: false) }
  SwitchRow(title, detail, on, enabled = account != null) { v ->
    on = v
    account?.let { ContentResolver.setSyncAutomatically(it, authority, v) }
  }
}

@Composable
private fun SettingsPage(engine: uniffi.quince_mobile.AccountInterface, account: Account?, onSignedOut: () -> Unit, onBack: () -> Unit, onReport: () -> Unit, onLicences: () -> Unit) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var every by remember { mutableLongStateOf(syncEvery(context)) }
  val choices = listOf(
    3_600L to R.string.main_every_hour, 3 * 3_600L to R.string.main_every_3_hours, 6 * 3_600L to R.string.main_every_6_hours,
    12 * 3_600L to R.string.main_every_12_hours, 86_400L to R.string.main_once_a_day,
  )
  val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() }
  var leaving by remember { mutableStateOf(false) }
  var unsent by remember { mutableIntStateOf(0) }
  var working by remember { mutableStateOf(false) }
  var trouble by remember { mutableStateOf<String?>(null) }

  // Report a Problem's recording outlives its page, as on the desktop: said here, with Stop.
  var recording by remember { mutableStateOf(ProblemReport.recordingSince(context)) }
  androidx.compose.runtime.LaunchedEffect(recording) {
    while (recording != null) { kotlinx.coroutines.delay(15_000); recording = ProblemReport.recordingSince(context) }
  }

  SubPage(stringResource(R.string.settings), onBack) {
    recording?.let { since ->
      item(key = "recording") {
        val left = ((ProblemReport.RECORD_FOR_MS - (System.currentTimeMillis() - since)) / 60_000 + 1).toInt().coerceAtLeast(1)
        Group {
          ListRow(
            stringResource(R.string.report_recording),
            detail = pluralStringResource(R.plurals.report_minutes_left, left, left),
            trailing = { SecondaryButton(stringResource(R.string.report_stop), onClick = { ProblemReport.stopRecording(context); recording = null }) },
          )
        }
        Spacer(Modifier.height(Space.group))
      }
    }
    item(key = "account") {
      Group { Box(Modifier.fillMaxWidth().padding(16.dp)) { AccountRow(engine, account, size = 56) } }
    }
    item(key = "photo-settings") { PhotoSettings(engine, withDrive = true) }
    item(key = "sync") {
      GroupLabel(stringResource(R.string.main_section_sync))
      Group {
        Column(Modifier.selectableGroup()) {
          choices.forEachIndexed { i, (seconds, label) ->
            Row(
              Modifier.fillMaxWidth().selectable(selected = every == seconds, role = Role.RadioButton, onClick = {
                every = seconds
                setSyncEvery(context, account, seconds)
              }).heightIn(min = Space.row).padding(horizontal = 16.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(stringResource(label), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
              // A tick beside the one chosen, as iOS marks a choice in a list.
              if (every == seconds) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            if (i < choices.lastIndex) RowDivider()
          }
        }
      }
      GroupFooter(stringResource(R.string.main_sync_footer))
    }
    item(key = "not-sent") { NotSentSection(engine, account) }
    item(key = "privacy") {
      GroupLabel(stringResource(R.string.main_section_privacy))
      Group {
        Text(stringResource(R.string.main_privacy_body), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
      }
    }
    item(key = "about") {
      GroupLabel(stringResource(R.string.main_section_about))
      Group {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
          Image(painterResource(R.drawable.skykeep_logo), contentDescription = null, modifier = Modifier.size(52.dp))
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("DroiCloud${version?.let { " $it" } ?: ""}", style = MaterialTheme.typography.titleMedium)
            UpdateRow()
          }
        }
        Text(
          stringResource(R.string.main_about_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
        )
        RowDivider()
        ListRow(stringResource(R.string.main_source_code), chevron = true, onClick = {
          context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/jecozh/DroiCloud")))
        })
        RowDivider()
        ListRow(stringResource(R.string.report_title), chevron = true, onClick = onReport)
        RowDivider()
        ListRow(stringResource(R.string.licences_title), chevron = true, onClick = onLicences)
      }
    }
    item(key = "sign-out") {
      Spacer(Modifier.height(Space.group))
      Group {
        Box(
          Modifier.fillMaxWidth().clickable(enabled = !working) {
            scope.launch {
              // Everything not yet at Apple: the phone's contacts and calendars, and the notes,
              // reminders and photo changes waiting in the engine's library.
              unsent = withContext(Dispatchers.IO) {
                (account?.let { SignOut.unsent(context.contentResolver, it) } ?: 0) +
                  (runCatching { engine.unsentChanges().toInt() }.getOrDefault(0))
              }
              leaving = true
            }
          }.heightIn(min = Space.row),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            stringResource(R.string.main_sign_out), style = MaterialTheme.typography.bodyLarge,
            color = if (working) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
          )
        }
      }
      trouble?.let { GroupFooter(it) }
    }
  }
  if (leaving) {
    AlertDialog(
      onDismissRequest = { leaving = false },
      title = { Text(stringResource(R.string.main_sign_out_title)) },
      text = {
        val body = stringResource(R.string.main_sign_out_body)
        Text(if (unsent > 0) pluralStringResource(R.plurals.main_unsent_changes, unsent, unsent) + "\n\n" + body else body)
      },
      // Three choices, stacked as Material lays out more than two: the safe one first, the one
      // that removes in the error colour, Cancel last.
      confirmButton = {
        Column(horizontalAlignment = Alignment.End) {
          for ((label, keep) in listOf(R.string.main_keep_copy to true, R.string.main_remove_from_phone to false)) {
            TextButton(
              onClick = {
                leaving = false
                working = true
                scope.launch {
                  val done = withContext(Dispatchers.IO) {
                    runCatching {
                      account?.let { a ->
                        if (keep) SignOut.keepCopy(context.contentResolver, a, context.resources)
                        SignOut.removeAccount(context, a)
                      }
                      // Remove from Phone: the account's library and Skykeep's own copies go too,
                      // as the desktop's Remove does; nothing of it is left in the app's storage.
                      if (!keep) { engine.forgetAccount(); SignOut.forgetHere(context) }
                      engine.signOut()
                      io.github.yashwanthkamireddi.skykeep.widgets.WidgetUpdates.scheduleAll(context)
                    }
                  }
                  working = false
                  done.onSuccess { onSignedOut() }.onFailure { trouble = context.getString(R.string.main_sign_out_failed, it.message ?: "") }
                }
              },
              colors = if (keep) ButtonDefaults.textButtonColors() else ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(label)) }
          }
          TextButton(onClick = { leaving = false }) { Text(stringResource(R.string.action_cancel)) }
        }
      },
    )
  }
}

/**
 * The settings that are about photos: backing up this phone's photos to iCloud, and keeping
 * copies of iCloud's where other apps see them. Settings lists them with Drive's copies too
 * (`withDrive`); the photo-only app shows them alone in its sheet.
 */
@Composable
private fun PhotoSettings(engine: uniffi.quince_mobile.AccountInterface, withDrive: Boolean) {
  val context = LocalContext.current
  // Off unless turned on; from that moment on, never the whole camera roll at once unless asked.
  var backup by remember { mutableStateOf(io.github.yashwanthkamireddi.skykeep.sync.PhotoBackup.on(context)) }
  var all by remember { mutableStateOf(io.github.yashwanthkamireddi.skykeep.sync.PhotoBackup.all(context)) }
  var askAll by remember { mutableStateOf(false) }
  // Which folders go: every one unless the person chose some.
  var chosenFolders by remember { mutableStateOf(io.github.yashwanthkamireddi.skykeep.sync.PhotoBackup.folders(context)) }
  var pickFolders by remember { mutableStateOf(false) }
  // The Library's alert when iCloud waits on an approval: on unless Don't Remind Me was chosen.
  var approvalAlerts by remember { mutableStateOf(ApprovalAlert.on(context)) }
  // What is still to go, read from the phone's own media list every few seconds while shown.
  val left by androidx.compose.runtime.produceState<Int?>(null, backup, all) {
    while (backup) {
      value = withContext(Dispatchers.IO) { runCatching { io.github.yashwanthkamireddi.skykeep.sync.PhotoBackup.left(context) }.getOrNull() }
      kotlinx.coroutines.delay(5_000)
    }
    value = null
  }
  // The photos to read, and where each was taken: without ACCESS_MEDIA_LOCATION Android hands
  // over photos with their location removed, and the backup in iCloud would be missing it.
  val media = (if (android.os.Build.VERSION.SDK_INT >= 33) arrayOf(android.Manifest.permission.READ_MEDIA_IMAGES, android.Manifest.permission.READ_MEDIA_VIDEO)
    else arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE)) + android.Manifest.permission.ACCESS_MEDIA_LOCATION
  val askMedia = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) { granted ->
    // Location is the person's choice: backup runs without it (photos then arrive without where).
    if (granted.filterKeys { it != android.Manifest.permission.ACCESS_MEDIA_LOCATION }.values.all { it }) {
      backup = true; io.github.yashwanthkamireddi.skykeep.sync.PhotoBackup.set(context, true)
      // Turned on: the photos already here are the person's to send or not, asked once (#312).
      // Not asked again once Back Up All was chosen: "New Photos Only" would then change nothing.
      askAll = !all
    }
  }
  // Copies kept where other apps see them (#590): off unless turned on.
  val keep = io.github.yashwanthkamireddi.skykeep.sync.KeepCopies
  var keepPhotos by remember { mutableStateOf(keep.on(context, uniffi.quince_mobile.KKind.PHOTOS)) }
  var keepDrive by remember { mutableStateOf(keep.on(context, uniffi.quince_mobile.KKind.DRIVE)) }
  // Where originals go: inside the app unless the person chose the gallery, which other apps
  // read, only after its warning.
  var place by remember { mutableStateOf(keep.place(context)) }
  var askGallery by remember { mutableStateOf(false) }
  fun keepPhotosOn() {
    keepPhotos = true; keep.set(context, uniffi.quince_mobile.KKind.PHOTOS, true)
  }
  // How many photos are kept so far, and whether the phone is too full to go on, read every few
  // seconds while shown (the count is there whether or not copies are being made: some may be).
  val kept by androidx.compose.runtime.produceState<Pair<uniffi.quince_mobile.KCount?, Boolean>>(null to false, keepPhotos, keepDrive, withDrive) {
    while (true) {
      value = withContext(Dispatchers.IO) { runCatching { engine.keepPhotosCount() }.getOrNull() to keep.full(context) }
      kotlinx.coroutines.delay(5_000)
    }
  }
  val storageScope = rememberCoroutineScope()
  var storageTick by remember { mutableIntStateOf(0) }
  // What the originals and the cache take, and about how much is still to fetch: read off the main
  // thread, again whenever the count moves.
  val storage by androidx.compose.runtime.produceState<Triple<Long, Long, Long>?>(null, kept.first?.kept, storageTick) {
    value = withContext(Dispatchers.IO) {
      Triple(
        runCatching { keep.photosBytes(context) }.getOrDefault(0L),
        runCatching { keep.cacheBytes(context) }.getOrDefault(0L),
        runCatching { keep.leftBytes(engine) }.getOrDefault(0L),
      )
    }
  }
  var cellular by remember { mutableStateOf(io.github.yashwanthkamireddi.skykeep.sync.PhotoBackup.mobileData(context)) }
  var charging by remember { mutableStateOf(io.github.yashwanthkamireddi.skykeep.sync.PhotoBackup.whileCharging(context)) }

  Column {
    GroupLabel(stringResource(R.string.app_photos))
    Group {
      SwitchRow(
        stringResource(R.string.main_back_up_photos),
        stringResource(if (all) R.string.main_back_up_all_detail else R.string.main_back_up_new_detail),
        backup,
      ) { on ->
        if (on) askMedia.launch(media) else { backup = false; io.github.yashwanthkamireddi.skykeep.sync.PhotoBackup.set(context, false) }
      }
      if (backup) {
        left?.takeIf { it > 0 }?.let { n ->
          Text(
            pluralStringResource(R.plurals.main_left_to_back_up, n, n),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
          )
        }
        RowDivider()
        ListRow(
          stringResource(R.string.backup_folders),
          value = chosenFolders?.let { pluralStringResource(R.plurals.backup_folders_some, it.size, it.size) } ?: stringResource(R.string.backup_folders_all),
          onClick = { pickFolders = true }, chevron = true,
        )
        if (!all) {
          RowDivider()
          ListRow(stringResource(R.string.main_back_up_existing), titleColor = MaterialTheme.colorScheme.primary, onClick = { askAll = true })
        }
        RowDivider()
        SwitchRow(stringResource(R.string.main_mobile_data), stringResource(R.string.main_mobile_data_detail), cellular) { cellular = it; io.github.yashwanthkamireddi.skykeep.sync.PhotoBackup.setMobileData(context, it) }
        RowDivider()
        SwitchRow(stringResource(R.string.main_while_charging), stringResource(R.string.main_while_charging_detail), charging) { charging = it; io.github.yashwanthkamireddi.skykeep.sync.PhotoBackup.setWhileCharging(context, it) }
      }
      RowDivider()
      SwitchRow(stringResource(R.string.photos_approval_alerts), stringResource(R.string.photos_approval_alerts_detail), approvalAlerts) {
        approvalAlerts = it; ApprovalAlert.set(context, it)
      }
    }
    GroupLabel(stringResource(R.string.keep_section))
    Group {
      val gallery = place == io.github.yashwanthkamireddi.skykeep.sync.KeepCopies.Place.Gallery
      // Store Originals: on or off, nothing asked; where they go is the switch below.
      SwitchRow(stringResource(R.string.keep_photos), stringResource(R.string.keep_photos_detail), keepPhotos) {
        keepPhotos = it; keep.set(context, uniffi.quince_mobile.KKind.PHOTOS, it)
      }
      kept.first?.takeIf { keepPhotos && it.total > 0u }?.let { n ->
        Text(
          pluralStringResource(R.plurals.keep_photos_progress, n.total.toInt(), n.kept.toInt(), n.total.toInt()),
          style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp),
        )
        androidx.compose.material3.LinearProgressIndicator(
          progress = { (n.kept.toFloat() / n.total.toFloat()).coerceIn(0f, 1f) },
          modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 14.dp).fillMaxWidth(),
          color = mark(Palette.App.Photos), trackColor = io.github.yashwanthkamireddi.skykeep.ui.theme.LocalExtras.current.fill,
        )
      }
      if (keepPhotos && kept.second) {
        Text(
          stringResource(R.string.keep_full),
          style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
          modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
        )
      }
      RowDivider()
      // Original Storage Location: off is this app, on the phone gallery. Always here, so the place
      // can be chosen before anything is fetched; the gallery only after its warning.
      SwitchRow(
        stringResource(R.string.keep_gallery),
        stringResource(if (gallery) R.string.keep_gallery_detail_on else R.string.keep_gallery_detail_off),
        gallery,
      ) { on ->
        if (on) askGallery = true
        else { place = io.github.yashwanthkamireddi.skykeep.sync.KeepCopies.Place.App; keep.setPlace(context, place) }
      }
    }
    GroupFooter(stringResource(R.string.keep_footer))
    if (withDrive) {
      GroupLabel(stringResource(R.string.icloud_drive))
      Group {
        SwitchRow(stringResource(R.string.keep_drive), stringResource(R.string.keep_drive_detail), keepDrive) {
          keepDrive = it; keep.set(context, uniffi.quince_mobile.KKind.DRIVE, it)
        }
        if (!keepPhotos && kept.second) {
          Text(
            stringResource(R.string.keep_full),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
          )
        }
      }
    }
    // What it all takes on this phone, and the one-touch way to have every original here.
    GroupLabel(stringResource(R.string.keep_storage_section))
    Group {
      val size = { n: Long -> android.text.format.Formatter.formatShortFileSize(context, n) }
      ListRow(stringResource(R.string.keep_storage_originals), value = storage?.first?.let(size) ?: "…")
      RowDivider()
      ListRow(stringResource(R.string.keep_storage_cache), value = storage?.second?.let(size) ?: "…")
      storage?.third?.takeIf { it > 0 }?.let { left ->
        RowDivider()
        ListRow(stringResource(R.string.keep_storage_left), value = "≈ ${size(left)}")
      }
      RowDivider()
      ListRow(
        stringResource(R.string.keep_download_all), titleColor = MaterialTheme.colorScheme.primary,
        onClick = {
          // Turning copies on makes them (every one missing); already on, a run is asked for now.
          if (!keepPhotos) keepPhotosOn()
          else storageScope.launch { withContext(Dispatchers.IO) { keep.now(context) } }
          android.widget.Toast.makeText(context, R.string.keep_download_started, android.widget.Toast.LENGTH_SHORT).show()
        },
      )
      RowDivider()
      ListRow(
        stringResource(R.string.keep_clear_cache), titleColor = MaterialTheme.colorScheme.primary,
        onClick = { storageScope.launch { withContext(Dispatchers.IO) { keep.clearCache(context) }; storageTick++ } },
      )
    }
  }
  if (pickFolders) {
    // The phone's folders with photos, the fullest first; Every Folder takes new ones too.
    val found by androidx.compose.runtime.produceState<List<io.github.yashwanthkamireddi.skykeep.sync.PhotoBackup.Folder>?>(null) {
      value = withContext(Dispatchers.IO) { runCatching { io.github.yashwanthkamireddi.skykeep.sync.PhotoBackup.phoneFolders(context) }.getOrDefault(emptyList()) }
    }
    var every by remember { mutableStateOf(chosenFolders == null) }
    var picked by remember { mutableStateOf(chosenFolders ?: emptySet()) }
    AlertDialog(
      onDismissRequest = { pickFolders = false },
      title = { Text(stringResource(R.string.backup_folders)) },
      text = {
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
          CheckRow(stringResource(R.string.backup_folders_every), stringResource(R.string.backup_folders_every_detail), every) { on ->
            every = on
            // Leaving Every Folder starts from what it was: every folder ticked, to untick from.
            if (!on && picked.isEmpty()) picked = found?.map { it.path }?.toSet() ?: emptySet()
          }
          val list = found
          when {
            list == null -> androidx.compose.material3.CircularProgressIndicator(Modifier.padding(16.dp).size(24.dp), strokeWidth = 2.dp)
            list.isEmpty() -> Text(
              stringResource(R.string.backup_folders_none), style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp),
            )
            else -> list.forEach { f ->
              CheckRow(f.path.trimEnd('/').substringAfterLast('/'), "${f.path.trimEnd('/')} · ${f.count}", every || f.path in picked, enabled = !every) { on ->
                picked = if (on) picked + f.path else picked - f.path
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = {
          pickFolders = false
          val chosen = if (every) null else picked
          chosenFolders = chosen
          io.github.yashwanthkamireddi.skykeep.sync.PhotoBackup.setFolders(context, chosen)
        }) { Text(stringResource(R.string.action_done)) }
      },
      dismissButton = { TextButton(onClick = { pickFolders = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
  }
  if (askGallery) {
    // Leaving the app's own storage: other apps see them, and uninstalling doesn't take them.
    AlertDialog(
      onDismissRequest = { askGallery = false },
      title = { Text(stringResource(R.string.keep_gallery_title)) },
      text = { Text(stringResource(R.string.keep_gallery_body)) },
      confirmButton = {
        TextButton(onClick = {
          askGallery = false
          place = io.github.yashwanthkamireddi.skykeep.sync.KeepCopies.Place.Gallery; keep.setPlace(context, place)
        }) { Text(stringResource(R.string.keep_gallery_confirm)) }
      },
      dismissButton = { TextButton(onClick = { askGallery = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
  }
  if (askAll) {
    AlertDialog(
      onDismissRequest = { askAll = false },
      title = { Text(stringResource(R.string.main_back_up_existing_title)) },
      text = {
        Text(stringResource(R.string.main_back_up_existing_body))
      },
      confirmButton = {
        TextButton(onClick = { askAll = false; all = true; io.github.yashwanthkamireddi.skykeep.sync.PhotoBackup.backUpAll(context) }) { Text(stringResource(R.string.main_back_up_all)) }
      },
      dismissButton = { TextButton(onClick = { askAll = false }) { Text(stringResource(R.string.main_new_photos_only)) } },
    )
  }
}

/**
 * The photo-only app's settings: a sheet that opens at once to the full height, over the
 * Collections page, holding only what is about photos. Closing it leaves the person exactly
 * where they were.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun PhotoSettingsSheet(engine: uniffi.quince_mobile.AccountInterface, onDismiss: () -> Unit) {
  // Not the page's black, as iOS's sheets aren't: in dark the sheet is one step up and the cards
  // on it another, so the sheet reads as a layer over the page. In light the page's own grey
  // already sits under white cards, which is the same layering.
  val colours = MaterialTheme.colorScheme
  val dark = colours.background.luminance() < 0.5f
  androidx.compose.material3.ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = if (dark) colours.surfaceContainer else colours.background,
    shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    MaterialTheme(
      colorScheme = if (dark) colours.copy(surfaceContainer = colours.surfaceContainerHighest) else colours,
      typography = MaterialTheme.typography, shapes = MaterialTheme.shapes,
    ) {
      Column(Modifier.fillMaxHeight().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(bottom = 32.dp)) {
        PhotoSettings(engine, withDrive = false)
      }
    }
  }
}

/** An app's mark, its name, and Android's switch, as Home's rows have them; the whole row toggles. */
@Composable
private fun IconSwitchRow(icon: Int, title: String, on: Boolean, onChange: (Boolean) -> Unit) {
  val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
  Row(
    Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = { v ->
      haptics.performHapticFeedback(if (v) androidx.compose.ui.hapticfeedback.HapticFeedbackType.ToggleOn else androidx.compose.ui.hapticfeedback.HapticFeedbackType.ToggleOff)
      onChange(v)
    }).heightIn(min = Space.row).padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(40.dp))
    Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    androidx.compose.material3.Switch(on, onCheckedChange = null)
  }
}

/** One choice among several that may all be taken: its name, a quiet line under it, and a tick box; the whole row toggles. */
@Composable
private fun CheckRow(title: String, detail: String, on: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
  Row(
    Modifier.fillMaxWidth().toggleable(on, enabled = enabled, role = Role.Checkbox, onValueChange = onChange).padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    androidx.compose.material3.Checkbox(on, onCheckedChange = null, enabled = enabled)
    Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
      Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
  }
}

/** A setting that is on or off: its name, what it means, and Android's switch; the whole row toggles. */
@Composable
private fun SwitchRow(title: String, detail: String, on: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
  val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
  Row(
    Modifier.fillMaxWidth().toggleable(on, enabled = enabled, role = Role.Switch, onValueChange = { v ->
      haptics.performHapticFeedback(if (v) androidx.compose.ui.hapticfeedback.HapticFeedbackType.ToggleOn else androidx.compose.ui.hapticfeedback.HapticFeedbackType.ToggleOff)
      onChange(v)
    }).heightIn(min = Space.row).padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.bodyLarge)
      Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.width(12.dp))
    androidx.compose.material3.Switch(on, onCheckedChange = null, enabled = enabled)
  }
}

private fun phoneCalendars(context: Context, account: Account): List<PhoneCalendar> {
  val out = ArrayList<PhoneCalendar>()
  context.contentResolver.query(
    Calendars.CONTENT_URI,
    arrayOf(Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.CALENDAR_COLOR, Calendars.VISIBLE, Calendars.CALENDAR_ACCESS_LEVEL),
    "${Calendars.ACCOUNT_TYPE}=? AND ${Calendars.ACCOUNT_NAME}=?", arrayOf(account.type, account.name),
    "${Calendars.CALENDAR_DISPLAY_NAME} COLLATE NOCASE",
  )?.use { c ->
    while (c.moveToNext()) {
      out += PhoneCalendar(c.getLong(0), c.getString(1) ?: "", c.getInt(2), c.getInt(3) != 0, c.getInt(4) < Calendars.CAL_ACCESS_CONTRIBUTOR)
    }
  }
  return out
}

/** A calendar shown or hidden on this phone: a setting of the phone's, never sent to iCloud. */
private fun showCalendar(context: Context, account: Account, id: Long, visible: Boolean) {
  val uri = Calendars.CONTENT_URI.buildUpon()
    .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
    .appendQueryParameter(Calendars.ACCOUNT_NAME, account.name)
    .appendQueryParameter(Calendars.ACCOUNT_TYPE, account.type)
    .build()
  context.contentResolver.update(uri, ContentValues().apply { put(Calendars.VISIBLE, if (visible) 1 else 0) }, "${Calendars._ID}=?", arrayOf(id.toString()))
}

/**
 * "just now" under a minute (Android's own words would be "0 minutes ago"), then "5 minutes ago"
 * in the app's language. Lowercased in English only, where it sits mid-sentence: German nouns
 * ("vor 5 Minuten") keep their capital.
 */
private fun ago(context: Context, ms: Long, now: Long = System.currentTimeMillis()): String =
  if (now - ms < DateUtils.MINUTE_IN_MILLIS) context.getString(R.string.main_just_now)
  else DateUtils.getRelativeTimeSpanString(ms, now, DateUtils.MINUTE_IN_MILLIS).toString().let {
    if (context.resources.configuration.locales[0].language == "en") it.lowercase() else it
  }
