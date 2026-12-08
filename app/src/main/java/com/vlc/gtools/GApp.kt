package com.vlc.gtools

import android.app.Application
import java.security.Security

class GApp : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            Security.insertProviderAt(org.conscrypt.Conscrypt.newProvider(), 1)
        } catch (_: Throwable) {
        }
    }
}
