package com.tuneflow.core.network.radio

import com.google.gson.Gson
import com.google.gson.JsonParseException

/**
 * Reads a list of stations: the JSON form below, or an M3U or PLS playlist.
 *
 * `{"stations":[{"name":"…","description":"…","country":"FR","logo":"https://…","preferred":1,
 * "streams":[{"label":"128k","url":"https://…"}]}]}`
 */
object RadioListParser {
    fun parse(text: String): List<RadioStation> {
        val content = text.removePrefix("\uFEFF").trim()
        return when {
            content.startsWith("{") -> parseJson(content)
            content.startsWith("[playlist]", ignoreCase = true) -> parsePls(content)
            // A segmented (HLS) stream is written like a playlist, but is a single station.
            "#EXT-X-" in content -> emptyList()
            else -> parseM3u(content)
        }
    }

    private fun parseJson(content: String): List<RadioStation> {
        val file =
            try {
                Gson().fromJson(content, ListFile::class.java)
            } catch (_: JsonParseException) {
                null
            }
        return file?.stations.orEmpty().filterNotNull().mapNotNull(ListStation::toStation)
    }

    private fun parseM3u(content: String): List<RadioStation> {
        val stations = mutableListOf<RadioStation>()
        var name: String? = null
        var logo: String? = null
        content.lineSequence().map(String::trim).forEach { line ->
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    name = line.substringAfterLast(',').trim().ifBlank { null }
                    logo = LOGO_ATTRIBUTE.find(line)?.groupValues?.get(1)?.takeIf(::isWebAddress)
                }
                isWebAddress(line) -> {
                    stations += singleStation(line, name, logo)
                    name = null
                    logo = null
                }
            }
        }
        return stations
    }

    private fun parsePls(content: String): List<RadioStation> {
        val values =
            content.lineSequence()
                .filter { '=' in it }
                .associate { it.substringBefore('=').trim().lowercase() to it.substringAfter('=').trim() }
        return values.entries
            .filter { it.key.startsWith("file") && isWebAddress(it.value) }
            .map { (key, url) -> singleStation(url, values["title${key.removePrefix("file")}"], logo = null) }
    }

    private fun singleStation(
        url: String,
        name: String?,
        logo: String?,
    ) = RadioStation(
        id = radioStationId(url),
        name = name?.takeIf(String::isNotBlank) ?: nameFromAddress(url),
        streams = listOf(radioStream(url)),
        logoUrl = logo,
    )

    private val LOGO_ATTRIBUTE = Regex("""tvg-logo="([^"]*)"""")

    private data class ListFile(val stations: List<ListStation?>? = null)

    private data class ListStation(
        val name: String? = null,
        val description: String? = null,
        val country: String? = null,
        val logo: String? = null,
        val preferred: Int? = null,
        val streams: List<ListStream?>? = null,
    ) {
        @Suppress("CyclomaticComplexMethod")
        fun toStation(): RadioStation? {
            val addresses =
                streams.orEmpty().filterNotNull().mapNotNull { stream ->
                    val url = stream.url?.trim()?.takeIf(::isWebAddress) ?: return@mapNotNull null
                    radioStream(url, stream.label.orEmpty())
                }
            if (addresses.isEmpty()) return null
            return RadioStation(
                id = radioStationId(addresses.first().url),
                name = name?.trim()?.takeIf(String::isNotEmpty) ?: nameFromAddress(addresses.first().url),
                streams = addresses,
                description = description.orEmpty(),
                countryCode = country.orEmpty().uppercase(),
                logoUrl = logo?.takeIf(::isWebAddress),
                preferredStream = (preferred ?: 0).coerceIn(0, addresses.lastIndex),
            )
        }
    }

    private data class ListStream(
        val label: String? = null,
        val url: String? = null,
    )
}

internal fun isWebAddress(value: String): Boolean =
    value.startsWith("http://", ignoreCase = true) || value.startsWith("https://", ignoreCase = true)

/** A readable name for a station given only by its address: the name of the server. */
internal fun nameFromAddress(url: String): String = url.substringAfter("://").substringBefore('/').substringBefore(':').ifBlank { url }
