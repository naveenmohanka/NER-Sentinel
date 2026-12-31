import unittest
from unittest.mock import patch

from staging_smoke import check, validate_base, wait_until_ready


class StagingSmokeTest(unittest.TestCase):
    @patch("staging_smoke.time.sleep")
    @patch("staging_smoke.fetch")
    def test_warmup_retries_public_transient_only(self, fetch, sleep):
        fetch.side_effect = [(503, b""), (200, b"[]")]
        self.assertTrue(wait_until_ready("https://example.org", 30))
        self.assertEqual(fetch.call_count, 2)
        self.assertTrue(all(call.args[1] == "/api/v1/zones" and not call.args[2:]
                            for call in fetch.call_args_list))
        sleep.assert_called_once()

    @patch("staging_smoke.fetch", return_value=(401, b""))
    def test_warmup_does_not_retry_auth_errors(self, fetch):
        self.assertFalse(wait_until_ready("https://example.org", 30))
        fetch.assert_called_once()

    @patch("staging_smoke.fetch")
    def test_zero_warmup_makes_no_request(self, fetch):
        self.assertFalse(wait_until_ready("https://example.org", 0))
        fetch.assert_not_called()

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
