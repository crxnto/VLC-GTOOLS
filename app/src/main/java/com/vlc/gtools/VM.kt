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
    val needPair: Boolean get() = Adb.needPair
    val logs get() = Adb.logs
    var busy by mutableStateOf(false)

    var pkg by mutableStateOf(prefs.getString("pkg", GAME_PKGS[0].first) ?: GAME_PKGS[0].first)
    var fps by mutableStateOf(prefs.getInt("fps", 60))
    var ds by mutableStateOf(prefs.getFloat("ds", 0.7f))
    val feats = mutableStateMapOf<String, Boolean>().apply {
        for ((k, _, _) in FEATURES) put(k, prefs.getBoolean("f_$k", true))
    }

    // Settings
    var autoOnLaunch by mutableStateOf(prefs.getBoolean("auto", true))
    var restoreFirst by mutableStateOf(prefs.getBoolean("restore_first", false))

    var temp by mutableStateOf("--")
    var batt by mutableStateOf("--")
    var ram by mutableStateOf("--")
    var running by mutableStateOf("--")

    fun choosePkg(v: String) { pkg = v; prefs.edit().putString("pkg", v).apply() }
    fun chooseFps(v: Int) { fps = v; prefs.edit().putInt("fps", v).apply() }
    fun chooseDs(v: Float) { ds = v; prefs.edit().putFloat("ds", v).apply() }
    fun toggle(k: String) {
        val n = !(feats[k] ?: false)
        feats[k] = n
        prefs.edit().putBoolean("f_$k", n).apply()
    }
    fun toggleAuto() { autoOnLaunch = !autoOnLaunch; prefs.edit().putBoolean("auto", autoOnLaunch).apply() }
    fun toggleRestoreFirst() { restoreFirst = !restoreFirst; prefs.edit().putBoolean("restore_first", restoreFirst).apply() }

    fun autoConnect() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (Adb.connect(app)) {
                    Adb.say("Connected")
                    try { refresh0() } catch (_: Throwable) {}
                } else {
                    Adb.say(if (Adb.needPair) "Pairing needed. Open CONNECT." else "Not connected")
                }
            } catch (t: Throwable) {
                Adb.say("Connect: ${t.message ?: t.javaClass.simpleName}")
            }
        }
    }

    fun disconnect() {
        viewModelScope.launch(Dispatchers.IO) { Adb.disconnect(); Adb.say("Disconnected") }
    }

    fun resetKeys() {
        viewModelScope.launch(Dispatchers.IO) {
            Adb.resetKeys(app)
            Adb.say("Keys reset. Pair again.")
        }
    }

    private fun run(block: () -> Unit) {
        if (!connected) { Adb.say("Connect first (CONNECT tab)"); return }
        if (busy) return
        busy = true
        viewModelScope.launch(Dispatchers.IO) {
            try { block() } catch (t: Throwable) {
                Adb.say("Error: ${t.message ?: t.javaClass.simpleName}")
                if (t.message?.contains("closed", true) == true) Adb.connected = false
            } finally { busy = false }
        }
    }

    fun boost() = run {
        if (restoreFirst) engine.restore(pkg)
        engine.boost(pkg, fps, ds, feats.filterValues { it }.keys)
        refresh0()
    }
    fun restore() = run { engine.restore(pkg); refresh0() }
    fun fixAnim() = run { engine.fixAnimations() }
    fun refresh() = run { refresh0() }

    private fun refresh0() {
        val s = engine.stats(pkg)
        temp = s.temp?.let { "$it C" } ?: "--"
        batt = s.level?.let { "$it%" } ?: "--"
        ram = s.ramMb?.let { "$it MB free" } ?: "--"
        running = if (s.running) "YES" else "NO"
    }
}
