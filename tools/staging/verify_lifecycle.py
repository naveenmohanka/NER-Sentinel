"""Exercise synthetic report and alert lifecycle on disposable CI services only."""
import argparse
import hashlib
import json
import os
import struct
import time
import urllib.error
import urllib.request
import uuid
import zlib
from pathlib import Path

from verify_oidc import BASE, ISSUER, token_for, wait_for
from staging_smoke import NoRedirect

OPENER = urllib.request.build_opener(NoRedirect)
API = BASE + "/api/v1"
REASON = "Synthetic isolated CI exercise"


def require(condition, label):
    if not condition:
        raise RuntimeError("FAIL " + label)
    print("PASS " + label, flush=True)


def call(path, token, data=None, expected=200, content_type="application/json", method=None):
    headers = {"Authorization": "Bearer " + token, "Content-Type": content_type}
    if isinstance(data, dict):
        data = json.dumps(data).encode()
    req = urllib.request.Request(API + path, data=data, headers=headers, method=method)
    try:
        with OPENER.open(req, timeout=20) as response:
            status, body = response.status, response.read(2 * 1024 * 1024 + 1)
    except urllib.error.HTTPError as error:
        status, body = error.code, b""
    if status != expected or len(body) > 2 * 1024 * 1024:
        raise RuntimeError(f"{req.get_method()} {path}: expected HTTP {expected}, got {status}")
    return body


def get(path, token):
    return json.loads(call(path, token))


def png():
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 32, 32, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress((b"\x00" + b"\x80\x40\x20" * 32) * 32)) + chunk(b"IEND", b""))


def multipart(fields, photo):
    boundary = "sentinel-ci-" + uuid.uuid4().hex
    parts = []
    for key, value in fields.items():
        parts.append(f'--{boundary}\r\nContent-Disposition: form-data; name="{key}"\r\n\r\n{value}\r\n'.encode())
    parts.append(f'--{boundary}\r\nContent-Disposition: form-data; name="image"; filename="fixture.png"\r\nContent-Type: image/png\r\n\r\n'.encode() + photo + b"\r\n")
    parts.append(f"--{boundary}--\r\n".encode())
    return b"".join(parts), "multipart/form-data; boundary=" + boundary


def record(rows, key, value):
    matches = [row for row in rows if row.get(key) == value]
    if len(matches) != 1:
        raise RuntimeError("Expected one matching record for " + key)
    return matches[0]


def preview(report, reviewer):
    body = call(f"/reports/{report}/preview", reviewer)
    require(body.startswith(b"\xff\xd8") and body.endswith(b"\xff\xd9"), "decoded JPEG evidence preview")
    return hashlib.sha256(body).hexdigest()


def start(tokens, state):
    writer, reviewer, manager, reader, receiver = (tokens[k] for k in ("writer", "reviewer", "manager", "reader", "alert"))
    fields = {"client_report_id": "ci-" + uuid.uuid4().hex, "device_id": "synthetic-ci-device",
              "lat": 27.3314, "lng": 88.6138, "report_type": "road_blockage",
              "timestamp": int(time.time() * 1000), "offline_synced": "true"}
    body, media = multipart(fields, png())
    call("/reports", reader, body, expected=403, content_type=media)
    receipt = json.loads(call("/reports", writer, body, content_type=media))
    report = receipt["report_id"]
    require(receipt["zone_id"] == "ZONE-A" and receipt["duplicate"] is False, "authenticated multipart submission")
    repeat = json.loads(call("/reports", writer, body, content_type=media))
    require(repeat["report_id"] == report and repeat["duplicate"] is True, "idempotent photo retry")
    altered, altered_media = multipart(dict(fields, report_type="landslide"), png())
    call("/reports", writer, altered, expected=409, content_type=altered_media)
    require(True, "conflicting retry rejected")
    row = record(get("/reports", reader), "client_report_id", fields["client_report_id"])
    require(row["review_status"] == "PENDING" and row["report_id"] == report, "report stored once")
    call(f"/reports/{report}/preview", reader, expected=403)
    call(f"/reports/{report}/preview", writer, expected=403)
    photo_hash = preview(report, reviewer)
    decision = {"status": "VERIFIED", "reason": REASON, "expected_version": 0}
    call(f"/reports/{report}/reviews", writer, decision, expected=403)
    review = json.loads(call(f"/reports/{report}/reviews", reviewer, decision))
    require(review["status"] == "VERIFIED" and review["revision"] == 1 and bool(review["reviewer"]), "officer review persisted")
    call(f"/reports/{report}/reviews", reviewer, decision, expected=409)
    alert = record(get("/alerts", manager), "reportId", report)
    aid = alert["id"]
    require(alert["status"] == "PENDING" and not any(x["id"] == aid for x in get("/alerts/inbox", receiver)),
            "field review creates pending alert without publication")
    approve = {"action": "APPROVE", "reason": REASON, "version": alert["version"]}
    call(f"/alerts/{aid}/actions", reviewer, approve, expected=403)
    call(f"/alerts/{aid}/actions", manager, dict(approve, version=0), expected=409)
    call(f"/alerts/{aid}/actions", manager, approve)
    published = record(get("/alerts/inbox", receiver), "id", aid)
    require(published["status"] == "APPROVED" and set(published["messages"]) == {"en", "hi", "ne"}, "approved multilingual inbox")
    call(f"/alerts/{aid}/ack", receiver, method="POST")
    call(f"/alerts/{aid}/ack", receiver, method="POST")
    approved = record(get("/alerts", manager), "id", aid)
    require(approved["acknowledgements"] == 1, "idempotent acknowledgement")
    outbox = [x for x in get("/alerts/delivery", manager) if x["alert"] == aid]
    require(len(outbox) == 1 and outbox[0]["kind"] == "APPROVE" and outbox[0]["state"] == "READY"
            and outbox[0]["attempts"] == 0, "durable outbox with external push disabled")
    state.write_text(json.dumps({"report": report, "alert": aid, "client": fields["client_report_id"], "photo_sha256": photo_hash}), encoding="utf-8")


