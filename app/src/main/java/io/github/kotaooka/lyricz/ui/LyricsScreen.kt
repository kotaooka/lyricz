package io.github.kotaooka.lyricz.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.kotaooka.lyricz.R
import io.github.kotaooka.lyricz.lyrics.LineLocator
import io.github.kotaooka.lyricz.lyrics.LyricsResult
import io.github.kotaooka.lyricz.lyrics.SearchLink
import io.github.kotaooka.lyricz.nowplaying.NowPlaying
import io.github.kotaooka.lyricz.ui.theme.LocalGlass
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun LyricsScreen(
    state: LyricsUiState,
    onRetry: () -> Unit,
    onToggleTranslation: () -> Unit,
    onToggleSync: () -> Unit,
    onOpenSettings: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val track = state.track
    Box(modifier.fillMaxSize()) {
        Backdrop(track?.artwork)
        Column(Modifier.fillMaxSize()) {
            TrackBar(track, onOpenSettings, compact)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (state.screen) {
                    Screen.Idle -> Message(stringResource(R.string.idle_title), stringResource(R.string.idle_body))
                    Screen.NeedsAccess -> Message(stringResource(R.string.idle_title), stringResource(R.string.access_short))
                    Screen.Track -> Body(state, onRetry)
                }
            }
            if (state.screen == Screen.Track && track != null) {
                ControlBar(state, track, onToggleTranslation, onToggleSync, compact)
            }
        }
    }
}

@Composable
private fun stringResource(id: Int) = androidx.compose.ui.res.stringResource(id)

