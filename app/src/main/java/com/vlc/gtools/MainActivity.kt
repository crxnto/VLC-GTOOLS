package com.vlc.gtools

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import rikka.shizuku.Shizuku

// Futuristic neon palette
val Bg = Color(0xFF070B12)
val Card1 = Color(0xFF101826)
val Card2 = Color(0xFF0C1220)
val Line = Color(0x2E00E5FF)
val Ink = Color(0xFF00E5FF)
val Txt = Color(0xFFE6F1FF)
val Muted = Color(0xFF7C8AA5)
val Accent = Color(0xFF7C4DFF)
val Mono = FontFamily.Monospace

private val NeonGrad = Brush.horizontalGradient(listOf(Color(0xFF00E5FF), Color(0xFF7C4DFF)))
private val CardGrad = Brush.verticalGradient(listOf(Card1, Card2))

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
fun Panel(modifier: Modifier = Modifier, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, Line, RoundedCornerShape(18.dp))
            .background(CardGrad)
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.width(3.dp).height(14.dp).background(NeonGrad, RoundedCornerShape(2.dp)))
                    T(title.uppercase(), 12, Ink, bold = true)
                }
            }
            content()
        }
    }
}

@Composable
fun T(s: String, size: Int = 12, color: Color = Txt, bold: Boolean = false) {
    Text(s, color = color, fontSize = size.sp, fontFamily = Mono, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
}

@Composable
fun Chip(label: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(999.dp))
            .border(
                1.dp,
                if (on) Color.Transparent else Line,
                RoundedCornerShape(999.dp)
            )
            .background(if (on) NeonGrad else Card2)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) { T(label, 12, if (on) Color(0xFF06121F) else Muted, true) }
}

@Composable
fun Btn(label: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (enabled) NeonGrad else Brush.horizontalGradient(listOf(Card2, Card2)))
            .border(1.dp, if (enabled) Color.Transparent else Line, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) { T(label, 14, if (enabled) Color(0xFF06121F) else Muted, true) }
}

@Composable
fun Field(value: String, hint: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, Line, RoundedCornerShape(12.dp))
            .background(Card2)
            .padding(10.dp)
    ) {
        if (value.isEmpty()) T(hint, 12, Muted)
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = TextStyle(color = Txt, fontSize = 14.sp, fontFamily = Mono),
            cursorBrush = SolidColor(Ink)
        )
    }
}

fun openUrl(ctx: android.content.Context, url: String) {
    try {
        ctx.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Throwable) {}
}

fun openShizuku(ctx: android.content.Context) {
    val i = ctx.packageManager.getLaunchIntentForPackage(SHIZUKU_PKG)
    if (i != null) ctx.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
fun ShizukuDialog() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val st = Adb.state
    var dismissed by remember(st) { mutableStateOf(false) }
    if (st == SState.READY || dismissed) return
    val title: String
    val body: String
    val action: String
    val onAction: () -> Unit
    when (st) {
        SState.NOT_INSTALLED -> {
            title = "SHIZUKU NOT FOUND"
            body = "VLC GTOOLS needs Shizuku to run its commands. Install Shizuku, start it, then come back."
            action = "INSTALL SHIZUKU"
            onAction = { openUrl(ctx, "https://play.google.com/store/apps/details?id=$SHIZUKU_PKG") }
        }
        SState.NOT_RUNNING -> {
            title = "SHIZUKU IS OFF"
            body = "Open Shizuku and start it (Wireless debugging or root). Then return to this app."
            action = "OPEN SHIZUKU"
            onAction = { openShizuku(ctx) }
        }
        else -> {
            title = "ALLOW VLC GTOOLS"
            body = "Shizuku is running. Give VLC GTOOLS permission to use it."
            action = "GRANT ACCESS"
            onAction = { Adb.requestPermission(ctx) }
        }
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { dismissed = true },
        containerColor = Card1,
        title = { T(title, 15, Ink, true) },
        text = { T(body, 12, Txt) },
        confirmButton = { Btn(action, true) { onAction() } },
        dismissButton = { Chip("LATER", false) { dismissed = true } }
    )
}

