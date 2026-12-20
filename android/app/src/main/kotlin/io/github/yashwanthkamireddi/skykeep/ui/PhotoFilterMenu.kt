package io.github.yashwanthkamireddi.skykeep.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import io.github.yashwanthkamireddi.skykeep.R
import io.github.yashwanthkamireddi.skykeep.ui.theme.mark

// The menu opened from the filter button: it grows out of the button as iOS menus do.
/**
 * The Library's filter menu as iOS draws it: a large rounded pane in the same glass as the
 * tab bar, that grows out of the filter button itself, the button swelling into the menu
 * with a little spring, and shrinks back into it. Its words are big and plain, the chosen one
 * ticked on the left; a tap outside it or Back puts it away.
 */
@Composable
internal fun FilterMenu(
  open: Boolean,
  anchor: androidx.compose.ui.geometry.Rect?,
  onDismiss: () -> Unit,
  content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
  val density = androidx.compose.ui.platform.LocalDensity.current
  val shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp)
  // Where this layer starts in the root, so the anchor (root pixels) lands in its own space.
  var origin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
  var width by remember { mutableStateOf(0) }
  Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot(); width = it.size.width }) {
    if (open) Box(
      Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } },
    )
    // Its right edge on the button's right edge, its top on the button's top: the menu covers
    // the button it came from, as on the iPhone.
    val right = anchor?.let { with(density) { (width - (it.right - origin.x)).coerceAtLeast(0f).toDp() } } ?: Space.page
    val top = anchor?.let { with(density) { (it.top - origin.y).toDp() } } ?: 56.dp
    // 0 is the button, 1 the open menu; the spring takes it a touch past 1 and back.
    val grow = remember { androidx.compose.animation.core.Animatable(0f) }
    var shown by remember { mutableStateOf(false) }
    val reduced = io.github.yashwanthkamireddi.skykeep.ui.theme.reducedMotion()
    LaunchedEffect(open) {
      if (open) {
        shown = true
        if (reduced) grow.snapTo(1f) else grow.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.74f, stiffness = 520f))
      } else {
        if (reduced) grow.snapTo(0f) else grow.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 900f))
        shown = false
      }
    }
    var menu by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val button = anchor?.size ?: with(density) { androidx.compose.ui.geometry.Size(40.dp.toPx(), 40.dp.toPx()) }
    if (shown) Column(
      Modifier.align(Alignment.TopEnd).padding(top = top, end = right)
        .width(260.dp)
        .onSizeChanged { menu = it }
        .graphicsLayer {
          // From the button's own size, about the button's centre, out to the full menu.
          val g = grow.value
          val mw = menu.width.coerceAtLeast(1).toFloat()
          val mh = menu.height.coerceAtLeast(1).toFloat()
          scaleX = androidx.compose.ui.util.lerp(button.width / mw, 1f, g)
          scaleY = androidx.compose.ui.util.lerp(button.height / mh, 1f, g)
          transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f - button.width / 2f / mw, button.height / 2f / mh)
          alpha = (g * 4f).coerceIn(0f, 1f)
        }
        // The tab bar's glass, misted a little whiter, and with no shadow, which showed through
        // the glass as a dark band down its side.
        .glass(shape, io.github.yashwanthkamireddi.skykeep.ui.theme.LocalExtras.current, mist = 0.10f, lifted = false)
        .clip(shape)
        .heightIn(max = 560.dp)
        .verticalScroll(rememberScrollState())
        .padding(vertical = 4.dp),
    ) {
      // The words come in once the glass has mostly grown, so they never squash with it.
      Column(Modifier.graphicsLayer { alpha = ((grow.value - 0.45f) / 0.55f).coerceIn(0f, 1f) }, content = content)
    }
  }
}

/** One line of the filter menu: the tick (or its empty place), the words, an optional mark. */
@Composable
internal fun FilterMenuRow(text: String, checked: Boolean, trailing: Int? = null, onClick: () -> Unit) {
  // The tab bar's ink, on the tab bar's glass.
  val ink = MaterialTheme.colorScheme.onSurface
  Row(
    Modifier.fillMaxWidth()
      .selectable(selected = checked, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
      .padding(start = 16.dp, end = 20.dp, top = 6.5.dp, bottom = 6.5.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.width(26.dp), contentAlignment = Alignment.CenterStart) {
      if (checked) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = ink, modifier = Modifier.size(16.dp))
    }
    Text(
      text, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
      style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
      modifier = Modifier.weight(1f),
    )
    if (trailing != null) Icon(painterResource(trailing), contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
  }
}

/** A small grey heading over a group of the filter menu's lines, as iOS menus name a section. */
@Composable
internal fun FilterMenuLabel(text: String) {
  Text(
    text, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f), maxLines = 1, overflow = TextOverflow.Ellipsis,
    style = MaterialTheme.typography.labelMedium,
    modifier = Modifier.padding(start = 42.dp, end = 20.dp, top = 6.dp, bottom = 2.dp),
  )
}

/** The filter menu's break between groups: a faint inset line, as iOS menus have. */
@Composable
internal fun FilterMenuDivider() {
  Box(
    Modifier.padding(horizontal = 20.dp, vertical = 3.dp).fillMaxWidth().height(1.dp)
      .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)),
  )
}
