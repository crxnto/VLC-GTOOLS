package com.vlc.gtools

import android.content.SharedPreferences
import java.util.Locale

val GAME_PKGS = listOf(
    "com.garena.game.codm" to "CODM Garena",
    "com.activision.callofduty.shooter" to "CODM Global",
    "com.tencent.tmgp.cod" to "CODM Tencent"
)

val FEATURES = listOf(
    Triple("clean", "Clean cache + RAM", "trim caches, kill background apps"),
    Triple("perf", "Fixed performance mode", "cmd power fixed-performance"),
    Triple("batt", "Unrestrict battery", "no standby limits for the game"),
    Triple("anim", "Animations off", "window/transition/animator = 0"),
    Triple("dnd", "Do Not Disturb", "silence popups while playing"),
    Triple("notice", "Hide heads-up", "no banner notifications")
)

@Volatile private var fpsLayer: String? = null

class Engine(private val p: SharedPreferences, private val log: (String) -> Unit) {

    private val snapKeys = listOf(
        "system" to "peak_refresh_rate",
        "system" to "min_refresh_rate",
        "global" to "window_animation_scale",
        "global" to "transition_animation_scale",
        "global" to "animator_duration_scale",
        "global" to "heads_up_notifications_enabled",
        "global" to "adaptive_battery_management_enabled",
        "global" to "angle_gl_driver_selection_pkgs",
        "global" to "angle_gl_driver_selection_values"
    )

    private fun sh(c: String) = Adb.sh(c)
    private fun bad(o: String): Boolean {
        val l = o.lowercase(Locale.US)
        return l.contains("exception") || l.contains("unknown") || l.contains("error") ||
            l.contains("usage") || l.contains("invalid") || l.contains("not found")
    }

    private fun isScale(k: String) = k.endsWith("_scale") || k == "animator_duration_scale"

    private fun snapshot() {
        if (p.getBoolean("snapped", false)) return
        val e = p.edit()
        for ((ns, k) in snapKeys) {
            var v = sh("settings get $ns $k")
            if (isScale(k)) {
                if (v == "null" || v.toFloatOrNull() == 0f || v.isBlank()) v = "1.0"
            }
            e.putString("s_${ns}_$k", v.ifBlank { "null" })
        }
        e.putBoolean("snapped", true).apply()
        log("Snapshot saved")
    }

