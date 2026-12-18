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
import android.util.Log
import android.view.Gravity
import android.app.AppOpsManager
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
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
import io.github.kotaooka.lyricz.tile.LyricsTileService
import io.github.kotaooka.lyricz.ui.LyricsViewModel
import io.github.kotaooka.lyricz.ui.theme.LyriczTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class OverlayService : LifecycleService(), SavedStateRegistryOwner {
    private val savedState = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    private lateinit var windowManager: WindowManager
    private var view: ComposeView? = null
    private lateinit var params: WindowManager.LayoutParams

    override fun onCreate() {
        savedState.performAttach()
        savedState.performRestore(null)
        super.onCreate()
        windowManager = getSystemService(WindowManager::class.java)
        val app = application as LyriczApp
        app.shared.acquire()
        app.feed.refresh()
        appOps.startWatchingMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, packageName, permissionWatcher)
        lifecycleScope.launch { app.floating.windowShown.collect { applyShown(it) } }
    }

    private val appOps by lazy { getSystemService(AppOpsManager::class.java) }
    private val mainHandler = Handler(Looper.getMainLooper())
    private val checkPermission = Runnable { if (!Settings.canDrawOverlays(this)) stopSelf() }
    private val permissionWatcher = AppOpsManager.OnOpChangedListener { _, _ ->
        mainHandler.removeCallbacks(checkPermission)
        mainHandler.postDelayed(checkPermission, 500)
    }
    private var attached = false

    private fun applyShown(shown: Boolean) {
        val current = view ?: return
        if (shown) attach(current) else detach(current)
    }

    private fun attach(current: View) {
        if (attached) return
        try {
            windowManager.addView(current, params)
            attached = true
        } catch (e: RuntimeException) {
            Log.w("Lyricz", "floating window not shown", e)
            stopSelf()
        }
    }

    private fun detach(current: View) {
        if (!attached) return
        attached = false
        runCatching { windowManager.removeView(current) }
    }

    private fun margin() = (12 * resources.displayMetrics.density).toInt()

    private fun fitWidth() {
        params.width = resources.displayMetrics.widthPixels - 2 * margin()
        params.x = margin()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val current = view ?: return
        fitWidth()
        params.y = params.y.coerceIn(0, (resources.displayMetrics.heightPixels - current.height).coerceAtLeast(0))
        if (attached) windowManager.updateViewLayout(current, params)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_STOP) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification(),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
        )
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (view == null) show()
        return START_NOT_STICKY
    }

    private fun show() {
        val app = application as LyriczApp
        val vm = ViewModelProvider(app.shared, lyricsViewModelFactory(app))[LyricsViewModel::class.java]
        val metrics = resources.displayMetrics
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            y = prefs.getInt(KEY_Y, (metrics.heightPixels * 0.12f).toInt())
        }
        fitWidth()
        val compose = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@OverlayService)
            setViewTreeSavedStateRegistryOwner(this@OverlayService)
            setViewTreeViewModelStoreOwner(app.shared)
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
        view = compose
        _running.value = true
        LyricsTileService.refresh(this)
        applyShown(app.floating.windowShown.value)
    }

    private fun moveBy(dy: Float) {
        val current = view?.takeIf { attached } ?: return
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
        mainHandler.removeCallbacks(checkPermission)
        appOps.stopWatchingMode(permissionWatcher)
        view?.let(::detach)
        view = null
        (application as LyriczApp).shared.release()
        _running.value = false
        LyricsTileService.refresh(this)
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

        fun stop(context: Context) {
            context.startService(Intent(context, OverlayService::class.java).setAction(ACTION_STOP))
        }

        fun permissionIntent(context: Context): Intent =
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))

        fun startOnLeave(context: Context) {
            try {
                launch(context)
            } catch (e: IllegalStateException) {
                Log.w("Lyricz", "floating window not started", e)
            }
        }

        fun start(context: Context) {
            (context.applicationContext as LyriczApp).floating.claimed()
            launch(context)
        }

        private fun launch(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(Intent(context, OverlayService::class.java))
            } else {
                context.startService(Intent(context, OverlayService::class.java))
            }
        }
    }
}
