package com.kiit.nersentinel.auth

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.kiit.nersentinel.BuildConfig
import com.kiit.nersentinel.worker.SyncScheduler
import net.openid.appauth.AuthState
import net.openid.appauth.AuthorizationException
import net.openid.appauth.ResponseTypeValues
import net.openid.appauth.AuthorizationRequest
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationService
import net.openid.appauth.AuthorizationServiceConfiguration

class OidcActivity : ComponentActivity() {
    private lateinit var service: AuthorizationService
    private var launched = false

    private val browser = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data: Intent = result.data ?: return@registerForActivityResult fail()
        val response = AuthorizationResponse.fromIntent(data)
            ?: return@registerForActivityResult fail()
        val state = AuthState(response, AuthorizationException.fromIntent(data))
        service.performTokenRequest(response.createTokenExchangeRequest()) { token, error ->
            if (isFinishing || isDestroyed) return@performTokenRequest
            if (token == null || error != null) {
                fail()
            } else {
                state.update(token, error)
                try {
                    OidcSession.save(state)
                    SyncScheduler.schedule(applicationContext, recoverAuthentication = true)
                    setResult(Activity.RESULT_OK)
                    finish()
                } catch (_: Exception) { fail() }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!OidcSession.enabled) { finish(); return }
        service = AuthorizationService(this)
        setContentView(ProgressBar(this))
        launched = savedInstanceState?.getBoolean("launched") ?: false
        if (launched) return
        AuthorizationServiceConfiguration.fetchFromIssuer(Uri.parse(BuildConfig.OIDC_ISSUER)) { config, error ->
            if (isFinishing || isDestroyed) return@fetchFromIssuer
            if (config == null || error != null || config.discoveryDoc?.issuer != BuildConfig.OIDC_ISSUER ||
                config.authorizationEndpoint.scheme != "https" || config.tokenEndpoint.scheme != "https") {
                fail(); return@fetchFromIssuer
            }
            try {
                val request = AuthorizationRequest.Builder(config, BuildConfig.OIDC_CLIENT_ID,
                    ResponseTypeValues.CODE,
                    Uri.parse("com.kiit.nersentinel:/oauth2redirect"))
                    .setScope(BuildConfig.OIDC_SCOPE).build()
                launched = true
                browser.launch(service.getAuthorizationRequestIntent(request))
            } catch (_: Exception) { fail() }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("launched", launched)
        super.onSaveInstanceState(outState)
    }

    private fun fail() {
        Toast.makeText(this, "Sign-in was cancelled or could not be completed.", Toast.LENGTH_LONG).show()
        setResult(Activity.RESULT_CANCELED)
        finish()
    }

    override fun onDestroy() {
        if (::service.isInitialized) service.dispose()
        super.onDestroy()
    }
}
