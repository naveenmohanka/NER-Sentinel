# Hosted staging on Render

The optional root `render.yaml` defines a separate staging API, dashboard and
PostgreSQL database. It does not provision anything until an operator creates
a Blueprint instance in Render. Services point at
`integration/field-reporting-review`; automatic deploys are off. Review the
resource names and plan availability before syncing an existing Blueprint.

The template selects free plans. Free web services sleep after inactivity and
free PostgreSQL expires after 30 days. Use only synthetic staging data, export
anything needed before expiry, and obtain approval before choosing paid plans.
See https://render.com/docs/free for current limits.

## Setup

1. Register a trusted HTTPS OIDC provider and separate public clients for the
   dashboard and Android. Follow [OIDC_DASHBOARD.md](OIDC_DASHBOARD.md) for
   scopes, audience, redirect URIs and Android Gradle properties.
2. In Render, create a Blueprint from this repository and the integration branch.
   Review the proposed resources and supply the `sync: false` values. The API
   needs the issuer, audience and exact dashboard HTTPS origin. The dashboard
   needs the API HTTPS origin, issuer and public client ID. If service URLs are
   assigned during creation, use the assigned URLs and rebuild after updating
   the environment values. Never put an OIDC client secret in a public value.
3. Render supplies the private database connection string to the API. The
   hosted profile separates credentials from the JDBC URL and fails startup
   when required configuration is missing. Database-backed evidence storage is
   enabled. Push and environmental feeds are disabled in this template.
4. Deploy the API, then rebuild and deploy the dashboard with its public
   build-time settings. Register the dashboard's exact `/auth/callback` URI
   and the Android redirect URI with the provider. Restrict API scopes to
   appropriate test identities.
5. Run [STAGING_CHECKS.md](STAGING_CHECKS.md) with short-lived staging tokens.
   Test a synthetic photo report, retry, review and restart persistence using
   [DEPLOYMENT_INTEGRATION.md](DEPLOYMENT_INTEGRATION.md). Test Android against
   the HTTPS API using `-PNER_API_BASE_URL=https://YOUR-API/` and the OIDC
   Gradle properties. FCM needs separate approved staging configuration and
   physical-device acceptance.

Do not use real citizen evidence until access, retention, backups and security
review are complete. Rotate any previously exposed credential before hosting.
The CI container builds verify image construction; they do not establish
provider login, hosted connectivity or device delivery.
