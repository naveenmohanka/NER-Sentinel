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
for isolated pilot testing. Android currently uses the pilot token entry;
its native login integration requires separate client registration and work.

Verify sign-in, callback, correct API audience and scopes, expiry, local sign-out
and denied access with a real staging identity provider before deployment.
