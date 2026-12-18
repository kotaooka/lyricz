package io.github.kotaooka.lyricz.settings

import io.github.kotaooka.lyricz.lyrics.Saved
import io.github.kotaooka.lyricz.lyrics.SavedParts
import io.github.kotaooka.lyricz.lyrics.TrackQuery
import io.github.kotaooka.lyricz.ui.LyricsTextSize
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.int

data class BackupSettings(
    val keepScreenOn: Boolean = true,
    val translateByDefault: Boolean = false,
    val autoUpdateCheck: Boolean = true,
    val textSize: LyricsTextSize = LyricsTextSize.Standard,
    val romanize: Boolean = true,
    val seekBlocked: Set<String> = emptySet(),
    val tileOpensFloating: Boolean = false,
    val floatOnLeave: Boolean = false,
) {
    fun mergedSeekBlocked(current: Set<String>): Set<String> = current + seekBlocked
}

sealed class BackupError : Exception() {
    class NotBackup : BackupError()
    class TooNew : BackupError()
}

data class Backup(val settings: BackupSettings, val tracks: List<Pair<TrackQuery, Saved>>) {
    fun encode(exportedAtMs: Long): String = json.encodeToString(
        File.serializer(),
        File(
            exportedAtMs = exportedAtMs,
            settings = FileSettings(
                keepScreenOn = settings.keepScreenOn,
                translateByDefault = settings.translateByDefault,
                autoUpdateCheck = settings.autoUpdateCheck,
                textSize = settings.textSize.key,
                romanize = settings.romanize,
                seekBlocked = settings.seekBlocked.sorted(),
                tileOpensFloating = settings.tileOpensFloating,
                floatOnLeave = settings.floatOnLeave,
            ),
            tracks = tracks.map { (query, saved) ->
                val parts = SavedParts.of(saved.lyrics)
                FileTrack(
                    title = query.title,
                    artist = query.artist,
                    album = query.album,
                    durationMs = query.durationMs,
                    kind = parts.kind,
                    times = parts.times,
                    lines = parts.lines,
                    savedAtMs = saved.savedAtMs,
                    chosen = saved.chosen,
                    offsetMs = saved.offsetMs,
                )
            },
        ),
    )

    companion object {
        const val FORMAT = "lyricz-backup"
        const val VERSION = 1

        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            explicitNulls = false
        }

        fun decode(text: String): Backup {
            val root = runCatching { json.parseToJsonElement(text) as JsonObject }.getOrNull() ?: throw BackupError.NotBackup()
            if ((root["format"] as? JsonPrimitive)?.content != FORMAT) throw BackupError.NotBackup()
            val version = (root["version"] as? JsonPrimitive)?.intOrNull ?: throw BackupError.NotBackup()
            if (version > VERSION) throw BackupError.TooNew()
            val file = runCatching { json.decodeFromJsonElement<File>(root) }.getOrNull() ?: throw BackupError.NotBackup()
            val s = file.settings
            return Backup(
                BackupSettings(
                    keepScreenOn = s.keepScreenOn,
                    translateByDefault = s.translateByDefault,
                    autoUpdateCheck = s.autoUpdateCheck,
                    textSize = LyricsTextSize.of(s.textSize),
                    romanize = s.romanize,
                    seekBlocked = s.seekBlocked.toSet(),
                    tileOpensFloating = s.tileOpensFloating,
                    floatOnLeave = s.floatOnLeave,
                ),
                file.tracks.mapNotNull { t ->
                    val lyrics = runCatching { SavedParts.lyrics(t.kind, t.times, t.lines) }.getOrElse { return@mapNotNull null }
                    TrackQuery(t.title, t.artist, t.album, t.durationMs) to Saved(lyrics, t.savedAtMs, t.chosen, t.offsetMs)
                },
            )
        }
    }

    @Serializable
    private data class File(
        val format: String = FORMAT,
        val version: Int = VERSION,
        val exportedAtMs: Long = 0,
        val settings: FileSettings = FileSettings(),
        val tracks: List<FileTrack> = emptyList(),
    )

    @Serializable
    private data class FileSettings(
        val keepScreenOn: Boolean = true,
        val translateByDefault: Boolean = false,
        val autoUpdateCheck: Boolean = true,
        val textSize: String = LyricsTextSize.Standard.key,
        val romanize: Boolean = true,
        val seekBlocked: List<String> = emptyList(),
        val tileOpensFloating: Boolean = false,
        val floatOnLeave: Boolean = false,
    )

    @Serializable
    private data class FileTrack(
        val title: String,
        val artist: String,
        val album: String? = null,
        val durationMs: Long? = null,
        val kind: String,
        val times: List<Long> = emptyList(),
        val lines: List<String> = emptyList(),
        val savedAtMs: Long = 0,
        val chosen: Boolean = false,
        val offsetMs: Long = 0,
    )
}
