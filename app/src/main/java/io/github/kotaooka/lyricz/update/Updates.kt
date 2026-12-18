package io.github.kotaooka.lyricz.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

data class LatestRelease(val version: String, val url: String)

object Versions {
    private fun parts(version: String): List<Int>? {
        val numbers = version.trim().removePrefix("v").substringBefore("-").split(".")
        return numbers.map { it.toIntOrNull() ?: return null }.takeIf { it.isNotEmpty() }
    }

    private fun preRelease(version: String) = version.contains("-")

    fun isNewer(latest: String, current: String): Boolean {
        val a = parts(latest) ?: return false
        val b = parts(current) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return preRelease(current) && !preRelease(latest)
    }
}

object UpdatePolicy {
    private const val DAY_MS = 24 * 60 * 60 * 1000L

    fun shouldAutoCheck(enabled: Boolean, lastCheckedMs: Long, nowMs: Long): Boolean =
        enabled && (nowMs < lastCheckedMs || nowMs - lastCheckedMs >= DAY_MS)
}

class ReleaseClient(
    private val url: HttpUrl,
    private val http: OkHttpClient,
    private val userAgent: String,
) {
    @Serializable
    private data class Release(
        @SerialName("tag_name") val tagName: String,
        @SerialName("html_url") val htmlUrl: String,
    )

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun latest(): LatestRelease? = try {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "application/vnd.github+json")
            .build()
        withContext(Dispatchers.IO) {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val release = json.decodeFromString<Release>(response.body.string())
                LatestRelease(release.tagName.removePrefix("v"), release.htmlUrl)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: LatestRelease) : UpdateState
    data object Failed : UpdateState
}

class UpdateChecker(
    private val client: ReleaseClient,
    private val currentVersion: String,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    suspend fun autoCheck(enabled: Boolean, lastCheckedMs: Long, onChecked: suspend (Long) -> Unit) {
        if (UpdatePolicy.shouldAutoCheck(enabled, lastCheckedMs, clock())) check(onChecked)
    }

    suspend fun check(onChecked: suspend (Long) -> Unit) {
        _state.value = UpdateState.Checking
        val latest = client.latest()
        _state.value = when {
            latest == null -> UpdateState.Failed
            Versions.isNewer(latest.version, currentVersion) -> UpdateState.Available(latest)
            else -> UpdateState.UpToDate
        }
        if (latest != null) onChecked(clock())
    }
}
