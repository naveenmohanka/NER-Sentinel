# Isolated staging verification

The `Isolated staging integration` GitHub Actions workflow starts a disposable
PostgreSQL database, Keycloak realm and production-profile backend on the
runner. It obtains real, short-lived OIDC access tokens and checks the
read-only staging smoke test, audience rejection and scope separation.
It then submits a synthetic multipart photo report, checks identical and conflicting
retries, verifies officer access and revision conflicts, approves a multilingual
notice, acknowledges it twice, and inspects the durable outbox. After restarting
the backend against the same PostgreSQL instance, it verifies the report, photo,
review, approval and acknowledgement remain, then cancels the notice and checks
the ordered audit history. Push delivery remains disabled; the checks confirm
outbox events are queued without external sends. Finally, it stops the backend,
uses PostgreSQL's custom-format dump and restores to a fresh disposable database.
The backend connects to that database and checks the original report ID, exact
photo-preview digest, review history, cancellation, acknowledgement and outbox.
The synthetic backup is deleted after restore. Hosted backup storage, encryption,
retention and recovery objectives must still be configured separately.
The database and identity provider are removed with the runner. Push and
environmental providers are disabled. The credentials in the realm file are
synthetic and intended only for the isolated CI network.

The workflow runs on pull requests targeting main, develop or
integration/field-reporting-review. It can also be run manually when the
workflow is present on the repository default branch.

This verifies the isolated backend and identity contract. Hosted staging still
requires an approved hosting environment, HTTPS URLs, persistent PostgreSQL,
a real identity provider and secrets in the host's secret manager. FCM device
delivery and hosted restart persistence require separate acceptance checks described
in [deployment integration](DEPLOYMENT_INTEGRATION.md). Never reuse the CI
realm credentials for hosted deployments.
