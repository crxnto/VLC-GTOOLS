package com.vlc.gtools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class GameEntry(val pkg: String, val name: String)

@Composable
fun GameCard(
    name: String, pkg: String, fps: Int, selected: Boolean, defaultBuiltIn: Boolean,
    onSelect: () -> Unit, onLaunch: () -> Unit, onRemove: (() -> Unit)? = null
) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) Brush.horizontalGradient(listOf(Color(0x33FF3B3B), Panel2)) else Brush.horizontalGradient(listOf(PanelC, Panel2)))
            .border(1.dp, if (selected) Accent else Line, RoundedCornerShape(16.dp))
            .clickable { onSelect() }
            .padding(14.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(name, color = Txt, fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    T(pkg, 10, Muted)
                }
                Pill("$fps FPS", if (selected) Accent else Muted) {}
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("BOOST + PLAY", Accent) { onLaunch() }
                if (onRemove != null) Pill("REMOVE", Color(0xFFFF6B6B)) { onRemove() }
            }
        }
    }
}

@Composable
fun GameSpace(vm: VM) {
    var picker by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf<GameEntry?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(Modifier.fillMaxWidth(), "GAMESPACE", accent = true) {
            T("Your game library. Pick a game, boost it, and it launches with your tweaks.", 11, Muted)
            Btn(if (vm.busy) "WORKING..." else "BOOST + LAUNCH SELECTED", vm.connected && !vm.busy, Modifier.fillMaxWidth()) { vm.boost() }
            Btn("RESTORE SELECTED", vm.connected && !vm.busy, Modifier.fillMaxWidth()) { vm.restore() }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn("ADD GAME +", true, Modifier.weight(1f)) { vm.loadInstalled(); picker = true }
            Pill("REFRESH LIBRARY", Muted) { vm.loadGames() }
        }
        Text("LIBRARY (${vm.games.size})", color = Muted, fontSize = 11.sp, fontFamily = Mono, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        vm.games.forEach { g ->
            GameCard(
                name = g.name, pkg = g.pkg,
                fps = vm.profileFps(g.pkg),
                selected = vm.pkg == g.pkg,
                defaultBuiltIn = GAME_PKGS.any { it.first == g.pkg },
                onSelect = { vm.choosePkg(g.pkg) },
                onLaunch = { vm.boost() },
                onRemove = if (GAME_PKGS.any { it.first == g.pkg }) null else { { confirmRemove = g } }
            )
        }
        if (vm.games.isEmpty()) Panel(Modifier.fillMaxWidth()) { T("No games yet. Tap ADD GAME + to add one.", 11, Muted) }
    }
    if (picker) AppPickerDialog(
        apps = vm.installed,
        query = vm.query,
        onQuery = { vm.query = it },
        onPick = { vm.addGame(it); picker = false },
        onDismiss = { picker = false }
    )
    confirmRemove?.let { g ->
        AlertDialog(
            onDismissRequest = { confirmRemove = null },
            containerColor = PanelC,
            title = { T("REMOVE ${g.name}?", 14, Txt, true) },
            text = { T("It stays installed on your phone — it is only removed from the VLC TWEAKS library.", 12, Txt) },
            confirmButton = { Btn("REMOVE", true) { vm.removeGame(g.pkg); confirmRemove = null } },
            dismissButton = { Pill("CANCEL", Muted) { confirmRemove = null } }
        )
    }
}

@Composable
fun AppPickerDialog(
    apps: List<GameEntry>, query: String, onQuery: (String) -> Unit,
    onPick: (GameEntry) -> Unit, onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelC,
        title = { T("ADD A GAME", 14, Txt, true) },
        text = {
            Column {
                Field(query, "search apps...", onQuery, Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                LazyColumn(Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val filtered = if (query.isBlank()) apps else apps.filter {
                        it.name.contains(query, true) || it.pkg.contains(query, true)
                    }
                    items(filtered.size) { i ->
                        val a = filtered[i]
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Panel2)
                                .clickable { onPick(a) }.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(a.name, color = Txt, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                T(a.pkg, 9, Muted, false)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { Pill("CLOSE", Muted) { onDismiss() } }
    )
}
