package com.sonic.dialer2.island

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.telecom.Call
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.sonic.dialer2.DialerApplication
import com.sonic.dialer2.telecom.CallStateRepository
import kotlinx.coroutines.delay

/**
 * Optional floating Dynamic Island overlay window shown over games/apps ONLY when:
 *   1. User explicitly granted SYSTEM_ALERT_WINDOW (Display over other apps), AND
 *   2. Active call presentation policy resolves to DYNAMIC_ISLAND.
 * Dismissing the overlay hides only the pill — never disconnects the call.
 */
class DynamicIslandOverlayService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)
    private var windowManager: WindowManager? = null
    private var overlayView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        attachOverlay()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_HIDE || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun attachOverlay() {
        val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm
        val app = application as DialerApplication

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 28
        }
        layoutParams = params

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@DynamicIslandOverlayService)
            setViewTreeViewModelStoreOwner(this@DynamicIslandOverlayService)
            setViewTreeSavedStateRegistryOwner(this@DynamicIslandOverlayService)
            setContent {
                val call by CallStateRepository.primaryCall.collectAsState()
                val cfg by app.layoutStorage.config.collectAsState()
                val islandCfg = cfg.dynamicIsland
                var expanded by remember(islandCfg.startExpandedOnIncoming) {
                    mutableStateOf(islandCfg.startExpandedOnIncoming)
                }
                var elapsedSec by remember { mutableLongStateOf(0L) }

                LaunchedEffect(call) {
                    if (call == null) {
                        stopSelf()
                    }
                }
                LaunchedEffect(call?.state, call?.connectTimeMillis) {
                    while (call?.state == Call.STATE_ACTIVE) {
                        val start = call?.connectTimeMillis ?: 0L
                        elapsedSec = if (start > 0L) (System.currentTimeMillis() - start) / 1000L else elapsedSec + 1L
                        delay(1000L)
                    }
                }

                val snap = call ?: return@setContent
                val phase = when (snap.state) {
                    Call.STATE_RINGING -> IslandCallPhase.INCOMING
                    Call.STATE_DIALING, Call.STATE_CONNECTING -> IslandCallPhase.OUTGOING
                    else -> IslandCallPhase.ONGOING
                }
                val h = elapsedSec / 3600L
                val m = (elapsedSec % 3600L) / 60L
                val s = elapsedSec % 60L
                val timer = if (h > 0L) "%02d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)

                DynamicIslandPill(
                    config = islandCfg,
                    callerName = snap.displayName,
                    phoneNumber = snap.number,
                    statusText = when (phase) {
                        IslandCallPhase.INCOMING -> "Incoming call"
                        IslandCallPhase.OUTGOING -> "Calling..."
                        IslandCallPhase.ONGOING -> "Connected"
                    },
                    simBadgeText = snap.simLabel,
                    durationText = timer,
                    phase = phase,
                    expanded = expanded,
                    isMuted = snap.isMuted,
                    isSpeakerOn = snap.isSpeakerOn,
                    reducedMotion = cfg.reducedMotion || cfg.lowPerformanceMode,
                    draggable = true,
                    onToggleExpanded = { expanded = !expanded },
                    onDragOffset = { dx, dy ->
                        val lp = layoutParams ?: return@DynamicIslandPill
                        lp.x = (lp.x + dx.roundToInt()).coerceIn(-280, 280)
                        lp.y = (lp.y + dy.roundToInt()).coerceIn(12, 900)
                        runCatching { wm.updateViewLayout(this@apply, lp) }
                    },
                    onAnswer = { CallStateRepository.answer() },
                    onDecline = {
                        CallStateRepository.reject()
                        stopSelf()
                    },
                    onEnd = {
                        CallStateRepository.disconnect()
                        stopSelf()
                    },
                    onToggleMute = { CallStateRepository.toggleMute() },
                    onToggleSpeaker = { CallStateRepository.toggleSpeaker() },
                    onDismissPopup = {
                        // Dismiss hides only the Island popup — call stays alive in notification shade!
                        stopSelf()
                    }
                )
            }
        }
        overlayView = view
        runCatching { wm.addView(view, params) }.onFailure { stopSelf() }
    }

    override fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        overlayView?.let { v -> runCatching { windowManager?.removeView(v) } }
        overlayView = null
        store.clear()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }

    companion object {
        const val ACTION_SHOW = "com.sonic.dialer2.island.SHOW"
        const val ACTION_HIDE = "com.sonic.dialer2.island.HIDE"

        fun showIfPermitted(context: Context): Boolean {
            if (!Settings.canDrawOverlays(context)) return false
            val intent = Intent(context, DynamicIslandOverlayService::class.java).apply {
                action = ACTION_SHOW
            }
            return runCatching { context.startService(intent); true }.getOrDefault(false)
        }

        fun hide(context: Context) {
            runCatching {
                context.stopService(Intent(context, DynamicIslandOverlayService::class.java))
            }
        }
    }
}
