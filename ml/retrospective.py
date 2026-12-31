"""Exploratory event-versus-unlabelled-background study. Never exports a hazard model."""
import argparse
import calendar
import csv
import hashlib
import json
import math
import random
import time
import urllib.error
import urllib.parse
import urllib.request
from collections import Counter, defaultdict
from datetime import date, datetime, timedelta, timezone
from pathlib import Path

ARCHIVE = "https://archive-api.open-meteo.com/v1/archive"
FEATURES = ("precip_1d_mm", "precip_3d_mm", "precip_7d_mm", "elevation_m")


def cell(row):
    # ERA5 is approximately 0.25 degrees. Keep a consistent point for each pair.
    return (round(float(row["latitude"]) * 4) / 4, round(float(row["longitude"]) * 4) / 4)


def cell_id(c):
    return f"{c[0]:.2f},{c[1]:.2f}"


def spatial_holdout(c):
    return int(hashlib.sha256(cell_id(c).encode()).hexdigest()[:8], 16) % 4 == 0


def pairs(rows):
    known = defaultdict(set)
    for r in rows:
        known[cell(r)].add(date.fromisoformat(r["event_date_utc"]))
    used = defaultdict(set)
    result, counts = [], Counter()
    for r in sorted(rows, key=lambda x: (x["event_date_utc"], int(x["event_id"]))):
        if r["location_accuracy"] not in ("exact", "1km", "5km") or r["trigger"] not in (
            "rain", "downpour", "continuous_rain"
        ):
            counts["excluded_accuracy_or_trigger"] += 1
            continue
        c, day = cell(r), date.fromisoformat(r["event_date_utc"])
        # One event per cell/day prevents duplicate weather rows.
        if day in used[c]:
            counts["duplicate_cell_day"] += 1
            continue
        last = calendar.monthrange(day.year, day.month)[1]
        candidates = [date(day.year, day.month, d) for d in range(1, last + 1)]
        candidates = [d for d in candidates if all(abs((d - k).days) > 7 for k in known[c])
                      and d not in used[c]]
        if not candidates:
            counts["no_matched_background"] += 1
            continue
        seed = int(hashlib.sha256(str(r["event_id"]).encode()).hexdigest()[:16], 16)
        background = random.Random(seed).choice(candidates)
        used[c].update((day, background))
        result.append((r, c, day, background))
    return result, counts


def archive_batch(cells, start, end):
    params = {"latitude": ",".join(str(c[0]) for c in cells),
              "longitude": ",".join(str(c[1]) for c in cells),
              "start_date": start.isoformat(), "end_date": end.isoformat(),
              "daily": "precipitation_sum", "timezone": "GMT", "models": "era5"}
    url = ARCHIVE + "?" + urllib.parse.urlencode(params)
    for attempt in range(5):
        try:
            with urllib.request.urlopen(url, timeout=60) as response:
                data = json.load(response)
            return data if isinstance(data, list) else [data]
        except urllib.error.HTTPError as error:
            if error.code not in (429, 500, 502, 503, 504) or attempt == 4:
                raise
            delay = error.headers.get("Retry-After", "")
            time.sleep(max(10 * (2 ** attempt), int(delay) if delay.isdigit() else 0))
        except (OSError, ValueError):
            if attempt == 4:
                raise
            time.sleep(5 * (2 ** attempt))


def weather_for(grouped, cache):
    cache.mkdir(parents=True, exist_ok=True)
    result = {}
    for (year, month), cells in sorted(grouped.items()):
        cells = sorted(cells)
        start = date(year, month, 1) - timedelta(days=7)
        end = date(year, month, calendar.monthrange(year, month)[1])
        for offset in range(0, len(cells), 15):
            batch = cells[offset:offset + 15]
            key = hashlib.sha256(json.dumps([batch, str(start), str(end), "era5-precip-v1"]).encode()).hexdigest()
            path = cache / (key + ".json")
            if path.exists():
                data = json.loads(path.read_text())
            else:
                data = archive_batch(batch, start, end)
                if len(data) != len(batch):
                    raise ValueError("Archive response length mismatch")
                path.write_text(json.dumps(data))
                time.sleep(1.1)
            for c, record in zip(batch, data):
                if (abs(float(record["latitude"]) - c[0]) > 0.35 or
                        abs(float(record["longitude"]) - c[1]) > 0.35):
                    raise ValueError("Archive location order mismatch")
                if record.get("daily_units", {}).get("precipitation_sum") != "mm":
                    raise ValueError("Unexpected precipitation units")
                daily = record["daily"]
                values = dict(zip(daily["time"], daily["precipitation_sum"]))
                result[(year, month, c)] = (values, record.get("elevation"))
    return result


def prepare(inventory, out, cache):
    with inventory.open(newline="", encoding="utf-8") as f:
        rows = list(csv.DictReader(f))
    matched, excluded = pairs(rows)
    grouped = defaultdict(set)
    for _, c, day, _ in matched:
        grouped[(day.year, day.month)].add(c)
    weather = weather_for(grouped, cache)
    output = []
    for r, c, event_day, background in matched:
        daily, elevation = weather[(event_day.year, event_day.month, c)]
        pair = []
        for day, label in [(event_day, 1), (background, 0)]:
            values = [daily.get((day - timedelta(days=i)).isoformat()) for i in range(1, 8)]
            if (any(v is None or not math.isfinite(v) or v < 0 for v in values)
                    or elevation is None or not math.isfinite(elevation)):
                break
            pair.append([r["event_id"], cell_id(c), day.isoformat(), label,
                         sum(values[:1]), sum(values[:3]), sum(values), elevation,
                         "test" if spatial_holdout(c) and day >= date(2015, 1, 1)
                         else "train" if not spatial_holdout(c) and day < date(2015, 1, 1)
                         else "excluded_split"])
        if len(pair) == 2:
            output.extend(pair)
        else:
            excluded["missing_weather_pair"] += 1

    out.mkdir(parents=True, exist_ok=True)
    path = out / "event_background_era5.csv"
    with path.open("w", newline="", encoding="utf-8") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(["pair_event_id", "cell", "date_utc", "reported_event", *FEATURES, "split"])
        w.writerows(output)
    manifest = {"source_inventory_sha256": hashlib.sha256(inventory.read_bytes()).hexdigest(),
                "output_sha256": hashlib.sha256(path.read_bytes()).hexdigest(),
                "weather_source": ARCHIVE, "weather_model": "ERA5 reanalysis",
                "generated_utc": datetime.now(timezone.utc).isoformat(),
                "labels": "1 = reported event, 0 = unlabelled matched background; not confirmed absence",
                "selection": "exact/1km/5km rain/downpour/continuous_rain; one event per cell/day",
                "matching": "same 0.25 degree cell and month; background >7 days from known reports",
                "split": "train before 2015 on non-holdout cells; test from 2015 on hashed holdout cells",
                "matched_pairs": len(matched), "rows": len(output), "excluded": dict(excluded),
                "split_counts": dict(Counter(r[-1] for r in output)),
                "warning": "Retrospective reanalysis and weak labels; unsuitable for operational forecasting."}
    (out / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n")
    return manifest


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--inventory", type=Path, default=Path("ml/inventory/ner_glc_events.csv"))
    p.add_argument("--out", type=Path, default=Path("ml/research"))
    p.add_argument("--cache", type=Path, default=Path("ml/data/era5-cache"))
    p.add_argument("--fetch-weather", action="store_true", required=True)
    a = p.parse_args()
    print(json.dumps(prepare(a.inventory, a.out, a.cache), indent=2))


if __name__ == "__main__":
    main()
