"""Exercise the real Android form against a disposable, USB-only local backend."""
import argparse
import contextlib
import http.client
import math
import os
from pathlib import Path
import re
import shutil
import subprocess as sp
import sys
import uuid

from device_push import MOBILE, Stop, program, run
from pilot_rehearsal import ROOT, api, free_port, local_env, rehearsal_directory, service, wait_for

PACKAGE = "com.kiit.nersentinel.fieldtest"
ACTIVITY = PACKAGE + "/com.kiit.nersentinel.MainActivity"
DEVICE_PORT = "tcp:18765"


def choose_adb(serial):
    if not re.fullmatch(r"[A-Za-z0-9_.:-]+", serial):
        raise Stop("Invalid device serial.")
    roots = [Path(os.environ[key]) for key in ("ANDROID_HOME", "ANDROID_SDK_ROOT") if os.environ.get(key)]
    roots.append(Path(os.environ.get("LOCALAPPDATA", Path.home())) / "Android/Sdk")
    return [program("adb", [root / "platform-tools/adb.exe" for root in roots]), "-s", serial]


def build():
    env = local_env()
    java_path = Path(env.get("JAVA_HOME", "")) / "bin" / ("java.exe" if os.name == "nt" else "java")
    java = str(java_path.resolve()) if java_path.is_file() else shutil.which("java")
    if not java:
        raise Stop("Java not found. Configure the Android Studio JDK.")
    gradle = [str(MOBILE / "gradlew.bat")] if os.name == "nt" else ["bash", "gradlew"]
    maven = [str(ROOT / "mvnw.cmd")] if os.name == "nt" else ["bash", "./mvnw"]
    print("Building the separate Field Test app...", flush=True)
    if sp.run([*gradle, ":app:assembleFieldTest"], cwd=MOBILE, env=env).returncode:
        raise Stop("Field Test APK build failed.")
    apks = list((MOBILE / "app/build/outputs/apk/fieldTest").glob("*.apk"))
    if len(apks) != 1:
        raise Stop("Expected one Field Test APK.")
    print("Building the isolated backend...", flush=True)
    if sp.run([*maven, "-DskipTests", "package"], cwd=ROOT, env=env).returncode:
        raise Stop("Backend build failed.")
    jar = ROOT / "target/demo-0.0.1-SNAPSHOT.jar"
    if not jar.is_file():
        raise Stop("Backend JAR was not produced.")
    return env, java, jar, apks[0]


def mappings(adb):
    result = run([*adb, "reverse", "--list"], "Cannot inspect USB reverse mappings.")
    return {parts[-2]: parts[-1] for line in result.splitlines()
            if len(parts := line.split()) >= 2}


@contextlib.contextmanager
def connect(adb, port):
    target = f"tcp:{port}"
    if DEVICE_PORT in mappings(adb):
        raise Stop("Field Test port already mapped. Stop the previous test before retrying.")
    run([*adb, "reverse", "--no-rebind", DEVICE_PORT, target],
        "Could not open the local USB connection.")
    try:
        yield
    finally:
        try:
            # Do not remove another session's mapping.
            if mappings(adb).get(DEVICE_PORT) == target:
                run([*adb, "reverse", "--remove", DEVICE_PORT], "Could not remove test mapping.")
        except (Stop, OSError, sp.SubprocessError):
            print("USB mapping cleanup not confirmed. Reconnect before repeating.", flush=True)


def install(adb, apk, reset):
    packages = run([*adb, "shell", "pm", "list", "packages", PACKAGE],
                   "Cannot inspect the selected device.").splitlines()
    if f"package:{PACKAGE}" in packages and not reset:
        raise Stop("Field Test already installed. For a fresh run, add --reset-test-app (only clears Field Test data).")
    result = run([*adb, "install", "-r", str(apk)], "Field Test install failed.", 120)
    if "Success" not in result:
        raise Stop("Field Test install not confirmed.")
    if reset:
        cleared = run([*adb, "shell", "pm", "clear", PACKAGE], "Could not clear Field Test data.")
        if "Success" not in cleared:
            raise Stop("Field Test reset not confirmed.")


def backend_args(java, jar, port, directory):
    return [java, "-jar", str(jar),
        "--spring.config.location=classpath:/application.properties",
        "--spring.profiles.active=dev", "--server.address=127.0.0.1",
        f"--server.port={port}", f"--spring.datasource.url=jdbc:h2:mem:field_{uuid.uuid4().hex}",
        "--spring.datasource.username=sa", "--spring.datasource.password=",
        "--sentinel.upload-dir=" + str(Path(directory) / "uploads"),
        "--sentinel.environment.enabled=false", "--sentinel.model.experimental-enabled=false",
        "--sentinel.push.enabled=false", "--sentinel.push.rehearsal=false"]


