package com.tuneflow.feature.browse

import com.tuneflow.core.network.ArtistSummary

/** The orders in which the artists can be listed. */
enum class ArtistSort(val label: String) {
    NameAscending("Name A–Z"),
    NameDescending("Name Z–A"),
    AlbumsDescending("Most albums"),
    AlbumsAscending("Fewest albums"),
}

/** The artists in the order chosen; those with as many albums are put by name. */
fun sortArtists(
    artists: List<ArtistSummary>,
    sort: ArtistSort,
): List<ArtistSummary> {
    val byName = compareBy<ArtistSummary, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
    return when (sort) {
        ArtistSort.NameAscending -> artists.sortedWith(byName)
        ArtistSort.NameDescending -> artists.sortedWith(byName.reversed())
        ArtistSort.AlbumsDescending -> artists.sortedWith(compareByDescending<ArtistSummary> { it.albumCount }.then(byName))
        ArtistSort.AlbumsAscending -> artists.sortedWith(compareBy<ArtistSummary> { it.albumCount }.then(byName))
    }
}
