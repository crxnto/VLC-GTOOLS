package com.vlc.gtools

import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import rikka.shizuku.Shizuku

const val SHIZUKU_PKG = "moe.shizuku.privileged.api"

enum class SState { NOT_INSTALLED, NOT_RUNNING, NO_PERMISSION, READY }

/** Shell access through Shizuku. */
object Adb {
    var state by mutableStateOf(SState.NOT_RUNNING)
    val connected: Boolean get() = state == SState.READY
    val logs = mutableStateListOf<String>()
    private val main = Handler(Looper.getMainLooper())

    fun say(s: String) {
        main.post {
            logs.add(s)
            while (logs.size > 40) logs.removeAt(0)
        }
    }

    fun installed(ctx: Context): Boolean = try {
        ctx.packageManager.getPackageInfo(SHIZUKU_PKG, 0); true
    } catch (_: Throwable) { false }

    fun refresh(ctx: Context) {
        val next = try {
            if (Shizuku.pingBinder()) {
                if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) SState.READY
                else SState.NO_PERMISSION
            } else if (installed(ctx)) SState.NOT_RUNNING else SState.NOT_INSTALLED
        } catch (_: Throwable) {
            if (installed(ctx)) SState.NOT_RUNNING else SState.NOT_INSTALLED
        }
        main.post { state = next }
    }

    fun toast(ctx: Context, msg: String) {
        main.post { android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_LONG).show() }
    }

    fun requestPermission(ctx: Context) {
        try {
            if (!Shizuku.pingBinder()) { toast(ctx, "Shizuku is not running"); return }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) { refresh(ctx); return }
            if (Shizuku.shouldShowRequestPermissionRationale()) {
                toast(ctx, "Blocked before. In Shizuku open Authorized apps and allow VLC GTOOLS.")
                openShizuku(ctx)
            } else {
                Shizuku.requestPermission(100)
            }
        } catch (t: Throwable) {
            toast(ctx, "Permission error: ${t.message}")
        }
    }

    /** Run one shell command as the Shizuku user (shell/root). Blocking. */
    fun sh(cmd: String): String {
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        )
        m.isAccessible = true
        val p = m.invoke(null, arrayOf("sh", "-c", "($cmd) 2>&1"), null, null) as Process
        return try {
            val out = p.inputStream.bufferedReader().readText()
            p.waitFor()
            out.trim()
        } finally {
            try { p.destroy() } catch (_: Throwable) {}
        }
    }
}
