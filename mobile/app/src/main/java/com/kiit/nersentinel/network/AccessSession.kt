package com.kiit.nersentinel.network

// Session-only access token for integration testing. Production should use OIDC with PKCE.
object AccessSession {
    @Volatile var token: String = ""
}
