package com.vlc.gtools

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {
    private val binderOk = Shizuku.OnBinderReceivedListener { Adb.refresh(this) }
    private val binderDead = Shizuku.OnBinderDeadListener { Adb.refresh(this) }
    private val permResult = Shizuku.OnRequestPermissionResultListener { _, r ->
        Adb.toast(this, if (r == android.content.pm.PackageManager.PERMISSION_GRANTED) "Access granted" else "Access denied")
        Adb.refresh(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addBinderReceivedListenerSticky(binderOk)
        Shizuku.addBinderDeadListener(binderDead)
        Shizuku.addRequestPermissionResultListener(permResult)
        setContent {
            val vm: VM = viewModel()
            Root(vm)
        }
    }

    override fun onResume() {
        super.onResume()
        Adb.refresh(this)
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(binderOk)
        Shizuku.removeBinderDeadListener(binderDead)
        Shizuku.removeRequestPermissionResultListener(permResult)
        super.onDestroy()
    }
}

@Composable
fun Root(vm: VM) {
    var started by remember { mutableStateOf(false) }
    ShizukuDialog()
    LaunchedEffect(vm.connected) { if (vm.connected) { vm.refresh(); vm.loadGames() } }
    Crossfade(targetState = started, animationSpec = tween(450), label = "root") { s ->
        if (!s) Splash { started = true } else MainScaffold(vm)
    }
    BoostCinematic(vm)
}

@Composable
fun Scroll(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { content() }
}

@Composable
fun MainScaffold(vm: VM) {
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf("HOME", "GAMESPACE", "TUNING", "FEATURES", "TOOLS", "SETTINGS")
    Row(
        Modifier.fillMaxSize().glassBackdrop().statusBarsPadding().navigationBarsPadding().padding(12.dp)
    ) {
        Column(
            Modifier.width(132.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HeaderBar(vm)
            Spacer(Modifier.height(4.dp))
            tabs.forEachIndexed { i, n -> Chip(n, tab == i, Modifier.fillMaxWidth()) { tab = i } }
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f).fillMaxHeight()) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val fwd = targetState > initialState
                    (slideInVertically(tween(280, easing = FastOutSlowInEasing)) { if (fwd) 60 else -60 } + fadeIn(tween(280))) togetherWith
                        (slideOutVertically(tween(220)) { if (fwd) -60 else 60 } + fadeOut(tween(180)))
                },
                label = "tab"
            ) { i ->
                when (i) {
                    0 -> Scroll { Home(vm) }
                    1 -> GameSpace(vm)
                    2 -> Scroll { Tuning(vm) }
                    3 -> Scroll { Features(vm) }
                    4 -> Scroll { Tools(vm) }
                    else -> Scroll { SettingsTab(vm) }
                }
            }
        }
    }
}

@Composable
fun HeaderBar(vm: VM) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.Image(
                androidx.compose.ui.res.painterResource(R.drawable.ic_fg), null,
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                    .border(1.dp, GlassEdge, RoundedCornerShape(12.dp))
            )
            Spacer(Modifier.width(8.dp))
            T("VLC\nGTOOLS", 13, Txt, true)
        }
        T(if (vm.connected) "SHIZUKU ON" else "SHIZUKU OFF", 10, if (vm.connected) Good else Muted, true)
        Pill(if (SmartPanelService.running) "PANEL ON" else "PANEL OFF", if (SmartPanelService.running) Good else Muted) {
            if (Settings.canDrawOverlays(ctx)) {
                if (SmartPanelService.running) ctx.stopService(Intent(ctx, SmartPanelService::class.java))
                else ctx.startService(Intent(ctx, SmartPanelService::class.java))
            } else {
                ctx.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }
}

/* ---------- Tabs ---------- */

@Composable
fun Home(vm: VM) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Panel(Modifier.fillMaxWidth(), "QUICK BOOST", accent = true) {
                T("Target: ${vm.pkg}", 11, Muted)
                T("${vm.fps} FPS  |  scale ${vm.ds}", 12, Txt, true)
                Btn(if (vm.busy) "WORKING..." else "BOOST + LAUNCH", vm.connected && !vm.busy, Modifier.fillMaxWidth()) { vm.boost() }
                Btn("RESTORE", vm.connected && !vm.busy, Modifier.fillMaxWidth()) { vm.restore() }
                if (!vm.connected) T("Enable Shizuku in SETTINGS to start tweaking.", 11, Muted)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Metric("TEMP", vm.temp, Modifier.weight(1f))
                Metric("BATT", vm.batt, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Metric("RAM FREE", vm.ram, Modifier.weight(1f))
                Metric("GAME", vm.running, Modifier.weight(1f))
            }
            Panel(Modifier.fillMaxWidth(), "LOG") {
                vm.logs.takeLast(6).forEach { T(it, 11, Txt) }
            }
        }
    }
}

