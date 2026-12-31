"""Build the ODbL road extract from a local OSM XML export. No user metadata is retained."""
from collections import Counter
from datetime import date
from hashlib import sha256
import json
import math
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

BBOX = (88.585, 27.300, 88.630, 27.350)
SOURCE = "https://api.openstreetmap.org/api/0.6/map?bbox=88.585,27.300,88.630,27.350"
OUT = Path(__file__).resolve().parents[1] / "src/main/resources/gangtok-roads.json"
CLASSES = set("trunk primary secondary tertiary unclassified residential living_street "
              "trunk_link primary_link secondary_link tertiary_link".split())


def tags(item):
    return {t.get("k"): t.get("v") for t in item.findall("tag")}


def allowed(t):
    for key in ("access", "vehicle", "motor_vehicle", "motorcar"):
        if t.get(key, "yes") not in {"yes", "permissive", "designated"}:
            return False
    return not (any("conditional" in k for k in t) or
                any(k in t for k in ("construction", "ford", "barrier")) or
                t.get("area") == "yes" or t.get("seasonal") == "yes" or
                t.get("smoothness") in {"impassable", "horrible", "very_horrible"})


def distance(a, b):
    return math.hypot((a[0]-b[0])*111195*math.cos(math.radians((a[1]+b[1])/2)),
                      (a[1]-b[1])*111195)


def build(source, day):
    raw = source.read_bytes()
    osm = ET.fromstring(raw)
    bounds = osm.find("bounds")
    if tuple(float(bounds.get(k)) for k in ("minlon", "minlat", "maxlon", "maxlat")) != BBOX:
        raise ValueError("Expected Gangtok bounding box")
    if any(tags(r).get("type", "").startswith("restriction") for r in osm.findall("relation")):
        raise ValueError("Review turn restrictions before refreshing this graph")
    xy = {}
    for node in osm.findall("node"):
        lon, lat = float(node.get("lon")), float(node.get("lat"))
        if BBOX[0] <= lon <= BBOX[2] and BBOX[1] <= lat <= BBOX[3] and allowed(tags(node)):
            xy[node.get("id")] = (lon, lat)

    uses, ways = Counter(), []
    for way in osm.findall("way"):
        t = tags(way)
        if t.get("highway") not in CLASSES or not allowed(t):
            continue
        direction = t.get("oneway", "yes" if t.get("junction") == "roundabout" else "no")
        if direction not in ("yes", "1", "true", "-1", "no", "0", "false") or any(
                k.startswith("oneway:") for k in t):
            raise ValueError("Review direction on way " + way.get("id"))
        refs = [nd.get("ref") for nd in way.findall("nd")]
        if direction == "-1":
            refs.reverse()
        uses.update(refs)
        ways.append((way.get("id"), t, direction not in ("no", "0", "false"), refs))

    edges = []
    for way_id, t, directed, refs in ways:
        part, length = [], 0
        for i, node in enumerate(refs):
            if node not in xy:
                part, length = [], 0
                continue
            if part:
                length += distance(xy[part[-1]], xy[node])
            part.append(node)
            if (uses[node] > 1 or length >= 120 or i == len(refs)-1 or refs[i+1] not in xy):
                if len(part) > 1 and part[0] != node and length > 0:
                    edges.append(dict(way=way_id, a=part[0], b=node, oneWay=directed,
                                      name=t.get("name") or t.get("ref") or t["highway"].replace("_", " "),
                                      metres=max(1, round(length)), line=[xy[n] for n in part]))
                part, length = [node], 0
    if not edges:
        raise ValueError("No roads")
    return dict(source=SOURCE, retrieved=date.fromisoformat(day).isoformat(), bbox=BBOX,
                attribution="© OpenStreetMap contributors", license="https://opendatacommons.org/licenses/odbl/1-0/",
                sourceHash=sha256(raw).hexdigest(), edges=edges)


if __name__ == "__main__":
    data = build(Path(sys.argv[1]), sys.argv[2])
    OUT.write_text(json.dumps(data, separators=(",", ":"), ensure_ascii=False) + "\n", encoding="utf-8")
    print(len(data["edges"]), "segments")
