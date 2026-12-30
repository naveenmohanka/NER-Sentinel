# Background pilot notifications

The server queues an opaque FCM data message when an officer approves a notice
or cancels an approved notice. The outbox is committed with the alert transition.
Delivery is disabled by default. The worker retries failed requests with backoff
and skips obsolete approvals. A successful send means FCM accepted the request.
It does not prove device delivery.

## Configure a test environment

1. Create a Firebase project and register Android application ID
   `com.kiit.nersentinel`. Enable the Firebase Cloud Messaging HTTP v1 API.
2. Configure Application Default Credentials on the server with permission to send
   FCM messages for that project. Prefer workload identity. For isolated local
   testing, point `GOOGLE_APPLICATION_CREDENTIALS` to a protected service account
   file outside the repository. Set `FCM_PROJECT_ID` and
   `SENTINEL_PUSH_ENABLED=true`. Restart the server.
3. Supply `FCM_APP_ID`, `FCM_API_KEY`, `FCM_SENDER_ID` and `FCM_PROJECT_ID` as
   local Gradle properties when building Android. Alternatively, place the downloaded
   `google-services.json` in `mobile/app/`. It is ignored by Git. All four properties,
   when supplied, take precedence over the file.
   These are client configuration values. Keep server credentials out of the app
   and source control.
4. Open Alert inbox on a test device and enable background notifications.
   Grant Android notification permission. Configure an identity session with
   `alerts.receive` to read notices. The subscription uses the pilot topic
   `ner_sentinel_pilot`.

## Check one Android debug device

Use your own authorized test device with the pilot debug app installed and Google
Play services available. Enable background notifications in the app, finish any
draft and leave the device unlocked. Instrumentation restarts the app process.
Use Python 3.10 or newer, the Android SDK, the same debug signing key as the
installed build and the Google Cloud CLI with local ADC for an authorized sender.

From the repository root, replace SERIAL with the exact value from `adb devices`.

```sh
python tools/device_push.py --serial SERIAL
python tools/device_push.py --serial SERIAL --send
```

The first command only validates. The second repeats validation, then requests
one short-lived data message for that installation. The tool builds and installs
the companion test APK `com.kiit.nersentinel.test` and leaves it installed for
reuse. It does not install the main app, change the subscription, create a database
notice or send to the pilot topic. The test APK asks the SDK for the current device
address, which goes through a temporary ADB loopback connection to the local tool.
The Google access token stays on the computer. Neither value is printed or saved
by the tool. Use a trusted machine and USB connection.

- VALIDATED means Firebase accepted a dry run.
- ACCEPTED means Firebase accepted a send request.
- POSTED means Android reported an active notification matching the test ID.
  The standard prompt asks you to check the inbox. The inbox itself is unchanged.
- NOT OBSERVED means the notification could not be confirmed within 60 seconds.
  A late delivery or quick dismissal is possible. Check the tablet before retrying.

This exercises the Android data-message handler while instrumentation runs.
Separately test the backend, pilot topic, and background or idle delivery on an
isolated project before relying on the full workflow.

## Operations

With `alerts.manage`, GET `/api/v1/alerts/delivery` returns up to 100 outbox
entries. POST `/api/v1/alerts/delivery/{event}/retry` requeues a failed entry.
READY entries are retained while delivery is disabled. Expired or cancelled
approvals are skipped when the worker runs. SENT means provider acceptance.
Review FAILED entries and credentials before retrying.

Topic subscriptions are public in Firebase. Messages contain opaque alert IDs,
revision, kind and expiry only. A notification prompts the user to open the
authenticated inbox. Cancellation removes a matching notification when received.
Messages may be delayed, duplicated or dropped. Android force-stop, permission
settings, connectivity and battery restrictions affect delivery. The inbox
remains authoritative. This pilot has no SMS, verified geographic subscriptions
or guaranteed emergency delivery. Test approval, cancellation, opt-out and
background delivery on physical devices before any deployment.

## Verification

Run `mvn test` and the Android debug build and unit tests in mobile.
Use a separate Firebase test project and synthetic reports for the end-to-end
device test. No live push is sent by the automated tests.
