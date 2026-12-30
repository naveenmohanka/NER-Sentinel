# Pilot alert workflow

A verified landslide or road blockage report assigned to a pilot zone creates a
pending candidate. The source review and candidate are recorded in one database
transaction. Officers inspect the source in the field report queue, then approve
or cancel the candidate in Alerts & Status with a reason. The approval publishes
a fixed advisory in English, Hindi and Nepali for up to six hours from creation.
The wording requires local guidance. It does not issue evacuation instructions.

Reopening or rejecting the source report cancels its active candidate or notice.
Recording road clearance also cancels the associated notice. Approval and cancellation
use a version check. Every transition has an actor and timestamp. Expired notices
are omitted from the inbox. Acknowledgements are idempotent per token subject and alert.

## Access

| API | Production scope |
| --- | --- |
| GET /api/v1/alerts, GET /api/v1/alerts/{id}/history | alerts.manage |
| POST /api/v1/alerts/{id}/actions | alerts.manage |
| GET /api/v1/alerts/inbox, POST /api/v1/alerts/{id}/ack | alerts.receive |

Action JSON contains action (APPROVE or CANCEL), reason and version from the queue.
JWT subjects identify officers and recipients. Use individual identities from the
configured issuer. The dev and test profiles use a fixed local identity and must
remain on an isolated test network.

## Android

Open Alerts from the bottom bar or the bell on Home. For production, open
Settings → Connection session and enter a short-lived token with `alerts.receive`.
Home and Alerts share a feed that checks every 15 seconds while visible. A
connection failure is shown separately from a successful empty response.
Choose English, Hindi or Nepali for notice messages. The choice is stored on
the device. Tap Acknowledge to record receipt in the app.

Screen notifications apply to the open inbox. Background notifications are a
separate opt-in in Alerts and Settings. They require a configured Firebase client
and sender. See [background alert setup](BACKGROUND_ALERTS.md). Both use the
Android notification permission on Android 13 and later. No SMS or guaranteed
delivery is provided. The pilot covers all zones. Follow official channels
for emergencies.

## Verification

Run mvn test, npm run build in web-dashboard, and the Android debug build and unit
tests in mobile. Test candidate creation, approval, acknowledgement, cancellation
and source reopening with synthetic reports on an isolated database. Configure a
real identity provider and validate devices, translations, delivery and operational
procedures before any deployment.
