package com.vlc.gtools

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ---------- VLC TWEAKS theme (dark gamer, red glow) ---------- */

val Bg = Color(0xFF07090F)
val PanelC = Color(0xFF10141D)
val Panel2 = Color(0xFF161B26)
val Line = Color(0xFF232B3B)
val Txt = Color(0xFFE8ECF4)
val Muted = Color(0xFF7C8698)
val Accent = Color(0xFFFF3B3B)
val Accent2 = Color(0xFFFF7A5C)
val Good = Color(0xFF39D98A)
val Mono = FontFamily.Monospace

@Composable
fun Panel(modifier: Modifier = Modifier, title: String? = null, accent: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(PanelC, Panel2)))
            .border(1.dp, if (accent) Color(0x55FF3B3B) else Line, RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (title != null) Text(
                title.uppercase(), color = if (accent) Accent else Muted,
                fontSize = 11.sp, fontFamily = Mono, fontWeight = FontWeight.Bold, letterSpacing = 2.sp
            )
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
            .clip(RoundedCornerShape(12.dp))
            .background(if (on) Color(0x22FF3B3B) else Panel2)
            .border(1.dp, if (on) Accent else Line, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) { T(label, 11, if (on) Accent else Muted, true) }
}

@Composable
fun Btn(label: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (enabled) Brush.horizontalGradient(listOf(Accent, Accent2)) else Brush.horizontalGradient(listOf(Panel2, Panel2)))
            .border(1.dp, if (enabled) Color.Transparent else Line, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) { T(label, 13, if (enabled) Color(0xFF0B0E14) else Muted, true) }
}

@Composable
fun Pill(label: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, Line, RoundedCornerShape(50))
            .background(Panel2)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) { T(label, 11, color, true) }
}

@Composable
fun Field(value: String, hint: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(Panel2).border(1.dp, Line, RoundedCornerShape(12.dp)).padding(12.dp)) {
        if (value.isEmpty()) T(hint, 12, Muted)
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = TextStyle(color = Txt, fontSize = 14.sp, fontFamily = Mono),
            cursorBrush = SolidColor(Accent)
        )
    }
}

@Composable
fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(PanelC)
            .border(1.dp, Line, RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        Column {
            T(label, 10, Muted, true)
            Spacer(Modifier.height(4.dp))
            T(value, 13, Txt, true)
        }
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
            body = "VLC TWEAKS needs Shizuku to run its commands. Install Shizuku, start it, then come back."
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
            title = "ALLOW VLC TWEAKS"
            body = "Shizuku is running. Give VLC TWEAKS permission to use it."
            action = "GRANT ACCESS"
            onAction = { Adb.requestPermission(ctx) }
        }
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { dismissed = true },
        containerColor = PanelC,
        title = { T(title, 15, Txt, true) },
        text = { T(body, 12, Txt) },
        confirmButton = { Btn(action, true) { onAction() } },
        dismissButton = { Pill("LATER", Muted) { dismissed = true } }
    )
}

/* ---------- Splash intro ---------- */

@Composable
fun Splash(onDone: () -> Unit) {
    var t by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        animate(0f, 1f, animationSpec = tween(1400, easing = FastOutSlowInEasing)) { v, _ -> t = v }
        onDone()
    }
    val scale by animateFloatAsState(
        targetValue = if (t < 0.15f) 0.72f else 1f,
        animationSpec = tween(600, easing = FastOutSlowInEasing), label = "scale"
    )
    val alpha = if (t > 0.85f) ((1f - t) / 0.15f).coerceIn(0f, 1f) else 1f
    Box(Modifier.fillMaxSize().background(Bg), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer { this.alpha = alpha; scaleX = scale; scaleY = scale }
        ) {
            Box(
                Modifier.size(96.dp).clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(Accent, Accent2))),
                contentAlignment = Alignment.Center
            ) { Text("VT", color = Color(0xFF0B0E14), fontSize = 34.sp, fontWeight = FontWeight.Black) }
            Spacer(Modifier.height(18.dp))
            Text("VLC TWEAKS", color = Txt, fontSize = 26.sp, fontFamily = Mono, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
            Spacer(Modifier.height(6.dp))
            T("GAME PERFORMANCE SUITE", 11, Muted)
            Spacer(Modifier.height(28.dp))
            Box(Modifier.width(190.dp).height(4.dp).clip(RoundedCornerShape(50)).background(Line)) {
                Box(
                    Modifier.fillMaxWidth(t.coerceIn(0f, 1f)).fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(Accent, Accent2)))
                )
            }
        }
    }
}

/* ---------- Boost / launch cinematic (GameSpace style) ---------- */

@Composable
fun BoostCinematic(vm: VM) {
    var visible by remember { mutableStateOf(false) }
    var launching by remember { mutableStateOf(false) }
    LaunchedEffect(vm.cine) {
        when {
            vm.cine -> { visible = true; launching = false }
            visible -> { launching = true; kotlinx.coroutines.delay(900); visible = false }
        }
    }
    if (!visible) return
    val inf = rememberInfiniteTransition(label = "cine")
    val pulse by inf.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "pulse"
    )
    val rot by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "rot")
    val gameName = (vm.games.firstOrNull { it.pkg == vm.pkg }?.name
        ?: GAME_PKGS.firstOrNull { it.first == vm.pkg }?.second ?: vm.pkg)
    Box(Modifier.fillMaxSize().background(Color(0xEE05070C)), contentAlignment = Alignment.Center) {
        Box(Modifier.size(230.dp).graphicsLayer { rotationZ = rot }, contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(50)).border(1.dp, Color(0x33FF3B3B), RoundedCornerShape(50)))
            Box(
                Modifier.fillMaxSize().padding(30.dp).clip(RoundedCornerShape(50))
                    .border(2.dp, Accent, RoundedCornerShape(50))
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            T(if (launching) "LAUNCHING" else "APPLYING TWEAKS", 12, Accent, true)
            Spacer(Modifier.height(10.dp))
            T(gameName, 20, Txt, true)
            Spacer(Modifier.height(26.dp))
            Box(
                Modifier.size(14.dp).clip(RoundedCornerShape(50))
                    .graphicsLayer { alpha = 0.35f + 0.65f * pulse }.background(Accent)
            )
            if (!launching) {
                Spacer(Modifier.height(28.dp))
                Box(Modifier.width(220.dp).height(4.dp).clip(RoundedCornerShape(50)).background(Line)) {
                    Box(
                        Modifier.fillMaxWidth((0.25f + 0.75f * pulse).coerceIn(0f, 1f)).fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(listOf(Accent, Accent2)))
                    )
                }
            }
        }
    }
}
