package io.github.kotaooka.lyricz.overlay

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.staticCompositionLocalOf
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.os.SystemClock
import androidx.compose.runtime.mutableLongStateOf
import io.github.kotaooka.lyricz.LyriczApp
import io.github.kotaooka.lyricz.R

val LocalFloatingStarter = staticCompositionLocalOf<() -> Unit> { {} }

@Composable
fun rememberFloatingStarter(opens: Boolean = true, onStarted: () -> Unit = {}, onCancelled: () -> Unit = {}, onIgnored: () -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val started by rememberUpdatedState(onStarted)
    val cancelled by rememberUpdatedState(onCancelled)
    val ignored by rememberUpdatedState(onIgnored)
    val begin = {
        if (opens) OverlayService.start(context)
        started()
    }
    var guide by rememberSaveable { mutableStateOf(false) }
    var waiting by rememberSaveable { mutableStateOf(false) }
    var waitingSince by rememberSaveable { mutableLongStateOf(0L) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { begin() }
    val proceed = {
        when (nextStep(context)) {
            FloatingStep.Guide -> guide = true
            FloatingStep.AskNotifications -> {
                markAsked(context)
                (context.applicationContext as LyriczApp).floating.skipNextLeave()
                ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            FloatingStep.Start -> begin()
        }
    }
    val latest by rememberUpdatedState(proceed)
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && waiting) {
                waiting = false
                when (FloatingSetup.afterPermission(Settings.canDrawOverlays(context), SystemClock.elapsedRealtime() - waitingSince)) {
                    PermissionReturn.Start -> latest()
                    PermissionReturn.Cancel -> cancelled()
                    PermissionReturn.Ignore -> ignored()
                }
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    if (guide) {
        FloatingGuide(
            onOpen = {
                guide = false
                waitingSince = SystemClock.elapsedRealtime()
                waiting = try {
                    context.startActivity(OverlayService.permissionIntent(context))
                    true
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(context, R.string.floating_no_settings, Toast.LENGTH_LONG).show()
                    cancelled()
                    false
                }
            },
            onDismiss = {
                guide = false
                cancelled()
            },
        )
    }
    return proceed
}

private fun nextStep(context: Context): FloatingStep = FloatingSetup.next(
    canDraw = Settings.canDrawOverlays(context),
    sdk = Build.VERSION.SDK_INT,
    notificationsAllowed = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
    askedBefore = prefs(context).getBoolean(KEY_ASKED, false),
)

private fun markAsked(context: Context) {
    prefs(context).edit().putBoolean(KEY_ASKED, true).apply()
}

private fun prefs(context: Context) = context.getSharedPreferences("floating", Context.MODE_PRIVATE)

private const val KEY_ASKED = "notifications_asked"

@Composable
private fun FloatingGuide(onOpen: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("floating_guide"),
        title = { Text(stringResource(R.string.floating_guide_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.floating_guide_body), style = MaterialTheme.typography.bodyMedium)
                Step(1, stringResource(R.string.floating_guide_step1))
                ListPicture()
                Step(2, stringResource(R.string.floating_guide_step2))
                SwitchPicture()
                Step(3, stringResource(R.string.floating_guide_step3))
            }
        },
        confirmButton = {
            TextButton(onClick = onOpen, modifier = Modifier.testTag("floating_guide_open")) { Text(stringResource(R.string.floating_guide_open)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.floating_guide_cancel)) }
        },
    )
}

@Composable
private fun Step(number: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(24.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("$number", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary)
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun Picture(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 34.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) { content() }
}

@Composable
private fun ListPicture() {
    Picture {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(32.dp).clip(CircleShape)) {
                Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null, modifier = Modifier.size(32.dp))
                Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.size(32.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SwitchPicture() {
    Picture {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.floating_guide_switch), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = true,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
            )
        }
    }
}