@Composable
fun Tuning(vm: VM) {
    Panel(Modifier.fillMaxWidth(), "TUNING") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            T("FPS target (used by BOOST) — for ${vm.pkg}", 12, Accent, true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30, 45, 60, 90).forEach { Chip("$it", vm.fps == it) { vm.chooseFps(it) } }
            }
            T("Resolution scale (applies on game restart)", 12, Accent, true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1.0f, 0.9f, 0.8f, 0.7f, 0.6f, 0.5f).forEach { Chip("$it", vm.ds == it) { vm.chooseDs(it) } }
            }
            T("Game renderer (changes graphics driver for this game)", 12, Accent, true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("default" to "DEFAULT", "gl" to "OPENGL", "angle" to "ANGLE/VULKAN").forEach { (k, n) ->
                    Chip(n, vm.render == k) { vm.chooseRender(k) }
                }
            }
            T("If the game crashes or glitches, pick DEFAULT and press RESTORE.", 11, Muted)
            Btn("DETECT PHONE GPU SUPPORT", vm.connected && !vm.busy) { vm.detectGpu() }
            vm.gpu.forEach { T(it, 11, Txt) }
            T("Current: ${vm.fps} FPS, scale ${vm.ds}, renderer ${vm.render}", 12, Txt)
        }
    }
}

@Composable
fun Features(vm: VM) {
    Panel(Modifier.fillMaxWidth(), "FEATURES (dim = off, red = on)") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FEATURES.forEach { (k, name, desc) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.width(200.dp)) { Chip(name, vm.feats[k] == true, Modifier.fillMaxWidth()) { vm.toggle(k) } }
                    T(desc, 11, Muted)
                }
            }
        }
    }
}

@Composable
fun Tools(vm: VM) {
    val ok = vm.connected && !vm.busy
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(Modifier.fillMaxWidth(), "BOOST TOOLS") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("CLEAN RAM + CACHE", ok, Modifier.fillMaxWidth()) { vm.cleanNow() }
                Btn("COMPILE GAME (speed)", ok, Modifier.fillMaxWidth()) { vm.compileGame() }
                Btn("JANKY FRAMES REPORT", ok, Modifier.fillMaxWidth()) { vm.jank() }
            }
        }
        Panel(Modifier.fillMaxWidth(), "FIX / RESTORE") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("RESTORE EVERYTHING", ok, Modifier.fillMaxWidth()) { vm.restore() }
                Btn("FIX ANIMATIONS (1.0)", ok, Modifier.fillMaxWidth()) { vm.fixAnim() }
                Btn("RESET GAME MODE", ok, Modifier.fillMaxWidth()) { vm.gameReset() }
                Spacer(Modifier.height(4.dp))
                T("LOG", 11, Accent, true)
                vm.logs.takeLast(6).forEach { T(it, 11, Txt) }
            }
        }
    }
}

@Composable
fun SettingsTab(vm: VM) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(Modifier.fillMaxWidth(), "SETTINGS") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                T(
                    when (Adb.state) {
                        SState.READY -> "Shizuku: READY"
                        SState.NO_PERMISSION -> "Shizuku: running, access not granted"
                        SState.NOT_RUNNING -> "Shizuku: installed, not running"
                        SState.NOT_INSTALLED -> "Shizuku: not installed"
                    }, 13, Txt, true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn("OPEN SHIZUKU", Adb.state != SState.NOT_INSTALLED) { openShizuku(ctx) }
                    Btn("GRANT ACCESS", Adb.state == SState.NO_PERMISSION) { Adb.requestPermission(ctx) }
                    Btn("RECHECK", true) { Adb.refresh(ctx) }
                }
                Btn("DOWNLOAD SHIZUKU (GitHub)", true) { openUrl(ctx, "https://github.com/RikkaApps/Shizuku/releases") }
                Spacer(Modifier.height(4.dp))
                T("SMART PANEL (display over other apps)", 12, Accent, true)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pill(if (SmartPanelService.running) "PANEL: ON" else "PANEL: OFF", if (SmartPanelService.running) Good else Muted) {
                        if (Settings.canDrawOverlays(ctx)) {
                            if (SmartPanelService.running) ctx.stopService(Intent(ctx, SmartPanelService::class.java))
                            else ctx.startService(Intent(ctx, SmartPanelService::class.java))
                        } else {
                            ctx.startActivity(
                                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                    T("floating stats + quick tweaks over the game", 11, Muted)
                }
                Spacer(Modifier.height(4.dp))
                T("Options", 12, Accent, true)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.width(230.dp)) { Chip("Restore before boost", vm.restoreFirst, Modifier.fillMaxWidth()) { vm.toggleRestoreFirst() } }
                    T("clean slate on every boost", 11, Muted)
                }
                T("VLC TWEAKS 0.4-beta (GameSpace edition)", 11, Muted)
            }
        }
        Panel(Modifier.fillMaxWidth(), "ABOUT") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                T("Developer: @VLC_TWEAKS", 12, Txt, true)
                T("Helper: CLD_TWEAKS", 12, Txt)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn("TELEGRAM UPDATES", true) { openUrl(ctx, "https://t.me/Gamevirtual0") }
                    Btn("DEVELOPER", true) { openUrl(ctx, "https://t.me/VLC_TWEAKS") }
                }
            }
        }
    }
}
