package io.github.kotaooka.lyricz.translate

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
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
    suspend fun detectLine(text: String): String? = null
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
            val hasKana = byScript.values.any { it == JAPANESE }
            val restLanguage = detectTogether(filled.filter { byScript[it] == null }, lines)
            val hanLanguage = if (hasKana) JAPANESE else detectTogether(filled.filter { byScript[it] == HAN }, lines)
            val own = lineLanguages(filled.filter { byScript[it] == null }, lines, restLanguage)
            val sources = filled.associateWith {
                when (val script = byScript[it]) {
                    null -> own[it] ?: restLanguage
                    HAN -> hanLanguage
                    else -> script
                }
            }
            val known = sources.values.filter { it != UNKNOWN }
            if (known.isNotEmpty() && known.all { it == target }) return TranslationOutcome.AlreadyInTarget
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

    private suspend fun lineLanguages(indices: List<Int>, lines: List<String>, overall: String): Map<Int, String> {
        val found = indices
            .filter { WORD.findAll(lines[it]).count() >= MIN_WORDS }
            .mapNotNull { i -> detector.detectLine(lines[i])?.let { i to it } }
            .filter { (_, language) -> language != overall && language != UNKNOWN && engine.supports(language) }
        val counts = found.groupingBy { it.second }.eachCount()
        return found.filter { (_, language) -> counts.getValue(language) >= MIN_LINES }.toMap()
    }

    private suspend fun detectTogether(indices: List<Int>, lines: List<String>): String =
        if (indices.isEmpty()) UNKNOWN else detector.detect(indices.joinToString("\n") { lines[it] }.take(SAMPLE_LENGTH))

    private fun scriptOf(line: String): String? {
        val scripts = line.map { Character.UnicodeScript.of(it.code) }
        return when {
            Character.UnicodeScript.HANGUL in scripts -> "ko"
            Character.UnicodeScript.HIRAGANA in scripts || Character.UnicodeScript.KATAKANA in scripts -> JAPANESE
            Character.UnicodeScript.HAN in scripts && Character.UnicodeScript.LATIN !in scripts -> HAN
            else -> null
        }
    }

    private companion object {
        const val SAMPLE_LENGTH = 600
        const val MIN_WORDS = 3
        const val MIN_LINES = 2
        val WORD = Regex("""\p{L}+""")
        const val UNKNOWN = "und"
        const val JAPANESE = "ja"
        const val HAN = "han"
    }
}

class MlKitDetector : LanguageDetector {
    private val client = LanguageIdentification.getClient()
    private val strict = LanguageIdentification.getClient(
        LanguageIdentificationOptions.Builder().setConfidenceThreshold(LINE_CONFIDENCE).build(),
    )

    override suspend fun detect(text: String): String = client.identifyLanguage(text).await()

    override suspend fun detectLine(text: String): String? =
        strict.identifyLanguage(text).await().takeIf { it != "und" }

    private companion object {
        const val LINE_CONFIDENCE = 0.7f
    }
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
