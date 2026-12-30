"""Local-only synthetic rehearsal through the real server and FCM worker."""
import contextlib
import json
import os
from pathlib import Path
import secrets
import shutil
import socket
import subprocess as sp
import tempfile
import time
import urllib.error
import urllib.request
import uuid
import webbrowser

from device_push import MOBILE, PROJECT, Stop, line

ROOT = MOBILE.parent
WEB = ROOT / "web-dashboard"


def free_port():
    with socket.socket() as listener:
        listener.bind(("127.0.0.1", 0))
        return listener.getsockname()[1]


def api(port, resource, value=None):
    url = f"http://127.0.0.1:{port}/api/v1/{resource}"
    request = urllib.request.Request(url, headers={"Content-Type": "application/json"},
        data=None if value is None else json.dumps(value).encode())
    # localhost HTTP only; never use proxy configuration or follow redirects.
    class NoRedirect(urllib.request.HTTPRedirectHandler):
        def redirect_request(self, *args):
            raise Stop("Unexpected local API redirect.")
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), NoRedirect())
    with opener.open(request, timeout=5) as response:
        body = response.read()
        return json.loads(body) if body else None


def wait_for(check, seconds, hint, process=None):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        if process is not None and process.poll() is not None:
            raise Stop("Local server exited. " + hint)
        try:
            result = check()
        except (OSError, urllib.error.URLError):
            result = None
        if result:
            return result
        time.sleep(0.5)
    raise Stop(hint)


@contextlib.contextmanager
def service(args, env, directory, name):
    # Do not include the environment or logs in errors; it may contain ADC metadata.
    with open(Path(directory) / (name + ".log"), "wb") as log:
        child = sp.Popen(args, env=env, cwd=directory, stdout=log, stderr=sp.STDOUT)
        try:
            yield child
        finally:
            if child.poll() is None:
                child.terminate()
                try:
                    child.wait(timeout=10)
                except sp.TimeoutExpired:
                    child.kill()
                    child.wait()


def local_env():
    env = {k: v for k, v in os.environ.items()
           if not k.upper().startswith(("SPRING_", "SENTINEL_", "FCM_", "SERVER_", "DATABASE_"))
           and k.upper() not in {"JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "_JAVA_OPTIONS",
                                "GOOGLE_APPLICATION_CREDENTIALS", "NEXT_PUBLIC_API_BASE_URL"}}
    if os.name == "nt" and not env.get("JAVA_HOME"):
        jbr = Path(env.get("ProgramFiles", r"C:\Program Files")) / "Android/Android Studio/jbr"
        if (jbr / "bin/java.exe").exists():
            env["JAVA_HOME"] = str(jbr)
    return env


def operation(port, stream, dashboard_port=None):
    # Synthetic data deliberately uses the Gangtok pilot zone. Never upload local phone reports.
    if any(api(port, resource) for resource in ("reports", "alerts", "alerts/delivery")):
        raise Stop("Local test database was not empty. No report was created.")
    record = api(port, "reports", {
        "client_report_id": str(uuid.uuid4()), "device_id": "SYNTHETIC-REHEARSAL",
        "report_type": "road_blockage", "lat": 27.3314, "lng": 88.6138,
        "timestamp": int(time.time() * 1000), "offline_synced": True})
    if record.get("zone_id") != "ZONE-A" or record.get("success") is not True:
        raise Stop("Synthetic report did not reach Zone A.")
    report = record["report_id"]
    print("REPORT STORED - synthetic Zone A report.", flush=True)
    if dashboard_port:
        print(f"Open http://127.0.0.1:{dashboard_port}/#reports. Review the only report, choose Verify,"
              " enter 'Test exercise' and save.", flush=True)
        webbrowser.open(f"http://127.0.0.1:{dashboard_port}/#reports")
    else:
        api(port, f"reports/{report}/reviews", {
            "status": "VERIFIED", "expected_version": 0, "reason": "Synthetic rehearsal"})
    candidate = wait_for(lambda: next((row for row in api(port, "alerts")
        if row["reportId"] == report and row["status"] == "PENDING"), None),
        180 if dashboard_port else 10, "No pending candidate created.")
    alert = candidate["id"]
    if api(port, "alerts/inbox") or api(port, "alerts/delivery"):
        raise Stop("Unapproved notice was published or queued.")
    print("VERIFIED - candidate pending, no notification sent yet.", flush=True)
    if dashboard_port:
        print(f"Open http://127.0.0.1:{dashboard_port}/alerts-status and review the candidate."
              " Enter 'Test exercise' and approve.", flush=True)
        webbrowser.open(f"http://127.0.0.1:{dashboard_port}/alerts-status")
    else:
        api(port, f"alerts/{alert}/actions", {
            "action": "APPROVE", "version": candidate["version"], "reason": "Synthetic rehearsal"})
    wait_for(lambda: any(row["id"] == alert for row in api(port, "alerts/inbox")),
             180 if dashboard_port else 10, "Approval did not publish the notice.")
    print("APPROVED - published to the isolated inbox.", flush=True)
    stream.write(("WORKFLOW " + alert + "\n").encode())
    events = wait_for(lambda: next((row for row in api(port, "alerts/delivery")
        if row["alert"] == alert and row["kind"] == "APPROVE" and row["state"] in ("SENT", "FAILED")), None),
        65, "FCM worker has not confirmed acceptance. Check device before retrying.")
    if events["state"] != "SENT":
        raise Stop("The backend delivery worker failed. Check ADC access.")
    print("OUTBOX SENT - automatic backend sender received FCM acceptance.", flush=True)
    if line(stream) != "POSTED":
        raise Stop("Backend accepted by FCM, but matching Android notification was not observed.")
    print("POSTED - Xiaomi received the notice generated by the officer approval.", flush=True)
    print("Look at the notification now. The test cancels it in 12 seconds.", flush=True)
    time.sleep(12)
    published = next(row for row in api(port, "alerts") if row["id"] == alert)
    api(port, f"alerts/{alert}/actions", {"action": "CANCEL", "version": published["version"],
        "reason": "Synthetic rehearsal finished"})
    if api(port, "alerts/inbox"):
        raise Stop("Cancelled notice remained in the test inbox.")
    stream.write(b"CANCEL\n")
    wait_for(lambda: any(row["alert"] == alert and row["kind"] == "CANCEL" and row["state"] == "SENT"
        for row in api(port, "alerts/delivery")), 65, "Cancellation was not accepted by FCM.")
    if line(stream) != "REMOVED":
        raise Stop("Cancellation accepted, but Android removal was not observed.")
    print("PASS - report, review, publication, worker send, device notification and cancellation.", flush=True)


