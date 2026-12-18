package io.github.kotaooka.lyricz.settings

import android.content.ContentResolver
import android.net.Uri
import io.github.kotaooka.lyricz.lyrics.LyricsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BackupFiles(
    private val resolver: ContentResolver,
    private val settings: SettingsStore,
    private val repository: LyricsRepository,
    private val canFloat: () -> Boolean = { false },
) {
    sealed interface Outcome {
        data class Exported(val tracks: Int, val skipped: Int = 0) : Outcome
        data class Imported(val tracks: Int) : Outcome
        data object TooNew : Outcome
        data object Unreadable : Outcome
        data object Failed : Outcome
    }

    suspend fun export(uri: Uri): Outcome = runCatching {
        val backup = Backup(settings.backupSettings(), repository.exportAll())
        val text = backup.encode(System.currentTimeMillis())
        withContext(Dispatchers.IO) {
            val out = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull() ?: resolver.openOutputStream(uri, "w")
            out!!.use { it.write(text.toByteArray()) }
        }
        Outcome.Exported(backup.tracks.size, repository.unexportedCount())
    }.getOrElse { if (it is CancellationException) throw it else Outcome.Failed }

    suspend fun import(uri: Uri): Outcome {
        val text = runCatching {
            withContext(Dispatchers.IO) { resolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }
        }.getOrElse { return Outcome.Failed }
        val backup = try {
            Backup.decode(text)
        } catch (e: BackupError.TooNew) {
            return Outcome.TooNew
        } catch (e: BackupError) {
            return Outcome.Unreadable
        } catch (e: RuntimeException) {
            return Outcome.Unreadable
        }
        return runCatching {
            repository.importAll(backup.tracks)
            settings.restore(backup.settings, canFloat())
            Outcome.Imported(backup.tracks.size)
        }.getOrElse { Outcome.Failed }
    }
}
