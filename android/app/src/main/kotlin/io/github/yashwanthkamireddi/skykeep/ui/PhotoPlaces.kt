package io.github.yashwanthkamireddi.skykeep.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import io.github.yashwanthkamireddi.skykeep.R
import uniffi.quince_mobile.PAlbum
import uniffi.quince_mobile.PSharedAlbum
import uniffi.quince_mobile.PView

// The places Photos has, the Library's filter views, and the ways its grid is drawn.
/**
 * The places Photos has besides the library, as the desktop's sidebar lists them. A view is named
 * by Apple's word in the person's language ([res]); an album by its own [name], or [res] when it
 * has none.
 */
internal data class PhotoPlace(val key: String, @StringRes val res: Int, val icon: Int, val view: PView, val name: String? = null)

@Composable
internal fun PhotoPlace.title(): String = name ?: stringResource(res)

internal val PLACES = listOf(
  PhotoPlace("library", R.string.photos_library, R.drawable.ic_photos, PView.Library),
  PhotoPlace("favorites", R.string.photos_favorites, R.drawable.ic_heart, PView.Favorites),
  PhotoPlace("recents", R.string.photos_recents, R.drawable.ic_clock, PView.Recents),
  PhotoPlace("videos", R.string.photos_videos, R.drawable.ic_video, PView.Videos),
  PhotoPlace("screenshots", R.string.photos_screenshots, R.drawable.ic_screenshot, PView.Screenshots),
  PhotoPlace("panoramas", R.string.photos_panoramas, R.drawable.ic_panorama, PView.Panoramas),
  PhotoPlace("portrait", R.string.photos_portrait, R.drawable.ic_portrait, PView.Portrait),
  PhotoPlace("hidden", R.string.photos_hidden, R.drawable.ic_eye_off, PView.Hidden),
  PhotoPlace("deleted", R.string.recently_deleted, R.drawable.ic_trash, PView.RecentlyDeleted),
)

internal fun placeOf(key: String, albums: List<PAlbum>, shared: List<PSharedAlbum>): PhotoPlace =
  PLACES.firstOrNull { it.key == key }
    ?: if (key.startsWith(QUERY)) PhotoPlace(key, R.string.action_search, R.drawable.ic_search, PView.Query(key.removePrefix(QUERY)))
    else if (key.startsWith(SHARED)) key.removePrefix(SHARED).let { zone ->
      PhotoPlace(key, R.string.photos_shared_album, R.drawable.ic_albums, PView.Shared(zone), shared.firstOrNull { it.zone == zone }?.title)
    } else key.removePrefix("album:").let { id -> PhotoPlace(key, R.string.photos_album, R.drawable.ic_albums, PView.Album(id), albums.firstOrNull { it.id == id }?.name) }

internal const val SHARED = "shared:"

/** A search's key: the typed words after it. Search shows what the engine's photo index finds. */
internal const val QUERY = "q:"

/**
 * A page's own filter (an album, Favorites…), as the iPhone's album filter: what of its photos
 * are shown, read from the index's marks (kind in the low two bits, 4 for a favorite).
 */
internal enum class PageFilter(@StringRes val label: Int, val keep: (Int) -> Boolean) {
  All(R.string.photos_all_items, { true }),
  Favorites(R.string.photos_favorites, { it and 4 != 0 }),
  Photos(R.string.photos_photos, { it and 3 != 1 }),
  Videos(R.string.photos_videos, { it and 3 == 1 }),
}

/** The Library filter's real views: every one is a view the engine can actually show. */
internal val FILTER_VIEWS = listOf(
  "library" to R.string.photos_library,
  "favorites" to R.string.photos_favorites,
  "videos" to R.string.photos_videos,
  "screenshots" to R.string.photos_screenshots,
  "panoramas" to R.string.photos_panoramas,
  "portrait" to R.string.photos_portrait,
  "hidden" to R.string.photos_hidden,
  "deleted" to R.string.recently_deleted,
)

/**
 * How the Library draws its photos, chosen in the filter menu's View Options: every one cropped
 * square (the default); the iPhone's Aspect Ratio Grid, as many a row as ever, each whole inside
 * its square; or Fill, rows that keep each photo's shape and run edge to edge.
 */
internal enum class GridStyle(val key: String, @StringRes val label: Int) {
  Square("square", R.string.photos_grid_square),
  Fit("aspect", R.string.photos_aspect_grid),
  Fill("fill", R.string.photos_grid_fill),
}
