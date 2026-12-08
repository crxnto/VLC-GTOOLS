package com.vlc.gtools

import android.annotation.SuppressLint
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Floating Smart Panel shown over other apps (games) with SYSTEM_ALERT_WINDOW. */
class SmartPanelService : Service() {

    companion object {
        var running by mutableStateOf(false)
        const val COLLAPSED = 0
        const val EXPANDED = 1
    }

    /** Minimal lifecycle + savedstate owner so Compose can run in an overlay window. */
    private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner {
        private val reg = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = reg
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
        fun create() { saved.performRestore(null); reg.handleLifecycleEvent(Lifecycle.Event.ON_CREATE) }
        fun destroy() { reg.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY) }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var wm: WindowManager
    private var root: ComposeView? = null
    private var owner: OverlayOwner? = null
    private val main = Handler(Looper.getMainLooper())
    private var mode by mutableStateOf(COLLAPSED)
    private var statTemp by mutableStateOf("--")
    private var statRam by mutableStateOf("--")
    private var statBatt by mutableStateOf("--")

    private val ticker = object : Runnable {
        override fun run() {
            val pkg = prefs().getString("pkg", GAME_PKGS[0].first) ?: GAME_PKGS[0].first
            scope.launch {
                try {
                    val s = Engine(prefs()) { }.stats(pkg)
                    main.post {
                        statTemp = s.temp?.let { "$it°C" } ?: "--"
                        statRam = s.ramMb?.let { "$it MB" } ?: "--"
                        statBatt = s.level?.let { "$it%" } ?: "--"
                    }
                } catch (_: Throwable) {}
            }
            main.postDelayed(this, 4000)
        }
    }

    private fun prefs() = getSharedPreferences("gtools", 0)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = true
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        owner = OverlayOwner().apply { create() }
        root = ComposeView(this).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent { PanelOverlay() }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24; y = 180
        }
        wm.addView(root, params)
        attachDrag(params)
        main.postDelayed(ticker, 1000)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDrag(params: WindowManager.LayoutParams) {
        val v = root ?: return
        var downX = 0f; var downY = 0f; var px = 0; var py = 0; var moved = false
        v.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; px = params.x; py = params.y; moved = false; true }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - downX).toInt(); val dy = (e.rawY - downY).toInt()
                    if (Math.abs(dx) > 8 || Math.abs(dy) > 8) {
                        moved = true
                        params.x = px + dx; params.y = py + dy
                        try { wm.updateViewLayout(v, params) } catch (_: Throwable) {}
                    }
                    true
                }
                MotionEvent.ACTION_UP -> { if (!moved) toggle(); true }
                else -> false
            }
        }
    }

    private fun toggle() {
        mode = if (mode == COLLAPSED) EXPANDED else COLLAPSED
    }

    private fun runSh(cmd: String, log: String? = null) {
        scope.launch {
            try { Adb.sh(cmd); if (log != null) Adb.say(log) } catch (_: Throwable) {}
        }
    }

    private fun boost() {
        val pkg = prefs().getString("pkg", GAME_PKGS[0].first) ?: GAME_PKGS[0].first
        val fps = prefs().getInt("fps_$pkg", 60)
        val ds = String.format(java.util.Locale.US, "%.2f", prefs().getFloat("ds_$pkg", 0.7f))
        runSh("cmd game set --mode performance --downscale $ds --fps $fps $pkg")
        runSh("settings put system peak_refresh_rate $fps.0")
        runSh("cmd package compile -m speed-profile -f $pkg", "Smart panel boost applied")
    }

    private fun launchGame() {
        val pkg = prefs().getString("pkg", GAME_PKGS[0].first) ?: GAME_PKGS[0].first
        runSh("monkey -p $pkg -c android.intent.category.LAUNCHER 1", "Launched $pkg")
    }

    override fun onDestroy() {
        running = false
        main.removeCallbacks(ticker)
        try { root?.let { wm.removeView(it) } } catch (_: Throwable) {}
        root = null
        owner?.destroy()
        owner = null
        scope.cancel()
        super.onDestroy()
    }

    @Composable
    private fun PanelOverlay() {
        if (mode == COLLAPSED) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Brush.linearGradient(listOf(Color(0xFF10141D), Color(0xFF161B26))))
                    .border(1.dp, Accent, RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("VT", color = Accent, fontSize = 15.sp, fontWeight = FontWeight.Black)
            }
        } else {
            Column(
                Modifier
                    .padding(4.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xF010141D))
                    .border(1.dp, Accent, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("SMART PANEL", color = Accent, fontSize = 11.sp, fontFamily = Mono, fontWeight = FontWeight.Bold)
                    Box(Modifier.weight(1f))
                    Text("—", color = Muted, fontSize = 13.sp, modifier = Modifier.clickable { toggle() }.padding(4.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniStat("TEMP", statTemp, Modifier.weight(1f))
                    MiniStat("BATT", statBatt, Modifier.weight(1f))
                    MiniStat("RAM", statRam, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniBtn("BOOST", Accent, Modifier.weight(1f)) { boost() }
                    MiniBtn("PLAY", Color(0xFF39D98A), Modifier.weight(1f)) { launchGame() }
                    MiniBtn("RAM", Color(0xFF9AA6BF), Modifier.weight(1f)) { runSh("pm trim-caches 2000M; am kill-all", "RAM cleaned") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniBtn("DND", Color(0xFF9AA6BF), Modifier.weight(1f)) { runSh("cmd notification set_dnd on", "DND on") }
                    MiniBtn("ANIM OFF", Color(0xFF9AA6BF), Modifier.weight(1f)) {
                        runSh("settings put global window_animation_scale 0; settings put global transition_animation_scale 0; settings put global animator_duration_scale 0", "Animations off")
                    }
                    MiniBtn("CLOSE", Color(0xFFFF6B6B), Modifier.weight(1f)) { stopSelf() }
                }
            }
        }
    }

    @Composable
    private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
        Box(
            modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF161B26))
                .border(1.dp, Color(0xFF232B3B), RoundedCornerShape(12.dp))
                .padding(8.dp)
        ) {
            Column {
                Text(label, color = Muted, fontSize = 8.sp, fontFamily = Mono, fontWeight = FontWeight.Bold)
                Text(value, color = Color(0xFFE8ECF4), fontSize = 12.sp, fontFamily = Mono, fontWeight = FontWeight.Bold)
            }
        }
    }

    @Composable
    private fun MiniBtn(label: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
        Box(
            modifier
                .clip(RoundedCornerShape(10.dp))
                .background(color.copy(alpha = 0.15f))
                .border(1.dp, color, RoundedCornerShape(10.dp))
                .clickable { onClick() }
                .padding(vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) { Text(label, color = color, fontSize = 10.sp, fontFamily = Mono, fontWeight = FontWeight.Bold) }
    }
}
