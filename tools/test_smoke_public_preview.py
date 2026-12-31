import io
import unittest
import urllib.error
from unittest.mock import Mock

from smoke_public_preview import check_route, validate_base


class Response(io.BytesIO):
    status = 200


class PreviewTests(unittest.TestCase):
    def test_origins(self):
        self.assertEqual(validate_base("https://example.com/"), "https://example.com")
        self.assertEqual(validate_base("http://127.0.0.1:8080"), "http://127.0.0.1:8080")
        for url in ("http://example.com", "https://user@example.com", "https://example.com/api", "https://example.com/?token=x"):
            with self.subTest(url=url), self.assertRaises(ValueError):
                validate_base(url)

    def test_zones_require_unique_ids(self):
        opener = Mock()
        opener.open.return_value = Response(b'[{"zone_id":"A"},{"zone_id":"A"}]')
        with self.assertRaisesRegex(ValueError, "duplicate"):
            check_route(opener, "https://example.com", "/api/v1/zones")

    def test_protected_route_requires_denial(self):
        opener = Mock()
        opener.open.side_effect = urllib.error.HTTPError("https://example.com", 403, "Forbidden", {}, None)
        self.assertEqual(check_route(opener, "https://example.com", "/api/v1/reports", protected=True), 403)
        opener.open.side_effect = None
        opener.open.return_value = Response(b'{}')
        with self.assertRaisesRegex(ValueError, "protected"):
            check_route(opener, "https://example.com", "/api/v1/reports", protected=True)


if __name__ == "__main__":
    unittest.main()
