package com.vlc.gtools

import android.app.Application
import android.content.pm.ApplicationInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class VM(private val app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("gtools", 0)
    private val engine = Engine(prefs) { Adb.say(it) }

    val connected: Boolean get() = Adb.connected
    val logs get() = Adb.logs
    var busy by mutableStateOf(false)
    var cine by mutableStateOf(false)

    val games = androidx.compose.runtime.mutableStateListOf<GameEntry>()
    val installed = androidx.compose.runtime.mutableStateListOf<GameEntry>()
    var query by mutableStateOf("")

    var pkg by mutableStateOf(prefs.getString("pkg", GAME_PKGS[0].first) ?: GAME_PKGS[0].first)
    var fps by mutableStateOf(prefs.getInt("fps", 60))
    var ds by mutableStateOf(prefs.getFloat("ds", 0.7f))
    val feats = mutableStateMapOf<String, Boolean>().apply {
        for ((k, _, _) in FEATURES) put(k, prefs.getBoolean("f_$k", true))
    }

    var render by mutableStateOf(prefs.getString("render", "default") ?: "default")
    val gpu = androidx.compose.runtime.mutableStateListOf<String>()
    var restoreFirst by mutableStateOf(prefs.getBoolean("restore_first", false))

    var temp by mutableStateOf("--")
    var batt by mutableStateOf("--")
    var ram by mutableStateOf("--")
    var running by mutableStateOf("--")

    /* ---- GameSpace library ---- */

    fun loadGames() {
        games.clear()
        GAME_PKGS.forEach { (p, n) -> games.add(GameEntry(p, n)) }
        prefs.getStringSet("games", emptySet())?.forEach { p ->
            if (games.none { it.pkg == p }) games.add(GameEntry(p, appLabel(p) ?: p))
        }
        if (games.none { it.pkg == pkg }) games.add(0, GameEntry(pkg, appLabel(pkg) ?: pkg))
    }

    fun loadInstalled() {
        viewModelScope.launch(Dispatchers.IO) {
            val pm = app.packageManager
            val list = pm.getInstalledPackages(0)
                .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
                .filter { it.packageName != app.packageName && it.packageName != SHIZUKU_PKG }
                .map { GameEntry(it.packageName, appLabel(it.packageName) ?: it.packageName) }
                .sortedBy { it.name.lowercase() }
            viewModelScope.launch(Dispatchers.Main) {
                installed.clear(); installed.addAll(list)
            }
        }
    }

    private fun appLabel(pkg: String): String? = try {
        val pm = app.packageManager
        val info: ApplicationInfo = pm.getApplicationInfo(pkg, 0)
        pm.getApplicationLabel(info).toString()
    } catch (_: Throwable) { null }

    fun addGame(g: GameEntry) {
        if (games.none { it.pkg == g.pkg }) {
            games.add(g)
            prefs.edit().putStringSet("games", games.filter { s -> GAME_PKGS.none { it.first == s.pkg } }.map { it.pkg }.toSet()).apply()
        }
        choosePkg(g.pkg)
        Adb.say("Added ${g.name} to GameSpace")
    }

    fun removeGame(pkgName: String) {
        games.removeAll { it.pkg == pkgName }
        prefs.edit().putStringSet("games", games.filter { s -> GAME_PKGS.none { it.first == s.pkg } }.map { it.pkg }.toSet()).apply()
        Adb.say("Removed $pkgName from GameSpace")
    }

    fun profileFps(p: String): Int = prefs.getInt("fps_$p", 60)

    /* ---- Settings ---- */

    fun choosePkg(v: String) {
        pkg = v
        prefs.edit().putString("pkg", v).apply()
        fps = prefs.getInt("fps_$v", 60)
        ds = prefs.getFloat("ds_$v", 0.7f)
        render = prefs.getString("render_$v", "default") ?: "default"
    }
    fun chooseFps(v: Int) { fps = v; prefs.edit().putInt("fps_$pkg", v).putInt("fps", v).apply() }
    fun chooseDs(v: Float) { ds = v; prefs.edit().putFloat("ds_$pkg", v).putFloat("ds", v).apply() }
    fun chooseRender(v: String) { render = v; prefs.edit().putString("render_$pkg", v).putString("render", v).apply() }
    fun detectGpu() = run {
        val l = engine.gpuInfo()
        viewModelScope.launch(Dispatchers.Main) { gpu.clear(); gpu.addAll(l) }
    }
    fun toggle(k: String) {
        val n = !(feats[k] ?: false)
        feats[k] = n
        prefs.edit().putBoolean("f_$k", n).apply()
    }
    fun toggleRestoreFirst() { restoreFirst = !restoreFirst; prefs.edit().putBoolean("restore_first", restoreFirst).apply() }

    private fun run(block: () -> Unit) {
        if (!connected) { Adb.say("Shizuku not ready (see SETTINGS)"); return }
        if (busy) return
        busy = true
        viewModelScope.launch(Dispatchers.IO) {
            try { block() } catch (t: Throwable) {
                val c = t.cause ?: t
                Adb.say("Error: ${c.message ?: c.javaClass.simpleName}")
                Adb.refresh(app)
            } finally {
                busy = false
                cine = false
            }
        }
    }

    fun boost() = run {
        cine = true
        if (restoreFirst) engine.restore(pkg)
        engine.boost(pkg, fps, ds, render, feats.filterValues { it }.keys)
        refresh0()
    }
    fun restore() = run { cine = true; engine.restore(pkg); refresh0() }
    fun fixAnim() = run { engine.fixAnimations() }
    fun cleanNow() = run { engine.cleanNow(); refresh0() }
    fun compileGame() = run { engine.compileGame(pkg) }
    fun jank() = run { engine.jank(pkg) }
    fun gameReset() = run { engine.gameReset(pkg) }
    fun refresh() = run { refresh0() }

    fun refresh0() {
        try {
            val s = engine.stats(pkg)
            temp = s.temp?.let { "$it C" } ?: "--"
            batt = s.level?.let { "$it%" } ?: "--"
            ram = s.ramMb?.let { "$it MB free" } ?: "--"
            running = if (s.running) "YES" else "NO"
        } catch (_: Throwable) {}
    }
}