def prepare(dashboard, reuse_dashboard_deps=False):
    env = local_env()
    java = (Path(env.get("JAVA_HOME", "")) / "bin" / ("java.exe" if os.name == "nt" else "java"))
    java = str(java.resolve()) if java.is_file() else shutil.which("java")
    if not java:
        raise Stop("Java was not found. Install or configure the Android Studio JDK.")
    if dashboard and not (shutil.which("npm") and shutil.which("node")):
        raise Stop("Dashboard requires Node.js and npm. Run without --dashboard for the API workflow.")
    port = free_port()
    web_port = free_port() if dashboard else None
    maven = [str(ROOT / "mvnw.cmd")] if os.name == "nt" else ["bash", "./mvnw"]
    print("Building local backend...", flush=True)
    if sp.run([*maven, "-DskipTests", "package"], cwd=ROOT, env=env).returncode:
        raise Stop("Backend build failed. Check the Maven output.")
    jar = ROOT / "target/demo-0.0.1-SNAPSHOT.jar"
    if not jar.is_file():
        raise Stop("Backend JAR was not produced.")
    if dashboard:
        print("Building the local dashboard...", flush=True)
        env["NEXT_PUBLIC_API_BASE_URL"] = f"http://127.0.0.1:{port}"
        npm = shutil.which("npm")
        if reuse_dashboard_deps and not (WEB / "node_modules/next/dist/bin/next").is_file():
            raise Stop("Existing dashboard dependencies not found. Omit --reuse-dashboard-deps.")
        commands = (["run", "build"],) if reuse_dashboard_deps else (["ci"], ["run", "build"])
        for args in commands:
            if sp.run([npm, *args], cwd=WEB, env=env).returncode:
                raise Stop("Dashboard build failed. Run without --dashboard to test the APIs.")

    def execute(address, stream):
        runtime = env.copy()
        runtime["SENTINEL_PUSH_REHEARSAL_TOKEN"] = address
        with tempfile.TemporaryDirectory(prefix="ner-rehearsal-") as directory, contextlib.ExitStack() as stack:
            server = stack.enter_context(service([java, "-jar", str(jar),
                "--spring.config.location=classpath:/application.properties",
                "--spring.profiles.active=dev", "--server.address=127.0.0.1",
                f"--server.port={port}", "--spring.datasource.url=jdbc:h2:mem:rehearsal_" + secrets.token_hex(16),
                "--spring.datasource.username=sa", "--spring.datasource.password=",
                "--sentinel.upload-dir=" + str(Path(directory) / "uploads"),
                "--sentinel.environment.enabled=false", "--sentinel.model.experimental-enabled=false",
                "--sentinel.push.enabled=true", "--sentinel.push.rehearsal=true",
                "--sentinel.push.project-id=" + PROJECT, "--sentinel.push.interval-ms=1000",
                "--sentinel.cors-origins=http://127.0.0.1:" + str(web_port or 3000)],
                runtime, directory, "backend"))
            # Check the server's own startup log before calling the local API.
            log = Path(directory) / "backend.log"
            wait_for(lambda: log.is_file() and f"Tomcat started on port {port}" in
                log.read_text(errors="replace"), 60, "Isolated backend did not start.", server)
            if dashboard:
                web = stack.enter_context(service([shutil.which("node"),
                    str(WEB / "node_modules/next/dist/bin/next"), "start", str(WEB),
                    "--hostname", "127.0.0.1", "--port", str(web_port)], env, directory, "dashboard"))
                wait_for(lambda: socket_ready(web_port), 30, "Local dashboard did not start.", web)
            operation(port, stream, web_port)
        print("Local rehearsal servers stopped. Normal app data and backend configuration unchanged.", flush=True)
    return execute


def socket_ready(port):
    with socket.create_connection(("127.0.0.1", port), timeout=1):
        return True
