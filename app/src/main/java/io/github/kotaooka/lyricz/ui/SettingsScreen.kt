package io.github.kotaooka.lyricz.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import java.time.LocalDate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.kotaooka.lyricz.LyriczApp
import android.provider.Settings as AndroidSettings
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.kotaooka.lyricz.R
import io.github.kotaooka.lyricz.overlay.rememberFloatingStarter
import io.github.kotaooka.lyricz.settings.Settings
import io.github.kotaooka.lyricz.update.UpdateState

@Composable
fun SettingsScreen(
    settings: Settings,
    versionName: String,
    onBack: () -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
    onTranslateByDefault: (Boolean) -> Unit,
    update: UpdateState,
    onAutoUpdateCheck: (Boolean) -> Unit,
    onCheckUpdate: () -> Unit,
    onDeleteModels: () -> Unit,
    onClearSeekBlocked: () -> Unit = {},
    onTextSize: (LyricsTextSize) -> Unit = {},
    onRomanize: (Boolean) -> Unit = {},
    onTileFloating: (Boolean) -> Unit = {},
    onFloatOnLeave: (Boolean) -> Unit = {},
    onExport: (Uri) -> Unit = {},
    onImport: (Uri) -> Unit = {},
) {
    val context = LocalContext.current
    val floating = (context.applicationContext as LyriczApp).floating
    var canFloat by remember { mutableStateOf(AndroidSettings.canDrawOverlays(context)) }
    LifecycleResumeEffect(Unit) {
        canFloat = AndroidSettings.canDrawOverlays(context)
        onPauseOrDispose { }
    }
    val allowFloating = rememberFloatingStarter(opens = false, onCancelled = { onFloatOnLeave(false) })
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let(onExport) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(onImport) }
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = MaterialTheme.colorScheme.onBackground)
            }
            Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
        }
        Column(Modifier.verticalScroll(rememberScrollState())) {
            TextSizeRow(settings.textSize, onTextSize)
            SwitchRow(stringResource(R.string.keep_screen_on), stringResource(R.string.keep_screen_on_body), settings.keepScreenOn, onKeepScreenOn)
            SwitchRow(stringResource(R.string.translate_default), stringResource(R.string.translate_default_body), settings.translateByDefault, onTranslateByDefault)
            SwitchRow(stringResource(R.string.romanize), stringResource(R.string.romanize_body), settings.romanize, onRomanize)
            SwitchRow(stringResource(R.string.float_on_leave), stringResource(R.string.float_on_leave_body), settings.floatOnLeave && canFloat) { on ->
                onFloatOnLeave(on)
                if (on) allowFloating()
            }
            SwitchRow(stringResource(R.string.tile_floating), stringResource(R.string.tile_floating_body), settings.tileOpensFloating, onTileFloating)
            Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                OutlinedButton(onClick = onDeleteModels, modifier = Modifier.heightIn(min = 44.dp).testTag("delete_models")) { Text(stringResource(R.string.delete_models), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground) }
            }
            if (settings.seekBlocked.isNotEmpty()) {
                InfoRow(stringResource(R.string.seek_blocked_title), stringResource(R.string.seek_blocked_body, settings.seekBlocked.sorted().joinToString(stringResource(R.string.list_separator))))
                Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                    OutlinedButton(onClick = onClearSeekBlocked, modifier = Modifier.heightIn(min = 44.dp).testTag("clear_seek_blocked")) {
                        Text(stringResource(R.string.seek_blocked_clear), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
            InfoRow(stringResource(R.string.backup_title), stringResource(R.string.backup_body))
            Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = {
                        floating.skipNextLeave()
                        exportLauncher.launch("lyricz-backup-${LocalDate.now()}.json")
                    },
                    modifier = Modifier.heightIn(min = 44.dp).testTag("export"),
                ) { Text(stringResource(R.string.backup_export), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground) }
                OutlinedButton(
                    onClick = {
                        floating.skipNextLeave()
                        importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                    },
                    modifier = Modifier.heightIn(min = 44.dp).testTag("import"),
                ) { Text(stringResource(R.string.backup_import), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground) }
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
            InfoRow(stringResource(R.string.version), "v$versionName")
            InfoRow(
                stringResource(R.string.check_update),
                when (update) {
                    UpdateState.Idle -> stringResource(R.string.check_update_body)
                    UpdateState.Checking -> stringResource(R.string.update_checking)
                    UpdateState.UpToDate -> stringResource(R.string.update_latest)
                    is UpdateState.Available -> stringResource(R.string.update_available_open, update.release.version)
                    UpdateState.Failed -> stringResource(R.string.update_failed)
                },
            ) {
                if (update is UpdateState.Available) openUrl(context, update.release.url) else if (update != UpdateState.Checking) onCheckUpdate()
            }
            SwitchRow(stringResource(R.string.auto_update_check), stringResource(R.string.auto_update_check_body), settings.autoUpdateCheck, onAutoUpdateCheck)
            InfoRow(stringResource(R.string.source_code), LyriczApp.REPOSITORY_URL) { openUrl(context, LyriczApp.REPOSITORY_URL) }
            InfoRow(stringResource(R.string.about_title), stringResource(R.string.about_body))
            InfoRow(stringResource(R.string.licenses_title), stringResource(R.string.licenses_body)) {
                openUrl(context, "${LyriczApp.REPOSITORY_URL}/blob/main/docs/licenses.md")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TextSizeRow(selected: LyricsTextSize, onSelect: (LyricsTextSize) -> Unit) {
    val labels = mapOf(
        LyricsTextSize.Small to R.string.text_size_small,
        LyricsTextSize.Standard to R.string.text_size_standard,
        LyricsTextSize.Large to R.string.text_size_large,
        LyricsTextSize.Huge to R.string.text_size_huge,
    )
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp)) {
        Text(stringResource(R.string.text_size), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp).testTag("text_size")) {
            LyricsTextSize.entries.forEachIndexed { index, size ->
                SegmentedButton(
                    selected = size == selected,
                    onClick = { onSelect(size) },
                    shape = SegmentedButtonDefaults.itemShape(index, LyricsTextSize.entries.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primary,
                        activeContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    icon = {},
                ) { Text(stringResource(labels.getValue(size)), style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Switch) { onChange(!checked) }
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(16.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            ),
        )
    }
}

@Composable
private fun InfoRow(title: String, body: String, onClick: (() -> Unit)? = null) {
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 56.dp)
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
        Text(
            body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