    fun boost(pkg: String, fps: Int, ds: Float, render: String, f: Set<String>) {
        snapshot()
        if ("clean" in f) {
            sh("pm trim-caches 2000M"); sh("am kill-all"); log("Cache + RAM cleaned")
        }
        sh("am force-stop $pkg")
        sh("cmd game reset $pkg")
        val d = String.format(Locale.US, "%.2f", ds)
        var o = sh("cmd game set --mode performance --downscale $d --fps $fps $pkg")
        if (bad(o)) o = sh("cmd game set --mode performance --fps $fps $pkg")
        if (bad(o)) o = sh("cmd game set --mode performance $pkg")
        if (bad(o)) {
            o = sh("cmd game mode performance $pkg")
            if (bad(o)) o = sh("cmd game mode 2 $pkg")
        }
        log(if (bad(o)) "Game mode: failed (${o.take(60)})" else "Game mode: performance, ${fps}fps, scale $d")
        val cfg = sh("cmd game list-configs $pkg")
        if (ds < 1f && (bad(o) || !cfg.contains("scal", true))) {
            log("Game downscale not confirmed by ROM. Using system resolution.")
            setSystemScale(ds)
        }

        sh("settings put system peak_refresh_rate $fps.0")
        sh("settings put system min_refresh_rate ${if (fps >= 60) 60 else fps}.0")
        log("Refresh rate -> $fps")

        when (render) {
            "gl" -> { setRenderer(pkg, "native"); log("Renderer: OpenGL (native driver)") }
            "angle" -> { setRenderer(pkg, "angle"); log("Renderer: ANGLE (OpenGL on Vulkan)") }
        }
        if ("perf" in f) { sh("cmd power set-fixed-performance-mode-enabled true"); log("Fixed performance on") }
        if ("batt" in f) {
            sh("dumpsys deviceidle whitelist +$pkg")
            sh("am set-standby-bucket $pkg active")
            sh("settings put global adaptive_battery_management_enabled 0")
            log("Battery unrestricted")
        }
        if ("anim" in f) {
            for (k in listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale"))
                sh("settings put global $k 0")
            log("Animations off")
        }
        if ("dnd" in f) {
            if (sh("settings get global zen_mode").trim() == "0") {
                sh("cmd notification set_dnd on"); p.edit().putBoolean("dnd_set", true).apply()
                log("DND on")
            }
        }
        if ("notice" in f) { sh("settings put global heads_up_notifications_enabled 0"); log("Heads-up hidden") }
        launch(pkg)
    }

    /** System-level downscale (wm size/density). Works on every phone; undone by RESTORE. */
    private fun setSystemScale(ds: Float) {
        val sz = Regex("(\\d+)x(\\d+)").find(sh("wm size").lines().firstOrNull { it.contains("Physical") } ?: "")
        val dn = Regex("(\\d+)").find(sh("wm density").lines().firstOrNull { it.contains("Physical") } ?: "")
        if (sz == null || dn == null) { log("System downscale: cannot read screen size"); return }
        val w = (sz.groupValues[1].toInt() * ds).toInt() / 2 * 2
        val h = (sz.groupValues[2].toInt() * ds).toInt() / 2 * 2
        val d = (dn.groupValues[1].toInt() * ds).toInt()
        sh("wm size ${w}x$h"); sh("wm density $d")
        p.edit().putBoolean("wm_set", true).apply()
        log("System resolution ${w}x$h (density $d)")
    }

    private fun setRenderer(pkg: String, value: String) {
        sh("settings put global angle_gl_driver_selection_pkgs $pkg")
        sh("settings put global angle_gl_driver_selection_values $value")
    }

    /** Lines describing what graphics APIs this phone offers. */
    fun gpuInfo(): List<String> {
        val out = ArrayList<String>()
        val gl = sh("getprop ro.opengles.version").trim().toIntOrNull()
        out.add("OpenGL ES: " + (gl?.let { "${it shr 16}.${it and 0xffff}" } ?: "unknown"))
        val vk = sh("pm list features | grep -E 'vulkan.(version|level)'").lines()
            .filter { it.contains("version") }.joinToString { it.substringAfter("name:").trim() }
        out.add("Vulkan: " + vk.ifBlank { "not reported" })
        val angle = sh("pm list packages com.android.angle").isNotBlank()
        out.add("ANGLE driver: " + if (angle) "available" else "not installed (may still work)")
        val gpu = sh("getprop ro.hardware.egl").ifBlank { sh("getprop ro.board.platform") }
        out.add("GPU/board: " + gpu.ifBlank { "unknown" })
        return out
    }

    fun launch(pkg: String) {
        val r = sh("cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER $pkg")
        val comp = r.lines().lastOrNull { it.contains("/") }?.trim()
        var o = ""
        if (!comp.isNullOrBlank()) o = sh("am start -n $comp")
        if (comp.isNullOrBlank() || bad(o)) sh("monkey -p $pkg -c android.intent.category.LAUNCHER 1")
        log("Launched $pkg")
    }

    fun restore(pkg: String) {
        sh("cmd game reset $pkg")
        sh("cmd game mode standard $pkg")
        sh("cmd power set-fixed-performance-mode-enabled false")
        if (p.getBoolean("wm_set", false)) {
            sh("wm size reset"); sh("wm density reset"); p.edit().putBoolean("wm_set", false).apply()
        }
        if (p.getBoolean("snapped", false)) {
            for ((ns, k) in snapKeys) {
                var v = p.getString("s_${ns}_$k", "null") ?: "null"
                if (isScale(k)) {
                    if (v == "null" || v.toFloatOrNull() == 0f) v = "1.0"
                }
                if (v == "null") sh("settings delete $ns $k") else sh("settings put $ns $k $v")
            }
            val e = p.edit()
            for ((ns, k) in snapKeys) e.remove("s_${ns}_$k")
            e.putBoolean("snapped", false).apply()
        } else {
            fixAnimations()
        }
        if (p.getBoolean("dnd_set", false)) {
            sh("cmd notification set_dnd off"); p.edit().putBoolean("dnd_set", false).apply()
        }
        log("Everything restored")
    }

    fun fixAnimations() {
        for (k in listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale"))
            sh("settings put global $k 1.0")
        log("Animations set to 1.0")
    }

    fun cleanNow() {
        sh("pm trim-caches 2000M"); sh("am kill-all"); log("Cache + RAM cleaned")
    }

    fun compileGame(pkg: String) {
        log("Compiling game (can take a minute)...")
        val o = sh("cmd package compile -m speed-profile -f $pkg")
        log(o.lines().lastOrNull { it.isNotBlank() }?.take(60) ?: "Compile done")
    }

    fun jank(pkg: String) {
        val l = sh("dumpsys gfxinfo $pkg").lines()
            .filter { it.contains("Janky frames") || it.contains("Total frames rendered") }
        if (l.isEmpty()) log("No frame data. Play the game first.") else l.forEach { log(it.trim()) }
    }

    fun gameReset(pkg: String) {
        sh("cmd game reset $pkg"); sh("cmd game mode standard $pkg"); log("Game mode reset")
    }

    /** Live game FPS from SurfaceFlinger frame timestamps. Null if no layer found. */
    fun fps(pkg: String): Int? {
        var layer = fpsLayer
        if (layer == null || !layer.contains(pkg)) {
            val l = sh("dumpsys SurfaceFlinger --list").lines().map { it.trim() }
                .filter { it.contains(pkg) && !it.startsWith("Background") && !it.contains("Bounds") }
            layer = l.firstOrNull { it.startsWith("SurfaceView") } ?: l.firstOrNull()
            fpsLayer = layer
        }
        if (layer == null) return null
        val rows = sh("dumpsys SurfaceFlinger --latency \"$layer\"").lines().drop(1).mapNotNull {
            val c = it.trim().split(Regex("\\s+")); if (c.size >= 3) c[1].toLongOrNull() else null
        }.filter { it > 0 && it < Long.MAX_VALUE / 2 }
        if (rows.size < 3) { fpsLayer = null; return null }
        val last = rows.last()
        val w = rows.filter { last - it <= 1_000_000_000L }
        if (w.size < 2) return 0
        return Math.round((w.size - 1) * 1e9 / (w.last() - w.first())).toInt()
    }

    /** Hottest CPU/SoC thermal zone in Celsius, or null. */
    fun cpuTemp(): Double? {
        val o = sh("for z in /sys/class/thermal/thermal_zone*; do echo \"\$(cat \$z/type):\$(cat \$z/temp)\"; done")
        val zs = o.lines().mapNotNull {
            val i = it.lastIndexOf(':'); if (i < 0) return@mapNotNull null
            val v = it.substring(i + 1).trim().toDoubleOrNull() ?: return@mapNotNull null
            val c = if (v > 1000) v / 1000.0 else if (v > 150) v / 10.0 else v
            if (c in 15.0..120.0) it.substring(0, i).lowercase() to c else null
        }
        val cpu = zs.filter { z -> listOf("cpu", "soc", "tsens", "ap", "big", "little", "gpu").any { z.first.contains(it) } }
        return (cpu.ifEmpty { zs }).maxOfOrNull { it.second }
    }

    data class Stats(val temp: Double?, val level: Int?, val ramMb: Int?, val running: Boolean)

    fun stats(pkg: String): Stats {
        val b = sh("dumpsys battery").lines().map { it.trim() }
        val t = b.firstOrNull { it.startsWith("temperature:") }?.substringAfter(":")?.trim()?.toIntOrNull()?.let { it / 10.0 }
        val l = b.firstOrNull { it.startsWith("level:") }?.substringAfter(":")?.trim()?.toIntOrNull()
        val r = sh("grep MemAvailable /proc/meminfo").filter { it.isDigit() }.toLongOrNull()?.let { (it / 1024).toInt() }
        val run = sh("pidof $pkg").isNotBlank()
        return Stats(t, l, r, run)
    }
}
