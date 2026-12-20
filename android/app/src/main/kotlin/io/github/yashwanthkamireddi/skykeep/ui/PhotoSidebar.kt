package io.github.yashwanthkamireddi.skykeep.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.yashwanthkamireddi.skykeep.R
import io.github.yashwanthkamireddi.skykeep.ui.theme.Palette
import io.github.yashwanthkamireddi.skykeep.ui.theme.mark
import uniffi.quince_mobile.PAlbum
import uniffi.quince_mobile.PSharedAlbum

/** The width from which the Photos app has a sidebar in place of its bottom bar, as iPadOS does. */
internal const val SIDEBAR_FROM_DP = 840

/** The sidebar's width. */
private val SIDEBAR_WIDTH = 300.dp

/**
 * The Photos app's sidebar on a wide screen (iPad style): Search, Library and Collections, then
 * Types and Albums that fold away. What is picked shows at its right. [selected] is "library",
 * "collections", or the key of the place open.
 */
@Composable
internal fun PhotoSidebar(
  selected: String,
  albums: List<PAlbum>,
  shared: List<PSharedAlbum>,
  zoom: Zoom,
  onZoom: (Zoom) -> Unit,
  onSearch: () -> Unit,
  onLibrary: () -> Unit,
  onCollections: () -> Unit,
  onPlace: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val tint = mark(Palette.App.Photos)
  var typesOpen by rememberSaveable { mutableStateOf(true) }
  var albumsOpen by rememberSaveable { mutableStateOf(true) }
  Column(modifier.width(SIDEBAR_WIDTH).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainerLow).statusBarsPadding().navigationBarsPadding()) {
    Row(
      Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable(onClick = onSearch).padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(painterResource(R.drawable.ic_search), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
      Spacer(Modifier.width(10.dp))
      Text(stringResource(R.string.action_search), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
    LazyColumn(Modifier.weight(1f)) {
      item { SidebarRow(R.drawable.ic_photos, stringResource(R.string.photos_library), selected == "library", tint, onLibrary) }
      item { SidebarRow(R.drawable.ic_albums, stringResource(R.string.photos_collections), selected == "collections", tint, onCollections) }
      item { SidebarSection(stringResource(R.string.photos_types), typesOpen) { typesOpen = !typesOpen } }
      if (typesOpen) items(PLACES.drop(1).size) { i ->
        val p = PLACES.drop(1)[i]
        SidebarRow(p.icon, p.title(), selected == p.key, tint) { onPlace(p.key) }
      }
      if (albums.isNotEmpty() || shared.isNotEmpty()) item { SidebarSection(stringResource(R.string.photos_albums), albumsOpen) { albumsOpen = !albumsOpen } }
      if (albumsOpen) {
        items(albums.size) { i ->
          val a = albums[i]
          SidebarRow(R.drawable.ic_albums, a.name, selected == "album:${a.id}", tint) { onPlace("album:${a.id}") }
        }
        items(shared.size) { i ->
          val s = shared[i]
          SidebarRow(R.drawable.ic_albums, s.title ?: stringResource(R.string.photos_shared_album), selected == "$SHARED${s.zone}", tint) { onPlace("$SHARED${s.zone}") }
        }
      }
    }
    // How the Library groups its photos, where the phone's bottom bar has it.
    if (selected == "library") Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      Zoom.entries.forEach { z ->
        val on = z == zoom
        Box(
          Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (on) tint.copy(alpha = 0.16f) else Color.Transparent)
            .selectable(selected = on, role = Role.Tab, onClick = { onZoom(z) }).padding(vertical = 8.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            stringResource(z.label), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (on) tint else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
          )
        }
      }
    }
  }
}

@Composable
private fun SidebarRow(icon: Int, label: String, on: Boolean, tint: Color, onClick: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 1.dp).clip(RoundedCornerShape(12.dp))
      .background(if (on) tint.copy(alpha = 0.14f) else Color.Transparent)
      .selectable(selected = on, role = Role.Tab, onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(painterResource(icon), contentDescription = null, tint = if (on) tint else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
    Spacer(Modifier.width(12.dp))
    Text(
      label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge,
      color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
      fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
    )
  }
}

/** A heading that folds its rows away, a chevron turned down while they show. */
@Composable
private fun SidebarSection(title: String, open: Boolean, onToggle: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().padding(top = 12.dp).clickable(onClick = onToggle).padding(horizontal = 24.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
    Icon(
      painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(18.dp).rotate(if (open) 90f else 0f),
    )
  }
}