def check_report(rows):
    if not rows:
        return None
    if len(rows) != 1:
        raise Stop("Expected exactly one new Field Test report.")
    row = rows[0]
    if not str(row.get("device_id", "")).startswith("FIELD-TEST-"):
        raise Stop("Unexpected report origin.")
    if row.get("review_status") != "PENDING" or row.get("offline_synced") is not True:
        raise Stop("Unexpected report state.")
    try:
        uuid.UUID(row["report_id"])
        uuid.UUID(row["client_report_id"])
        lat, lng = float(row["lat"]), float(row["lng"])
        if not math.isfinite(lat) or not math.isfinite(lng) or abs(lat) > 90 or abs(lng) > 180:
            raise ValueError
    except (KeyError, TypeError, ValueError):
        raise Stop("Report ID or coordinates missing or invalid.") from None
    if not row.get("image_url"):
        raise Stop("Received report without a photo. Repeat with a JPEG or PNG attachment.")
    return row


def verify_preview(port, report):
    # The backend ID is checked, and neither coordinates nor image bytes are printed.
    with contextlib.closing(http.client.HTTPConnection("127.0.0.1", port, timeout=10)) as connection:
        connection.request("GET", f"/api/v1/reports/{report['report_id']}/preview")
        response = connection.getresponse()
        if response.status != 200 or not response.getheader("Content-Type", "").startswith("image/jpeg"):
            raise Stop("Backend could not decode the stored photo.")
        data = response.read(10 * 1024 * 1024 + 1)
        if not data.startswith(b"\xff\xd8\xff") or not data.endswith(b"\xff\xd9") or len(data) > 10 * 1024 * 1024:
            raise Stop("Backend returned an invalid JPEG preview.")


def operation(adb, port):
    if DEVICE_PORT in mappings(adb):
        raise Stop("Expected the device test endpoint to be disconnected.")
    if api(port, "reports") or api(port, "alerts") or api(port, "alerts/delivery"):
        raise Stop("Expected an empty local test database.")
    run([*adb, "shell", "am", "start", "-n", ACTIVITY], "Open NER Sentinel Field Test manually.")
    print("FIELD TEST READY - no backend connection, no production data or push.", flush=True)
    print("On the tablet, open the Field Test app's Report an Incident form.", flush=True)
    print("Choose a test incident type, get your location (only if comfortable), and attach a non-personal JPEG or PNG.", flush=True)
    print("After GPS and photo are ready, turn Wi-Fi/mobile data off and submit. Check My reports shows Queued.", flush=True)
    input("Press Enter here ONLY after the report is saved and shows Queued: ")
    if api(port, "reports") or DEVICE_PORT in mappings(adb):
        raise Stop("The backend was not isolated during the queued phase.")
    print("OFFLINE PHASE - you confirmed Queued; the backend has received no reports.", flush=True)
    with connect(adb, port):
        print("USB LINK READY - turn Wi-Fi/mobile data back on. Leave the Field Test app open.", flush=True)
        print("Waiting for WorkManager to upload the queued report (up to 4 minutes)...", flush=True)
        row = wait_for(lambda: check_report(api(port, "reports")), 240,
                       "No report arrived. Check the app's My reports and USB connection.")
        verify_preview(port, row)
        if api(port, "alerts/inbox") or api(port, "alerts/delivery"):
            raise Stop("Unexpected alert or delivery event.")
        print("REPORT RECEIVED - one pending report, valid coordinates, stable client ID and decoded photo preview.", flush=True)
        input("Confirm My reports now says Sent, and Alerts shows No active notices. Then press Enter: ")
        if len(api(port, "reports")) != 1:
            raise Stop("Unexpected duplicate report.")
        print("PASS - app form, offline queue, reconnect upload, photo preview and isolated inbox.", flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", required=True)
    parser.add_argument("--reset-test-app", action="store_true",
                        help="Clear only com.kiit.nersentinel.fieldtest before a fresh run")
    args = parser.parse_args()
    adb = choose_adb(args.serial)
    if run([*adb, "get-state"], "Connect the authorized test device.") != "device":
        raise Stop("Device is not ready.")
    if DEVICE_PORT in mappings(adb):
        raise Stop("Field Test port already mapped. Stop the earlier rehearsal first.")
    env, java, jar, apk = build()
    install(adb, apk, args.reset_test_app)
    port = free_port()
    with rehearsal_directory() as directory, service(
            backend_args(java, jar, port, directory), env, directory, "backend") as server:
        log = Path(directory) / "backend.log"
        wait_for(lambda: log.is_file() and f"Tomcat started on port {port}" in
                 log.read_text(errors="replace"), 60, "Isolated backend did not start.", server)
        operation(adb, port)
    print("Test server stopped. The normal NER Sentinel app and its data were not changed.", flush=True)


if __name__ == "__main__":
    try:
        main()
    except (KeyboardInterrupt, EOFError):
        print("\nSTOP: Field Test interrupted. The test server and USB mapping will be cleaned up.")
        sys.exit(1)
    except Stop as error:
        print("STOP:", error)
        sys.exit(1)
    except (OSError, sp.SubprocessError, http.client.HTTPException, ValueError) as error:
        print("STOP:", type(error).__name__, "- check USB, local server and app state.")
        sys.exit(1)
