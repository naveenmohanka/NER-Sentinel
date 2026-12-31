import unittest
from unittest.mock import patch

from staging_smoke import check, validate_base


class StagingSmokeTest(unittest.TestCase):
    def test_origins(self):
        self.assertEqual(validate_base("https://example.org/"), "https://example.org")
        self.assertEqual(validate_base("http://127.0.0.1:8080", True), "http://127.0.0.1:8080")
        for url in ("http://example.org", "http://localhost", "https://user:pass@example.org",
                    "https://example.org/path", "https://example.org/?token=x"):
            with self.assertRaises(ValueError):
                validate_base(url)

    def test_credentials_required_before_requests(self):
        with patch("staging_smoke.fetch") as fetch:
            with self.assertRaises(ValueError):
                check("https://example.org")
            fetch.assert_not_called()

    def test_checks_authentication_and_json(self):
        with patch("staging_smoke.fetch", side_effect=[
            (200, b"[]"), (401, b""), (403, b""), (200, b"[]"), (200, b"{}")
        ]):
            self.assertTrue(all(ok for _, ok, _ in check("https://example.org", "read", "alert")))

    def test_public_only_cannot_claim_authentication(self):
        with patch("staging_smoke.fetch", return_value=(200, b"invalid")):
            results = check("https://example.org", public_only=True)
            self.assertEqual(len(results), 1)
            self.assertFalse(results[0][1])


if __name__ == "__main__":
    unittest.main()
