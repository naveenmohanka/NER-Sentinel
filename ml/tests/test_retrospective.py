import sys
import unittest
from datetime import date
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from retrospective import pairs, spatial_holdout


class MatchingTest(unittest.TestCase):
    def test_background_avoids_known_reports(self):
        rows = [{"event_id": "1", "latitude": "25", "longitude": "92",
                 "event_date_utc": "2017-06-15", "location_accuracy": "1km", "trigger": "rain"},
                {"event_id": "2", "latitude": "25", "longitude": "92",
                 "event_date_utc": "2017-06-25", "location_accuracy": "25km", "trigger": "rain"}]
        result, _ = pairs(rows)
        self.assertEqual(len(result), 1)
        _, cell, event, background = result[0]
        self.assertGreater(abs((background - event).days), 7)
        self.assertGreater(abs((background - date(2017, 6, 25)).days), 7)
        self.assertEqual(background.month, event.month)
        self.assertEqual(result, pairs(rows)[0])
        self.assertEqual(spatial_holdout(cell), spatial_holdout(cell))


if __name__ == "__main__":
    unittest.main()
