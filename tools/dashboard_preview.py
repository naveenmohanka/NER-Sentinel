"""Launch the command dashboard and isolated local API; never dispatch or send push."""
import argparse
import contextlib
import os
from pathlib import Path
import shutil
import subprocess as sp
import sys
import time
import uuid

from device_push import Stop
from field_rehearsal import backend_args
from pilot_rehearsal import ROOT, WEB, api, free_port, local_env, rehearsal_directory, service, show_dashboard, socket_ready, wait_for


def seed_sample(port):
    """Explicitly synthetic demo reports, never a production data source."""
    if api(port, "reports") or api(port, "alerts") or api(port, "alerts/delivery"):
        raise Stop("Expected an empty sample database.")
    samples = [
        ("road_blockage", 27.3314, 88.6138, False),
        ("landslide", 27.3250, 88.5940, True),
        ("crack_spotted", 27.3100, 88.5900, False),
    ]
    for index, (kind, lat, lng, verify) in enumerate(samples):
        record = api(port, "reports", {
            "client_report_id": str(uuid.uuid4()), "device_id": "SYNTHETIC-DASHBOARD",
            "report_type": kind, "lat": lat, "lng": lng, "timestamp": int(time.time() * 1000) - index * 600000,
            "offline_synced": True})
        if not record.get("success"):
            raise Stop("Synthetic report not accepted.")
        if verify:
            api(port, f"reports/{record['report_id']}/reviews", {
                "status": "VERIFIED", "expected_version": 0,
                "reason": "Synthetic dashboard demonstration, not a real incident."})
    if api(port, "alerts/inbox") or api(port, "alerts/delivery"):
        raise Stop("Unexpected publication of sample notices.")


def build(env, port, sample, reuse):
    java_path = Path(env.get("JAVA_HOME", "")) / "bin" / ("java.exe" if os.name == "nt" else "java")
    java = str(java_path.resolve()) if java_path.is_file() else shutil.which("java")
    npm, node = shutil.which("npm"), shutil.which("node")
    if not (java and npm and node):
        raise Stop("Java, Node.js and npm are required.")
    maven = [str(ROOT / "mvnw.cmd")] if os.name == "nt" else ["bash", "./mvnw"]
    print("Building the isolated backend...", flush=True)
    if sp.run([*maven, "-DskipTests", "package"], cwd=ROOT, env=env).returncode:
        raise Stop("Backend build failed.")
    jar = ROOT / "target/demo-0.0.1-SNAPSHOT.jar"
    if not jar.is_file():
        raise Stop("Backend JAR missing.")
    env["NEXT_PUBLIC_API_BASE_URL"] = f"http://127.0.0.1:{port}"
    env["NEXT_PUBLIC_REHEARSAL_DATA"] = "1" if sample else "0"
    next_bin = WEB / "node_modules/next/dist/bin/next"
    if reuse and not next_bin.is_file():
        raise Stop("Dependencies missing. Run without --reuse-dashboard-deps.")
    if not reuse and sp.run([npm, "ci"], cwd=WEB, env=env).returncode:
        raise Stop("Dashboard dependency installation failed.")
    print("Building the dashboard...", flush=True)
    if sp.run([npm, "run", "build"], cwd=WEB, env=env).returncode:
        raise Stop("Dashboard build failed.")
    return java, jar, node, next_bin


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sample", action="store_true", help="Load three explicitly synthetic reports into the disposable database")
    parser.add_argument("--reuse-dashboard-deps", action="store_true", help="Skip npm ci after a previous successful install")
    args = parser.parse_args()
    env = local_env()
    port, web_port = free_port(), free_port()
    while web_port == port:
        web_port = free_port()
    java, jar, node, next_bin = build(env, port, args.sample, args.reuse_dashboard_deps)
    with rehearsal_directory() as directory, contextlib.ExitStack() as stack:
        server = stack.enter_context(service(
            backend_args(java, jar, port, directory) + [f"--sentinel.cors-origins=http://127.0.0.1:{web_port}"],
            env, directory, "backend"))
        log = Path(directory) / "backend.log"
        wait_for(lambda: log.is_file() and f"Tomcat started on port {port}" in
                 log.read_text(errors="replace"), 60, "Local backend did not start.", server)
        if args.sample:
            seed_sample(port)
        web = stack.enter_context(service([node, str(next_bin), "start", str(WEB), "--hostname", "127.0.0.1",
                                           "--port", str(web_port)], env, directory, "dashboard"))
        wait_for(lambda: socket_ready(web_port), 30, "Dashboard did not start.", web)
        print("SYNTHETIC DEMO - no real incidents." if args.sample else "EMPTY LOCAL WORKSPACE - no live data.",
              flush=True)
        print("No production data, Firebase sends or dispatcher connection. Data is discarded on exit.", flush=True)
        show_dashboard(f"http://127.0.0.1:{web_port}/")
        input("Press Enter to stop the local preview after reviewing it: ")
    print("Preview closed; normal backend configuration unchanged.", flush=True)


if __name__ == "__main__":
    try:
        main()
    except (KeyboardInterrupt, EOFError):
        print("\nLocal preview interrupted; cleaning up.")
    except (Stop, OSError, sp.SubprocessError, ValueError) as error:
        print("STOP:", str(error) if isinstance(error, Stop) else type(error).__name__)
        sys.exit(1)
