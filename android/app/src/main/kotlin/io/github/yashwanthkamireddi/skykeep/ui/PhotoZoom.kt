package io.github.yashwanthkamireddi.skykeep.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.util.lerp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

// The zoom from a thumbnail into the viewer and back, and the drag that closes it.
/**
 * Swipe-down-to-close, fed from the photo page up to the overlay: the page's gesture detector
 * owns deciding a downward one-finger drag is a dismiss (not a page swipe or a pan), then reports
 * each delta and the release velocity here. Null when no viewer is open.
 */
internal class PhotoDismiss(val onDelta: (Offset) -> Unit, val onEnd: (Float) -> Unit)

/** How far down (fraction of screen height) a swipe must go to close; buttons fade over it. */
internal const val DISMISS_FRACTION = 0.04f

internal val LocalPhotoDismiss = androidx.compose.runtime.staticCompositionLocalOf<PhotoDismiss?> { null }

/**
 * The live swipe-down drag, read by the viewer: only the PHOTO follows the finger (offset and
 * scale); the buttons stay put and just fade (`bars`, 1 shown .. 0 gone) with the drag distance.
 * Lambdas so readers can sample them inside graphicsLayer without recomposing.
 */
internal class PhotoDrag(val offset: () -> Offset, val scale: () -> Float, val bars: () -> Float)

internal val LocalPhotoDrag = androidx.compose.runtime.staticCompositionLocalOf<PhotoDrag?> { null }

/**
 * Overlays a full-screen photo viewer that grows from the tapped thumbnail's screen bounds and
 * shrinks back into them on close (iPhone/Xiaomi style). `bounds` is the thumbnail in root pixels;
 * the content gets a `requestClose` that plays the shrink before `onClosed` fires. A swipe down on
 * the photo drags it with the finger (scaling down, scrim fading) and, past a threshold, shrinks
 * it back to the thumbnail from exactly where the finger left it.
 */
