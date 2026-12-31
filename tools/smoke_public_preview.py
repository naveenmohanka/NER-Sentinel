"""Check the read-only NER Sentinel preview without sending credentials."""
import argparse
import ipaddress
import json
import sys
import time
import urllib.error
import urllib.parse
import urllib.request


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def validate_base(url):
    parsed = urllib.parse.urlsplit(url)
    if not parsed.hostname or parsed.username or parsed.password or parsed.query or parsed.fragment or parsed.path not in ("", "/"):
        raise ValueError("Base URL must be an origin without credentials, path, query or fragment")
    if parsed.scheme != "https":
        try:
            local = ipaddress.ip_address(parsed.hostname).is_loopback
        except ValueError:
            local = parsed.hostname == "localhost"
        if parsed.scheme != "http" or not local:
            raise ValueError("HTTPS is required except on loopback")
    return url.rstrip("/")


def check_route(opener, base, path, protected=False, retries=3):
    for attempt in range(retries):
        try:
            request = urllib.request.Request(base + path, headers={"Accept": "application/json"})
            with opener.open(request, timeout=30) as response:
                status = response.status
                if protected:
                    raise ValueError(f"{path}: protected route returned {status}")
                if status != 200:
                    raise ValueError(f"{path}: expected 200, received {status}")
                data = json.load(response)
                if not isinstance(data, (dict, list)) or not data:
                    raise ValueError(f"{path}: expected nonempty JSON object or array")
                if path == "/api/v1/zones":
                    if not isinstance(data, list) or not all(isinstance(z, dict) and z.get("zone_id") for z in data):
                        raise ValueError(f"{path}: missing zone IDs")
                    if len({z["zone_id"] for z in data}) != len(data):
                        raise ValueError(f"{path}: duplicate zone IDs")
                return status
        except urllib.error.HTTPError as error:
            if protected and error.code in (401, 403):
                return error.code
            if error.code not in (502, 503, 504) or attempt == retries - 1:
                raise ValueError(f"{path}: HTTP {error.code}") from error
        except (urllib.error.URLError, TimeoutError) as error:
            if attempt == retries - 1:
                raise ValueError(f"{path}: connection failed") from error
        time.sleep(2 ** attempt)
    raise ValueError(f"{path}: no attempts made")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base-url", required=True)
    args = parser.parse_args()
    try:
        base = validate_base(args.base_url)
        opener = urllib.request.build_opener(NoRedirect)
        for path in ("/api/v1/zones", "/api/v1/zones/ZONE-A", "/api/v1/evidence/gangtok", "/api/v1/roads/network"):
            print(f"PASS GET {path} {check_route(opener, base, path)}", flush=True)
        for path in ("/api/v1/reports", "/api/v1/alerts", "/api/v1/alerts/inbox"):
            print(f"PASS GET {path} {check_route(opener, base, path, protected=True)}", flush=True)
    except (ValueError, OSError, json.JSONDecodeError) as error:
        print(f"FAIL {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
