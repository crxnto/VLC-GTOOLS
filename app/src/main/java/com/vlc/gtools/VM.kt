package com.vlc.gtools

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.muntashirakon.adb.AdbPairingRequiredException
import io.github.muntashirakon.adb.android.AdbMdns
import io.github.muntashirakon.adb.android.AndroidUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class VM(private val app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("gtools", 0)
    private val engine = Engine(prefs) { say(it) }

    var connected by mutableStateOf(false)
    var needPair by mutableStateOf(false)
    var pairPort by mutableStateOf("")
    var pairCode by mutableStateOf("")
    var busy by mutableStateOf(false)
    val logs = mutableStateListOf<String>()

    var pkg by mutableStateOf(prefs.getString("pkg", GAME_PKGS[0].first) ?: GAME_PKGS[0].first)
    var fps by mutableStateOf(prefs.getInt("fps", 60))
    var ds by mutableStateOf(prefs.getFloat("ds", 0.7f))
    val feats = mutableStateMapOf<String, Boolean>().apply {
        for ((k, _, _) in FEATURES) put(k, prefs.getBoolean("f_$k", true))
    }

    var temp by mutableStateOf("--")
    var batt by mutableStateOf("--")
    var ram by mutableStateOf("--")
    var running by mutableStateOf("--")

    fun say(s: String) {
        viewModelScope.launch(Dispatchers.Main) {
            logs.add(s)
            while (logs.size > 40) logs.removeAt(0)
        }
    }

    fun choosePkg(v: String) { pkg = v; prefs.edit().putString("pkg", v).apply() }
    fun chooseFps(v: Int) { fps = v; prefs.edit().putInt("fps", v).apply() }
    fun chooseDs(v: Float) { ds = v; prefs.edit().putFloat("ds", v).apply() }
    fun toggle(k: String) {
        val n = !(feats[k] ?: false)
        feats[k] = n
        prefs.edit().putBoolean("f_$k", n).apply()
    }

    fun autoConnect() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val m = Adb.m(app)
                val ok = m.autoConnect(app, 5000)
                Adb.connected = ok
                connected = ok
                if (ok) { needPair = false; say("Connected"); refresh0Safe() } else say("Not connected. Open SETUP.")
            } catch (e: AdbPairingRequiredException) {
                needPair = true
                say("Pairing needed. Open SETUP.")
            } catch (t: Throwable) {
                say("Connect: ${t.message ?: t.javaClass.simpleName}")
            }
        }
    }

    fun findPairPort() {
        viewModelScope.launch(Dispatchers.IO) {
            say("Searching pairing port... (open Pair with code in Wireless debugging)")
            val latch = CountDownLatch(1)
            var found = -1
            val mdns = AdbMdns(app, AdbMdns.SERVICE_TYPE_TLS_PAIRING) { _, port ->
                found = port
                latch.countDown()
            }
            mdns.start()
            try { latch.await(60, TimeUnit.SECONDS) } catch (_: InterruptedException) {}
            mdns.stop()
            if (found > 0) { pairPort = found.toString(); say("Pairing port $found") } else say("Port not found")
        }
    }

    fun pair() {
        val port = pairPort.trim().toIntOrNull()
        if (port == null || pairCode.isBlank()) { say("Enter port and code"); return }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val ok = Adb.m(app).pair(AndroidUtils.getHostIpAddress(app), port, pairCode.trim())
                say(if (ok) "Paired!" else "Pair failed")
                if (ok) { pairCode = ""; autoConnect() }
            } catch (t: Throwable) {
                say("Pair: ${t.message ?: t.javaClass.simpleName}")
            }
        }
    }

    private fun run(block: () -> Unit) {
        if (!connected) { say("Connect first (SETUP)"); return }
        if (busy) return
        busy = true
        viewModelScope.launch(Dispatchers.IO) {
            try { block() } catch (t: Throwable) {
                say("Error: ${t.message ?: t.javaClass.simpleName}")
                if (t.message?.contains("closed", true) == true) connected = false
            } finally { busy = false }
        }
    }

    fun boost() = run {
        engine.boost(pkg, fps, ds, feats.filterValues { it }.keys)
        refresh0()
    }
    fun restore() = run { engine.restore(pkg); refresh0() }
    fun fixAnim() = run { engine.fixAnimations() }
    fun refresh() = run { refresh0() }

    private fun refresh0Safe() {
        try { refresh0() } catch (_: Throwable) {}
    }

    private fun refresh0() {
        val s = engine.stats(pkg)
        temp = s.temp?.let { "$it C" } ?: "--"
        batt = s.level?.let { "$it%" } ?: "--"
        ram = s.ramMb?.let { "$it MB free" } ?: "--"
        running = if (s.running) "YES" else "NO"
    }
}
