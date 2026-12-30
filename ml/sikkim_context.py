"""Build the Gangtok reference snapshot. No training labels are inferred."""
import hashlib
import io
import json
import math
import time
from datetime import datetime, timedelta, timezone
from pathlib import Path
from urllib.parse import urlencode
from urllib.request import urlopen

ROOT = Path(__file__).resolve().parents[1]
REF = ROOT / "ml/sikkim/references.json"
OUT = ROOT / "src/main/resources/gangtok.json"
NASA = ("https://gis.earthdata.nasa.gov/portal/rest/services/Landslides/"
        "Global_Landslide_Susceptibility/ImageServer")
RUNS = "https://single-runs-api.open-meteo.com/v1/forecast"
ANCHOR = (27.3314, 88.6138)
UTC = timezone.utc


def read(url):
    with urlopen(url, timeout=60) as response:
        data = response.read(2_000_001)
    if len(data) > 2_000_000:
        raise ValueError("Unexpected response size")
    return data


def grid():
    from PIL import Image
    url = NASA + "/exportImage?" + urlencode(dict(
        f="image", bbox="88.550000,27.26672667,88.675000,27.39172667", bboxSR=4326,
        imageSR=4326, size="15,15", format="tiff", pixelType="U8",
        interpolation="RSP_NearestNeighbor"))
    data = read(url)
    with Image.open(io.BytesIO(data)) as image:
        if image.size != (15, 15) or image.mode != "L":
            raise ValueError("Unexpected raster layout")
        west, north = image.tag_v2[33922][3:5]
        dx, dy = image.tag_v2[33550][:2]
        if any(abs(a - b) > 1e-7 for a, b in zip(
                (west, north, dx, dy), (88.55, 27.39172667, 1/120, 1/120))):
            raise ValueError("Grid georeferencing changed")
        rows = [[image.getpixel((x, y)) for x in range(15)] for y in range(15)]
        if any(v not in range(1, 6) for row in rows for v in row):
            raise ValueError("Missing or unknown NASA rank")
    return dict(west=west, north=north, step=dx, rows=rows, url=url,
                sha256=hashlib.sha256(data).hexdigest())


def extract(data, run):
    j = json.loads(data)
    if j["hourly_units"] != {"time": "unixtime", "precipitation": "mm"} or j["utc_offset_seconds"] != 0:
        raise ValueError("Unexpected units")
    lat, lon = j["latitude"], j["longitude"]
    if not (abs(lat - ANCHOR[0]) < 0.15 and abs(lon - ANCHOR[1]) < 0.15):
        raise ValueError("Unexpected forecast grid")
    t, v = j["hourly"]["time"], j["hourly"]["precipitation"]
    if not t or len(t) != len(v) or len(set(t)) != len(t) or t[0] != int(run.timestamp()):
        raise ValueError("Invalid run axis")
    hourly = dict(zip(t, v))
    # +19 to +43 h, i.e. 00:30 to 00:30 IST around the reference date.
    start = int(run.timestamp()) + 19 * 3600
    values = [hourly.get(start + h * 3600) for h in range(1, 25)]
    if any(v is None or not math.isfinite(v) or v < 0 for v in values):
        raise ValueError("Incomplete forecast window")
    return dict(grid_lat=lat, grid_lon=lon, start_utc=start, hourly_mm=values,
                total_mm=round(sum(values), 3), sha256=hashlib.sha256(data).hexdigest())


def archive(day):
    run = datetime.fromisoformat(day).replace(tzinfo=UTC) - timedelta(days=1)
    url = RUNS + "?" + urlencode(dict(latitude=ANCHOR[0], longitude=ANCHOR[1],
        run=run.strftime("%Y-%m-%dT%H:%M"), models="ecmwf_ifs", hourly="precipitation",
        timeformat="unixtime"))
    summary = extract(read(url), run)
    return dict(day=day, run_utc=int(run.timestamp()), url=url, **summary)


def main():
    refs = json.loads(REF.read_text())
    dates = sorted({r["event_day"] or r["published"] for r in refs["records"]})
    for url in refs["gsi"].values():
        with urlopen(url, timeout=40) as response:
            if response.read(5) != b"%PDF-":
                raise ValueError("Review changed GSI link")
    raster = grid()
    runs = []
    for day in dates:
        print("Fetching", day, flush=True)
        runs.append(archive(day))
        time.sleep(1)
    result = dict(retrieved=datetime.now(UTC).date().isoformat(), grid=raster,
                  anchor=ANCHOR, runs=runs, **refs)
    OUT.write_text(json.dumps(result, allow_nan=False, indent=2) + "\n")


if __name__ == "__main__":
    main()
