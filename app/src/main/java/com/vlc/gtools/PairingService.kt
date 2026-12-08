package com.vlc.gtools

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import io.github.muntashirakon.adb.android.AdbMdns
import io.github.muntashirakon.adb.android.AndroidUtils
import kotlin.concurrent.thread

/**
 * Shizuku-style pairing: a foreground service finds the wireless-debugging pairing port,
 * then shows a notification with a reply box. Type the 6-digit code there, no need to leave
 * the Pair dialog.
 */
class PairingService : Service() {
    companion object {
        const val CH = "pairing"
        const val ID = 42
        const val ACT_REPLY = "com.vlc.gtools.PAIR_REPLY"
        const val ACT_STOP = "com.vlc.gtools.PAIR_STOP"
        const val KEY_CODE = "code"

        fun start(ctx: Context) {
            ctx.startForegroundService(Intent(ctx, PairingService::class.java))
        }
    }

    private var mdns: AdbMdns? = null
    @Volatile private var port = -1

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CH) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CH, "ADB pairing", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        when (intent?.action) {
            ACT_STOP -> { stopSelf(); return START_NOT_STICKY }
            ACT_REPLY -> {
                val code = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_CODE)?.toString()?.trim().orEmpty()
                handleCode(code)
            }
            else -> {
                startForeground(ID, build("Looking for pairing service...", false),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
                startDiscovery()
            }
        }
        return START_NOT_STICKY
    }

    private fun startDiscovery() {
        if (mdns != null) return
        try {
            val m = AdbMdns(this, AdbMdns.SERVICE_TYPE_TLS_PAIRING) { _, p ->
                port = p
                notify("Pairing service found. Enter the 6-digit code.", true)
            }
            m.start()
            mdns = m
            Adb.say("Pairing: waiting for service")
        } catch (t: Throwable) {
            Adb.say("mDNS: ${t.message}")
            notify("Cannot search: ${t.message}", false)
        }
    }

    private fun handleCode(code: String) {
        if (port <= 0) { notify("Pairing service not found yet. Tap Pair with code in Wireless debugging.", false); return }
        if (code.length < 6) { notify("Enter the 6-digit code.", true); return }
        notify("Pairing...", false)
        thread {
            try {
                val ok = Adb.m(applicationContext).pair(AndroidUtils.getHostIpAddress(applicationContext), port, code)
                if (!ok) { notify("Pair failed. Check the code and try again.", true); return@thread }
                Adb.say("Paired")
                val c = Adb.connect(applicationContext)
                notify(if (c) "Paired and connected!" else "Paired. Tap CONNECT in the app.", false)
                Thread.sleep(1500)
                stopSelf()
            } catch (t: Throwable) {
                Adb.say("Pair: ${t.message}")
                notify("Error: ${t.message ?: t.javaClass.simpleName}", true)
            }
        }
    }

    private fun build(text: String, reply: Boolean) = NotificationCompat.Builder(this, CH)
        .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
        .setContentTitle("VLC GTOOLS")
        .setContentText(text)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .apply {
            if (reply) {
                val ri = RemoteInput.Builder(KEY_CODE).setLabel("Pairing code").build()
                val pi = PendingIntent.getService(
                    this@PairingService, 0,
                    Intent(this@PairingService, PairingService::class.java).setAction(ACT_REPLY),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )
                addAction(NotificationCompat.Action.Builder(android.R.drawable.ic_menu_edit, "Enter pairing code", pi)
                    .addRemoteInput(ri).build())
            }
            val stop = PendingIntent.getService(
                this@PairingService, 1,
                Intent(this@PairingService, PairingService::class.java).setAction(ACT_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            addAction(NotificationCompat.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stop).build())
        }
        .build()

    private fun notify(text: String, reply: Boolean) {
        getSystemService(NotificationManager::class.java).notify(ID, build(text, reply))
    }

    override fun onDestroy() {
        try { mdns?.stop() } catch (_: Throwable) {}
        mdns = null
        super.onDestroy()
    }
}
