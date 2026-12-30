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

Open Alert inbox. Configure a session token with alerts.receive in Connection session
for production. The screen refreshes every 15 seconds while open. Choose a language
and acknowledge a notice. Screen notifications can be enabled explicitly and
require Android notification permission on Android 13 and newer. They are removed
when the inbox closes or the next refresh no longer returns the notice.

This pilot has no background push service, SMS, delivery guarantee, geofenced
subscriptions or public warning authority. The inbox currently serves all pilot
zones to authenticated recipients. Acknowledgement records an app action and does
not establish delivery to a person. Use official channels for emergencies.

## Verification

Run mvn test, npm run build in web-dashboard, and the Android debug build and unit
tests in mobile. Test candidate creation, approval, acknowledgement, cancellation
and source reopening with synthetic reports on an isolated database. Configure a
real identity provider and validate devices, translations, delivery and operational
procedures before any deployment.
