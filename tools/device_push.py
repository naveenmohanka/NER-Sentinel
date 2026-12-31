"""One opt-in Android FCM test on one authorized debug device. Python 3.10+, stdlib only."""
import argparse
import contextlib
import http.client
import json
import os
from pathlib import Path
import re
import secrets
import shutil
import socket
import subprocess as sp
import sys
import time
import tempfile

PROJECT = "ner-sentinel-pilot-test"
PACKAGE = "com.kiit.nersentinel"
MOBILE = Path(__file__).resolve().parents[1] / "mobile"
ERRORS = {
    "NO_FIREBASE": "Install the Firebase-configured debug app first.",
    "WRONG_PROJECT": "The installed app uses a different Firebase project.",
    "OPT_IN_REQUIRED": "Enable background notifications in the app first.",
    "NOTIFICATIONS_BLOCKED": "Allow app notifications and the Pilot alerts channel in Android.",
    "REGISTRATION_FAILED": "Check the device network and Google Play services, then retry.",
}


class Stop(Exception):
    pass


def program(name, candidates):
    for path in candidates:
        if path.is_file():
            return str(path)
    found = shutil.which(name)
    if not found:
        raise Stop(f"Cannot find {name}. Check your SDK installation.")
    return found


def run(args, hint, timeout=30):
    result = sp.run(args, capture_output=True, timeout=timeout)
    if result.returncode:
        raise Stop(hint)
    return result.stdout.decode("utf-8", errors="replace").strip()


def build_test():
    windows = os.name == "nt"
    env = os.environ.copy()
    if windows and not env.get("JAVA_HOME"):
        jbr = Path(env.get("ProgramFiles", r"C:\Program Files")) / "Android/Android Studio/jbr"
        if (jbr / "bin/java.exe").exists():
            env["JAVA_HOME"] = str(jbr)
    wrapper = [str(MOBILE / "gradlew.bat")] if windows else ["bash", "gradlew"]
    print("Building the Android instrumentation APK...", flush=True)
    status = sp.run([*wrapper, ":app:assembleDebugAndroidTest"], cwd=MOBILE, env=env)
    apk = MOBILE / "app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
    if status.returncode or not apk.is_file():
        raise Stop("Test APK build failed. Check Gradle output and mobile/local.properties.")
    return apk


def request(auth, message, validate):
    # Direct TLS to the fixed FCM endpoint. Never follow redirects or echo credentials.
    if set(message) != {"token", "android", "data"} or not message["token"]:
        raise Stop("A single-device FCM address is required.")
    body = json.dumps({"validate_only": validate, "message": message})
    headers = {"Authorization": "Bearer " + auth, "Content-Type": "application/json",
               "X-Goog-User-Project": PROJECT}
    with contextlib.closing(http.client.HTTPSConnection("fcm.googleapis.com", timeout=15)) as conn:
        conn.request("POST", f"/v1/projects/{PROJECT}/messages:send", body, headers)
        response = conn.getresponse()
        status = response.status
        response.read()
    if not 200 <= status < 300:
        hint = {401: "Check your Application Default Credentials.",
                403: "Check project access, quota permission and FCM send permission.",
                404: "Check the installed app's registration and Firebase project.",
                429: "Wait before retrying."}.get(status, "Check Firebase project configuration.")
        raise Stop(f"FCM HTTP {status}. {hint}")


def line(stream, stage="response"):
    data = stream.readline(8192)
    if not data.endswith(b"\n"):
        raise Stop(f"Device probe disconnected during {stage}.")
    return data.decode("ascii").strip()


