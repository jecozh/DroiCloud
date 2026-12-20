package io.github.yashwanthkamireddi.skykeep.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.yashwanthkamireddi.skykeep.R

// The Years / Months / Days / All switch and the Search field.
/**
 * The Library's time switch, as the iOS Photos app has it: Years, Months, Days, All. A small
 * frosted capsule above the bottom bar; the chosen one is lit in the Photos colour.
 */
@Composable
internal fun ZoomBar(selected: Zoom, modifier: Modifier, onSelect: (Zoom) -> Unit) {
  val extras = io.github.yashwanthkamireddi.skykeep.ui.theme.LocalExtras.current
  // The iPhone's switch: no accent, the chosen one bold on a faint lit capsule.
  val colour = MaterialTheme.colorScheme.onSurface
  // One lens slides from step to step, as the tab bar's does.
  SlidingPickRow(
    selected, colour, 100.dp,
    modifier.glass(CircleShape, extras).padding(3.dp)
      .selectableGroup(),
  ) {
    for (z in Zoom.entries) {
      val on = z == selected
      Text(
        stringResource(z.label),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
        color = if (on) colour else colour.copy(alpha = 0.7f),
        maxLines = 1,
        modifier = Modifier.spot(z).clip(CircleShape)
          .selectable(selected = on, role = androidx.compose.ui.semantics.Role.Tab, onClick = { onSelect(z) })
          .padding(horizontal = 14.dp, vertical = 7.dp),
      )
    }
  }
}

/**
 * Search's field, as the Photos app has it: a rounded field with a magnifier and a clear
 * button, and Cancel beside it. It opens with the keyboard up; Search on the keyboard just
 * puts the keyboard away (the results follow the typing).
 */
@Composable
internal fun SearchField(query: String, onQuery: (String) -> Unit, onCancel: () -> Unit) {
  val focus = remember { androidx.compose.ui.focus.FocusRequester() }
  val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
  val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
  LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
  Row(
    // Solid behind the status bar and the field, so results scrolling up never show through.
    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).statusBarsPadding().height(SEARCH_BAR).padding(horizontal = Space.page),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    androidx.compose.material3.TextField(
      value = query, onValueChange = onQuery, singleLine = true,
      placeholder = { Text(stringResource(R.string.photos_search_hint_short)) },
      leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null, modifier = Modifier.size(20.dp)) },
      trailingIcon = if (query.isNotEmpty()) ({
        IconButton(onClick = { onQuery("") }) {
          Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_close), modifier = Modifier.size(18.dp))
        }
      }) else null,
      shape = CircleShape,
      colors = androidx.compose.material3.TextFieldDefaults.colors(
        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent,
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      ),
      keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
      keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { keyboard?.hide(); focusManager.clearFocus() }),
      modifier = Modifier.weight(1f).focusRequester(focus),
    )
    TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
  }
}
