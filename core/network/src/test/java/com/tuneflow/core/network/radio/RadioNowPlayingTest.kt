package com.tuneflow.core.network.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RadioNowPlayingTest {
    private val programme =
        """
        {"steps":{
          "a":{"start":100,"end":200,"depth":1,"title":"The show","titleConcept":"Concept","path":"franceinter/podcasts/the-show"},
          "b":{"start":120,"end":150,"depth":2,"embedType":"song","title":"Song","authors":"Artist"}
        }}
        """

    @Test
    fun theSongGoingOnComesWithItsShow() {
        val replay = "https://www.radiofrance.fr/franceinter/podcasts/the-show"
        assertEquals(NowOnAir("Song", "Artist", "Concept", replay), parseLiveMeta(programme, 130))
        assertEquals(NowOnAir(show = "Concept · The show", replayUrl = replay), parseLiveMeta(programme, 160))
        assertNull(parseLiveMeta(programme, 300))
        assertNull(parseLiveMeta("not a programme", 130))
    }

    @Test
    fun picturesComeFromTheSongThenTheShowAndOnlyWhenTheyAreAddresses() {
        val pictures =
            """
            {"steps":{
              "a":{"start":100,"end":200,"depth":1,"title":"The show","visual":"a248cb1c-c305-4f4f-8b15-0b09f7075f69"},
              "b":{"start":120,"end":150,"depth":2,"embedType":"song","title":"Song","authors":"Artist","visual":"https://example.org/song.jpg"},
              "c":{"start":120,"end":150,"depth":3,"visual":"a-code-not-an-address"}
            }}
            """
        val show = "https://www.radiofrance.fr/pikapi/images/a248cb1c-c305-4f4f-8b15-0b09f7075f69/800x800"
        assertEquals(listOf("https://example.org/song.jpg", show), parseLiveMeta(pictures, 130)?.images)
        assertEquals(listOf(show), parseLiveMeta(pictures, 170)?.images)
    }

    @Test
    fun theEpisodePageAndTheNamedShowWinOverTheWrappingBlock() {
        val info =
            """
            {"steps":{
              "a":{"start":100,"end":200,"depth":1,"title":"Le 19h30","titleConcept":"Le 19h30/20h30","path":"franceinfo/podcasts/le-20-21"},
              "b":{"start":100,"end":200,"depth":2,"title":"Israel","titleConcept":"Les informés","path":"franceinfo/podcasts/les-informes/episode-1"}
            }}
            """
        val onAir = parseLiveMeta(info, 150)
        assertEquals("https://www.radiofrance.fr/franceinfo/podcasts/les-informes/episode-1", onAir?.replayUrl)
        assertEquals("Les informés · Israel", onAir?.show)
        val concert =
            """
            {"steps":{
              "a":{"start":100,"end":200,"depth":1,"title":"Vondracek joue Dvorak","titleConcept":"Le Concert du soir","path":"francemusique/podcasts/concert"},
              "b":{"start":100,"end":200,"depth":2,"title":"Paris,Maison de la Radio/Janacek,Dvorak"}
            }}
            """
        assertEquals("Le Concert du soir · Vondracek joue Dvorak", parseLiveMeta(concert, 150)?.show)
    }

    @Test
    fun aSongAloneHasNoShowAndItsShopPageIsNotAReplay() {
        val fip =
            """
            {"steps":{"s":{"start":100,"end":200,"depth":3,"embedType":"song","title":"Dwa zerduszka","authors":"Joanna Kulig",
              "path":"https://music.apple.com/fr/album/x","visual":"https://www.radiofrance.fr/s3/x/400x400.jpg"}}}
            """
        assertEquals(
            NowOnAir("Dwa zerduszka", "Joanna Kulig", null, null, listOf("https://www.radiofrance.fr/s3/x/400x400.jpg")),
            parseLiveMeta(fip, 150),
        )
        val mouv =
            """
            {"steps":{
              "p":{"start":100,"end":200,"depth":1,"title":"La Playlist"},
              "s":{"start":120,"end":150,"depth":3,"embedType":"song","title":"Carre","authors":"Norsacce","path":"https://music.apple.com/y"}
            }}
            """
        assertEquals(NowOnAir("Carre", "Norsacce"), parseLiveMeta(mouv, 130))
        assertEquals(NowOnAir(show = "La Playlist"), parseLiveMeta(mouv, 160))
    }

    @Test
    fun onlyTheMainStationsOfRadioFranceAreKnown() {
        assertEquals(7, radioFranceNumber("https://icecast.radiofrance.fr/fip-midfi.mp3?id=radiofrance"))
        assertEquals(1, radioFranceNumber("https://direct.radiofrance.fr/live/franceinter-lofi.mp3"))
        assertEquals(1, radioFranceNumber("http://direct.franceinter.fr/live/franceinter-midfi.mp3"))
        assertEquals(1, radioFranceNumber("https://stream.radiofrance.fr/franceinter/franceinter.m3u8?id=radiofrance"))
        assertEquals(7, radioFranceNumber("https://icecast.radiofrance.fr/fip-midfi.mp3"))
        assertNull(radioFranceNumber("https://icecast.radiofrance.fr/fip_rock-midfi.mp3"))
        assertNull(radioFranceNumber("https://example.com/franceinter-midfi.mp3"))
        assertNull(radioFranceNumber("https://icecast.radiofrance.fr/fipjazz-midfi.mp3"))
        assertNull(radioFranceNumber("https://icecast.rtl.fr/rtl-1-44-128"))
    }

    @Test
    fun aStreamTitleIsReadAsArtistAndSong() {
        assertEquals(NowOnAir(song = "Song", artist = "Artist"), nowOnAirFromStreamTitle("Artist - Song"))
        assertEquals(NowOnAir(show = "Morning news"), nowOnAirFromStreamTitle(" Morning news "))
        assertNull(nowOnAirFromStreamTitle(" - "))
    }
}
