import unittest
from unittest.mock import patch
import dashboard_preview as preview
from device_push import Stop


class DashboardPreviewTest(unittest.TestCase):
    def test_seeds_only_disposable_demo_reports(self):
        posted, reviews = [], []
        def api(port, resource, body=None):
            if resource == "reports" and body is not None:
                posted.append(body)
                return {"success": True, "report_id": str(len(posted))}
            if resource.endswith("/reviews"):
                reviews.append(body)
            return []
        with patch.object(preview, "api", side_effect=api):
            preview.seed_sample(12345)
        self.assertEqual(len(posted), 3)
        self.assertEqual(len(reviews), 1)
        self.assertTrue(all(r["device_id"] == "SYNTHETIC-DASHBOARD" for r in posted))
        self.assertIn("Synthetic", reviews[0]["reason"])

    def test_refuses_nonempty_database(self):
        with patch.object(preview, "api", return_value=[{"report_id": "existing"}]), self.assertRaises(Stop):
            preview.seed_sample(12345)
