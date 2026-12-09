package com.vlc.gtools

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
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
        fun create() {
            saved.performRestore(null)
            reg.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            reg.handleLifecycleEvent(Lifecycle.Event.ON_START)
            reg.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        fun destroy() {
            reg.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            reg.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            reg.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var wm: WindowManager
    private var root: ComposeView? = null
    private var owner: OverlayOwner? = null
    private var lp: WindowManager.LayoutParams? = null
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
        lp = params
        wm.addView(root, params)
        main.postDelayed(ticker, 1000)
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

    private fun moveBy(dx: Float, dy: Float) {
        val v = root ?: return
        val l = lp ?: return
        l.x += dx.toInt(); l.y += dy.toInt()
        try { wm.updateViewLayout(v, l) } catch (_: Throwable) {}
    }

    @Composable
    private fun PanelOverlay() {
        val drag = Modifier.pointerInput(Unit) {
            detectDragGestures { change, d -> change.consume(); moveBy(d.x, d.y) }
        }
        if (mode == COLLAPSED) {
            Box(
                Modifier
                    .size(58.dp)
                    .then(drag)
                    .clip(CircleShape)
                    .border(2.dp, GlassEdge, CircleShape)
                    .clickable { toggle() }
            ) {
                Image(painterResource(R.drawable.ic_fg), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        } else {
            val shape = RoundedCornerShape(22.dp)
            Box(
                Modifier
                    .width(286.dp)
                    .clip(shape)
                    .border(1.dp, GlassEdge, shape)
            ) {
                Image(
                    painterResource(R.drawable.ic_fg), null,
                    Modifier.matchParentSize(), contentScale = ContentScale.Crop
                )
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(listOf(Color(0xCC060A16), Color(0xE6060A16)))
                    )
                )
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = drag) {
                        Text("VLC GTOOLS", color = Accent, fontSize = 12.sp, fontFamily = Mono, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Box(Modifier.weight(1f))
                        Text("MINIMIZE", color = Muted, fontSize = 10.sp, fontFamily = Mono, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(50)).clickable { toggle() }.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniStat("TEMP", statTemp, Modifier.weight(1f))
                        MiniStat("BATT", statBatt, Modifier.weight(1f))
                        MiniStat("RAM", statRam, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniBtn("BOOST", Accent, Modifier.weight(1f)) { boost() }
                        MiniBtn("PLAY", Good, Modifier.weight(1f)) { launchGame() }
                        MiniBtn("CLEAN RAM", Accent2, Modifier.weight(1f)) { runSh("pm trim-caches 2000M; am kill-all", "RAM cleaned") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniBtn("DND", Color.White, Modifier.weight(1f)) { runSh("cmd notification set_dnd on", "DND on") }
                        MiniBtn("NO ANIM", Color.White, Modifier.weight(1f)) {
                            runSh("settings put global window_animation_scale 0; settings put global transition_animation_scale 0; settings put global animator_duration_scale 0", "Animations off")
                        }
                        MiniBtn("CLOSE", Color(0xFFFF6B6B), Modifier.weight(1f)) { stopSelf() }
                    }
                }
            }
        }
    }

    @Composable
    private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
        val shape = RoundedCornerShape(14.dp)
        Box(
            modifier
                .clip(shape)
                .background(GlassFill)
                .border(1.dp, GlassEdge, shape)
                .padding(horizontal = 8.dp, vertical = 7.dp)
        ) {
            Column {
                Text(label, color = Muted, fontSize = 8.sp, fontFamily = Mono, fontWeight = FontWeight.Bold)
                Text(value, color = Color.White, fontSize = 12.sp, fontFamily = Mono, fontWeight = FontWeight.Bold)
            }
        }
    }

    @Composable
    private fun MiniBtn(label: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
        val shape = RoundedCornerShape(14.dp)
        Box(
            modifier
                .clip(shape)
                .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.32f), color.copy(alpha = 0.10f))))
                .border(1.dp, color.copy(alpha = 0.8f), shape)
                .clickable { onClick() }
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) { Text(label, color = color, fontSize = 10.sp, fontFamily = Mono, fontWeight = FontWeight.Bold) }
    }
}
