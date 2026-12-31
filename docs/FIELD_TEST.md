# Physical Android field reporting rehearsal

This is a local staging exercise, not an operational emergency-reporting service.
Use a test incident type and a JPEG/PNG photo of a neutral object. The current
location is shared only if you choose to grant permission and attach it. Do not
use someone else's information, a photo of a person, or an actual emergency.

## Prerequisites

- The Windows/Linux development worktree containing this revision, Android SDK,
  Java/JDK, Python 3.10+ and an authorized USB-connected Android device.
- Android Studio's local.properties points to the installed Android SDK.
- The main NER Sentinel app can remain installed. This rehearsal does not use
  its database, credentials, subscriptions or stored reports.

Run from the repository root (replace SERIAL with the selected adb serial):

```sh
python tools/field_rehearsal.py --serial SERIAL
```

The script builds and installs **NER Sentinel Field Test**, package
`com.kiit.nersentinel.fieldtest`. It is a separate debug-signed build type with
its own Android data, an always-visible field-test banner and a fixed
loopback-only endpoint. Firebase's initialization provider and the app's
messaging service are removed from this variant; push subscription controls are
disabled. The script does not require Firebase credentials or Google Cloud CLI.

The Java backend uses a fresh in-memory H2 database, a temporary upload
directory, a randomly chosen laptop loopback port and the dev profile. Live
environment/model calls and push delivery are disabled. It is not open to the
LAN. The script opens the test device's loopback port through ADB reverse only
after you confirm the report is queued. It refuses to replace an existing
mapping. Do not expose that local dev server to the internet.

## Device steps

1. Wait for FIELD TEST READY. Select the separate Field Test app. Choose a test
   incident type, obtain current location voluntarily and attach a non-personal
   JPEG or PNG up to 10 MB.
2. After location and photo selection, switch off Wi-Fi and mobile data.
   Submit. Open My reports and check the entry is **Queued**. Press Enter in
   the laptop terminal. The script checks that the disconnected backend has
   received nothing.
3. Wait for USB LINK READY and restore your usual internet connection. Keep
   Field Test open. WorkManager should upload using the private USB mapping
   (it can take a few minutes after a failed retry).
4. The script checks exactly one report arrived, its client and server IDs,
   valid coordinates, pending review and a decoded JPEG preview of the uploaded
   photo. It checks that no alert was published or queued. Your coordinates and
   image are not printed. Confirm My reports says **Sent** and Alerts says
   **No active notices** before pressing Enter.

PASS means the server-side checks and user-confirmed app steps completed. The
runner does not itself inspect Android UI, verify GPS accuracy, or assert the
radio state. The prior FCM workflow has a separate automated device probe.
This exercise does not verify production authentication, cloud staging,
geographic coverage or real emergency delivery.

On completion (or Ctrl+C), the local server and temporary USB mapping are
cleaned up. The normal app remains unchanged. The separate Field Test app
retains its own local report/photo until it is uninstalled or explicitly reset.
If you need a fresh run, use:

```sh
python tools/field_rehearsal.py --serial SERIAL --reset-test-app
```

This option clears only the explicitly named Field Test application's data;
it never clears the normal app. Do not use the Field Test build for real
reports. A retained temporary-directory warning means the laptop test files
could not be removed automatically.

## Implementation changes

- New reports get an installation-scoped random pseudonym instead of the
  shared hardcoded phone identifier. Previously stored reports retain theirs.
- JPEG/PNG content and size are checked before saving a private durable image.
  Existing PNG attachments with a JPG filename are recognized by their content.
  Uploads do not create a new temporary cache copy per retry. Missing or
  unsupported local images become a visible failed report rather than silently
  disappearing.
- CI builds the separate Field Test variant and runs the offline tool and image
  format unit tests. The physical USB rehearsal still requires the device owner.
