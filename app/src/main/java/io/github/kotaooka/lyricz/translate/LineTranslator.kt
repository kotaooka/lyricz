package io.github.kotaooka.lyricz.translate

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.Locale

sealed interface TranslationOutcome {
    data class Done(val lines: List<String>) : TranslationOutcome
    data object AlreadyInTarget : TranslationOutcome
    data object Unsupported : TranslationOutcome
    data object Failed : TranslationOutcome
}

interface LineTranslator {
    suspend fun translate(lines: List<String>, target: String, onDownloading: () -> Unit): TranslationOutcome
}

interface LanguageDetector {
    suspend fun detect(text: String): String
}

interface TranslationEngine {
    fun supports(tag: String): Boolean
    suspend fun isReady(source: String, target: String): Boolean
    suspend fun translate(source: String, target: String, texts: List<String>): List<String>
}

object TranslationTarget {
    fun of(locale: Locale): String = if (locale.language == "ja") "ja" else "en"
}

class LyricsTranslator(
    private val detector: LanguageDetector,
    private val engine: TranslationEngine,
) : LineTranslator {
    override suspend fun translate(lines: List<String>, target: String, onDownloading: () -> Unit): TranslationOutcome {
        val filled = lines.indices.filter { lines[it].isNotBlank() }
        if (filled.isEmpty()) return TranslationOutcome.Done(lines.map { "" })
        return try {
            val byScript = filled.associateWith { scriptOf(lines[it]) }
            val rest = filled.filter { byScript[it] == null }
            val restLanguage = if (rest.isEmpty()) UNKNOWN else detector.detect(rest.joinToString("\n") { lines[it] }.take(SAMPLE_LENGTH))
            val sources = filled.associateWith { byScript[it] ?: restLanguage }
            if (sources.values.all { it == target }) return TranslationOutcome.AlreadyInTarget
            val groups = sources.entries
                .filter { (_, source) -> source != target && source != UNKNOWN && engine.supports(source) }
                .groupBy({ it.value }, { it.key })
            if (groups.isEmpty()) return TranslationOutcome.Unsupported
            if (groups.keys.any { !engine.isReady(it, target) }) onDownloading()
            val result = MutableList(lines.size) { "" }
            groups.forEach { (source, indices) ->
                engine.translate(source, target, indices.map { lines[it] }).forEachIndexed { i, text -> result[indices[i]] = text }
            }
            TranslationOutcome.Done(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            TranslationOutcome.Failed
        }
    }

    private fun scriptOf(line: String): String? = when {
        line.any { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HANGUL } -> "ko"
        line.any {
            val script = Character.UnicodeScript.of(it.code)
            script == Character.UnicodeScript.HIRAGANA || script == Character.UnicodeScript.KATAKANA
        } -> "ja"
        else -> null
    }

    private companion object {
        const val SAMPLE_LENGTH = 600
        const val UNKNOWN = "und"
    }
}

class MlKitDetector : LanguageDetector {
    private val client = LanguageIdentification.getClient()
    override suspend fun detect(text: String): String = client.identifyLanguage(text).await()
}

class MlKitEngine : TranslationEngine {
    private val models = RemoteModelManager.getInstance()

    override fun supports(tag: String): Boolean = TranslateLanguage.fromLanguageTag(tag) != null

    override suspend fun isReady(source: String, target: String): Boolean =
        listOf(source, target).all { tag ->
            val language = TranslateLanguage.fromLanguageTag(tag) ?: return false
            models.isModelDownloaded(TranslateRemoteModel.Builder(language).build()).await()
        }

    override suspend fun translate(source: String, target: String, texts: List<String>): List<String> {
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(requireNotNull(TranslateLanguage.fromLanguageTag(source)))
            .setTargetLanguage(requireNotNull(TranslateLanguage.fromLanguageTag(target)))
            .build()
        return Translation.getClient(options).use { client ->
            client.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            texts.map { client.translate(it).await() }
        }
    }

    suspend fun deleteModels() {
        runCatching {
            models.getDownloadedModels(TranslateRemoteModel::class.java).await()
                .forEach { models.deleteDownloadedModel(it).await() }
        }
    }
}
