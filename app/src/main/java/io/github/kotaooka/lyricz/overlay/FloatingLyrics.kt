package io.github.kotaooka.lyricz.overlay

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kotaooka.lyricz.R
import io.github.kotaooka.lyricz.lyrics.LineLocator
import io.github.kotaooka.lyricz.settings.Settings
import io.github.kotaooka.lyricz.translate.HangulRomanizer
import io.github.kotaooka.lyricz.ui.Content
import io.github.kotaooka.lyricz.ui.LyricsViewModel
import io.github.kotaooka.lyricz.ui.rememberCurrentIndex
import kotlinx.coroutines.flow.StateFlow

@Composable
fun FloatingLyrics(
    vm: LyricsViewModel,
    settings: StateFlow<Settings>,
    onClose: () -> Unit,
    onOpen: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val prefs by settings.collectAsStateWithLifecycle()
    val track = state.track
    val content = state.content
    val index = if (track != null && content is Content.Synced) {
        rememberCurrentIndex(track) { LineLocator.indexAt(content.lines, it - state.offsetMs) }
    } else {
        -1
    }
    val view = remember(state, index) { floatingView(state, index) }
    val scale = prefs.textSize.scale
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .pointerInput(Unit) {
                detectDragGestures(onDragEnd = onDragEnd, onDragCancel = onDragEnd) { change, drag ->
                    change.consume()
                    onDrag(drag.y)
                }
            }
            .clickable(onClick = onOpen)
            .padding(start = 18.dp, top = 12.dp, bottom = 14.dp)
            .testTag("floating"),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            if (track != null) {
                Text(
                    "${track.title} · ${track.artist}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AnimatedContent(
                targetState = view,
                transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(220)) },
                label = "floating",
            ) { shown ->
                when (shown) {
                    is FloatingView.Lines -> Lines(shown, scale, prefs.romanize)
                    is FloatingView.Message -> Text(
                        stringResource(messageOf(shown.kind)),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
        IconButton(onClick = onClose, modifier = Modifier.size(44.dp).testTag("floating_close")) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.floating_close), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Lines(lines: FloatingView.Lines, scale: Float, romanize: Boolean) {
    Column(Modifier.padding(top = 6.dp)) {
        val current = lines.current
        if (current != null) {
            Text(
                current,
                fontSize = 20.sp * scale,
                lineHeight = 27.sp * scale,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            val reading = remember(current, romanize) { if (romanize && HangulRomanizer.hasHangul(current)) HangulRomanizer.romanize(current) else null }
            if (reading != null) {
                Text(
                    reading,
                    fontSize = 13.sp * scale,
                    lineHeight = 18.sp * scale,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            lines.translation?.let {
                Text(
                    it,
                    fontSize = 14.sp * scale,
                    lineHeight = 20.sp * scale,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        lines.next?.let {
            Text(
                it,
                fontSize = 15.sp * scale,
                lineHeight = 21.sp * scale,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = if (current != null) 6.dp else 0.dp),
            )
        }
    }
}

private fun messageOf(kind: FloatingView.Kind): Int = when (kind) {
    FloatingView.Kind.Idle -> R.string.floating_idle
    FloatingView.Kind.Loading -> R.string.loading
    FloatingView.Kind.NotFound -> R.string.not_found
    FloatingView.Kind.Instrumental -> R.string.instrumental
    FloatingView.Kind.NoTiming -> R.string.floating_no_timing
    FloatingView.Kind.Failed -> R.string.floating_failed
}
