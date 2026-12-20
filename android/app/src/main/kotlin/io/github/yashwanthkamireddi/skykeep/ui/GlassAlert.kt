package io.github.yashwanthkamireddi.skykeep.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// An alert as iPadOS draws it: glass, left-aligned words, capsule buttons.
/** One button of a [GlassAlert]: its words, whether it is the one to take (bold), and what it does. */
internal class GlassButton(val label: String, val bold: Boolean = false, val onClick: () -> Unit)

/**
 * An alert as iPadOS 26 draws one: a pane of dark (or light) glass with large rounded corners over
 * the screen dimmed behind it, the title and message read from the left, and the buttons below as
 * capsules: the one to take filled in the accent, the others a faint fill. Two sit side by side,
 * more are stacked with the one to take first.
 */
@Composable
internal fun GlassAlert(title: String, message: String, buttons: List<GlassButton>, onDismiss: () -> Unit) {
  androidx.compose.ui.window.Dialog(
    onDismissRequest = onDismiss,
    properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
  ) {
    val view = androidx.compose.ui.platform.LocalView.current
    // The screen behind is dimmed, not blurred, as iPadOS has it.
    androidx.compose.runtime.SideEffect {
      (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window?.setDimAmount(0.45f)
    }
    val extras = io.github.yashwanthkamireddi.skykeep.ui.theme.LocalExtras.current
    val colours = MaterialTheme.colorScheme
    val ink = colours.onSurface
    val shape = RoundedCornerShape(34.dp)
    Column(
      Modifier.padding(horizontal = 32.dp).widthIn(max = 360.dp).fillMaxWidth()
        // The pane's glass: the frost, nearly whole so the words read over any photo, and the lit rim.
        .shadow(24.dp, shape, ambientColor = extras.shadow, spotColor = extras.shadow)
        .background(extras.frost.copy(alpha = 0.94f), shape)
        .background(Color.White.copy(alpha = 0.04f), shape)
        .border(1.dp, extras.rim, shape)
        .clip(shape)
        .padding(14.dp),
    ) {
      Column(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 18.dp)) {
        Text(
          title, color = ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
          modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(6.dp))
        Text(message, color = ink.copy(alpha = 0.82f), style = MaterialTheme.typography.bodyLarge)
      }
      // The one to take first in a stack; on the right when two sit side by side, as iPadOS puts it.
      val first = buttons.filter { it.bold } + buttons.filterNot { it.bold }
      @Composable
      fun Capsule(b: GlassButton, modifier: Modifier) {
        Box(
          modifier.heightIn(min = 50.dp).clip(CircleShape)
            .background(if (b.bold) colours.primary else ink.copy(alpha = 0.10f))
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = b.onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            b.label, color = if (b.bold) Color.White else ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
          )
        }
      }
      if (buttons.size == 2) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          for (b in first.reversed()) Capsule(b, Modifier.weight(1f))
        }
      } else {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          for (b in first) Capsule(b, Modifier.fillMaxWidth())
        }
      }
    }
  }
}
