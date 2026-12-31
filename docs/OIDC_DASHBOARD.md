# Dashboard OIDC sign-in

The dashboard supports an optional public OpenID Connect client using the
authorization code flow with PKCE. Configure these build-time variables:

- `NEXT_PUBLIC_OIDC_AUTHORITY` — HTTPS issuer URL with OIDC discovery.
- `NEXT_PUBLIC_OIDC_CLIENT_ID` — public SPA client ID. Do not supply a secret.
- `NEXT_PUBLIC_OIDC_SCOPE` — space-separated scopes including `openid` and
  the API scopes granted to the current user.
- `NEXT_PUBLIC_API_BASE_URL` — HTTPS origin of the backend.

Register the exact dashboard origin followed by `/auth/callback` as a redirect
URI. The provider must support public clients, PKCE S256, browser access to
discovery and token endpoints, and issue JWT access tokens with the backend's
configured audience. Configure `OIDC_ISSUER_URI`, `OIDC_AUDIENCE` and
`CORS_ORIGINS` on the backend. Provider-specific audience configuration and
scope assignment must be completed in the provider.

Rebuild the dashboard after changing these public values. In Connection
settings select Sign in. Tokens are stored in browser session storage and sent
to the configured API. The backend validates issuer, audience and scopes.
Automatic renewal is disabled. After expiry, sign in again. End local session
clears the dashboard session; it does not end the provider's SSO session.
Use HTTPS and a restrictive content security policy in hosted environments.

When OIDC is unconfigured, the existing manual token entry remains available
for isolated pilot testing.

## Android client

Register a separate native public client with redirect URI
`com.kiit.nersentinel:/oauth2redirect`. Configure Gradle properties
`NER_OIDC_ISSUER`, `NER_OIDC_CLIENT_ID` and `NER_OIDC_SCOPE` (space-separated,
including `openid` and required API scopes). Use an HTTPS issuer matching the
discovery document exactly. Rebuild the app and select Sign in in Settings.
The native client uses AppAuth and stores its authorization state encrypted
with Android Keystore. If the provider issues a refresh token, AppAuth refreshes
access tokens as needed. Request `offline_access` only when the provider permits
it. End local session clears device credentials and leaves provider SSO intact.
The isolated field-test build keeps its existing test session behavior.

For background uploads after expiry, the provider must issue a usable refresh
token. Otherwise the user must sign in again before queued reports can sync.
Successful sign-in or setting a new pilot token schedules recovery of unsent
reports previously denied with HTTP 401 or 403. Other upload failures remain
visible and require their own resolution. The app marks a report Sent only
when the backend returns a complete successful report receipt.

Verify sign-in, callback, correct API audience and scopes, expiry, local sign-out
and denied access with a real staging identity provider before deployment.
