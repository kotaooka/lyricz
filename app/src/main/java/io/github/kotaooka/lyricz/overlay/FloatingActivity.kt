package io.github.kotaooka.lyricz.overlay

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import io.github.kotaooka.lyricz.ui.theme.LyriczTheme

class FloatingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val fresh = savedInstanceState == null
        setContent {
            LyriczTheme {
                val start = rememberFloatingStarter(onStarted = ::finish, onCancelled = ::finish, onIgnored = ::finish)
                LaunchedEffect(Unit) { if (fresh) start() }
            }
        }
    }
}
