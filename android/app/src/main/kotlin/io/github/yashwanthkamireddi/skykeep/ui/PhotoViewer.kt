package io.github.yashwanthkamireddi.skykeep.ui

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale as drawScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.yashwanthkamireddi.skykeep.R
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.quince_mobile.AccountInterface
import uniffi.quince_mobile.PFlag
import uniffi.quince_mobile.PIndex
import uniffi.quince_mobile.PSize

// A photo full screen: its pages, the swipe that opens Info, and the buttons over it.
/**
 * Swipe up / down on the photo to open / shut the Info view: the page reports each vertical delta
 * and the release velocity; `open` says which way a swipe means.
 */
internal class InfoDrag(val open: () -> Boolean, val onStart: () -> Unit, val onDelta: (Float) -> Unit, val onEnd: (Float) -> Unit)

/**
 * A photo full screen: swipe for the next, pinch or double-tap to zoom, tap to show or hide the
 * bars; Share, Favorite and Delete (with Undo) at the bottom; a film plays where it is.
 */
@Composable
internal fun Viewer(engine: AccountInterface, idx: PIndex, start: Int, readOnly: Boolean, onClose: () -> Unit, onPage: (Int) -> Unit = {}, onFlag: (String, PFlag, Boolean, Int?) -> Unit) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val extras = io.github.yashwanthkamireddi.skykeep.ui.theme.LocalExtras.current
  val photoDrag = LocalPhotoDrag.current
  // Back, as the system draws it: the photo shrinks a little under the swipe, and goes back to its
  // thumbnail when it is let go; a swipe taken back springs it up again.
  var backP by remember { mutableFloatStateOf(0f) }
  androidx.activity.compose.PredictiveBackHandler { events ->
    try {
      events.collect { backP = it.progress }
      onClose()
    } catch (e: kotlin.coroutines.cancellation.CancellationException) {
      androidx.compose.animation.core.animate(backP, 0f) { v, _ -> backP = v }
      throw e
    }
  }
  FullScreen()
  val pager = rememberPagerState(initialPage = start) { idx.ids.size }
  var bars by remember { mutableStateOf(true) }
  // Whether the current Live photo's clip is on screen, reported by its page (hides the badge).
  var livePlaying by remember { mutableStateOf(false) }
  // The Info view, as the iPhone has it: the photo slides up and its details show below it.
  // `infoP` runs 0 (closed) .. 1 (open); a swipe up on the photo drags it open with the finger, a
  // swipe down drags it shut, and the "i" button opens or shuts it.
  var infoP by remember { mutableFloatStateOf(0f) }
  // How far the photo rises when Info is open, in pixels (set from the photo's fitted height).
  var infoShift by remember { mutableFloatStateOf(1f) }
  val settleJob = remember { arrayOfNulls<kotlinx.coroutines.Job>(1) }
  fun animateInfo(to: Float) {
    settleJob[0]?.cancel()
    settleJob[0] = scope.launch {
      Animatable(infoP).animateTo(to, androidx.compose.animation.core.spring(dampingRatio = 0.9f, stiffness = 380f)) { infoP = value }
    }
  }
  val info = infoP > 0.5f
  // Where the current Info swipe began (0 closed, 1 open), and the screen height for its 4% rule.
  val infoStart = remember { floatArrayOf(0f) }
  val screenH = remember { floatArrayOf(0f) }
  val infoDrag = remember {
    InfoDrag(
      open = { infoP > 0.5f },
      onStart = { settleJob[0]?.cancel(); infoStart[0] = if (infoP > 0.5f) 1f else 0f },
      onDelta = { dy -> settleJob[0]?.cancel(); infoP = (infoP - dy / infoShift).coerceIn(0f, 1f) },
      onEnd = { vy ->
        // Like the swipe-down close: moving 4% of the screen (or a quick flick) is enough.
        val moved = kotlin.math.abs(infoP - infoStart[0]) * infoShift
        val far = screenH[0] > 0f && moved > screenH[0] * DISMISS_FRACTION
        val opening = infoStart[0] < 0.5f
        val toOpen = if (opening) far || vy < -600f else !(far || vy > 600f)
        animateInfo(if (toOpen) 1f else 0f)
      },
    )
  }
  // Back closes the Info view first, as on the iPhone; registered after the close handler so it wins.
  BackHandler(enabled = info) { animateInfo(0f) }
  // Report the photo on screen so the overlay can shrink back to the right thumbnail.
  LaunchedEffect(pager.currentPage) { onPage(pager.currentPage) }
  var viewW by remember { mutableIntStateOf(0) }
  var viewH by remember { mutableIntStateOf(0) }
  Box(Modifier.fillMaxSize().graphicsLayer { val s = 1f - 0.12f * backP; scaleX = s; scaleY = s }.background(Color.Black).onSizeChanged { viewW = it.width; viewH = it.height }) {
    // Where the current photo's fitted picture ends, and how far it must rise so its foot sits at
    // 40% of the screen with Info open (a tall photo rises further, its top leaving the screen).
    val curId = idx.ids[pager.currentPage]
    val aspect = thumbs.get(curId)?.let { if (it.height > 0) it.width.toFloat() / it.height else null } ?: 0.75f
    val fitH = if (viewW > 0) minOf(viewH.toFloat(), viewW / aspect) else 0f
    val photoBottom = (viewH + fitH) / 2f
    val shift = (photoBottom - viewH * 0.40f).coerceAtLeast(1f)
    SideEffect { infoShift = shift; screenH[0] = viewH.toFloat() }
    // Newest-on-the-right, to match the filmstrip: page 0 (newest, taken_at DESC) renders at the
    // right end, and swiping right-to-left walks back in time.
    HorizontalPager(
      pager, key = { idx.ids[it] }, beyondViewportPageCount = 1, reverseLayout = true,
      // Swipe-down moves only the photo: it follows the finger and shrinks a little.
      // With Info open the photo rises to make room for its details below.
      modifier = Modifier.fillMaxSize().graphicsLayer {
        val d = photoDrag
        val o = d?.offset() ?: Offset.Zero
        val s = d?.scale() ?: 1f
        translationX = o.x; translationY = o.y - infoP * infoShift; scaleX = s; scaleY = s
      },
    ) { page ->
      PhotoPage(engine, idx.ids[page], kind = idx.marks[page].toInt() and 3, current = pager.currentPage == page, onPlaying = { livePlaying = it }, infoDrag = infoDrag) { bars = !bars }
    }
    // The details, below the risen photo; they rise with it and fade in.
    if (infoP > 0f && viewH > 0) {
      val density = LocalDensity.current
      val top = photoBottom - shift * infoP + with(density) { 12.dp.toPx() }
      PhotoInfo(
        engine, curId, idx.taken[pager.currentPage],
        Modifier.fillMaxWidth()
          .offset { IntOffset(0, top.roundToInt()) }
          .height(with(density) { (viewH - top).coerceAtLeast(0f).toDp() })
          .graphicsLayer { alpha = infoP * (photoDrag?.bars?.invoke() ?: 1f) },
        infoDrag = infoDrag,
      )
    }
    // The current Live photo's "LIVE" badge: fixed on screen (it does not ride the photo during a
    // swipe-down), fading with the drag like the buttons, and fading out while the clip plays.
    val currentLive = (idx.marks.getOrNull(pager.currentPage)?.toInt()?.and(3)) == 2
    AnimatedVisibility(
      currentLive && !livePlaying, enter = fadeIn(), exit = fadeOut(),
      modifier = Modifier.align(Alignment.TopStart).graphicsLayer { alpha = (photoDrag?.bars?.invoke() ?: 1f) * (1f - infoP) },
    ) {
      Box(
        // The same frosted glass as the tab bar and the viewer's buttons.
        Modifier.statusBarsPadding().padding(start = 16.dp, top = 74.dp)
          .clip(RoundedCornerShape(50)).glass(RoundedCornerShape(50), extras).padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(painterResource(R.drawable.ic_live), contentDescription = stringResource(R.string.photos_live), tint = Color.White, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text(stringResource(R.string.photos_live), style = MaterialTheme.typography.labelMedium, color = Color.White)
        }
      }
    }
    val at = pager.currentPage
    val id = idx.ids[at]
    val favorite = (idx.marks[at].toInt() and 4) != 0
    // Top: round back, a centred date pill, and round "more" -- the iPhone Photos layout.
    // The buttons stay where they are during a swipe-down and only fade with its distance.
    // With Info open the top bar steps aside, as the iPhone's does.
    AnimatedVisibility(bars && infoP < 0.99f, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopStart).graphicsLayer { alpha = (photoDrag?.bars?.invoke() ?: 1f) * (1f - infoP) }) {
      Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ViewerButton(R.drawable.ic_back, stringResource(R.string.action_back), onClose)
        // The title pill sits centred, as tall as the round buttons, in two lines (big over small),
        // as the iPhone has it: with a place, the place over the date and time; without one, the
        // date over the time. The year shows only when it is not this one.
        val taken = Instant.ofEpochSecond(idx.taken[at]).atZone(ZoneId.systemDefault())
        val item = rememberItem(engine, id)
        val address = rememberAddress(item?.latitude, item?.longitude)
        val placeName = address?.let { a -> landmark(a) ?: a.subLocality ?: a.locality ?: a.subAdminArea ?: a.adminArea }
        val locale = java.util.Locale.getDefault()
        fun fmt(skeleton: String) = java.time.format.DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton), locale)
        val date = taken.format(fmt(if (taken.year == java.time.LocalDate.now().year) "MMMd" else "yMMMd"))
        val time = taken.format(fmt(if (android.text.format.DateFormat.is24HourFormat(context)) "Hm" else "hm"))
        val (big, small) = if (placeName != null) placeName to "$date  $time" else date to time
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
          Column(
            Modifier.height(48.dp).widthIn(min = 120.dp).clip(RoundedCornerShape(50)).glass(RoundedCornerShape(50), extras)
              .padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
          ) {
            Text(
              big, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, lineHeight = 18.sp),
            )
            Text(
              small, color = Color.White.copy(alpha = 0.85f), maxLines = 1,
              style = MaterialTheme.typography.labelSmall.copy(lineHeight = 14.sp),
            )
          }
        }
        ViewerButton(R.drawable.ic_more_horizontal, stringResource(R.string.photos_more), { /* TODO: viewer more menu */ })
      }
    }
    // Bottom: the filmstrip of thumbnails, then a centred action pill flanked by share and delete.
    AnimatedVisibility(bars, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = photoDrag?.bars?.invoke() ?: 1f }) {
      Column(
        Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)))).navigationBarsPadding().padding(top = 16.dp, bottom = 8.dp),
      ) {
        // The filmstrip fades away while Info is open; the buttons stay.
        Filmstrip(engine, idx, pager, Modifier.fillMaxWidth().padding(bottom = 12.dp).graphicsLayer { alpha = 1f - infoP })
        Row(
          Modifier.fillMaxWidth().padding(horizontal = 20.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ViewerButton(R.drawable.ic_share, stringResource(R.string.action_share), { scope.launch { share(context, engine, listOf(id)) } })
          // The middle actions ride one glass pill, as the iPhone groups them.
          Row(
            Modifier.clip(RoundedCornerShape(50)).glass(RoundedCornerShape(50), extras).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (!readOnly) ViewerButton(if (favorite) R.drawable.ic_heart_fill else R.drawable.ic_heart, stringResource(if (favorite) R.string.photos_unfavorite else R.string.photos_favorite), { onFlag(id, PFlag.FAVORITE, !favorite, null) }, bare = true)
            ViewerButton(R.drawable.ic_info, stringResource(R.string.photos_info), { animateInfo(if (info) 0f else 1f) }, bare = true, on = info)
            ViewerButton(R.drawable.ic_filter, stringResource(R.string.photos_adjust), { /* TODO: adjust */ }, bare = true)
          }
          // A shared album's photo is only looked at and shared, never deleted from here.
          if (!readOnly) ViewerButton(R.drawable.ic_trash, stringResource(R.string.action_delete), { onFlag(id, PFlag.DELETED, true, R.string.photos_moved_to_deleted); if (idx.ids.size <= 1) onClose() })
          else Spacer(Modifier.size(48.dp))
        }
      }
    }
  }
}

