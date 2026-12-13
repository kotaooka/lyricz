package io.github.kotaooka.lyricz.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.kotaooka.lyricz.LyriczApp
import io.github.kotaooka.lyricz.MainActivity
import io.github.kotaooka.lyricz.R
import io.github.kotaooka.lyricz.lyricsViewModelFactory
import io.github.kotaooka.lyricz.ui.LyricsViewModel
import io.github.kotaooka.lyricz.ui.theme.LyriczTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class OverlayService : LifecycleService(), SavedStateRegistryOwner, ViewModelStoreOwner {
    private val savedState = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry
    override val viewModelStore = ViewModelStore()

    private lateinit var windowManager: WindowManager
    private var view: ComposeView? = null
    private lateinit var params: WindowManager.LayoutParams

    override fun onCreate() {
        savedState.performAttach()
        savedState.performRestore(null)
        super.onCreate()
        windowManager = getSystemService(WindowManager::class.java)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_STOP || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification(),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
        )
        if (view == null) show()
        return START_NOT_STICKY
    }

    private fun show() {
        val app = application as LyriczApp
        val vm = ViewModelProvider(this, lyricsViewModelFactory(app))[LyricsViewModel::class.java]
        val metrics = resources.displayMetrics
        val margin = (12 * metrics.density).toInt()
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        params = WindowManager.LayoutParams(
            metrics.widthPixels - margin * 2,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = margin
            y = prefs.getInt(KEY_Y, (metrics.heightPixels * 0.12f).toInt())
        }
        val compose = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@OverlayService)
            setViewTreeSavedStateRegistryOwner(this@OverlayService)
            setViewTreeViewModelStoreOwner(this@OverlayService)
            setContent {
                LyriczTheme {
                    FloatingLyrics(
                        vm = vm,
                        settings = app.settings.settings,
                        onClose = { stopSelf() },
                        onOpen = { openApp() },
                        onDrag = ::moveBy,
                        onDragEnd = { prefs.edit().putInt(KEY_Y, params.y).apply() },
                    )
                }
            }
        }
        windowManager.addView(compose, params)
        view = compose
        _running.value = true
    }

    private fun moveBy(dy: Float) {
        val current = view ?: return
        val maxY = resources.displayMetrics.heightPixels - current.height
        params.y = (params.y + dy.toInt()).coerceIn(0, maxY.coerceAtLeast(0))
        windowManager.updateViewLayout(current, params)
    }

    private fun openApp() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
    }

    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.floating_channel), NotificationManager.IMPORTANCE_LOW))
        }
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, OverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(getString(R.string.floating_notification))
            .setContentIntent(open)
            .addAction(0, getString(R.string.floating_close), stop)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    override fun onDestroy() {
        view?.let { windowManager.removeView(it) }
        view = null
        viewModelStore.clear()
        _running.value = false
        super.onDestroy()
    }

    companion object {
        private const val ACTION_STOP = "io.github.kotaooka.lyricz.overlay.STOP"
        private const val CHANNEL = "floating"
        private const val NOTIFICATION_ID = 1
        private const val PREFS = "floating"
        private const val KEY_Y = "y"

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running.asStateFlow()

        fun toggle(context: Context) {
            if (_running.value) {
                context.startService(Intent(context, OverlayService::class.java).setAction(ACTION_STOP))
                return
            }
            if (!Settings.canDrawOverlays(context)) {
                Toast.makeText(context, R.string.floating_permission, Toast.LENGTH_LONG).show()
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                return
            }
            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(Intent(context, OverlayService::class.java))
            } else {
                context.startService(Intent(context, OverlayService::class.java))
            }
        }
    }
}