@Composable
internal fun ZoomOverlay(
  enterBounds: Rect?,
  exitBounds: () -> Rect?,
  ensureVisible: suspend () -> Unit,
  // The thumbnail bitmap of the photo being grown/shrunk (kept aspect-correct, not the square
  // crop); the transition crops it to fill its animated frame. Null falls back to scaling.
  heroBitmap: () -> ImageBitmap?,
  onClosed: () -> Unit,
  content: @Composable (() -> Unit) -> Unit,
) {
  val scope = rememberCoroutineScope()
  val progress = remember { Animatable(0f) }
  var closing by remember { mutableStateOf(false) }
  // The rect the photo grows from / shrinks to. Set to the tapped thumb on open; recomputed to the
  // currently-viewed photo's live bounds just before the shrink.
  var target by remember { mutableStateOf(enterBounds) }
  // Swipe-down-to-close state. `drag` is the live finger offset while open; `closeOffset`/
  // `closeScale` freeze that transform when a drag crosses the close threshold, so the shrink
  // begins from exactly where the finger left the photo. `shRef` carries the screen height into
  // the release callback (which has no access to the constraints).
  var drag by remember { mutableStateOf(Offset.Zero) }
  var closeOffset by remember { mutableStateOf(Offset.Zero) }
  var closeScale by remember { mutableFloatStateOf(1f) }
  val shRef = remember { floatArrayOf(0f) }
  LaunchedEffect(Unit) { progress.animateTo(1f, androidx.compose.animation.core.tween(300)) }
  val requestClose: () -> Unit = {
    if (!closing) {
      closing = true
      scope.launch {
        // If the current photo is already on screen, leave the grid untouched -- only scroll it
        // into view when it has actually scrolled off, so closing never shifts the list.
        var b = exitBounds()
        if (b == null) { ensureVisible(); b = exitBounds() }
        target = b ?: target                  // shrink to where it actually is now
        progress.animateTo(0f, androidx.compose.animation.core.tween(260))
        onClosed()
      }
    }
  }
  val dismiss = remember {
    PhotoDismiss(
      onDelta = { d -> drag += d },
      onEnd = { velocityY ->
        val h = shRef[0]
        val dy = drag.y
        // A short drag (4% of the screen) or any quick downward flick closes.
        if (h > 0f && (dy > h * DISMISS_FRACTION || velocityY > 1000f)) {
          // Past the threshold: freeze the current transform and shrink to the thumbnail from it.
          val f = (dy / h).coerceIn(0f, 1f)
          closeOffset = drag
          closeScale = lerp(1f, 0.82f, f)
          requestClose()
        } else {
          // Not far enough: spring the photo back to full screen.
          scope.launch {
            val start = drag
            Animatable(1f).animateTo(0f, androidx.compose.animation.core.spring()) { drag = start * value }
          }
        }
      },
    )
  }
  // What the viewer reads to move only the photo and fade the buttons. Not tied to `closing`, so
  // the photo stays where the finger left it while the close is being set up.
  val photoDrag = remember {
    PhotoDrag(
      offset = { drag },
      scale = { val h = shRef[0]; if (h > 0f) lerp(1f, 0.82f, (drag.y / h).coerceIn(0f, 1f)) else 1f },
      bars = { val h = shRef[0]; if (h > 0f) 1f - (drag.y / (h * DISMISS_FRACTION)).coerceIn(0f, 1f) else 1f },
    )
  }
  val density = LocalDensity.current
  BoxWithConstraints(Modifier.fillMaxSize()) {
    val sw = constraints.maxWidth.toFloat()
    val sh = constraints.maxHeight.toFloat()
    shRef[0] = sh
    val p = progress.value
    // How far the open photo has been swiped down, 0..1 of the screen. Drives the scale-down and
    // the scrim fade while the finger is on it.
    val frac = if (sh > 0f) (drag.y / sh).coerceIn(0f, 1f) else 0f
    val openScale = lerp(1f, 0.82f, frac)
    // The scrim is opaque while open, fades as the photo is dragged down, and follows the grow/
    // shrink while opening or closing.
    val scrimAlpha = if (p >= 1f) 1f - 0.75f * frac else p
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = scrimAlpha }.background(Color.Black))
    val b = target
    val bmp = heroBitmap()
    val haveHero = b != null && bmp != null && sw > 0f && sh > 0f
    // Provide swipe-down only while fully open and not already closing.
    val liveDismiss = if (p >= 1f && !closing) dismiss else null
    if (haveHero) {
      // Crop a single hero image to fill a frame that morphs from the square thumbnail to the
      // photo's fitted rectangle on screen. ContentScale.Crop means: at the start the square frame
      // shows exactly the thumbnail's crop; at the end the frame has the photo's own aspect, so
      // Crop fills it with no crop at all -- identical to the fitted viewer. No black bars, no
      // squish anywhere between. The real viewer (same pixels once open) is shown only when open,
      // and follows the dismiss drag (translate + scale down).
      // The viewer itself moves only its photo with the drag (via LocalPhotoDrag); its buttons
      // stay put and fade.
      Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (p >= 1f) 1f else 0f }) {
        CompositionLocalProvider(LocalPhotoDismiss provides liveDismiss, LocalPhotoDrag provides photoDrag) { content(requestClose) }
      }
      if (p < 1f) {
        val imgAspect = bmp!!.width.toFloat() / bmp.height.toFloat()
        val screenAspect = sw / sh
        val fitW = if (imgAspect > screenAspect) sw else sh * imgAspect
        val fitH = if (imgAspect > screenAspect) sw / imgAspect else sh
        // The fitted rectangle carries any drag transform frozen when a swipe-down began the
        // close, so the shrink starts exactly where the finger released the photo.
        val endW = fitW * closeScale
        val endH = fitH * closeScale
        val endL = (sw - endW) / 2f + closeOffset.x
        val endT = (sh - endH) / 2f + closeOffset.y
        val l = lerp(b!!.left, endL, p)
        val t = lerp(b.top, endT, p)
        val w = lerp(b.width, endW, p)
        val h = lerp(b.height, endH, p)
        Image(
          bitmap = bmp,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .offset { IntOffset(l.roundToInt(), t.roundToInt()) }
            .size(with(density) { w.toDp() }, with(density) { h.toDp() })
            .clipToBounds(),
        )
      }
    } else {
      // Fallback (thumbnail bitmap not cached): the old scale of the fitted viewer.
      val mod = if (b != null && sw > 0f && sh > 0f) Modifier.graphicsLayer {
        transformOrigin = TransformOrigin(0f, 0f)
        scaleX = lerp(b.width / sw, 1f, p)
        scaleY = lerp(b.height / sh, 1f, p)
        translationX = lerp(b.left, 0f, p)
        translationY = lerp(b.top, 0f, p)
      } else Modifier.graphicsLayer { alpha = p }
      Box(mod.fillMaxSize()) {
        CompositionLocalProvider(LocalPhotoDismiss provides liveDismiss, LocalPhotoDrag provides photoDrag) { content(requestClose) }
      }
    }
  }
}