@Composable
private fun PhotoPage(engine: AccountInterface, id: String, kind: Int, current: Boolean, onPlaying: (Boolean) -> Unit = {}, infoDrag: InfoDrag? = null, onTap: () -> Unit) {
  // kind: 0 image, 1 video, 2 Live. A video plays from a tap on its play button; a Live photo
  // plays its short clip while held, as the iPhone does, and rests on the still otherwise.
  val video = kind == 1
  val live = kind == 2
  val context = LocalContext.current
  val picture by produceState<ImageBitmap?>(thumbs.get(id), id) {
    val big = withContext(Dispatchers.IO) {
      val file = cached(context, id, "medium")
      runCatching {
        if (file.exists()) decode(file, 2048)
        // The original kept inside the app, when there is one: read here, not fetched (a film's
        // original is no still, so its picture is still Apple's).
        else (if (!video) io.github.yashwanthkamireddi.skykeep.sync.KeepCopies.kept(context, id)?.let { decode(it, 2048) } else null)
          ?: if (engine.photoFile(id, PSize.MEDIUM, file.path)) decode(file, 2048) else null
      }.getOrNull()
    }
    if (big != null) value = big
  }
  var film by remember { mutableStateOf<File?>(null) }
  // A film's own original when kept inside the app, else Apple's playable version, fetched once.
  fun filmFile(): File? {
    val file = cached(context, id, "video")
    return runCatching {
      if (file.exists()) file
      else (if (video) io.github.yashwanthkamireddi.skykeep.sync.KeepCopies.kept(context, id) else null)
        ?: if (engine.photoFile(id, PSize.VIDEO, file.path)) file else null
    }.getOrNull()
  }
  var playing by remember { mutableStateOf(false) }
  // One ExoPlayer per page, released on dispose. Unlike VideoView it replays cleanly: a Live
  // photo can be held again and again. `videoShown` tracks the first rendered frame, so the
  // still underneath is only hidden once the clip is actually on screen (no black flash).
  val player = remember(id) {
    androidx.media3.exoplayer.ExoPlayer.Builder(context).build().apply { volume = 0f }
  }
  var videoShown by remember(id) { mutableStateOf(false) }
  var ended by remember(id) { mutableStateOf(false) }
  // The clip's display aspect (width / height), so its TextureView is fitted like the still.
  var videoAspect by remember(id) { mutableFloatStateOf(0f) }
  DisposableEffect(player) {
    val listener = object : androidx.media3.common.Player.Listener {
      override fun onRenderedFirstFrame() { videoShown = true }
      override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
        if (videoSize.width > 0 && videoSize.height > 0) videoAspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
      }
      override fun onPlaybackStateChanged(state: Int) {
        // The iPhone holds the last frame until release: a Live clip plays once and stops there.
        if (state == androidx.media3.common.Player.STATE_ENDED) ended = true
      }
    }
    player.addListener(listener)
    onDispose { player.removeListener(listener); player.release() }
  }
  LaunchedEffect(current, live) {
    if (!current) playing = false
    if ((live || current) && film == null) film = withContext(Dispatchers.IO) { filmFile() }
  }
  LaunchedEffect(playing) {
    if (playing && film == null) film = withContext(Dispatchers.IO) { filmFile() }
  }
  // Drive the player from `playing`: load and start on press, stop and rewind on release.
  LaunchedEffect(playing, film) {
    val file = film
    if (playing && file != null) {
      player.setMediaItem(androidx.media3.common.MediaItem.fromUri(android.net.Uri.fromFile(file)))
      // The iPhone plays a Live photo's clip once per hold, not on a loop.
      player.repeatMode = androidx.media3.common.Player.REPEAT_MODE_OFF
      player.prepare()
      player.playWhenReady = true
    } else {
      // Pause but hold the current frame so the fade-out shows video, not a jump to frame 0.
      // The next press sets a fresh media item and resets these flags.
      player.playWhenReady = false
    }
  }
  // On release (playing false) reset for the next hold, after the fade-out.
  LaunchedEffect(playing) {
    if (!playing) {
      // Wait out the 500ms fade-out before rewinding, so the clip never jumps mid-fade.
      kotlinx.coroutines.delay(520)
      if (!playing) { player.pause(); player.seekTo(0); videoShown = false; ended = false }
    }
  }
  var scale by remember { mutableFloatStateOf(1f) }
  var offset by remember { mutableStateOf(Offset.Zero) }
  LaunchedEffect(current) { if (!current) { scale = 1f; offset = Offset.Zero } }
  // Swipe-down-to-close: the overlay supplies the handler while this photo is the open one.
  val dismiss = LocalPhotoDismiss.current
  Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    val f = film
    // Show the clip while held; a Live clip plays once and holds its last frame until release,
    // as the iPhone does. `ended` is no longer used to hide it.
    val showVideo = playing && f != null
    // The iPhone's Live-photo feel: the clip fades in over the still and the frame swells a hair
    // as it comes alive, then settles back as it fades out. Only for Live; a full video hard-cuts.
    val liveAnim by androidx.compose.animation.core.animateFloatAsState(
      targetValue = if (live && showVideo && videoShown) 1f else 0f,
      // Fade in and out over the same 500ms: long enough to see the still grow into the clip and back.
      animationSpec = androidx.compose.animation.core.tween(durationMillis = 500),
      label = "live-play",
    )
    val liveSwell = 1f + 0.10f * liveAnim
    // The still is always drawn underneath; the player sits on top and the still stays visible
    // until the first video frame actually renders (videoShown), so there is never a black flash.
    run {
      picture?.let {
        Image(
          it, contentDescription = stringResource(if (video) R.string.photos_video else R.string.photos_photo), contentScale = ContentScale.Fit,
          // clipToBounds keeps the display frame fixed: zoom scales the CONTENT and crops at the
          // screen edge, instead of letting the enlarged image spill past its area.
          modifier = Modifier.fillMaxSize().clipToBounds()
            .pointerInput(id, live, scale > 1f) {
              if (live) return@pointerInput // Live photos use the overlay gesture below.
              detectTapGestures(
                onTap = { onTap() },
                onDoubleTap = { if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f },
              )
            }
            .pointerInput(id, live, scale > 1f) {
              if (live) return@pointerInput
              // Pinch zooms; once zoomed a drag pans. At 1x a swipe still turns the page.
              if (scale > 1f) detectTransformGestures { _, pan, zoom, _ ->
                scale = (scale * zoom).coerceIn(1f, 5f)
                offset = if (scale > 1f) offset + pan else Offset.Zero
              } else awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var zoom = 1f
                // 0 undecided, 1 pinch, 2 swipe-down-to-close, 3 horizontal (left to the pager).
                var mode = 0
                val slop = viewConfiguration.touchSlop
                val tracker = VelocityTracker()
                while (true) {
                  val event = awaitPointerEvent()
                  val pressed = event.changes.count { it.pressed }
                  if (pressed == 0) break
                  if (pressed >= 2) {
                    mode = 1
                    zoom *= event.calculateZoom()
                    scale = zoom.coerceIn(1f, 5f)
                    event.changes.forEach { it.consume() }
                    continue
                  }
                  val change = event.changes.first()
                  if (mode == 0) {
                    val dx = change.position.x - down.position.x
                    val dy = change.position.y - down.position.y
                    if (abs(dx) > slop || abs(dy) > slop) {
                      // Vertical: up opens Info, down shuts it when open, else down dismisses.
                      // Sideways is left unconsumed so the pager turns the page.
                      mode = verticalMode(dx, dy, infoDrag, dismiss)
                      if (mode == 5) infoDrag?.onStart()
                    }
                  }
                  when (mode) {
                    2 -> {
                      tracker.addPosition(change.uptimeMillis, change.position)
                      dismiss?.onDelta(change.positionChange())
                      change.consume()
                    }
                    5 -> {
                      tracker.addPosition(change.uptimeMillis, change.position)
                      infoDrag?.onDelta(change.positionChange().y)
                      change.consume()
                    }
                    3 -> break // hand the horizontal swipe to the pager
                  }
                }
                if (mode == 2) dismiss?.onEnd(tracker.calculateVelocity().y)
                if (mode == 5) infoDrag?.onEnd(tracker.calculateVelocity().y)
              }
            }
            .graphicsLayer {
              scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y
              // Live: as the clip comes alive the still grows (below) and fades out, while the
              // video fades in over it; on release the still fades back in and settles.
              if (live) alpha = 1f - liveAnim
            }
            .drawWithContent {
              // A Live photo's still swells a hair as the clip comes alive, but only INSIDE the
              // photo's own fitted frame: the frame stays put, the picture grows within it.
              val pic = picture
              if (!live || liveSwell <= 1f || pic == null || pic.height == 0) { drawContent(); return@drawWithContent }
              val ia = pic.width.toFloat() / pic.height
              val wide = ia > size.width / size.height
              val fw = if (wide) size.width else size.height * ia
              val fh = if (wide) size.width / ia else size.height
              val l = (size.width - fw) / 2f
              val t = (size.height - fh) / 2f
              clipRect(l, t, l + fw, t + fh) {
                drawScale(liveSwell, liveSwell, center) {
                  this@drawWithContent.drawContent()
                }
              }
            },
        )
      }
    }
    // One PlayerView, shown only once a frame has rendered. ExoPlayer replays cleanly, so holding
    // a Live photo again and again works; a full video plays the same way from its play button.
    // Keep the player mounted through the fade-out: for Live, until the fade animation reaches 0.
    if (showVideo || (live && liveAnim > 0f)) {
      // Live fades the clip in/out (liveAnim) at its normal size -- the video is never enlarged;
      // a full video hard-cuts once its first frame renders.
      val vidAlpha = if (live) liveAnim else if (videoShown) 1f else 0f
      // A TextureView, not PlayerView's default SurfaceView: a SurfaceView is its own window layer
      // and ignores Compose alpha, so the clip popped in at full strength and hid the still's
      // swell. A TextureView draws inside the layer, so the crossfade really shows. It is sized to
      // the clip's own aspect (the still's until the clip reports one), as the still is fitted.
      val pic = picture
      val aspect = if (videoAspect > 0f) videoAspect else if (pic != null && pic.height > 0) pic.width.toFloat() / pic.height else 0f
      AndroidView(
        factory = { c -> android.view.TextureView(c).also { player.setVideoTextureView(it) } },
        onRelease = { player.clearVideoTextureView(it) },
        modifier = (if (aspect > 0f) Modifier.aspectRatio(aspect) else Modifier.fillMaxSize()).graphicsLayer { alpha = vidAlpha },
      )
    }
    // Live photo gestures, on a transparent layer ABOVE the VideoView (which would otherwise
    // swallow the touch once it mounts). One detector owns the press: a quick tap toggles the bars,
    // a downward swipe closes the viewer, and a hold plays the clip until release. Playback waits
    // ~100ms before starting, so a swipe-to-close gets the first say instead of being eaten by an
    // instant play; a horizontal swipe is left for the pager.
    if (live) Box(
      Modifier.fillMaxSize().pointerInput(id) {
        // PointerInputScope is a normal coroutine scope, so withTimeoutOrNull can race the 100ms
        // delay against a nested restricted awaitPointerEventScope that reads the pointer events.
        while (true) {
          val down = awaitPointerEventScope { awaitFirstDown(requireUnconsumed = false) }
          val slop = viewConfiguration.touchSlop
          val tracker = VelocityTracker()
          var mode = 0 // 0 undecided, 2 dismiss, 3 horizontal (pager), 4 hold-to-play, 10 tap
          // Phase 1: for up to 100ms, see what the finger does before committing to playback.
          kotlinx.coroutines.withTimeoutOrNull(100L) {
            awaitPointerEventScope {
              while (true) {
                val event = awaitPointerEvent()
                if (event.changes.none { it.pressed }) { mode = 10; return@awaitPointerEventScope }
                val change = event.changes.first()
                val dx = change.position.x - down.position.x
                val dy = change.position.y - down.position.y
                if (abs(dx) > slop || abs(dy) > slop) {
                  mode = verticalMode(dx, dy, infoDrag, dismiss)
                  return@awaitPointerEventScope
                }
              }
            }
          }
          if (mode == 0) { mode = 4; playing = true } // held still for 100ms: start playing
          when (mode) {
            2 -> {
              awaitPointerEventScope {
                while (true) {
                  val event = awaitPointerEvent()
                  if (event.changes.none { it.pressed }) break
                  val change = event.changes.first()
                  tracker.addPosition(change.uptimeMillis, change.position)
                  dismiss?.onDelta(change.positionChange())
                  change.consume()
                }
              }
              dismiss?.onEnd(tracker.calculateVelocity().y)
            }
            5 -> {
              infoDrag?.onStart()
              awaitPointerEventScope {
                while (true) {
                  val event = awaitPointerEvent()
                  if (event.changes.none { it.pressed }) break
                  val change = event.changes.first()
                  tracker.addPosition(change.uptimeMillis, change.position)
                  infoDrag?.onDelta(change.positionChange().y)
                  change.consume()
                }
              }
              infoDrag?.onEnd(tracker.calculateVelocity().y)
            }
            4 -> {
              awaitPointerEventScope {
                while (true) { val event = awaitPointerEvent(); if (event.changes.none { it.pressed }) break }
              }
              playing = false
            }
            10 -> onTap()
          }
        }
      },
    )
    // The "LIVE" badge is drawn by the Viewer, not here, so it stays put during a swipe-down and
    // just fades; this page only reports whether its clip is playing.
    LaunchedEffect(current, showVideo) { if (current) onPlaying(live && showVideo) }
    if (video && !showVideo) IconButton(onClick = { playing = true }, modifier = Modifier.size(72.dp).background(Color.Black.copy(alpha = 0.4f), CircleShape)) {
      Icon(painterResource(R.drawable.ic_play), contentDescription = stringResource(R.string.photos_play), tint = Color.White, modifier = Modifier.size(36.dp))
    }
  }
}

