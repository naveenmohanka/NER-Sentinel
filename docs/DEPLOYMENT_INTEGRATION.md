# Backend deployment integration

The backend supports filesystem evidence storage for local use and JDBC evidence
storage for a persistent PostgreSQL deployment. H2 is supported for development
and tests. Set `SENTINEL_STORAGE_MODE=database` to use the same database as
field reports. The default remains `filesystem`.

## Staging configuration

- Set `DATABASE_URL` to a PostgreSQL JDBC URL and provide `DATABASE_USER` and
  `DATABASE_PASSWORD` through your host's secret manager.
- Configure `OIDC_ISSUER_URI` and `OIDC_AUDIENCE` for the trusted identity provider.
  Production API routes validate JWT issuer, audience and required scopes.
- Set `CORS_ORIGINS` to the exact HTTPS dashboard origin.
- Set `SENTINEL_STORAGE_MODE=database`. The schema creates an `evidence_images`
  table. To migrate an existing deployment, back up the database and uploads,
  stop writers, mount the old uploads at `UPLOAD_DIR`, and temporarily set
  `SENTINEL_MIGRATE_FILES=true` alongside database mode. Startup copies only
  referenced images, preserving keys and checking existing content. Missing or
  conflicting files stop startup. Remove the migration flag after success and
  verify protected previews before resuming writes. Source files are retained.
- FCM is disabled by default. To test it in staging, configure
  `SENTINEL_PUSH_ENABLED=true`, `FCM_PROJECT_ID` and server-side Application
  Default Credentials with messaging permission. Keep credentials out of Git.
- Push delivery retries transient HTTP failures and network errors with bounded
  exponential backoff. FCM `Retry-After` is respected up to 24 hours. Permanent
  HTTP failures and events that exhaust ten attempts move to `FAILED`.
  Inspect `/api/v1/alerts/delivery` with an `alerts.manage` token, fix the
  underlying issue, then use the protected retry endpoint for failed events.
  Delivery is at least once, so clients must continue deduplicating revisions.
- Environmental data and experimental model use are opt-in. Confirm provider
  terms and independent validation before enabling them.

## Acceptance checks

Use an isolated staging database and test identities with the appropriate
scopes. Submit a report with a photo, retry the same ID, review it, approve a
pilot alert, check outbox delivery and acknowledge it from a test device.
Restart the backend and verify report history and photo preview still work.
Cancel the alert and verify the device clears it. Test an expired token,
network loss, and a conflicting retry with different evidence.

Android and dashboard support optional OIDC authorization-code login with PKCE.
Configure their issuer, public client IDs, redirect URIs and scopes against the
same identity provider as the API. See [dashboard setup](OIDC_DASHBOARD.md).
Without client configuration, the pilot token controls remain available.
Use HTTPS endpoints for both clients.

Explicit `prod` takes precedence if a local profile is also active. Local
`dev` and `test` profiles alone allow unauthenticated requests and must never
be exposed publicly.
