import csv
import hashlib
import json
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "ml"))
from evaluate_retrospective import evaluate


class SnapshotTest(unittest.TestCase):
    def test_hashes_and_research_split(self):
        inventory = ROOT / "ml/inventory/ner_glc_events.csv"
        manifest = json.loads((inventory.parent / "manifest.json").read_text())
        self.assertEqual(hashlib.sha256(inventory.read_bytes()).hexdigest(), manifest["sha256"])
        research = ROOT / "ml/research/event_background_era5.csv"
        rm = json.loads((research.parent / "manifest.json").read_text())
        self.assertEqual(hashlib.sha256(research.read_bytes()).hexdigest(), rm["output_sha256"])
        self.assertEqual(manifest["sha256"], rm["source_inventory_sha256"])
        with research.open(newline="") as f:
            rows = list(csv.DictReader(f))
        self.assertEqual(len(rows), rm["rows"])
        pairs = {}
        for row in rows:
            pairs.setdefault(row["pair_event_id"], []).append(row)
        self.assertTrue(all(len(p) == 2 and {r["reported_event"] for r in p} == {"0", "1"}
                            and len({r["split"] for r in p}) == 1 for p in pairs.values()))

    def test_evaluation_matches_checked_in_report(self):
        folder = ROOT / "ml/research"
        actual = evaluate(folder / "event_background_era5.csv")
        expected = json.loads((folder / "evaluation.json").read_text())
        for metric in ("roc_auc", "average_precision", "balanced_accuracy_at_0_5"):
            self.assertAlmostEqual(actual[metric], expected[metric], places=5)
        self.assertEqual(actual["dataset_sha256"], expected["dataset_sha256"])


if __name__ == "__main__":
    unittest.main()
