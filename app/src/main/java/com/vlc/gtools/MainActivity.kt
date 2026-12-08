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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

val Bg = Color(0xFFFFEAD7)
val Wood1 = Color(0xFFA77B5A)
val Wood2 = Color(0xFF825E41)
val Ink = Color(0xFF2D241D)
val Txt = Color(0xFFE4D5C7)
val Muted = Color(0xFF9C8C7E)
val Accent = Color(0xFFD4AC8E)
val Mono = FontFamily.Monospace

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: VM = viewModel()
            Root(vm)
        }
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier
            .padding(end = 6.dp, bottom = 6.dp)
            .drawBehind {
                drawRect(Color(0x66000000), topLeft = Offset(6.dp.toPx(), 6.dp.toPx()), size = size)
            }
            .border(4.dp, Ink)
            .background(Brush.verticalGradient(listOf(Wood1, Wood2)))
            .padding(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) T(title, 13, Txt, bold = true)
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
            .border(3.dp, Ink)
            .background(if (on) Color.White else Ink)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) { T(label, 12, if (on) Ink else Muted, true) }
}

@Composable
fun Btn(label: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .border(4.dp, Ink)
            .background(if (enabled) Accent else Muted)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) { T(label, 14, Ink, true) }
}

@Composable
fun Field(value: String, hint: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.border(3.dp, Ink).background(Ink).padding(10.dp)) {
        if (value.isEmpty()) T(hint, 12, Muted)
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = TextStyle(color = Txt, fontSize = 14.sp, fontFamily = Mono),
            cursorBrush = SolidColor(Txt)
        )
    }
}

@Composable
fun Root(vm: VM) {
    var tab by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { vm.autoConnect() }
    Row(
        Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding().padding(10.dp)
    ) {
        Column(Modifier.width(118.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            T("VLC\nGTOOLS", 16, Ink, true)
            listOf("HOME", "TUNING", "FEATURES", "SETUP").forEachIndexed { i, n ->
                Chip(n, tab == i, Modifier.fillMaxWidth()) { tab = i }
            }
            Spacer(Modifier.weight(1f))
            T(if (vm.connected) "ADB: ON" else "ADB: OFF", 11, if (vm.connected) Ink else Color(0xFFB03A2E), true)
            T("BETA 1", 11, Ink)
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f).fillMaxHeight()) {
            when (tab) {
                0 -> Home(vm)
                1 -> Tuning(vm)
                2 -> Features(vm)
                else -> Setup(vm)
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
                T("Target ${vm.fps} FPS  |  scale ${vm.ds}", 12, Txt)
                Btn(if (vm.busy) "WORKING..." else "BOOST + LAUNCH", vm.connected && !vm.busy, Modifier.fillMaxWidth()) { vm.boost() }
                Btn("RESTORE", vm.connected && !vm.busy, Modifier.fillMaxWidth()) { vm.restore() }
                if (!vm.connected) T("Not connected. Go to SETUP.", 11, Accent)
            }
        }
        Panel(Modifier.weight(1f).fillMaxHeight(), "MONITOR") {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                T("Temp     ${vm.temp}"); T("Battery  ${vm.batt}"); T("RAM      ${vm.ram}"); T("Game on  ${vm.running}")
                Btn("REFRESH", vm.connected && !vm.busy, Modifier.fillMaxWidth()) { vm.refresh() }
                T("LOG", 11, Accent, true)
                vm.logs.takeLast(10).forEach { T(it, 11, Txt) }
            }
        }
    }
}

@Composable
fun Tuning(vm: VM) {
    Panel(Modifier.fillMaxSize(), "TUNING") {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            T("FPS target", 12, Accent, true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30, 45, 60, 90).forEach { Chip("$it", vm.fps == it) { vm.chooseFps(it) } }
            }
            T("Resolution scale (applies on game restart)", 12, Accent, true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1.0f, 0.9f, 0.8f, 0.7f, 0.6f, 0.5f).forEach { Chip("$it", vm.ds == it) { vm.chooseDs(it) } }
            }
            T("Tools", 12, Accent, true)
            Btn("FIX ANIMATIONS (set 1.0)", vm.connected && !vm.busy) { vm.fixAnim() }
        }
    }
}

@Composable
fun Features(vm: VM) {
    Panel(Modifier.fillMaxSize(), "FEATURES (dark = off, white = on)") {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FEATURES.forEach { (k, name, desc) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Chip(name, vm.feats[k] == true, Modifier.width(190.dp)) { vm.toggle(k) }
                    T(desc, 11, Txt)
                }
            }
        }
    }
}

@Composable
fun Setup(vm: VM) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(Modifier.weight(1f).fillMaxHeight(), "BUILT-IN ADB") {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                T(if (vm.connected) "Status: CONNECTED" else if (vm.needPair) "Status: PAIRING NEEDED" else "Status: NOT CONNECTED", 12, Txt, true)
                Btn("CONNECT", true, Modifier.fillMaxWidth()) { vm.autoConnect() }
                T("1. Turn on Wi-Fi\n2. Settings > Developer options > Wireless debugging ON\n3. Tap Pair device with pairing code\n4. Open this app in split-screen or floating window\n5. Tap FIND PORT, type the 6-digit code, tap PAIR", 11, Txt)
            }
        }
        Panel(Modifier.weight(1f).fillMaxHeight(), "PAIR") {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("FIND PORT", true, Modifier.fillMaxWidth()) { vm.findPairPort() }
                Field(vm.pairPort, "pairing port", { vm.pairPort = it.filter { c -> c.isDigit() } }, Modifier.fillMaxWidth())
                Field(vm.pairCode, "6-digit code", { vm.pairCode = it.filter { c -> c.isDigit() }.take(6) }, Modifier.fillMaxWidth())
                Btn("PAIR", true, Modifier.fillMaxWidth()) { vm.pair() }
                vm.logs.takeLast(4).forEach { T(it, 11, Accent) }
            }
        }
    }
}
