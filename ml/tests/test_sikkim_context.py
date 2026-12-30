import json
import sys
import unittest
from datetime import datetime, timedelta, timezone
from pathlib import Path
from urllib.parse import parse_qs, urlsplit

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from sikkim_context import ANCHOR, OUT, REF, extract


class SikkimSnapshotTest(unittest.TestCase):
    def test_entries_preserve_uncertainty_and_provenance(self):
        data = json.loads(OUT.read_text())
        for key, value in json.loads(REF.read_text()).items():
            self.assertEqual(data[key], value)
        self.assertEqual(len(data["gsi"]), 8)
        self.assertEqual(len(data["records"]), 9)
        self.assertEqual([r["event_day"] for r in data["records"] if r["event_day"]],
                         ["2025-05-22", "2025-07-28"])
        for r in data["records"]:
            self.assertIn(r["source_id"], data["sources"])
            self.assertNotIn("lat", r)
            self.assertNotIn("event_next_24h", r)
        self.assertEqual(data["anchor"], list(ANCHOR))
        self.assertEqual([r["day"] for r in data["runs"]],
                         sorted({r["event_day"] or r["published"] for r in data["records"]}))
        for r in data["runs"]:
            init = datetime.fromtimestamp(r["run_utc"], timezone.utc)
            self.assertEqual((init + timedelta(days=1)).date().isoformat(), r["day"])
            self.assertEqual(init.hour, 0)
            params = parse_qs(urlsplit(r["url"]).query)
            self.assertEqual(params["run"], [init.strftime("%Y-%m-%dT%H:%M")])
            self.assertEqual(params["models"], ["ecmwf_ifs"])
            self.assertEqual(r["start_utc"], r["run_utc"] + 19 * 3600)
            self.assertEqual(len(r["hourly_mm"]), 24)
            self.assertAlmostEqual(sum(r["hourly_mm"]), r["total_mm"], places=3)
            self.assertRegex(r["sha256"], "^[0-9a-f]{64}$")

    def test_grid_layout(self):
        grid = json.loads(OUT.read_text())["grid"]
        self.assertAlmostEqual(grid["step"], 1 / 120)
        self.assertEqual(len(grid["rows"]), 15)
        self.assertTrue(all(len(row) == 15 for row in grid["rows"]))
        self.assertTrue(all(1 <= rank <= 5 for row in grid["rows"] for rank in row))

    def test_interval_end_alignment_and_invalid_inputs(self):
        run = datetime(2025, 5, 21, tzinfo=timezone.utc)
        sample = dict(hourly_units=dict(time="unixtime", precipitation="mm"),
                      utc_offset_seconds=0, latitude=ANCHOR[0], longitude=ANCHOR[1],
                      hourly=dict(time=[int(run.timestamp()) + h*3600 for h in range(48)],
                                  precipitation=list(range(48))))
        def parse():
            return extract(json.dumps(sample).encode(), run)

        self.assertEqual(parse()["hourly_mm"], list(range(20, 44)))
        for invalid in [None, -1, float("nan")]:
            sample["hourly"]["precipitation"][43] = invalid
            with self.assertRaises(ValueError):
                parse()
        sample["hourly"]["precipitation"][43] = 43
        sample["hourly_units"]["precipitation"] = "inch"
        with self.assertRaises(ValueError):
            parse()
        sample["hourly_units"]["precipitation"] = "mm"
        sample["hourly"]["time"][20] += 60
        with self.assertRaises(ValueError):
            parse()
