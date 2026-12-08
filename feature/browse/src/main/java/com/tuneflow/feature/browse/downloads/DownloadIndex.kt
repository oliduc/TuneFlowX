package com.tuneflow.feature.browse.downloads

import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.tuneflow.core.network.SessionData
import com.tuneflow.core.network.TrackSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.IOException
import java.security.MessageDigest

enum class DownloadState { Queued, Downloading, Done, Failed }

/** A track kept on the device, or waiting to be, with what is needed to show it without the server. */
data class DownloadEntry(
    val account: String,
    val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: String?,
    val artistId: String?,
    val durationSec: Int,
    val coverArtId: String?,
    val contentType: String?,
    val suffix: String?,
    val isFavorite: Boolean,
    /** The place of the track in the list it was taken from. */
    val order: Int,
    val compressed: Boolean,
    val state: DownloadState = DownloadState.Queued,
    val sizeBytes: Long = 0L,
    val failures: Int = 0,
    /** Kept because the track is a favourite, and removed when it no longer is. */
    val automatic: Boolean = false,
) {
    val key: String
        get() = downloadKey(account, trackId)
}

/** Tells apart the libraries of different servers and users. */
fun downloadAccount(session: SessionData): String = digest("${session.serverUrl}\n${session.username}")

internal fun downloadKey(
    account: String,
    trackId: String,
): String = digest("$account\n$trackId")

private fun digest(value: String): String =
    MessageDigest.getInstance("SHA-1")
        .digest(value.toByteArray())
        .joinToString("") { "%02x".format(it) }

internal fun TrackSummary.toDownloadEntry(
    account: String,
    order: Int,
    compressed: Boolean,
): DownloadEntry =
    DownloadEntry(
        account = account,
        trackId = id,
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        artistId = artistId,
        durationSec = durationSec,
        coverArtId = coverArtId,
        contentType = contentType,
        suffix = suffix,
        isFavorite = isFavorite,
        order = order,
        compressed = compressed,
    )

/** The list of the downloads and their files, written to [directory] after each change. */
class DownloadIndex(private val directory: File) {
    private val gson = Gson()
    private val indexFile = File(directory, "index.json")
    private val lock = Any()
    private val _entries = MutableStateFlow(read())
    val entries: StateFlow<List<DownloadEntry>> = _entries.asStateFlow()

    fun find(key: String): DownloadEntry? = _entries.value.firstOrNull { it.key == key }

    fun audioFile(entry: DownloadEntry): File {
        val extension =
            if (entry.compressed) {
                "mp3"
            } else {
                entry.suffix?.filter(Char::isLetterOrDigit)?.lowercase()?.takeIf(String::isNotEmpty) ?: "audio"
            }
        return File(File(directory, "audio").apply { mkdirs() }, "${entry.key}.$extension")
    }

    /** One picture for all the tracks that share it. */
    fun coverFile(entry: DownloadEntry): File? =
        entry.coverArtId?.let { File(File(directory, "covers").apply { mkdirs() }, downloadKey(entry.account, it)) }

    fun add(added: List<DownloadEntry>) {
        change { current ->
            val known = current.map { it.key }.toSet()
            current + added.filterNot { it.key in known }.distinctBy { it.key }
        }
    }

    fun update(
        key: String,
        transform: (DownloadEntry) -> DownloadEntry,
    ) {
        change { current -> current.map { if (it.key == key) transform(it) else it } }
    }

    fun remove(keys: Set<String>) {
        synchronized(lock) {
            val removed = _entries.value.filter { it.key in keys }
            change { current -> current.filterNot { it.key in keys } }
            removed.forEach { entry ->
                val audio = audioFile(entry)
                audio.delete()
                File(audio.parentFile, "${audio.name}.part").delete()
                val shared = _entries.value.any { it.account == entry.account && it.coverArtId == entry.coverArtId }
                if (!shared) coverFile(entry)?.delete()
            }
        }
    }

    private fun change(transform: (List<DownloadEntry>) -> List<DownloadEntry>) {
        synchronized(lock) {
            val next = transform(_entries.value)
            if (next == _entries.value) return
            write(next)
            _entries.value = next
        }
    }

    private fun read(): List<DownloadEntry> =
        try {
            if (indexFile.isFile) {
                gson.fromJson(indexFile.readText(), Array<DownloadEntry>::class.java)?.toList().orEmpty()
            } else {
                emptyList()
            }
        } catch (_: IOException) {
            emptyList()
        } catch (_: JsonParseException) {
            emptyList()
        }

    /** Written beside, then renamed, so that a stop in the middle leaves the former list. */
    private fun write(entries: List<DownloadEntry>) {
        try {
            directory.mkdirs()
            val next = File(directory, "index.json.new")
            next.writeText(gson.toJson(entries))
            next.renameTo(indexFile)
        } catch (_: IOException) {
            // A full device: the list stays right until the application closes.
        }
    }
}
