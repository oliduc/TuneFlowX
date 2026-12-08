package com.tuneflow.core.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackCacheKeyTest {
    @Test
    fun trackKeyIgnoresTheSignatureOfTheAddress() {
        val first = "https://m.example.com/rest/stream.view?id=42&u=a&t=111&s=xx&v=1.16.1&c=TuneFlow&f=json&format=raw"
        val second = "https://m.example.com/rest/stream.view?id=42&u=a&t=222&s=yy&v=1.16.1&c=TuneFlow&f=json&format=raw"

        assertEquals(cacheKeyFor(first), cacheKeyFor(second))
        assertEquals("track:42:raw:", cacheKeyFor(first))
    }

    @Test
    fun formatIsPartOfTheKey() {
        val mp3 = "https://m.example.com/rest/stream.view?id=42&u=a&t=1&s=x&format=mp3&maxBitRate=0"

        assertEquals("track:42:mp3:0", cacheKeyFor(mp3))
    }

    @Test
    fun radiosAndLocalFilesAreNotKept() {
        assertNull(cacheKeyFor("https://icecast.radiofrance.fr/franceinter-midfi.mp3"))
        assertNull(cacheKeyFor("file:///data/user/0/app/files/downloads/audio/abc.flac"))
    }
}
