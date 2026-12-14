package io.github.kotaooka.lyricz.ui

import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.collectAsState
import io.github.kotaooka.lyricz.overlay.OverlayService
import io.github.kotaooka.lyricz.overlay.LocalFloatingStarter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.kotaooka.lyricz.R
import io.github.kotaooka.lyricz.lyrics.Candidate
import io.github.kotaooka.lyricz.lyrics.Lyrics
import kotlin.math.abs

@Composable
fun MoreMenu(
    showTiming: Boolean,
    onCopy: (() -> Unit)?,
    onFindOther: () -> Unit,
    onTiming: () -> Unit,
    onBrowser: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val floating by OverlayService.running.collectAsState()
    val startFloating = LocalFloatingStarter.current
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag("more")) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more), tint = MaterialTheme.colorScheme.onBackground)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (onCopy != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.copy_lyrics)) },
                    onClick = {
                        open = false
                        onCopy()
                    },
                    modifier = Modifier.testTag("menu_copy"),
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.find_other)) },
                onClick = {
                    open = false
                    onFindOther()
                },
                modifier = Modifier.testTag("menu_find_other"),
            )
            DropdownMenuItem(
                text = { Text(stringResource(if (floating) R.string.floating_hide else R.string.floating_show)) },
                onClick = {
                    open = false
                    if (floating) OverlayService.stop(context) else startFloating()
                },
                modifier = Modifier.testTag("menu_floating"),
            )
            if (showTiming) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.timing)) },
                    onClick = {
                        open = false
                        onTiming()
                    },
                    modifier = Modifier.testTag("menu_timing"),
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.search_browser)) },
                onClick = {
                    open = false
                    onBrowser()
                },
                modifier = Modifier.testTag("menu_browser"),
            )
        }
    }
}

fun formatOffset(offsetMs: Long): String = "%+.1f".format(offsetMs / 1000.0)

@Composable
fun TimingPanel(offsetMs: Long, onShift: (Long) -> Unit, onReset: () -> Unit, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).testTag("timing")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.timing_title),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.timing_close), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val earlier = stringResource(R.string.timing_earlier)
            val later = stringResource(R.string.timing_later)
            OutlinedButton(
                onClick = { onShift(-500) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp).semantics { contentDescription = earlier }.testTag("timing_earlier"),
            ) { Text(stringResource(R.string.timing_earlier_short), color = MaterialTheme.colorScheme.onBackground, maxLines = 1) }
            Text(
                stringResource(R.string.timing_value, formatOffset(offsetMs)),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.width(76.dp).testTag("timing_value"),
            )
            OutlinedButton(
                onClick = { onShift(500) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp).semantics { contentDescription = later }.testTag("timing_later"),
            ) { Text(stringResource(R.string.timing_later_short), color = MaterialTheme.colorScheme.onBackground, maxLines = 1) }
            TextButton(onClick = onReset, enabled = offsetMs != 0L, modifier = Modifier.heightIn(min = 44.dp)) {
                Text(stringResource(R.string.timing_reset))
            }
        }
    }
}

fun orderCandidates(candidates: List<Candidate>, durationMs: Long?): List<Candidate> {
    val wanted = durationMs?.takeIf { it > 0 } ?: return candidates
    return candidates.sortedBy { candidate -> candidate.durationMs?.let { abs(it - wanted) } ?: Long.MAX_VALUE }
}

private fun lengthMatches(candidate: Candidate, durationMs: Long?): Boolean {
    val wanted = durationMs ?: return false
    val actual = candidate.durationMs ?: return false
    return abs(actual - wanted) <= 2_000
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchSheet(
    search: SearchUi,
    durationMs: Long?,
    onSearch: (String) -> Unit,
    onChoose: (Candidate) -> Unit,
    onClose: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        var text by remember { mutableStateOf(search.text) }
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        ) {
            Text(stringResource(R.string.search_title), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.padding(top = 12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.search_hint)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch(text) }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        focusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        cursorColor = MaterialTheme.colorScheme.onBackground,
                    ),
                    modifier = Modifier.weight(1f).testTag("search_field"),
                )
                Spacer(Modifier.width(10.dp))
                Button(onClick = { onSearch(text) }, modifier = Modifier.heightIn(min = 52.dp).testTag("search_go")) {
                    Text(stringResource(R.string.search_button))
                }
            }
            Spacer(Modifier.padding(top = 12.dp))
            when (val status = search.status) {
                SearchUi.Status.Idle -> Note(stringResource(R.string.search_idle))
                SearchUi.Status.Searching -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 12.dp), color = MaterialTheme.colorScheme.primary)
                SearchUi.Status.Failed -> Note(stringResource(R.string.search_failed))
                is SearchUi.Status.Results -> if (status.candidates.isEmpty()) {
                    Note(stringResource(R.string.search_empty))
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp).testTag("search_results")) {
                        items(orderCandidates(status.candidates, durationMs)) { candidate ->
                            CandidateRow(candidate, lengthMatches(candidate, durationMs)) { onChoose(candidate) }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp))
}

@Composable
private fun CandidateRow(candidate: Candidate, lengthMatch: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
    ) {
        Text(
            candidate.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            listOfNotNull(candidate.artist.ifBlank { null }, candidate.album?.ifBlank { null }).joinToString(", "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            candidate.durationMs?.let { Tag(formatTime(it), highlight = false) }
            Tag(
                stringResource(
                    when (candidate.lyrics) {
                        is Lyrics.Synced -> R.string.search_synced
                        is Lyrics.Plain -> R.string.search_plain
                        Lyrics.Instrumental -> R.string.search_instrumental
                    },
                ),
                highlight = false,
            )
            if (lengthMatch) Tag(stringResource(R.string.search_length_match), highlight = true)
        }
    }
}

@Composable
private fun Tag(text: String, highlight: Boolean) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = if (highlight) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .background(
                if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                RoundedCornerShape(6.dp),
            )
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}