def exchange(stream, session, auth, live, workflow=None):
    stream.write((session[:32] + "\n").encode())
    if not secrets.compare_digest(line(stream, "handshake"), "READY " + session[32:]):
        raise Stop("Device handshake failed.")
    stream.write((PROJECT + "\n").encode())
    print("DEVICE LINK READY - checking Firebase registration.", flush=True)
    registration = line(stream, "Firebase registration")
    if registration in ERRORS:
        raise Stop(ERRORS[registration])
    match = re.fullmatch(r"DEVICE ([0-9a-f-]{36}) (\d{13}) ([A-Za-z0-9_:.=-]{20,4096})", registration)
    if not match:
        raise Stop("Unexpected device response. No send attempted.")
    alert_id, device_time, address = match.groups()
    print("REGISTERED - validating FCM request.", flush=True)
    message = {
        "token": address,
        "android": {"ttl": "90s", "priority": "normal", "restricted_package_name": PACKAGE},
        "data": {"alert_id": alert_id, "kind": "APPROVE", "revision": "1",
                 "expires_at": str(int(device_time) + 120000)},
    }
    request(auth, message, True)
    print("VALIDATED - Firebase accepted the dry run.", flush=True)
    if not live:
        stream.write(b"STOP\n")
        return
    if workflow is not None:
        workflow(address, stream)
        return
    request(auth, message, False)
    print("ACCEPTED - one device only. Checking Android for up to 60 seconds...", flush=True)
    stream.write(b"SENT\n")
    if line(stream) != "POSTED":
        raise Stop("NOT OBSERVED - FCM accepted the request but Android posting was not confirmed.")
    print("POSTED - Android reported the matching NER Sentinel notification.", flush=True)


def instrument_command(adb, session, transport):
    return [*adb, "shell", "am", "instrument", "-w", "-r", "-e", "class",
        PACKAGE + ".DevicePushProbe", "-e", "probeSession", session, *transport,
        PACKAGE + ".test/androidx.test.runner.AndroidJUnitRunner"]


def diagnostic(log):
    log.seek(0)
    output = log.read().decode("utf-8", errors="replace")
    stages = re.findall(r"probeStage=(STARTED|HANDSHAKE_REJECTED|HANDSHAKE_OK|REGISTRATION_REQUEST|REGISTERED)\b", output)
    errors = [name for name in ("SecurityException", "SocketTimeoutException", "ConnectException", "IOException",
              "IllegalStateException", "AssertionError", "Process crashed", "INSTRUMENTATION_FAILED")
              if name in output]
    print("Probe diagnostics:", "stage=" + (stages[-1] if stages else "not reported"),
          "failure=" + (", ".join(errors) if errors else "no classified exception"), flush=True)


@contextlib.contextmanager
def instrumentation(adb, session, transport):
    # Capture runner status without writing or displaying arbitrary exception text.
    with tempfile.TemporaryFile() as log:
        process = sp.Popen(instrument_command(adb, session, transport), stdout=log, stderr=sp.STDOUT)
        try:
            yield process
        except BaseException:
            if process.poll() is None:
                try:
                    process.wait(timeout=3)
                except sp.TimeoutExpired:
                    pass
            diagnostic(log)
            raise
        finally:
            try:
                process.wait(timeout=10)
            except sp.TimeoutExpired:
                process.kill()
                process.wait()


