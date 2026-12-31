"""Verify an isolated CI backend using short-lived local Keycloak tokens."""
import argparse
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import json
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from staging_smoke import check, validate_base

ISSUER = "http://localhost:8180/realms/ner-sentinel"
BASE = "http://localhost:8080"


def request(url, data=None, token=None):
    headers = {}
    if token:
        headers["Authorization"] = "Bearer " + token
    if data is not None:
        headers["Content-Type"] = "application/x-www-form-urlencoded"
    req = urllib.request.Request(url, data=data, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=5) as response:
            return response.status, response.read(2 * 1024 * 1024)
    except urllib.error.HTTPError as error:
        return error.code, b""


def wait_for(url):
    deadline = time.monotonic() + 150
    while time.monotonic() < deadline:
        try:
            if request(url)[0] == 200:
                return
        except (OSError, urllib.error.URLError):
            pass
        time.sleep(2)
    raise RuntimeError("Service readiness timed out")


def token_for(client):
    # These credentials belong only to the disposable local CI realm.
    body = urllib.parse.urlencode({
        "grant_type": "client_credentials", "client_id": client, "client_secret": "ci-only-" + client
    }).encode()
    status, raw = request(ISSUER + "/protocol/openid-connect/token", body)
    if status != 200:
        raise RuntimeError("Local token request failed: HTTP " + str(status))
    return json.loads(raw)["access_token"]


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--wait-issuer", action="store_true")
    args = parser.parse_args()
    wait_for(ISSUER + "/.well-known/openid-configuration")
    if args.wait_issuer:
        print("OIDC discovery ready")
        return
    wait_for(BASE + "/api/v1/zones")
    base = validate_base(BASE, allow_local=True)
    reader = token_for("sentinel-reader")
    alert = token_for("sentinel-alert")
    wrong = token_for("sentinel-wrong-audience")
    results = check(base, reader, alert)
    for label, ok, detail in results:
        print("PASS" if ok else "FAIL", label, detail)
    for path, credential, expected, label in [
        ("/api/v1/reports", wrong, 401, "wrong audience rejected"),
        ("/api/v1/alerts/inbox", reader, 403, "reader cannot access inbox"),
        ("/api/v1/reports", alert, 403, "alert client cannot read reports"),
    ]:
        status, _ = request(base + path, token=credential)
        ok = status == expected
        print("PASS" if ok else "FAIL", label, "HTTP", status)
        results.append((label, ok, str(status)))
    if not all(ok for _, ok, _ in results):
        raise SystemExit(1)


if __name__ == "__main__":
    main()
