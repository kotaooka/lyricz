package io.github.kotaooka.lyricz.translate

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.tasks.await

sealed interface TranslationOutcome {
    data class Done(val lines: List<String>) : TranslationOutcome
    data object AlreadyJapanese : TranslationOutcome
    data object Unsupported : TranslationOutcome
    data object Failed : TranslationOutcome
}

interface LineTranslator {
    suspend fun translate(lines: List<String>, onDownloading: () -> Unit): TranslationOutcome
}

class MlKitTranslator : LineTranslator {
    private val identifier = LanguageIdentification.getClient()
    private val models = RemoteModelManager.getInstance()

    override suspend fun translate(lines: List<String>, onDownloading: () -> Unit): TranslationOutcome {
        val sample = lines.filter { it.isNotBlank() }.joinToString("\n").take(SAMPLE_LENGTH)
        if (sample.isBlank()) return TranslationOutcome.Done(lines.map { "" })
        return try {
            val tag = identifier.identifyLanguage(sample).await()
            if (tag == "ja") return TranslationOutcome.AlreadyJapanese
            val source = TranslateLanguage.fromLanguageTag(tag) ?: return TranslationOutcome.Unsupported
            if (!models.isModelDownloaded(TranslateRemoteModel.Builder(source).build()).await() ||
                !models.isModelDownloaded(TranslateRemoteModel.Builder(TranslateLanguage.JAPANESE).build()).await()
            ) {
                onDownloading()
            }
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(source)
                .setTargetLanguage(TranslateLanguage.JAPANESE)
                .build()
            Translation.getClient(options).use { client ->
                client.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
                TranslationOutcome.Done(lines.map { if (it.isBlank()) "" else client.translate(it).await() })
            }
        } catch (e: Exception) {
            TranslationOutcome.Failed
        }
    }

    suspend fun deleteModels() {
        runCatching {
            models.getDownloadedModels(TranslateRemoteModel::class.java).await()
                .forEach { models.deleteDownloadedModel(it).await() }
        }
    }

    private companion object {
        const val SAMPLE_LENGTH = 600
    }
}
