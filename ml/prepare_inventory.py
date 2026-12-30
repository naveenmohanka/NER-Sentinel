"""Export a minimal, attributable NASA GLC event snapshot for Northeast India."""
import argparse
import csv
import hashlib
import json
import time
import urllib.parse
import urllib.request
from collections import Counter
from datetime import datetime, timezone
from pathlib import Path

SERVICE = ("https://gis.earthdata.nasa.gov/portal/rest/services/Landslides/"
           "COOLR_Reports_Points/FeatureServer/0/query")
STATES = {"arunachal pradesh", "assam", "manipur", "meghalaya", "mizoram",
          "nagaland", "sikkim", "tripura"}
FIELDS = ("objectid,event_id,event_date,latitude,longitude,country_name,"
          "admin_division_name,location_accuracy,landslide_trigger,event_import_source")
WHERE = ("country_name = 'India' AND event_import_source = 'GLC' AND "
         "latitude >= 21.5 AND latitude <= 29.7 AND longitude >= 88 AND longitude <= 97.5")


def query(params):
    url = SERVICE + "?" + urllib.parse.urlencode({**params, "f": "json"})
    for attempt in range(3):
        try:
            with urllib.request.urlopen(url, timeout=40) as response:
                data = json.load(response)
            if "error" in data:
                raise ValueError("NASA service error: " + str(data["error"].get("code")))
            return data
        except (OSError, ValueError):
            if attempt == 2:
                raise
            time.sleep(2 ** attempt)


def fetch():
    ids = query({"where": WHERE, "returnIdsOnly": "true"}).get("objectIds") or []
    ids = sorted(set(ids))
    rows = []
    for start in range(0, len(ids), 200):
        batch = ids[start:start + 200]
        result = query({"objectIds": ",".join(map(str, batch)), "outFields": FIELDS,
                        "returnGeometry": "false"})
        features = [f["attributes"] for f in result.get("features", [])]
        if result.get("exceededTransferLimit") or {f["objectid"] for f in features} != set(batch):
            raise RuntimeError("Incomplete NASA response; rerun the export")
        rows.extend(features)
        time.sleep(0.25)
    return rows


def export(rows, directory):
    directory.mkdir(parents=True, exist_ok=True)
    counts = Counter()
    accepted, seen = [], set()
    for r in sorted(rows, key=lambda x: x["objectid"]):
        state = (r.get("admin_division_name") or "").strip().lower()
        if state not in STATES:
            counts["outside_eight_states_or_unknown"] += 1
            continue
        try:
            event = int(r["event_id"])
            lat, lon = float(r["latitude"]), float(r["longitude"])
            date = datetime.fromtimestamp(r["event_date"] / 1000, timezone.utc).date().isoformat()
            if not (-90 <= lat <= 90 and -180 <= lon <= 180) or date > datetime.now(timezone.utc).date().isoformat():
                raise ValueError("Invalid coordinates or date")
        except (ValueError, TypeError, OverflowError, OSError, KeyError):
            counts["invalid_or_missing"] += 1
            continue
        if event in seen:
            counts["duplicate_event_id"] += 1
            continue
        seen.add(event)
        accepted.append([r["objectid"], event, date, lat, lon,
                         r["admin_division_name"], r.get("location_accuracy") or "unknown",
                         r.get("landslide_trigger") or "unknown", "GLC"])
    path = directory / "ner_glc_events.csv"
    with path.open("w", newline="", encoding="utf-8") as stream:
        writer = csv.writer(stream, lineterminator="\n")
        writer.writerow(["source_object_id", "event_id", "event_date_utc", "latitude", "longitude",
                         "state", "location_accuracy", "trigger", "source_catalog"])
        writer.writerows(accepted)
    manifest = {
        "source": SERVICE, "source_catalog": "GLC", "query": WHERE,
        "retrieved_utc": datetime.now(timezone.utc).isoformat(),
        "states": sorted(STATES), "queried_records": len(rows), "retained_events": len(accepted),
        "excluded": dict(counts), "by_state": dict(sorted(Counter(r[5] for r in accepted).items())),
        "by_location_accuracy": dict(sorted(Counter(r[6] for r in accepted).items())),
        "date_min": min((r[2] for r in accepted), default=None),
        "date_max": max((r[2] for r in accepted), default=None),
        "sha256": hashlib.sha256(path.read_bytes()).hexdigest(),
        "label": "reported event only; no verified non-events",
        "attribution": "NASA Goddard Space Flight Center Global Landslide Catalog via COOLR",
    }
    (directory / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    return manifest


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--out", type=Path, default=Path(__file__).parent / "inventory")
    args = parser.parse_args()
    print(json.dumps(export(fetch(), args.out), indent=2))


if __name__ == "__main__":
    main()
