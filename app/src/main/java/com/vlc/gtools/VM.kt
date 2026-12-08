package com.vlc.gtools

import android.app.Application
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

    fun choosePkg(v: String) { pkg = v; prefs.edit().putString("pkg", v).apply() }
    fun chooseFps(v: Int) { fps = v; prefs.edit().putInt("fps", v).apply() }
    fun chooseDs(v: Float) { ds = v; prefs.edit().putFloat("ds", v).apply() }
    fun chooseRender(v: String) { render = v; prefs.edit().putString("render", v).apply() }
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
            } finally { busy = false }
        }
    }

    fun boost() = run {
        if (restoreFirst) engine.restore(pkg)
        engine.boost(pkg, fps, ds, render, feats.filterValues { it }.keys)
        refresh0()
    }
    fun restore() = run { engine.restore(pkg); refresh0() }
    fun fixAnim() = run { engine.fixAnimations() }
    fun cleanNow() = run { engine.cleanNow(); refresh0() }
    fun compileGame() = run { engine.compileGame(pkg) }
    fun jank() = run { engine.jank(pkg) }
    fun gameReset() = run { engine.gameReset(pkg) }
    fun refresh() = run { refresh0() }

    private fun refresh0() {
        val s = engine.stats(pkg)
        temp = s.temp?.let { "$it C" } ?: "--"
        batt = s.level?.let { "$it%" } ?: "--"
        ram = s.ramMb?.let { "$it MB free" } ?: "--"
        running = if (s.running) "YES" else "NO"
    }
}
