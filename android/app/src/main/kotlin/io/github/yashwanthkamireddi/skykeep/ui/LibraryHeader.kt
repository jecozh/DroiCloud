package io.github.yashwanthkamireddi.skykeep.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.github.yashwanthkamireddi.skykeep.R
import io.github.yashwanthkamireddi.skykeep.sync.SendToIphone
import io.github.yashwanthkamireddi.skykeep.ui.theme.Palette
import io.github.yashwanthkamireddi.skykeep.ui.theme.mark

// The Library's header over the photos: title, round glass buttons, the Select capsule, and the upload banner.
/** Height of the iCloud Photos Library's fixed top bar, below the status bar. */
internal val LIBRARY_BAR = 92.dp

/** Height of the Search field's row, below the status bar. */
internal val SEARCH_BAR = 68.dp

/**
 * The iCloud Photos app's Library bar: the oversized title and its date line on the left, with
 * the frosted filter and Select controls on the right, all on one row over the photos. In
 * selection the right-hand controls become filter and close, as in the Photos app.
 */
@Composable
internal fun LibraryTopBar(
  title: String,
  years: String?,
  selecting: Boolean,
  note: PhotoSyncNote?,
  onNote: () -> Unit,
  fade: Float,
  onFilter: () -> Unit,
  onMore: () -> Unit,
  onSelect: () -> Unit,
  onCancel: () -> Unit,
  onFilterPlaced: (androidx.compose.ui.geometry.Rect) -> Unit,
  filterOpen: Boolean,
  onUpload: () -> Unit,
) {
  // Xiaomi's Library floats the title over a soft gradient that starts at the very top of the
  // screen (status bar included, so there is no seam) and melts away below the title. It only
  // shows once photos slide under it (`fade`, 0 at rest to 1 scrolled); at rest the page is bare.
  val ink = androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.onSurface, Color.White, fade)
  val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  // Like Xiaomi's, the scrim reaches well past the text and eases out over many stops, so its
  // lower edge is never seen. The text also carries a faint shadow for bright photos.
  val shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.45f * fade), blurRadius = 8f)
  Box(Modifier.fillMaxWidth().height(top + LIBRARY_BAR + 72.dp)) {
    Canvas(Modifier.fillMaxSize()) {
      drawRect(
        Brush.verticalGradient(
          0f to Color.Black.copy(alpha = 0.70f * fade),
          0.30f to Color.Black.copy(alpha = 0.60f * fade),
          0.55f to Color.Black.copy(alpha = 0.42f * fade),
          0.72f to Color.Black.copy(alpha = 0.24f * fade),
          0.86f to Color.Black.copy(alpha = 0.09f * fade),
          1f to Color.Transparent,
        ),
      )
    }
    Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)) {
      Row(
        Modifier.fillMaxWidth().padding(start = Space.page + 4.dp, end = Space.page),
        verticalAlignment = Alignment.Top,
      ) {
        // The iPhone's Photos header: a big bold "Library", the dates on screen in small grey
        // beneath it, and on the right a round filter button and a Select capsule.
        Column(Modifier.weight(1f).padding(top = 8.dp, end = 12.dp)) {
          Text(
            stringResource(R.string.photos_library),
            style = MaterialTheme.typography.headlineLarge.copy(shadow = shadow),
            fontWeight = FontWeight.Bold,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
          )
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(top = 8.dp),
        ) {
          // Upload stands on its own, left of the filter, rather than inside its menu.
          // The open filter menu covers it; through that glass it would show as a stray mark.
          Box(Modifier.graphicsLayer { alpha = if (filterOpen) 0f else 1f }) {
            LibraryGlassCircle(R.drawable.ic_add, stringResource(R.string.photos_upload), onUpload, tint = Color.White)
          }
          // Its place is reported so the filter menu can open from it, as iOS menus grow out of
          // the button that opens them.
          // While its menu is open the button has become the menu, so it is not drawn beneath it.
          Box(Modifier.onGloballyPositioned { onFilterPlaced(it.boundsInRoot()) }.graphicsLayer { alpha = if (filterOpen) 0f else 1f }) {
            LibraryGlassCircle(R.drawable.ic_filter, stringResource(R.string.photos_filter), onFilter, tint = Color.White)
          }
          LibraryGlassPill(stringResource(if (selecting) R.string.action_cancel else R.string.photos_select), if (selecting) onCancel else onSelect)
        }
      }
      // The second line, under the title and the controls so it has the whole width: the count
      // (or the dates on screen), then, when there is something about syncing, a bullet and it,
      // with a chevron that says there is more (touched, it opens the alert), as the iPhone's does.
      val line = listOfNotNull(title.takeIf { it.isNotBlank() }, years).joinToString(" · ")
      Box(Modifier.fillMaxWidth().padding(start = Space.page + 4.dp, end = Space.page)) {
        if (note != null) {
          val said = listOfNotNull(title.takeIf { it.isNotBlank() }, note.status).joinToString(" • ")
          Row(
            Modifier.clip(MaterialTheme.shapes.small).clickable(onClick = onNote).padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (note.syncing) Icon(painterResource(R.drawable.ic_sync), contentDescription = null, tint = ink.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
            Text(
              said, style = MaterialTheme.typography.bodyMedium.copy(shadow = shadow),
              color = ink.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            )
            Icon(painterResource(R.drawable.ic_chevron_right_bold), contentDescription = null, tint = ink.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
          }
        } else if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodyMedium.copy(shadow = shadow), color = ink.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
  }
}

/**
 * The iCloud Photos top bar's filter control: a frosted glass disc with the filter glyph,
 * the material the Photos app uses for its floating controls. Named for TalkBack.
 */
@Composable
private fun LibraryGlassCircle(icon: Int, label: String, onClick: () -> Unit, tint: androidx.compose.ui.graphics.Color? = null) {
  val extras = io.github.yashwanthkamireddi.skykeep.ui.theme.LocalExtras.current
  Box(
    Modifier.size(40.dp).clip(CircleShape).glass(CircleShape, extras)
      .clickable(onClick = onClick, role = androidx.compose.ui.semantics.Role.Button)
      .semantics { contentDescription = label },
    contentAlignment = Alignment.Center,
  ) {
    Icon(painterResource(icon), contentDescription = null, tint = tint ?: MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
  }
}

/** The Select pill: a frosted capsule with a word, as the Photos app's Select control. */
@Composable
private fun LibraryGlassPill(text: String, onClick: () -> Unit) {
  val extras = io.github.yashwanthkamireddi.skykeep.ui.theme.LocalExtras.current
  val shape = CircleShape
  Box(
    Modifier.clip(shape).glass(shape, extras)
      .clickable(onClick = onClick, role = androidx.compose.ui.semantics.Role.Button)
      .padding(horizontal = 16.dp, vertical = 9.dp)
      .semantics { contentDescription = text },
    contentAlignment = Alignment.Center,
  ) {
    // The iPhone's Select: plain white words on glass, no accent.
    Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
  }
}

/**
 * An upload from the Upload button as it stands: "Uploading 2 of 5" with a bar while it goes;
 * once through with some that couldn't go, which and why, with Try Again for those that may go
 * yet, until the person says OK.
 */
@Composable
internal fun UploadPanel(up: SendToIphone.Upload, onTryAgain: () -> Unit, onDismiss: () -> Unit) {
  val t = up.tally
  Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      if (!up.ended) {
        Text(
          if (t.total <= 1) stringResource(R.string.photos_uploading_one) else stringResource(R.string.photos_uploading_progress, minOf(t.through + 1, t.total), t.total),
          style = MaterialTheme.typography.bodyLarge,
        )
        LinearProgressIndicator(
          progress = { if (t.total == 0) 0f else t.through / t.total.toFloat() }, modifier = Modifier.fillMaxWidth(),
          color = mark(Palette.App.Photos), trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {},
        )
      } else {
        val n = t.failed.size
        val notUploaded = pluralStringResource(R.plurals.photos_not_uploaded, n, n)
        Text(
          if (t.uploaded > 0) stringResource(R.string.photos_upload_result, pluralStringResource(R.plurals.photos_uploaded, t.uploaded, t.uploaded), notUploaded)
          else notUploaded,
          style = MaterialTheme.typography.bodyLarge,
        )
        for (why in t.failed.take(3)) {
          Text(why, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (n > 3) Text(pluralStringResource(R.plurals.photos_and_more, n - 3, n - 3), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.align(Alignment.End)) {
          TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) }
          if (t.again > 0) TextButton(onClick = onTryAgain) { Text(stringResource(R.string.action_try_again)) }
        }
      }
    }
  }
}
