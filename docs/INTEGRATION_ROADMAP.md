# NER Sentinel integration roadmap

## Scope of this draft

Based on develop at 6cb16583 and the dashboard from feature/unified-command-dashboard.
The draft connects the Android report queue, Spring API and dashboard map/report log.
It adds JDBC persistence, idempotent submissions, sample polygon matching, restricted CORS,
JWT authorization for production, and integration checks. Zone shapes remain illustrative. See the
[Gangtok archive](SIKKIM_EVIDENCE.md) for the district records, static NASA grid,
weather runs and Geological Survey of India sheets available under Risk Assessment.

## Run the integration locally

Use a JDK 17, Maven, Node 24 and the Android SDK required by mobile/app/build.gradle.kts.

1. Start the backend with the dev profile, for example
   `SPRING_PROFILES_ACTIVE=dev mvn spring-boot:run` on a Unix shell.
   The default H2 file is under data/. This profile permits unauthenticated requests and is
   for local testing only. Never expose it to the internet.
2. In web-dashboard, run `npm ci` then `npm run dev`. Set
   NEXT_PUBLIC_API_BASE_URL in .env.local if the backend is elsewhere. Set CORS_ORIGINS
   on the backend to the exact dashboard origin.
3. Build Android with `cd mobile && bash gradlew -PNER_API_BASE_URL=http://10.0.2.2:8080/ assembleDebug`.
   Use the host LAN address for a physical device on a trusted test network. Release
   builds disallow cleartext traffic and require an HTTPS URL ending in a slash.
4. Submit a report offline, reconnect, and check the report ID in the dashboard.
   Restart the backend and verify that the report remains. Retry the same client ID
   and check that the API returns the original report ID.

Windows PowerShell can set environment variables with `$env:SPRING_PROFILES_ACTIVE="dev"`
and run `mvn spring-boot:run` and `mobile\\gradlew.bat` from the appropriate directory.

## Production configuration and remaining dependencies

Production is the default profile. Configure OIDC_ISSUER_URI and OIDC_AUDIENCE and provide JWTs with
reports.read / reports.write scopes as appropriate. Operators reviewing field evidence need
both reports.read and reports.review. See [Field report review](FIELD_REVIEW.md). The token controls in the app and dashboard
are temporary, memory-only integration tools. Integrate the chosen identity provider
with OIDC authorization code + PKCE, refresh and logout before
production. Expired tokens require retry after reauthentication. Never commit tokens.

Set DATABASE_URL to a PostgreSQL JDBC URL, DATABASE_USER and DATABASE_PASSWORD through
a secret manager, and UPLOAD_DIR to a persistent private volume. For a scaled deployment,
replace local media with authenticated object storage and use versioned database
migrations and backups. The image endpoint checks size and file signatures, and stores
server-generated names. Add full image decoding and scanning, retention and access
controls before handling real citizen evidence. Rotate the credential previously
committed to feat/backend-final and coordinate history cleanup with repository owners.
This draft does not rotate credentials or rewrite history.

## Delivery milestones

| Priority | Work | Acceptance |
| --- | --- | --- |
| 1 | Review security, rotate exposed credentials, verify database and identity configuration | No secrets in tracked files; unauthorized writes rejected |
| 2 | Review Android Room migration, queued uploads, HTTP errors and media retention | Offline report survives restart, retry produces one server record |
| 3 | Verify API contract and geographic assignment | JSON and multipart work; out-of-area reports remain unassigned |
| 4 | Validate local boundaries and obtain georeferenced corridor and road layers | Source, version, CRS and timestamps visible |
| 5 | Integrate timestamped rainfall and optional soil/satellite observations | Missing/stale inputs visible; provider failures tested |
| 6 | Train and validate a landslide model on labelled historical data | Spatial/temporal holdouts, precision, recall, PR-AUC and ROC-AUC documented |
| 7 | Separate hazard, evidence confidence and response priority | Verified observations and exposure inform review; report count alone does not change hazard |
| 8 | Implement road graph routing and verified shelter data | Closures exclude edges; no route is returned when no suitable path exists |
| 9 | Implement alert review, approval, dispatch, cancellation and acknowledgement | Provider receipts and audit records tested with authorized operators |
| 10 | Test real device-to-device relay and multilingual warnings | Authenticated payloads, deduplication and delivery acknowledgements verified |
| 11 | Deploy staging and rehearse integrated demo | One report traceable from Room through API, map and operator review |

## Known limitations

Response and alerts still contain sample data. Alert dispatch is disabled.
Risk Assessment displays historical evidence. The map and report log read the API.
Zone geometry remains illustrative. Operators can review field reports from the dashboard. The standalone root GIS page still uses sample data.
The model requires appropriate labelled data and domain validation. Local sensor feeds,
SMS/IVR, routing and mesh relay require further work and external access. Device tests,
staging deployment and production security review remain outstanding.

## Team review

Review this draft against develop before merging. Ask the Android, backend and GIS/
dashboard owners to review their respective contracts. Run the integration workflow
and resolve failures before release. No deployment or merge is performed by this draft.

## Environmental and model milestone

See [ENVIRONMENT_AND_MODEL.md](ENVIRONMENT_AND_MODEL.md) for the Open-Meteo adapter,
research model training and validation requirements. The current engine leaves
operational hazard unassessed until a scientifically reviewed model and authoritative
zone data are available. Experimental estimates never trigger alerts.

## Road planning milestone

The [Gangtok road planner](ROAD_PLANNING.md) calculates routes on a limited
OSM graph and handles verified blockage reports and clearances. Check current
road restrictions and the matching radius in the field. Authoritative road
status, hazard penalties and verified shelter access remain outstanding.
