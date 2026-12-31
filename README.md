# NER Sentinel

**Landslide preparedness and operational intelligence for Northeast India**

Smart India Hackathon project combining offline field reporting, officer review,
geographic evidence, environmental research and road-planning support. The current
pilot covers three illustrative zones around Gangtok, Sikkim.

NER Sentinel is a research prototype. It does not issue official landslide
warnings, certify a route as safe, or dispatch emergency responders. Follow
local authorities for real emergencies.

## Current system

| Component | Implemented capability | Scope and limitations |
| --- | --- | --- |
| Android | Kotlin/Compose, Room, GPS and photo reporting, offline queue and background sync, report history, alert inbox | USB field rehearsal passed on an authorized Xiaomi device. Nearby-device relay still needs a separate physical-device acceptance test. |
| Java backend | Spring API, persistent reports and evidence, idempotent submissions, officer review, alert lifecycle and audit history | Production routes require OIDC access tokens with appropriate scopes. |
| Web command centre | Field-report queue, map, evidence, review decisions, road planner and alert management | Pilot data and limited road network. Full hosted officer access requires an identity provider. |
| Environmental research | Timestamped Open-Meteo inputs, NASA susceptibility, historical landslide evidence and experimental model evaluation | Missing/stale inputs are marked unavailable. Experimental estimates do not trigger warnings. |
| Notifications | Approved multilingual notices, opt-in FCM worker, durable outbox and retry handling | Physical-device synthetic push rehearsal passed. Hosted public preview has push disabled. |

## Architecture

```mermaid
flowchart TD
  A[Android field app] --> B[Room offline queue]
  B --> C[Spring API]
  C --> D[PostgreSQL reports and evidence]
  D --> E[Officer review dashboard]
  E --> F[Approved pilot notice]
  F --> G[Alert inbox]
  F --> H[Durable FCM outbox]
  H --> A
  I[Environmental and GIS evidence] --> E
```

Field reports are stored on the device first. When connectivity and an authorized
session are available, the sync worker submits a stable client report ID.
Identical retries return the original receipt. Officers inspect source evidence
and independently verify or reject a report. A qualifying verified report can
create an alert candidate. Explicit approval publishes a pilot notice and an
outbox event. Every decision retains its revision and history. The experimental
hazard model does not approve notices automatically.

## Run locally

Use JDK 17, Maven, Node.js 24 and the Android SDK configured in the project.
Run the commands from the repository root. The development profile permits
unauthenticated local testing. Keep it on a trusted local development machine.

**PowerShell**

```powershell
$env:SPRING_PROFILES_ACTIVE = "dev"
mvn spring-boot:run
```

In another terminal:

```powershell
cd web-dashboard
npm ci
npm run dev
```

Open the local dashboard at http://localhost:3000 and the zones endpoint at
http://localhost:8080/api/v1/zones. Configure the dashboard API origin and
backend CORS as described in the integration documentation if they differ
from the defaults.

Open the repository's `mobile` directory in Android Studio. Android SDK location
belongs in `mobile/local.properties`; keep local Firebase configuration out of
Git. To build against the Android emulator's host loopback:

```powershell
cd mobile
.\gradlew.bat -PNER_API_BASE_URL=http://10.0.2.2:8080/ testDebugUnitTest assembleDebug
```

For physical-device testing, follow the isolated field rehearsal and background
alert docs. Release builds require HTTPS.

## Public preview

[Read-only hosted API](https://ner-sentinel-public-preview-ya9j.onrender.com/api/v1/zones)

The isolated free Render preview serves public zone data, historical evidence and
the pilot road network. Reports, protected images, alert publication and all
writes are denied. The preview can sleep when idle; its database is temporary.
A repeatable credential-free check is available:

```powershell
python tools/smoke_public_preview.py --base-url https://ner-sentinel-public-preview-ya9j.onrender.com
```

The authenticated hosted environment needs the real OIDC issuer, audience,
public client registrations, redirect URIs and exact HTTPS origins. Follow the
[Render staging guide](docs/RENDER_STAGING.md) and
[OIDC setup](docs/OIDC_DASHBOARD.md). Keep production credentials in the host's
secret manager and rotate any previously exposed credentials.

## Testing and documentation

| Area | Guide |
| --- | --- |
| Local integration | [Integration roadmap](docs/INTEGRATION_ROADMAP.md) |
| Android offline reporting | [Field rehearsal](docs/FIELD_TEST.md) |
| Operator review | [Field report review](docs/FIELD_REVIEW.md) |
| Alert lifecycle | [Pilot alerts](docs/ALERT_WORKFLOW.md), [background notifications](docs/BACKGROUND_ALERTS.md) |
| GIS evidence and routing | [Gangtok evidence](docs/SIKKIM_EVIDENCE.md), [road planning](docs/ROAD_PLANNING.md) |
| Research | [Environmental inputs and model](docs/ENVIRONMENT_AND_MODEL.md), [retrospective study](docs/RETROSPECTIVE_STUDY.md) |
| Identity and persistence | [Deployment integration](docs/DEPLOYMENT_INTEGRATION.md), [isolated staging](docs/ISOLATED_STAGING.md), [hosted smoke checks](docs/STAGING_CHECKS.md) |

Pull requests run the backend, Android, dashboard, model and staging checks.
The main branch requires independent review. Keep feature changes in branches,
integrate into develop, then promote a tested release candidate to main.

## Remaining external acceptance

- Complete real hosted OIDC login and role assignment for dashboard and Android.
- Validate official zone boundaries, road conditions, environmental data and the
  research model with relevant authorities before any operational use.
- Run physical-device mesh relay acceptance and repeat FCM acceptance using the
  intended staging environment.
- Establish credential rotation, retention, backup and restore procedures before
  accepting real citizen evidence.

## Team

| Member | Original contribution |
| --- | --- |
| Naveen | Android app and offline-first field intelligence |
| Hridant | Java backend and dynamic risk engine |
| Kalash | GIS map layers and dynamic routing |
| Shreyas | Unified command dashboard |
| Mahi | Pitch and presentation |
| Muskan | Pitch and presentation |

Developed for educational, research and hackathon purposes.

**NER Sentinel — Observe. Validate. Escalate.**
