package com.tuneflow.core.network.radio

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.tuneflow.core.network.NetworkFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/** What a station has on the air: a song, with its artist, or only the name of a show. */
data class NowOnAir(
    val song: String? = null,
    val artist: String? = null,
    val show: String? = null,
    /** The page of the show on the site of the station, to listen to it again. */
    val replayUrl: String? = null,
    /** Pictures of what is on the air, the song first, then the show. */
    val images: List<String> = emptyList(),
)

/** What the stream itself announces, usually "Artist - Title". */
fun nowOnAirFromStreamTitle(text: String): NowOnAir? {
    val title = text.trim().takeIf { announced -> announced.any(Char::isLetterOrDigit) } ?: return null
    val artist = title.substringBefore(" - ", "").trim()
    val song = title.substringAfter(" - ", "").trim()
    return if (artist.isEmpty() || song.isEmpty()) NowOnAir(show = title) else NowOnAir(song = song, artist = artist)
}

private val RADIO_FRANCE_HOST = Regex("""(?:radiofrance|fipradio|franceinter|franceinfo|francemusique|franceculture|mouv)\.fr""")

// The station comes alone ("franceinter.m3u8", "franceinter/") or with a quality ("franceinter-midfi"):
// a web radio such as "fip_rock-midfi" is not the main programme.
private val RADIO_FRANCE_STREAM =
    Regex("""(?<!\w)(franceinter|franceinfo|francemusique|franceculture|mouv|fip)(?:[-_](?:midfi|lofi|hifi)|(?=[./?]|$))""")
private val RADIO_FRANCE_NUMBERS =
    mapOf("franceinter" to 1, "franceinfo" to 2, "francemusique" to 4, "franceculture" to 5, "mouv" to 6, "fip" to 7)

/** The number Radio France gives to the station of a stream, for its main stations. */
fun radioFranceNumber(streamUrl: String): Int? =
    RADIO_FRANCE_STREAM
        .takeIf { RADIO_FRANCE_HOST.containsMatchIn(streamUrl) }
        ?.find(streamUrl)
        ?.let { RADIO_FRANCE_NUMBERS[it.groupValues[1]] }

/** The programme Radio France publishes for its stations. */
class RadioFranceProgramme internal constructor(
    private val client: OkHttpClient,
) {
    constructor() : this(NetworkFactory.sharedHttpClient())

    /** What the station has on the air now; null when it cannot be told. */
    suspend fun onAir(number: Int): NowOnAir? =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder().url("https://api.radiofrance.fr/livemeta/pull/$number").build()
                client.newCall(request).execute().use { response ->
                    val body = response.body()?.string()
                    if (response.isSuccessful && body != null) {
                        parseLiveMeta(body, System.currentTimeMillis() / 1_000)
                    } else {
                        null
                    }
                }
            } catch (_: IOException) {
                null
            }
        }
}

/** Reads the steps going on at [nowSeconds]: from the show down to the song it is playing. */
internal fun parseLiveMeta(
    json: String,
    nowSeconds: Long,
): NowOnAir? {
    val current =
        try {
            val steps = (JsonParser.parseString(json) as? JsonObject)?.get("steps") as? JsonObject
            steps?.entrySet().orEmpty()
                .mapNotNull { it.value as? JsonObject }
                .filter { (it.number("start") ?: Long.MAX_VALUE) <= nowSeconds && nowSeconds < (it.number("end") ?: 0L) }
                .sortedBy { it.number("depth") ?: 0L }
        } catch (_: JsonParseException) {
            emptyList()
        }
    if (current.isEmpty()) return null
    val song = current.lastOrNull { it.isSong() }
    val shows = current.filterNot { it.isSong() }
    // The deepest step that names its show ("Les informés de franceinfo" under "Le 19h30/20h30"),
    // and the deepest one that has a page: the one of the episode when there is one.
    val named = shows.lastOrNull { it.text("titleConcept") != null }
    val page = shows.lastOrNull { it.replayUrl() != null }?.replayUrl()
    val images = current.asReversed().mapNotNull { it.picture() }.distinct()
    return if (song != null) {
        NowOnAir(
            song = song.text("title"),
            artist = song.text("authors"),
            show = named?.text("titleConcept"),
            replayUrl = page,
            images = images,
        )
    } else {
        val deepest = named ?: shows.last()
        val show = listOfNotNull(deepest.text("titleConcept"), deepest.text("title")).distinct().joinToString(" · ")
        NowOnAir(show = show, replayUrl = page, images = images).takeIf { show.isNotEmpty() }
    }
}

private fun JsonObject.isSong(): Boolean = text("embedType") == "song"

/** The picture of the step: Radio France gives its identifier, which its image service turns into a picture. */
private fun JsonObject.picture(): String? {
    val visual = text("visual")?.trim().orEmpty()
    return when {
        visual.startsWith("https://") -> visual
        PICTURE_ID.matches(visual) -> "https://www.radiofrance.fr/pikapi/images/$visual/800x800"
        else -> null
    }
}

private val PICTURE_ID = Regex("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")

/** The page of the step on the site of Radio France, when it has one. */
private fun JsonObject.replayUrl(): String? =
    // A song's path is the page of a music shop, not a show.
    text("path")?.takeIf { !isSong() && "://" !in it }?.trim('/')?.let { "https://www.radiofrance.fr/$it" }

private fun JsonElement.primitiveText(): String? = takeIf { it.isJsonPrimitive }?.asString?.trim()?.takeIf(String::isNotEmpty)

/** A text, or the texts of a list put together. */
private fun JsonObject.text(name: String): String? {
    val value = get(name) ?: return null
    return if (value.isJsonArray) {
        value.asJsonArray.mapNotNull { it.primitiveText() }.joinToString(", ").takeIf(String::isNotEmpty)
    } else {
        value.primitiveText()
    }
}

private fun JsonObject.number(name: String): Long? = text(name)?.toLongOrNull()
