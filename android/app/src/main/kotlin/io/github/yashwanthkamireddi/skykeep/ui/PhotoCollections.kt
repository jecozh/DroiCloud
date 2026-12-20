package io.github.yashwanthkamireddi.skykeep.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.yashwanthkamireddi.skykeep.R
import io.github.yashwanthkamireddi.skykeep.ui.theme.Palette
import io.github.yashwanthkamireddi.skykeep.ui.theme.mark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.quince_mobile.AccountInterface
import uniffi.quince_mobile.PAlbum
import uniffi.quince_mobile.PLibrary
import uniffi.quince_mobile.PLibraryChoice
import uniffi.quince_mobile.PSharedAlbum
import uniffi.quince_mobile.PView

// Collections: the places, the albums and the shared albums, each with its newest photo.
/** The library switcher's choices, in the desktop's words. */
private val LIBRARIES = listOf(PLibrary.BOTH to R.string.photos_both_libraries, PLibrary.PERSONAL to R.string.photos_personal_library, PLibrary.SHARED to R.string.photos_shared_library)

/**
 * Collections: the places the desktop's sidebar lists, then the albums and the shared albums, each
 * with its newest photo. With a Shared Library, which library the views show is chosen here, as
 * the desktop's switcher chooses it.
 */
@Composable
internal fun Collections(
  engine: AccountInterface, albums: List<PAlbum>, shared: List<PSharedAlbum>, library: PLibraryChoice?,
  onBack: () -> Unit, onOpen: (String) -> Unit, onLibrary: (PLibrary) -> Unit, standalone: Boolean = false,
  accountButton: (@Composable () -> Unit)? = null,
) {
  // In the standalone Photos app the two-tab bar is the way back; the system back is handled by
  // PhotosPage, and this page has no separate back arrow.
  BackHandler(enabled = !standalone, onBack = onBack)
  // Covers at least 150dp across: three a row on a phone, more on a wider screen.
  val across = (((androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp - 2 * Space.page.value + 10) / 160f).toInt()).coerceAtLeast(3)
  val pairs = albums.chunked(across)
  val sharedPairs = shared.chunked(across)
  TitledList(
    stringResource(R.string.photos_collections),
    onBack = if (standalone) null else onBack,
    backLabel = stringResource(R.string.photos_library),
    // The account, top right, as the iPhone's Photos has it: where the settings are opened from.
    actions = { accountButton?.invoke() },
    // The photo-only app's pages put their title at the very top, on the controls' row, as its
    // Library does.
    titleInBar = standalone,
  ) {
    if (library?.hasShared == true) item {
      SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = Space.page).padding(bottom = 16.dp)) {
        LIBRARIES.forEachIndexed { i, (which, label) ->
          SegmentedButton(
            selected = library.showing == which, onClick = { onLibrary(which) },
            shape = SegmentedButtonDefaults.itemShape(i, LIBRARIES.size),
          ) { Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
      }
    }
    item { SectionHeader(stringResource(R.string.photos_types)) }
    item {
      GroupCard(PLACES.drop(1), inset = 56, modifier = Modifier.padding(horizontal = Space.page)) { p ->
        ListRow(
          p.title(), chevron = true, onClick = { onOpen(p.key) },
          leading = { Icon(painterResource(p.icon), contentDescription = null, tint = mark(Palette.App.Photos), modifier = Modifier.size(24.dp)) },
          trailing = if (p.key == "hidden") ({ Icon(painterResource(R.drawable.ic_lock), contentDescription = stringResource(R.string.photos_locked), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp)) }) else null,
        )
      }
    }
    if (albums.isNotEmpty()) {
      item { SectionHeader(stringResource(R.string.photos_albums)) }
      items(pairs.size) { r ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = Space.page).padding(bottom = 14.dp)) {
          for (a in pairs[r]) AlbumTile(engine, a, Modifier.weight(1f)) { onOpen("album:${a.id}") }
          repeat(across - pairs[r].size) { Spacer(Modifier.weight(1f)) }
        }
      }
    }
    if (shared.isNotEmpty()) {
      item { SectionHeader(stringResource(R.string.photos_shared_albums)) }
      items(sharedPairs.size) { r ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = Space.page).padding(bottom = 14.dp)) {
          for (a in sharedPairs[r]) SharedAlbumTile(engine, a, Modifier.weight(1f)) { onOpen("$SHARED${a.zone}") }
          repeat(across - sharedPairs[r].size) { Spacer(Modifier.weight(1f)) }
        }
      }
    }
  }
}

/** A shared album: its newest photo, its name and how many it holds, as icloud.com lists them. */
@Composable
private fun SharedAlbumTile(engine: AccountInterface, a: PSharedAlbum, modifier: Modifier, onClick: () -> Unit) {
  val context = LocalContext.current
  val cover by produceState<ImageBitmap?>(null, a.zone, a.cover) { value = a.cover?.let { thumbnail(context, engine, it, 360) } }
  Column(modifier.clickable(onClick = onClick).semantics(mergeDescendants = true) {}) {
    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
      cover?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
    Text(a.title ?: stringResource(R.string.photos_shared_album), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
    Text(
      pluralStringResource(R.plurals.photos_items, a.count.toInt(), a.count.toInt()),
      style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun AlbumTile(engine: AccountInterface, a: PAlbum, modifier: Modifier, onClick: () -> Unit) {
  val context = LocalContext.current
  val cover by produceState<ImageBitmap?>(null, a.id, a.cover) { value = a.cover?.let { thumbnail(context, engine, it, 360) } }

  Column(modifier.clickable(onClick = onClick).semantics(mergeDescendants = true) {}) {
    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
      cover?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
    Text(a.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
    Text("${a.count}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}
