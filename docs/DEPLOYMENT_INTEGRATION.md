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
- Environmental data and experimental model use are opt-in. Confirm provider
  terms and independent validation before enabling them.

## Acceptance checks

Use an isolated staging database and test identities with the appropriate
scopes. Submit a report with a photo, retry the same ID, review it, approve a
pilot alert, check outbox delivery and acknowledge it from a test device.
Restart the backend and verify report history and photo preview still work.
Cancel the alert and verify the device clears it. Test an expired token,
network loss, and a conflicting retry with different evidence.

The Android and dashboard clients need an identity-provider login integration
for unattended production use. Their current manually supplied session tokens
are intended for pilot testing. Configure HTTPS endpoints for both clients.