@Composable
fun Root(vm: VM) {
    var tab by remember { mutableStateOf(0) }
    ShizukuDialog()
    LaunchedEffect(vm.connected) { if (vm.connected) vm.refresh() }
    Row(
        Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding().padding(12.dp)
    ) {
        Column(
            Modifier.width(126.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            T("VLC", 20, Ink, true)
            T("GTOOLS", 20, Txt, true)
            Spacer(Modifier.height(4.dp))
            listOf("HOME", "TUNING", "FEATURES", "TOOLS", "SETTINGS").forEachIndexed { i, n ->
                Chip(n, tab == i, Modifier.fillMaxWidth()) { tab = i }
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.width(28.dp).height(2.dp).background(NeonGrad))
            T(if (vm.connected) "SHIZUKU: ON" else "SHIZUKU: OFF", 11, if (vm.connected) Ink else Color(0xFFFF5C7A), true)
            T("BETA 1", 11, Muted)
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f).fillMaxHeight()) {
            when (tab) {
                0 -> Home(vm)
                1 -> Tuning(vm)
                2 -> Features(vm)
                3 -> Tools(vm)
                else -> SettingsTab(vm)
            }
        }
    }
}

@Composable
fun Home(vm: VM) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(Modifier.weight(1f).fillMaxHeight(), "GAME") {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GAME_PKGS.forEach { (p, n) -> Chip(n, vm.pkg == p, Modifier.fillMaxWidth()) { vm.choosePkg(p) } }
                T("Target ${vm.fps} FPS  |  scale ${vm.ds}", 12, Muted)
                Btn(if (vm.busy) "WORKING..." else "BOOST + LAUNCH", vm.connected && !vm.busy, Modifier.fillMaxWidth()) { vm.boost() }
                Btn("RESTORE", vm.connected && !vm.busy, Modifier.fillMaxWidth()) { vm.restore() }
                if (!vm.connected) T("Shizuku not ready. See SETTINGS.", 11, Ink)
            }
        }
        Panel(Modifier.weight(1f).fillMaxHeight(), "MONITOR") {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                T("Temp     ${vm.temp}"); T("Battery  ${vm.batt}"); T("RAM      ${vm.ram}"); T("Game on  ${vm.running}")
                Btn("REFRESH", vm.connected && !vm.busy, Modifier.fillMaxWidth()) { vm.refresh() }
                T("LOG", 11, Ink, true)
                vm.logs.takeLast(10).forEach { T(it, 11, Muted) }
            }
        }
    }
}


@Composable
fun Tuning(vm: VM) {
    Panel(Modifier.fillMaxSize(), "TUNING") {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            T("FPS target (used by BOOST)", 12, Ink, true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30, 45, 60, 90).forEach { Chip("$it", vm.fps == it) { vm.chooseFps(it) } }
            }
            T("Resolution scale (applies on game restart)", 12, Ink, true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1.0f, 0.9f, 0.8f, 0.7f, 0.6f, 0.5f).forEach { Chip("$it", vm.ds == it) { vm.chooseDs(it) } }
            }
            T("Game renderer (changes graphics driver for this game)", 12, Ink, true)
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
    Panel(Modifier.fillMaxSize(), "FEATURES (dim = off, neon = on)") {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FEATURES.forEach { (k, name, desc) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Chip(name, vm.feats[k] == true, Modifier.width(190.dp)) { vm.toggle(k) }
                    T(desc, 11, Muted)
                }
            }
        }
    }
}


@Composable
fun Tools(vm: VM) {
    val ok = vm.connected && !vm.busy
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(Modifier.weight(1f).fillMaxHeight(), "BOOST TOOLS") {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("CLEAN RAM + CACHE", ok, Modifier.fillMaxWidth()) { vm.cleanNow() }
                Btn("COMPILE GAME (speed)", ok, Modifier.fillMaxWidth()) { vm.compileGame() }
                Btn("JANKY FRAMES REPORT", ok, Modifier.fillMaxWidth()) { vm.jank() }
            }
        }
        Panel(Modifier.weight(1f).fillMaxHeight(), "FIX / RESTORE") {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("RESTORE EVERYTHING", ok, Modifier.fillMaxWidth()) { vm.restore() }
                Btn("FIX ANIMATIONS (1.0)", ok, Modifier.fillMaxWidth()) { vm.fixAnim() }
                Btn("RESET GAME MODE", ok, Modifier.fillMaxWidth()) { vm.gameReset() }
                T("LOG", 11, Ink, true)
                vm.logs.takeLast(6).forEach { T(it, 11, Muted) }
            }
        }
    }
}

@Composable
fun SettingsTab(vm: VM) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Panel(Modifier.fillMaxSize(), "SETTINGS") {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            T("Options (dim = off, neon = on)", 12, Ink, true)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Chip("Restore before boost", vm.restoreFirst, Modifier.width(230.dp)) { vm.toggleRestoreFirst() }
                T("clean slate on every boost", 11, Muted)
            }
            T("VLC GTOOLS 0.4 beta 1", 11, Muted)
        }
    }
}