def resume(tokens, state):
    ids = json.loads(state.read_text(encoding="utf-8"))
    report, aid = ids["report"], ids["alert"]
    reviewer, manager, reader, receiver = (tokens[k] for k in ("reviewer", "manager", "reader", "alert"))
    row = record(get("/reports", reader), "client_report_id", ids["client"])
    require(row["report_id"] == report and row["review_status"] == "VERIFIED", "report survives backend restart")
    require(preview(report, reviewer) == ids["photo_sha256"], "photo preview unchanged after restart")
    history = get(f"/reports/{report}/reviews", reviewer)
    require(len(history) == 1 and history[0]["status"] == "VERIFIED", "review history survives restart")
    alert = record(get("/alerts", manager), "id", aid)
    require(alert["status"] == "APPROVED" and alert["acknowledgements"] == 1, "approval and acknowledgement survive restart")
    record(get("/alerts/inbox", receiver), "id", aid)
    call(f"/alerts/{aid}/actions", manager, {"action": "CANCEL", "reason": REASON, "version": alert["version"]})
    require(not any(x["id"] == aid for x in get("/alerts/inbox", receiver)), "cancelled notice removed from inbox")
    call(f"/alerts/{aid}/ack", receiver, expected=409, method="POST")
    require([x["status"] for x in get(f"/alerts/{aid}/history", manager)] == ["PENDING", "APPROVED", "CANCELLED"],
            "complete ordered audit trail")
    events = [x for x in get("/alerts/delivery", manager) if x["alert"] == aid]
    require(sorted(x["kind"] for x in events) == ["APPROVE", "CANCEL"]
            and all(x["state"] == "READY" and x["attempts"] == 0 for x in events), "both outbox events persist; no external send")


def restored(tokens, state):
    ids = json.loads(state.read_text(encoding="utf-8"))
    report, aid = ids["report"], ids["alert"]
    reviewer, manager, reader, receiver = (tokens[k] for k in ("reviewer", "manager", "reader", "alert"))
    row = record(get("/reports", reader), "client_report_id", ids["client"])
    require(row["report_id"] == report and row["review_status"] == "VERIFIED", "report restored to fresh database")
    require(preview(report, reviewer) == ids["photo_sha256"], "restored photo matches original preview")
    history = get(f"/reports/{report}/reviews", reviewer)
    require(len(history) == 1 and history[0]["status"] == "VERIFIED" and bool(history[0]["reviewer"]),
            "restored review and reviewer identity")
    alert = record(get("/alerts", manager), "id", aid)
    require(alert["status"] == "CANCELLED" and alert["acknowledgements"] == 1, "restored cancellation and acknowledgement")
    require(not any(x["id"] == aid for x in get("/alerts/inbox", receiver)), "restored inbox excludes cancelled notice")
    require([x["status"] for x in get(f"/alerts/{aid}/history", manager)] == ["PENDING", "APPROVED", "CANCELLED"],
            "restored ordered audit trail")
    events = [x for x in get("/alerts/delivery", manager) if x["alert"] == aid]
    require(sorted(x["kind"] for x in events) == ["APPROVE", "CANCEL"]
            and all(x["state"] == "READY" and x["attempts"] == 0 for x in events),
            "restored outbox with no external deliveries")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("phase", choices=("start", "resume", "restored"))
    parser.add_argument("--state", type=Path, required=True)
    args = parser.parse_args()
    expected = {"GITHUB_ACTIONS": "true", "SPRING_PROFILES_ACTIVE": "prod",
                "DATABASE_URL": "jdbc:postgresql://localhost:5432/" +
                    ("sentinel_restored" if args.phase == "restored" else "sentinel_staging"),
                "SENTINEL_PUSH_ENABLED": "false", "SENTINEL_ENVIRONMENT_ENABLED": "false",
                "SENTINEL_STORAGE_MODE": "database", "OIDC_ISSUER_URI": ISSUER}
    if any(os.environ.get(k) != v for k, v in expected.items()):
        parser.error("Requires disposable GitHub Actions staging configuration")
    wait_for(BASE + "/api/v1/zones")
    tokens = {role: token_for("sentinel-" + role) for role in ("writer", "reviewer", "manager", "reader", "alert")}
    {"start": start, "resume": resume, "restored": restored}[args.phase](tokens, args.state)


if __name__ == "__main__":
    main()
