package com.tuneflow.feature.browse

import com.tuneflow.core.network.ArtistSummary
import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistSortTest {
    private val artists =
        listOf(
            ArtistSummary("1", "ABBA", 1),
            ArtistSummary("2", "-M-", 4),
            ArtistSummary("3", "a sei voci", 1),
            ArtistSummary("4", "Zaz", 3),
        )

    private fun names(sort: ArtistSort) = sortArtists(artists, sort).map { it.name }

    @Test
    fun byNameInBothDirections() {
        assertEquals(listOf("-M-", "a sei voci", "ABBA", "Zaz"), names(ArtistSort.NameAscending))
        assertEquals(listOf("Zaz", "ABBA", "a sei voci", "-M-"), names(ArtistSort.NameDescending))
    }

    @Test
    fun byNumberOfAlbumsThenByName() {
        assertEquals(listOf("-M-", "Zaz", "a sei voci", "ABBA"), names(ArtistSort.AlbumsDescending))
        assertEquals(listOf("a sei voci", "ABBA", "Zaz", "-M-"), names(ArtistSort.AlbumsAscending))
    }
}