@Composable
private fun TrackBar(track: NowPlaying?, onOpenSettings: () -> Unit, compact: Boolean) {
    val glass = LocalGlass.current
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (compact) androidx.compose.ui.graphics.Color.Transparent else glass.pane)
            .then(if (compact) Modifier else Modifier.statusBarsPadding())
            .padding(start = 20.dp, end = 8.dp, top = if (compact) 22.dp else 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val art = track?.artwork
        if (art != null) {
            Image(
                bitmap = art.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(6.dp)),
            )
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                track?.title ?: stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (track != null && track.artist.isNotEmpty()) {
                Text(
                    track.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("settings")) {
            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Body(state: LyricsUiState, onRetry: () -> Unit) {
    val track = state.track ?: return
    val context = LocalContext.current
    when (val content = state.content) {
        Content.None, Content.Loading -> Message(stringResource(R.string.loading), null, busy = true)
        Content.Instrumental -> Message(stringResource(R.string.instrumental), null)
        Content.NotFound -> Message(stringResource(R.string.not_found), stringResource(R.string.not_found_body)) {
            Button(onClick = { openSearch(context, track) }) { Text(stringResource(R.string.search_browser)) }
        }
        is Content.Failed -> Message(
            stringResource(if (content.reason == LyricsResult.Failed.Reason.Network) R.string.failed_network else R.string.failed_server),
            null,
        ) {
            Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
        }
        is Content.Synced -> LyricLines(
            texts = content.lines.map { it.text },
            translations = (state.translation as? Translation.Shown)?.lines,
            currentIndex = if (state.syncEnabled) rememberCurrentIndex(track) { LineLocator.indexAt(content.lines, it) } else null,
        )
        is Content.Plain -> LyricLines(
            texts = content.lines,
            translations = (state.translation as? Translation.Shown)?.lines,
            currentIndex = null,
        )
    }
}

@Composable
private fun rememberCurrentIndex(track: NowPlaying, locate: (Long) -> Int): Int {
    var position by remember(track) { mutableLongStateOf(track.positionAt(SystemClock.elapsedRealtime())) }
    LaunchedEffect(track) {
        while (true) {
            position = track.positionAt(SystemClock.elapsedRealtime())
            if (!track.isPlaying) break
            delay(100)
        }
    }
    return locate(position)
}

@Composable
private fun LyricLines(texts: List<String>, translations: List<String>?, currentIndex: Int?) {
    val listState = remember(texts) { LazyListState() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val anchor = maxHeight * 0.36f
        LaunchedEffect(currentIndex) {
            if (currentIndex != null && currentIndex >= 0) listState.animateScrollToItem(currentIndex)
        }
        LazyColumn(
            state = listState,
            contentPadding = if (currentIndex != null) PaddingValues(top = anchor, bottom = maxHeight * 0.6f) else PaddingValues(vertical = 24.dp),
            modifier = Modifier.fillMaxSize().testTag("lyrics"),
        ) {
            itemsIndexed(texts, key = { index, _ -> index }) { index, text ->
                val distance = currentIndex?.let { if (it < 0) index + 1 else abs(index - it) }
                LyricRow(text, translations?.getOrNull(index), distance)
            }
        }
    }
}

@Composable
private fun LyricRow(text: String, translation: String?, distance: Int?) {
    val gold = MaterialTheme.colorScheme.primary
    val current = distance == 0
    val alpha = when (distance) {
        null, 0 -> 1f
        1 -> 0.75f
        2 -> 0.5f
        else -> 0.3f
    }
    val blurRadius = when (distance) {
        null, 0, 1 -> 0.dp
        2 -> 0.6.dp
        else -> 1.4.dp
    }
    val barWidth = with(LocalDensity.current) { 4.dp.toPx() }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp)
            .animateContentSize(tween(450))
            .drawBehind {
                if (current) {
                    drawRoundRect(gold, topLeft = Offset.Zero, size = Size(barWidth, size.height), cornerRadius = CornerRadius(barWidth / 2))
                }
            }
            .padding(start = 16.dp, top = 10.dp, bottom = 10.dp)
            .alpha(alpha)
            .blur(blurRadius),
    ) {
        if (text.isBlank()) {
            Text("♪", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(
                text,
                style = if (current) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                color = if (current || distance == null) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!translation.isNullOrBlank()) {
            Text(
                translation,
                style = if (current) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodySmall,
                color = if (current) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = if (current) 6.dp else 2.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ControlBar(
    state: LyricsUiState,
    track: NowPlaying,
    onToggleTranslation: () -> Unit,
    onToggleSync: () -> Unit,
    compact: Boolean,
) {
    val glass = LocalGlass.current
    val context = LocalContext.current
    val synced = state.content is Content.Synced
    val hasLines = synced || state.content is Content.Plain
    Column(
        Modifier
            .fillMaxWidth()
            .background(if (compact) androidx.compose.ui.graphics.Color.Transparent else glass.pane)
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 16.dp),
    ) {
        val duration = track.durationMs
        if (duration != null && duration > 0) {
            var position by remember(track) { mutableLongStateOf(track.positionAt(SystemClock.elapsedRealtime())) }
            LaunchedEffect(track) {
                while (true) {
                    position = track.positionAt(SystemClock.elapsedRealtime())
                    if (!track.isPlaying) break
                    delay(500)
                }
            }
            LinearProgressIndicator(
                progress = { (position.toFloat() / duration).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = glass.line,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime(position), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatTime(duration), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        translationNote(state.translation)?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (hasLines) {
                    ToggleChip(stringResource(R.string.translation), state.translation !is Translation.Off, onToggleTranslation, "toggle_translation")
                }
                if (synced) {
                    ToggleChip(stringResource(R.string.sync), state.syncEnabled, onToggleSync, "toggle_sync")
                }
            }
            if (state.content !is Content.NotFound) {
                OutlinedButton(
                    onClick = { openSearch(context, track) },
                    modifier = Modifier.heightIn(min = 44.dp).testTag("search"),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Text(stringResource(R.string.search_browser), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
                }
            }
        }
    }
}

@Composable
private fun ToggleChip(label: String, selected: Boolean, onClick: () -> Unit, tag: String) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.heightIn(min = 44.dp).testTag(tag),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            labelColor = MaterialTheme.colorScheme.onBackground,
        ),
    )
}

@Composable
private fun translationNote(translation: Translation): String? = when (translation) {
    Translation.Working -> stringResource(R.string.translation_working)
    Translation.Downloading -> stringResource(R.string.translation_downloading)
    Translation.AlreadyJapanese -> stringResource(R.string.translation_japanese)
    Translation.Unsupported -> stringResource(R.string.translation_unsupported)
    Translation.Failed -> stringResource(R.string.translation_failed)
    else -> null
}

@Composable
fun Message(title: String, body: String?, busy: Boolean = false, action: (@Composable () -> Unit)? = null) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        if (busy) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(16.dp))
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
        if (body != null) {
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        }
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            action()
        }
    }
}

fun formatTime(ms: Long): String {
    val total = ms / 1000
    return "%d:%02d".format(total / 60, total % 60)
}

fun openSearch(context: Context, track: NowPlaying) = openUrl(context, SearchLink.forTrack(track.title, track.artist))

fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        android.widget.Toast.makeText(context, url, android.widget.Toast.LENGTH_LONG).show()
    }
}
