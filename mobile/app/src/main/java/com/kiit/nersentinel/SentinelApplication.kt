package com.kiit.nersentinel

import android.app.Application
import com.kiit.nersentinel.auth.OidcSession

class SentinelApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        OidcSession.initialize(this)
    }
}
