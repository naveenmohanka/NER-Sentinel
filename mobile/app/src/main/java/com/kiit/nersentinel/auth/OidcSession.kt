package com.kiit.nersentinel.auth

import android.content.Context
import android.os.Looper
import com.kiit.nersentinel.BuildConfig
import com.kiit.nersentinel.network.AccessSession
import net.openid.appauth.AuthState
import net.openid.appauth.AuthorizationService
import org.json.JSONObject
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

object OidcSession {
    private var app: Context? = null
    private var vault: SessionVault? = null
    private var state: AuthState? = null
    val enabled: Boolean get() = BuildConfig.OIDC_ENABLED && !BuildConfig.FIELD_TEST

    @Synchronized fun initialize(context: Context) {
        if (!enabled || app != null) return
        app = context.applicationContext
        vault = SessionVault(context.applicationContext)
        state = try {
            vault?.load()?.let {
                val saved = JSONObject(it)
                if (saved.getString("issuer") != BuildConfig.OIDC_ISSUER ||
                    saved.getString("client") != BuildConfig.OIDC_CLIENT_ID) {
                    vault?.clear()
                    null
                } else AuthState.jsonDeserialize(saved.getString("state"))
            }
        } catch (_: Exception) { vault?.clear(); null }
    }

    @Synchronized fun signedIn(): Boolean {
        val current = state ?: return false
        val expiry = current.accessTokenExpirationTime
        return current.isAuthorized && (expiry == null || expiry > System.currentTimeMillis() ||
            current.refreshToken != null)
    }

    private fun persist(value: AuthState) {
        val envelope = JSONObject().put("issuer", BuildConfig.OIDC_ISSUER)
            .put("client", BuildConfig.OIDC_CLIENT_ID).put("state", value.jsonSerializeString())
        checkNotNull(vault).save(envelope.toString())
    }

    @Synchronized fun save(value: AuthState) {
        persist(value)
        state = value
    }

    @Synchronized fun clear() {
        state = null
        vault?.clear()
        AccessSession.token = ""
    }

    /** Called on the OkHttp worker thread. AppAuth coalesces concurrent refreshes. */
    fun accessToken(): String {
        if (!enabled) return AccessSession.token
        val current: AuthState
        val context: Context
        synchronized(this) {
            current = state ?: return ""
            context = app ?: return ""
            val expires = current.accessTokenExpirationTime
            if (expires == null || expires > System.currentTimeMillis() + 60000)
                return current.accessToken ?: ""
            if (current.refreshToken == null || Looper.myLooper() == Looper.getMainLooper()) return ""
        }
        val latch = CountDownLatch(1)
        val service = AuthorizationService(context)
        var result = ""
        try {
            current.performActionWithFreshTokens(service) { access, _, error ->
                try {
                    synchronized(this) {
                        if (state === current && error == null && access != null) {
                            persist(current)
                            result = access
                        }
                    }
                } catch (_: Exception) {
                    result = ""
                } finally {
                    service.dispose()
                    latch.countDown()
                }
            }
        } catch (_: Exception) {
            service.dispose()
            return ""
        }
        return if (latch.await(25, TimeUnit.SECONDS)) result else ""
    }
}