/**
 * A control over a photo: a white glyph. On its own it wears a sheer dark disc, legible on any
 * picture; `bare` drops the disc for use inside a shared pill.
 */
@Composable
private fun ViewerButton(icon: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, bare: Boolean = false, on: Boolean = false) {
  val extras = io.github.yashwanthkamireddi.skykeep.ui.theme.LocalExtras.current
  if (bare) {
    // Inside the action pill: a tight box so the pill's height equals the round buttons beside it
    // (iPhone proportion). No glass of its own -- it rides the pill's glass. `on` (Info open)
    // lights it as the iPhone does: a white disc with the glyph in black.
    Box(
      modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClick, role = androidx.compose.ui.semantics.Role.Button)
        .semantics { contentDescription = label; selected = on },
      contentAlignment = Alignment.Center,
    ) {
      if (on) Box(Modifier.size(34.dp).background(Color.White, CircleShape))
      Icon(painterResource(icon), contentDescription = null, tint = if (on) Color.Black else Color.White, modifier = Modifier.size(26.dp))
    }
  } else {
    // A round glass button, matching the tab bar / Library controls: a 48dp disc in a 54dp target.
    Box(
      modifier.size(54.dp).clip(CircleShape).clickable(onClick = onClick, role = androidx.compose.ui.semantics.Role.Button).semantics { contentDescription = label },
      contentAlignment = Alignment.Center,
    ) {
      Box(Modifier.size(48.dp).clip(CircleShape).glass(CircleShape, extras), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
      }
    }
  }
}
