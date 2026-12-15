package io.github.kotaooka.lyricz

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.kotaooka.lyricz.ui.LyricsScreen
import io.github.kotaooka.lyricz.ui.LyricsViewModel
import io.github.kotaooka.lyricz.ui.Screen
import io.github.kotaooka.lyricz.ui.SheetDrag
import io.github.kotaooka.lyricz.ui.SheetSettle
import io.github.kotaooka.lyricz.ui.theme.LyriczTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class SheetActivity : ComponentActivity() {
    override fun onStart() {
        super.onStart()
        (application as LyriczApp).floating.screenShown()
    }

    override fun onStop() {
        (application as LyriczApp).floating.screenHidden()
        super.onStop()
    }

    override fun onDestroy() {
        (application as LyriczApp).shared.release()
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as LyriczApp
        app.shared.acquire()
        setContent {
            LyriczTheme {
                val vm: LyricsViewModel = viewModel(viewModelStoreOwner = app.shared, factory = lyricsViewModelFactory(app))
                val state by vm.state.collectAsStateWithLifecycle()
                val settings by app.settings.settings.collectAsStateWithLifecycle()
                KeepScreenOn(settings.keepScreenOn && state.screen == Screen.Track)
                val scope = rememberCoroutineScope()
                var offset by remember { mutableFloatStateOf(0f) }
                var settleJob by remember { mutableStateOf<Job?>(null) }
                LaunchedEffect(Unit) { vm.checkTranslationTarget() }
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val density = LocalDensity.current
                    val fullPx = with(density) { maxHeight.toPx() }
                    val sheetPx = fullPx * 0.6f
                    val maxGrow = fullPx - sheetPx
                    val flingPx = with(density) { 400.dp.toPx() }
                    fun settle(velocity: Float) {
                        settleJob?.cancel()
                        settleJob = scope.launch {
                            when (SheetDrag.settle(offset, velocity, sheetPx, flingPx)) {
                                SheetSettle.Expand -> {
                                    animate(offset, -maxGrow, animationSpec = tween(200)) { value, _ -> offset = value }
                                    startActivity(Intent(this@SheetActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    finish()
                                    overrideTransitionNone()
                                }
                                SheetSettle.Dismiss -> {
                                    animate(offset, sheetPx, animationSpec = tween(200)) { value, _ -> offset = value }
                                    finish()
                                }
                                SheetSettle.Stay -> animate(offset, 0f, animationSpec = tween(250)) { value, _ -> offset = value }
                            }
                        }
                    }
                    val nested = remember(sheetPx, maxGrow, flingPx) {
                        object : NestedScrollConnection {
                            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                                if (source != NestedScrollSource.UserInput) return Offset.Zero
                                settleJob?.cancel()
                                val used = SheetDrag.beforeScroll(offset, available.y, maxGrow)
                                offset += used
                                return Offset(0f, used)
                            }

                            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                                if (source != NestedScrollSource.UserInput) return Offset.Zero
                                val used = SheetDrag.afterScroll(available.y)
                                offset += used
                                return Offset(0f, used)
                            }

                            override suspend fun onPreFling(available: Velocity): Velocity {
                                if (offset == 0f || settleJob?.isActive == true) return Velocity.Zero
                                settle(available.y)
                                return available
                            }
                        }
                    }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { finish() },
                    )
                    val grow = (-offset).coerceAtLeast(0f)
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .offset { IntOffset(0, offset.coerceAtLeast(0f).roundToInt()) }
                            .fillMaxWidth()
                            .height(with(density) { (sheetPx + grow).toDp() })
                            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                            .nestedScroll(nested)
                            .draggable(
                                orientation = Orientation.Vertical,
                                state = rememberDraggableState { delta -> offset = (offset + delta).coerceAtLeast(-maxGrow) },
                                onDragStarted = { settleJob?.cancel() },
                                onDragStopped = { velocity -> settle(velocity) },
                            )
                            .testTag("sheet"),
                    ) {
                        LyricsScreen(
                            state = state,
                            onRetry = vm::retry,
                            onToggleTranslation = vm::toggleTranslation,
                            onToggleSync = vm::toggleSync,
                            onControl = vm::control,
                            onSeek = vm::seekTo,
                            onSeekLine = vm::seekToLine,
                            onShiftOffset = vm::shiftOffset,
                            onResetOffset = vm::resetOffset,
                            onOpenSearch = vm::openSearch,
                            onSearch = vm::search,
                            onChoose = vm::choose,
                            onCloseSearch = vm::closeSearch,
                            onClearNotice = vm::clearNotice,
                            textSize = settings.textSize,
                            romanize = settings.romanize,
                            onFloatingStarted = ::finish,
                            onOpenSettings = {
                                startActivity(
                                    Intent(this@SheetActivity, MainActivity::class.java)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        .putExtra(EXTRA_OPEN_SETTINGS, true),
                                )
                                finish()
                            },
                            compact = true,
                        )
                        Box(
                            Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp)
                                .size(width = 40.dp, height = 4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)),
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        (application as LyriczApp).feed.refresh()
    }

    @Suppress("DEPRECATION")
    private fun overrideTransitionNone() {
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            overridePendingTransition(0, 0)
        }
    }
}
