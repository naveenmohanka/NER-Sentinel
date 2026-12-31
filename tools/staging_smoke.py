"""Read-only staging checks. Tokens are supplied through environment variables."""
import argparse
import json
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

MAX_BYTES = 2 * 1024 * 1024


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def validate_base(value, allow_local=False):
    parsed = urllib.parse.urlsplit(value)
    local = parsed.hostname in ("localhost", "127.0.0.1", "::1")
    if (not parsed.hostname or parsed.username or parsed.password or parsed.query
            or parsed.fragment or parsed.path not in ("", "/")
            or not (parsed.scheme == "https" or
                    (allow_local and local and parsed.scheme == "http"))):
        raise ValueError("Use an HTTPS origin, or HTTP loopback with --allow-local")
    return value.rstrip("/")


def fetch(base, path, token="", timeout=20):
    headers = {"Accept": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    request = urllib.request.Request(base + path, headers=headers, method="GET")
    opener = urllib.request.build_opener(NoRedirect)
    try:
        with opener.open(request, timeout=timeout) as response:
            body = response.read(MAX_BYTES + 1)
            if len(body) > MAX_BYTES:
                raise ValueError("Response exceeds size limit")
            return response.status, body
    except urllib.error.HTTPError as error:
        return error.code, b""


def wait_until_ready(base, seconds):
    """Retry only the public readiness request within the specified time budget."""
    deadline = time.monotonic() + seconds
    while True:
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            return False
        try:
            status, body = fetch(base, "/api/v1/zones", timeout=min(20, remaining))
            if status == 200:
                return isinstance(json.loads(body), (list, dict))
            if status not in (429, 502, 503, 504):
                return False
        except (OSError, urllib.error.URLError):
            pass
        except ValueError:
            return False
        remaining = deadline - time.monotonic()
        if remaining > 0:
            time.sleep(min(5, remaining))


def check(base, read_token="", alert_token="", public_only=False):
    checks = [("/api/v1/zones", "", "public zones", True, False)]
    if not public_only:
        if not read_token or not alert_token:
            raise ValueError("Set SENTINEL_SMOKE_READ_TOKEN and SENTINEL_SMOKE_ALERT_TOKEN")
        checks += [
            ("/api/v1/reports", "", "anonymous reports denied", False, True),
            ("/api/v1/alerts/inbox", "", "anonymous inbox denied", False, True),
            ("/api/v1/reports", read_token, "authorized reports", True, False),
            ("/api/v1/alerts/inbox", alert_token, "authorized inbox", True, False),
        ]
    results = []
    for path, token, label, json_required, denied in checks:
        try:
            status, body = fetch(base, path, token)
            ok = status in (401, 403) if denied else status == 200
            if ok and json_required:
                payload = json.loads(body)
                ok = isinstance(payload, (list, dict))
            results.append((label, ok, "HTTP " + str(status)))
        except (OSError, ValueError, urllib.error.URLError) as error:
            # Do not print response bodies, URLs with credentials, or tokens.
            results.append((label, False, type(error).__name__))
    return results


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base-url", required=True)
    parser.add_argument("--allow-local", action="store_true")
    parser.add_argument("--public-only", action="store_true")
    parser.add_argument("--warmup-seconds", type=int, default=0,
                        help="Wait up to this many seconds for public readiness")
    args = parser.parse_args()
    if not 0 <= args.warmup_seconds <= 300:
        parser.error("--warmup-seconds must be between 0 and 300")
    try:
        base = validate_base(args.base_url, args.allow_local)
        if not args.public_only and not all(os.getenv(name, "").strip() for name in
                ("SENTINEL_SMOKE_READ_TOKEN", "SENTINEL_SMOKE_ALERT_TOKEN")):
            raise ValueError("Set SENTINEL_SMOKE_READ_TOKEN and SENTINEL_SMOKE_ALERT_TOKEN")
        if args.warmup_seconds and not wait_until_ready(base, args.warmup_seconds):
            print("FAIL public readiness", file=sys.stderr)
            return 1
        results = check(base, os.getenv("SENTINEL_SMOKE_READ_TOKEN", "").strip(),
                        os.getenv("SENTINEL_SMOKE_ALERT_TOKEN", "").strip(), args.public_only)
    except ValueError as error:
        print("Configuration error:", error, file=sys.stderr)
        return 2
    for label, ok, detail in results:
        print(("PASS" if ok else "FAIL"), label, detail)
    return 0 if all(ok for _, ok, _ in results) else 1


if __name__ == "__main__":
    sys.exit(main())