def probe(adb, auth, live, workflow=None):
    # The private adb channel avoids USB reverse socket interruptions.
    session = secrets.token_hex(32)
    capability = sp.run([*adb, "shell", "run-as", PACKAGE, "pwd"], capture_output=True, timeout=15)
    if capability.returncode == 0:
        from probe_transport import PrivateProbe
        print("Using the authorized device's private debug channel.", flush=True)
        with PrivateProbe(adb, PACKAGE, session) as stream:
            with instrumentation(adb, session, ["-e", "probeTransport", "private-files"]) as process:
                stream.process = process
                exchange(stream, session, auth, live, workflow)
        return
    print("Private debug channel unavailable; using ADB reverse.", flush=True)
    with socket.socket() as server:
        server.bind(("127.0.0.1", 0))
        server.listen(1)
        server.settimeout(1)
        local = f"tcp:{server.getsockname()[1]}"
        port = run([*adb, "reverse", "tcp:0", local], "ADB reverse failed. Reconnect the device.")
        if not port.isdigit() or not 0 < int(port) <= 65535:
            raise Stop("ADB did not return a port. Check Android SDK platform-tools.")
        try:
            with instrumentation(adb, session, ["-e", "probePort", port]) as process:
                deadline = time.monotonic() + 40
                while time.monotonic() < deadline and process.poll() is None:
                    try:
                        peer, _ = server.accept()
                    except socket.timeout:
                        continue
                    with peer, peer.makefile("rwb", buffering=0) as stream:
                        peer.settimeout(75)
                        exchange(stream, session, auth, live, workflow)
                    break
                else:
                    raise Stop("Probe did not start. Check the installed debug build and signing key.")
        finally:
            result = sp.run([*adb, "reverse", "--remove", "tcp:" + port], capture_output=True, timeout=10)
            if result.returncode:
                print("Check the temporary ADB reverse mapping after reconnecting.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", required=True, help="Exact serial from adb devices")
    parser.add_argument("--workflow", action="store_true", help="Run isolated server review and FCM delivery")
    parser.add_argument("--dashboard", action="store_true", help="Review and approve in local dashboard during workflow")
    parser.add_argument("--reuse-dashboard-deps", action="store_true", help="Reuse dependencies from a successful npm ci")
    parser.add_argument("--send", action="store_true", help="Deliver one message after validation")
    args = parser.parse_args()
    if args.reuse_dashboard_deps and not args.dashboard:
        parser.error("--reuse-dashboard-deps requires --dashboard.")
    if (args.workflow and not args.send) or (args.dashboard and not args.workflow):
        parser.error("Workflow requires --send, dashboard requires --workflow.")
    if not re.fullmatch(r"[A-Za-z0-9_.:-]+", args.serial):
        raise Stop("Invalid device serial.")
    env = os.environ
    roots = [Path(env[key]) for key in ("ANDROID_HOME", "ANDROID_SDK_ROOT") if env.get(key)]
    roots.append(Path(env.get("LOCALAPPDATA", Path.home())) / "Android/Sdk")
    adb = [program("adb", [p / "platform-tools/adb.exe" for p in roots]), "-s", args.serial]
    gcloud = program("gcloud", [
        Path(env[key]) / "Google/Cloud SDK/google-cloud-sdk/bin/gcloud.cmd"
        for key in ("ProgramFiles(x86)", "ProgramFiles", "LOCALAPPDATA") if env.get(key)])
    hint = "Connect the selected device, unlock it and allow USB debugging."
    if run([*adb, "get-state"], hint) != "device":
        raise Stop(hint)
    if "package:" not in run([*adb, "shell", "pm", "path", PACKAGE], "Install NER Sentinel debug first."):
        raise Stop("Missing NER Sentinel debug app.")
    print("Target:", run([*adb, "shell", "getprop", "ro.product.model"], hint))
    print("Finish any open draft before running instrumentation. The app process will restart.")
    apk = build_test()
    workflow = None
    sys.modules.setdefault("device_push", sys.modules[__name__])
    if args.workflow:
        from pilot_rehearsal import prepare
        workflow = prepare(args.dashboard, args.reuse_dashboard_deps)
    auth = run([gcloud, "auth", "application-default", "print-access-token"],
               "ADC unavailable. Check gcloud auth application-default login.", 60)
    if not auth or any(char.isspace() for char in auth):
        raise Stop("No usable ADC access token.")
    hint = "Test APK install failed. Check the USB installation prompt and debug signing key."
    print("Installing the companion test APK. Accept the tablet prompt if shown.", flush=True)
    if "Success" not in run([*adb, "install", "-r", "-t", str(apk)], hint, 120):
        raise Stop(hint)
    probe(adb, auth, args.send, workflow)


if __name__ == "__main__":
    try:
        main()
    except Stop as error:
        print("STOP:", error)
        sys.exit(1)
    except (OSError, sp.SubprocessError, UnicodeError, http.client.HTTPException) as error:
        print("STOP:", type(error).__name__, "- check USB and network. If accepted, check the tablet before retrying.")
        sys.exit(1)
