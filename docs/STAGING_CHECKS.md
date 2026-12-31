# Read-only staging checks

After configuring a staging API with production security enabled, run:

```powershell
python tools/staging_smoke.py --base-url https://YOUR-STAGING-API
```

For a sleeping staging service, add `--warmup-seconds 120`. The tool waits
for the public zones endpoint before checking authentication. It retries only
transient readiness failures, within the requested budget (maximum 300 seconds).

Provide short-lived access tokens through the environment as
`SENTINEL_SMOKE_READ_TOKEN` (reports.read) and
`SENTINEL_SMOKE_ALERT_TOKEN` (alerts.receive). Use your secret manager or
secure shell input to set them. Do not commit tokens or paste them into logs.
The tool checks public zones, anonymous denial and authorized reads. It does
not create reports, publish alerts, or send notifications. Redirects are not
followed and response bodies are not printed.

For connectivity only, add `--public-only`. For a local HTTP test, add
`--allow-local`. Local dev profiles permit anonymous access, so the full
security check should run against a production-profile staging instance.

A successful run does not establish FCM delivery or persistence across a
restart. Use the isolated device rehearsal and the acceptance checks in
DEPLOYMENT_INTEGRATION.md for those checks.
