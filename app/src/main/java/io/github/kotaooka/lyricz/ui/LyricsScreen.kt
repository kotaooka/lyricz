package io.github.kotaooka.lyricz.ui

import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import io.github.kotaooka.lyricz.nowplaying.PlayerCommand
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.FilledIconButton
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onLongClick
import io.github.kotaooka.lyricz.overlay.LocalFloatingStarter
import io.github.kotaooka.lyricz.overlay.OverlayService
import androidx.compose.runtime.collectAsState
import io.github.kotaooka.lyricz.overlay.rememberFloatingStarter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import io.github.kotaooka.lyricz.lyrics.Candidate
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import io.github.kotaooka.lyricz.translate.HangulRomanizer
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
import androidx.compose.ui.unit.sp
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
    onControl: (PlayerCommand) -> Unit = {},
    onSeek: (Float) -> Unit = {},
    onSeekLine: (Int) -> Unit = {},
    onShiftOffset: (Long) -> Unit = {},
    onResetOffset: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onSearch: (String) -> Unit = {},
    onChoose: (Candidate) -> Unit = {},
    onCloseSearch: () -> Unit = {},
    onClearNotice: () -> Unit = {},
    textSize: LyricsTextSize = LyricsTextSize.Standard,
    romanize: Boolean = true,
    onFloatingStarted: () -> Unit = {},
    banner: (@Composable () -> Unit)? = null,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val track = state.track
    CompositionLocalProvider(LocalFloatingStarter provides rememberFloatingStarter(onStarted = onFloatingStarted)) {
        Box(modifier.fillMaxSize()) {
            Backdrop(track?.artwork)
            Column(Modifier.fillMaxSize()) {
                TrackBar(track, onOpenSettings, compact)
                banner?.invoke()
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (state.screen) {
                        Screen.Idle -> Message(stringResource(R.string.idle_title), stringResource(R.string.idle_body))
                        Screen.NeedsAccess -> Message(stringResource(R.string.idle_title), stringResource(R.string.access_short))
                        Screen.Track -> CompositionLocalProvider(LocalLyricsTextSize provides textSize, LocalRomanize provides romanize) {
                            Body(state, onRetry, onSeekLine, onOpenSearch)
                        }
                    }
                    state.notice?.let { notice ->
                        LaunchedEffect(state.noticeId) {
                            delay(6_000)
                            onClearNotice()
                        }
                        Text(
                            stringResource(
                                when (notice) {
                                    Notice.SeekUnsupported -> R.string.seek_unsupported
                                    Notice.OtherLength -> R.string.other_length
                                },
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable(onClick = onClearNotice)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("notice"),
                        )
                    }
                }
                if (state.screen == Screen.Track && track != null) {
                    ControlBar(state, track, onToggleTranslation, onToggleSync, onControl, onSeek, onShiftOffset, onResetOffset, onOpenSearch, compact)
                }
            }
            val search = state.search
            if (search != null && state.screen == Screen.Track) {
                SearchSheet(search, track?.durationMs, onSearch, onChoose, onCloseSearch)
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
private fun Body(state: LyricsUiState, onRetry: () -> Unit, onSeekLine: (Int) -> Unit, onOpenSearch: () -> Unit) {
    val track = state.track ?: return
    val context = LocalContext.current
    when (val content = state.content) {
        Content.None, Content.Loading -> Message(stringResource(R.string.loading), null, busy = true)
        Content.Instrumental -> Message(stringResource(R.string.instrumental), null)
        Content.NotFound -> Message(stringResource(R.string.not_found), stringResource(R.string.not_found_body2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onOpenSearch, modifier = Modifier.testTag("find_other")) { Text(stringResource(R.string.find_other)) }
                OutlinedButton(onClick = { openSearch(context, track) }) {
                    Text(stringResource(R.string.search_browser), color = MaterialTheme.colorScheme.onBackground)
                }
            }
            TextButton(
                onClick = onRetry,
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
                modifier = Modifier.padding(top = 4.dp).testTag("retry_search"),
            ) {
                Text(stringResource(R.string.retry_search), color = MaterialTheme.colorScheme.onBackground)
            }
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
            currentIndex = if (state.syncEnabled) rememberCurrentIndex(track) { LineLocator.indexAt(content.lines, it - state.offsetMs) } else null,
            onTap = if (track.canSeek && !state.seekUnsupported) onSeekLine else null,
        )
        is Content.Plain -> LyricLines(
            texts = content.lines,
            translations = (state.translation as? Translation.Shown)?.lines,
            currentIndex = null,
            onTap = null,
        )
    }
}

@Composable
internal fun rememberCurrentIndex(track: NowPlaying, locate: (Long) -> Int): Int {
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
private fun LyricLines(texts: List<String>, translations: List<String>?, currentIndex: Int?, onTap: ((Int) -> Unit)?) {
    val listState = remember(texts) { LazyListState() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val anchor = maxHeight * 0.36f
        LaunchedEffect(currentIndex) {
            if (currentIndex != null && currentIndex >= 0) listState.glideTo(currentIndex)
        }
        LazyColumn(
            state = listState,
            contentPadding = if (currentIndex != null) PaddingValues(top = anchor, bottom = maxHeight * 0.6f) else PaddingValues(vertical = 24.dp),
            modifier = Modifier.fillMaxSize().testTag("lyrics"),
        ) {
            itemsIndexed(texts, key = { index, _ -> index }) { index, text ->
                val distance = currentIndex?.let { if (it < 0) index + 1 else abs(index - it) }
                LyricRow(text, translations?.getOrNull(index), distance, onTap?.let { tap -> { tap(index) } })
            }
        }
    }
}

private suspend fun LazyListState.glideTo(index: Int) {
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    if (item == null || isScrollInProgress && item.offset == 0) {
        if (item == null) animateScrollToItem(index)
        return
    }
    animateScrollBy(item.offset.toFloat(), tween(LINE_GLIDE_MS, easing = FastOutSlowInEasing))
}

private const val LINE_GLIDE_MS = 520
private const val OTHER_LINE_SCALE = 0.82f

@Composable
private fun LyricRow(text: String, translation: String?, distance: Int?, onTap: (() -> Unit)?) {
    val textScale = LocalLyricsTextSize.current.scale
    val romanize = LocalRomanize.current
    val reading = remember(text, romanize) { if (romanize && HangulRomanizer.hasHangul(text)) HangulRomanizer.romanize(text) else null }
    val gold = MaterialTheme.colorScheme.primary
    val current = distance == 0
    val motion = tween<Float>(LINE_GLIDE_MS, easing = FastOutSlowInEasing)
    val alpha by animateFloatAsState(
        when (distance) {
            null, 0 -> 1f
            1 -> 0.75f
            2 -> 0.5f
            else -> 0.3f
        },
        motion,
        label = "alpha",
    )
    val scale by animateFloatAsState(if (current || distance == null) 1f else OTHER_LINE_SCALE, motion, label = "scale")
    val barAlpha by animateFloatAsState(if (current) 1f else 0f, motion, label = "bar")
    val blurRadius by animateDpAsState(
        when (distance) {
            null, 0, 1 -> 0.dp
            2 -> 0.6.dp
            else -> 1.4.dp
        },
        tween(LINE_GLIDE_MS, easing = FastOutSlowInEasing),
        label = "blur",
    )
    val textColor by animateColorAsState(
        if (current || distance == null) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
        tween(LINE_GLIDE_MS, easing = FastOutSlowInEasing),
        label = "color",
    )
    val barWidth = with(LocalDensity.current) { 4.dp.toPx() }
    val seekLabel = stringResource(R.string.line_seek)
    val copyLabel = stringResource(R.string.line_copy)
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val copied = LyricsCopy.line(text, translation)
    Column(
        Modifier
            .fillMaxWidth()
            .then(
                when {
                    onTap != null -> Modifier.combinedClickable(
                        onClickLabel = seekLabel,
                        onLongClickLabel = if (copied != null) copyLabel else null,
                        onLongClick = copied?.let { text -> { copyLine(haptics, context, text) } },
                        onClick = onTap,
                    )
                    copied != null -> Modifier
                        .pointerInput(copied) { detectTapGestures(onLongPress = { copyLine(haptics, context, copied) }) }
                        .semantics {
                            onLongClick(copyLabel) {
                                copyLine(haptics, context, copied)
                                true
                            }
                        }
                    else -> Modifier
                },
            )
            .padding(horizontal = 28.dp)
            .drawBehind {
                if (barAlpha > 0f) {
                    drawRoundRect(
                        gold,
                        topLeft = Offset.Zero,
                        size = Size(barWidth, size.height),
                        cornerRadius = CornerRadius(barWidth / 2),
                        alpha = barAlpha,
                    )
                }
            }
            .padding(start = 16.dp, top = 10.dp, bottom = 10.dp)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
            .blur(blurRadius),
    ) {
        if (text.isBlank()) {
            Text("♪", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(text, style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp * textScale, lineHeight = 34.sp * textScale), color = textColor)
            if (reading != null) {
                Text(
                    reading,
                    style = MaterialTheme.typography.bodyLarge.let { it.copy(fontSize = it.fontSize * textScale, lineHeight = it.lineHeight * textScale) },
                    color = textColor.copy(alpha = 0.8f),
                    modifier = Modifier.padding(top = 2.dp).testTag("reading"),
                )
            }
        }
        if (!translation.isNullOrBlank()) {
            Text(
                translation,
                style = MaterialTheme.typography.bodyLarge.let { it.copy(fontSize = it.fontSize * textScale, lineHeight = it.lineHeight * textScale) },
                color = textColor,
                modifier = Modifier.padding(top = 4.dp),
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
    onControl: (PlayerCommand) -> Unit,
    onSeek: (Float) -> Unit,
    onShiftOffset: (Long) -> Unit,
    onResetOffset: () -> Unit,
    onOpenSearch: () -> Unit,
    compact: Boolean,
) {
    val glass = LocalGlass.current
    var showTiming by remember(track.query) { mutableStateOf(false) }
    val context = LocalContext.current
    val synced = state.content is Content.Synced
    val hasLines = synced || state.content is Content.Plain
    val floating by OverlayService.running.collectAsState()
    val startFloating = LocalFloatingStarter.current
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
            var dragging by remember(track.query) { mutableStateOf<Float?>(null) }
            val fraction = dragging ?: (position.toFloat() / duration).coerceIn(0f, 1f)
            SeekBar(
                fraction = fraction,
                enabled = track.canSeek && !state.seekUnsupported,
                onDrag = { dragging = it },
                onDone = {
                    dragging?.let(onSeek)
                    dragging = null
                },
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    formatTime(dragging?.let { (it * duration).toLong() } ?: position),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Transport(track.isPlaying, onControl)
                Text(
                    formatTime(duration),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.End,
                )
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Transport(track.isPlaying, onControl)
            }
        }
        if (showTiming && synced) {
            TimingPanel(state.offsetMs, onShiftOffset, onResetOffset) { showTiming = false }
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
                ToggleChip(stringResource(R.string.floating_chip), floating, { if (floating) OverlayService.stop(context) else startFloating() }, "toggle_floating")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (synced && state.offsetMs != 0L && !showTiming) {
                    Text(
                        androidx.compose.ui.res.stringResource(R.string.timing_value, formatOffset(state.offsetMs)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MoreMenu(
                    showTiming = synced,
                    onCopy = copyAll(state)?.let { text -> { copyText(context, text) } },
                    onFindOther = onOpenSearch,
                    onTiming = { showTiming = true },
                    onBrowser = { openSearch(context, track) },
                )
            }
        }
    }
}

@Composable
private fun SeekBar(fraction: Float, enabled: Boolean, onDrag: (Float) -> Unit, onDone: () -> Unit) {
    val glass = LocalGlass.current
    val drag by rememberUpdatedState(onDrag)
    val done by rememberUpdatedState(onDone)
    var width by remember { mutableIntStateOf(1) }
    val label = stringResource(R.string.seek)
    val input = if (enabled) {
        Modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    drag((offset.x / width).coerceIn(0f, 1f))
                    done()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset -> drag((offset.x / width).coerceIn(0f, 1f)) },
                    onDragEnd = { done() },
                    onDragCancel = { done() },
                ) { change, _ ->
                    change.consume()
                    drag((change.position.x / width).coerceIn(0f, 1f))
                }
            }
            .semantics {
                setProgress { value ->
                    drag(value.coerceIn(0f, 1f))
                    done()
                    true
                }
            }
    } else {
        Modifier
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(28.dp)
            .onSizeChanged { width = it.width.coerceAtLeast(1) }
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
            }
            .then(input)
            .testTag("seek"),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(glass.line)) {
            Box(Modifier.fillMaxWidth(fraction).height(4.dp).background(MaterialTheme.colorScheme.primary))
        }
        if (enabled) {
            Box(
                Modifier
                    .offset { IntOffset((fraction * width).roundToInt() - 7.dp.roundToPx(), 0) }
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

@Composable
private fun Transport(playing: Boolean, onControl: (PlayerCommand) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onControl(PlayerCommand.Previous) }, modifier = Modifier.size(48.dp).testTag("previous")) {
            Icon(painterResource(R.drawable.ic_skip_previous), stringResource(R.string.previous_track), tint = MaterialTheme.colorScheme.onBackground)
        }
        FilledIconButton(
            onClick = { onControl(PlayerCommand.TogglePlay) },
            modifier = Modifier.size(52.dp).testTag("play_pause"),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            Icon(
                painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play),
                stringResource(if (playing) R.string.pause else R.string.play),
                modifier = Modifier.size(28.dp),
            )
        }
        IconButton(onClick = { onControl(PlayerCommand.Next) }, modifier = Modifier.size(48.dp).testTag("next")) {
            Icon(painterResource(R.drawable.ic_skip_next), stringResource(R.string.next_track), tint = MaterialTheme.colorScheme.onBackground)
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
    Translation.AlreadyInTarget -> stringResource(R.string.translation_already)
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

private fun copyAll(state: LyricsUiState): String? {
    val texts = when (val content = state.content) {
        is Content.Synced -> content.lines.map { it.text }
        is Content.Plain -> content.lines
        else -> return null
    }
    return LyricsCopy.all(texts, (state.translation as? Translation.Shown)?.lines).ifBlank { null }
}

private fun copyLine(haptics: HapticFeedback, context: android.content.Context, text: String) {
    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    copyText(context, text)
}
