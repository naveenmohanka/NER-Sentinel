import csv
import json
import math
import subprocess
import sys
import tempfile
import unittest
from datetime import datetime, timedelta, timezone
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from train import FEATURES, load_rows, split, instant


class TrainingTest(unittest.TestCase):
    def test_train_export_with_synthetic_data(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            data = root / "synthetic.csv"
            with data.open("w", newline="") as f:
                writer = csv.writer(f)
                writer.writerow(["issued_at", "spatial_group", *FEATURES, "event_next_24h"])
                for group, start in [("train", "2020-01-01"), ("holdout", "2022-01-01")]:
                    dt = datetime.fromisoformat(start).replace(tzinfo=timezone.utc)
                    for i in range(40):
                        writer.writerow([(dt + timedelta(days=i)).isoformat(), group,
                                         i % 10, 10 + i % 10, i % 7, 900, i % 2])
            out = root / "model"
            subprocess.run([sys.executable, str(Path(__file__).resolve().parents[1] / "train.py"),
                            "--csv", str(data), "--cutoff", "2021-01-01T00:00:00Z",
                            "--test-groups", "holdout", "--version", "synthetic-test",
                            "--provenance", "Synthetic test only", "--out", str(out)],
                           check=True, capture_output=True, text=True)
            metrics = json.loads(Path(str(out) + ".metrics.json").read_text())
            self.assertEqual(metrics["status"], "EXPERIMENTAL")
            self.assertEqual(metrics["train_rows"], 40)
            self.assertEqual(metrics["test_rows"], 40)
            self.assertTrue(math.isfinite(metrics["roc_auc"]))
            self.assertIn("schema_version=1", Path(str(out) + ".properties").read_text())
            train, test = split(load_rows(data), instant("2021-01-01T00:00:00Z"), {"holdout"})
            self.assertFalse({r[1] for r in train} & {r[1] for r in test})


if __name__ == "__main__":
    unittest.main()
