"""Local tests with synthetic addresses only. No device or cloud access."""
import contextlib
import io
import json
import socket
import unittest
from unittest.mock import patch

import device_push as push

SESSION = "a" * 32 + "b" * 32
ADDRESS = "sample:registrationAddress_1234"
ID = "9c1b0499-af9d-468c-b3d3-a713940bfd7c"
DEVICE = f"DEVICE {ID} 1800000000000 {ADDRESS}"


class DevicePushTest(unittest.TestCase):
    def run_exchange(self, reply=DEVICE, final="POSTED", live=True, accept=True):
        left, right = socket.socketpair()
        with left, right, left.makefile("rwb", buffering=0) as stream, contextlib.redirect_stdout(io.StringIO()) as captured:
            check = SESSION[32:] if accept else "wrong-session"
            right.sendall(f"READY {check}\n{reply}\n{final}\n".encode())
            right.shutdown(socket.SHUT_WR)
            push.exchange(stream, SESSION, "fakeCredential", live)
            print_out = captured.getvalue()
            expected = "SENT" if live else "STOP"
            self.assertEqual(right.recv(1024).decode(), f"{SESSION[:32]}\n{push.PROJECT}\n{expected}\n")

        return print_out

    def test_one_device(self):

        with patch.object(push, "request") as request:
            output = self.run_exchange()
        self.assertEqual([call.args[2] for call in request.call_args_list], [True, False])
        message = request.call_args.args[1]
        self.assertEqual(set(message), {"android", "data", "token"})
        self.assertEqual(message["token"], ADDRESS)
        self.assertEqual(message["android"]["restricted_package_name"], push.PACKAGE)
        self.assertEqual(message["data"], {"alert_id": ID, "kind": "APPROVE", "revision": "1",
                                           "expires_at": "1800000120000"})
        self.assertIn("POSTED", output)
        for secret in [ADDRESS, "fakeCredential"]:
            self.assertNotIn(secret, output)

    def test_default_validation(self):
        with patch.object(push, "request") as request:
            self.run_exchange(live=False)
        self.assertEqual(request.call_count, 1)
        self.assertTrue(request.call_args.args[2])

    def test_refuse_mismatch_disabled_and_invalid_handshake(self):
        with patch.object(push, "request") as request:
            for reason in [*push.ERRORS, "INVALID", "DEVICE wrong"]:
                with self.assertRaises(push.Stop):
                    self.run_exchange(reply=reason)
            with self.assertRaises(push.Stop):
                self.run_exchange(accept=False)
        request.assert_not_called()

    def test_rejected_dry_run_does_not_send(self):
        with patch.object(push, "request", side_effect=push.Stop("forbidden")) as request:
            with self.assertRaises(push.Stop):
                self.run_exchange()
        self.assertEqual(request.call_count, 1)

    def test_acceptance_is_not_posting(self):
        with patch.object(push, "request"), self.assertRaisesRegex(push.Stop, "NOT OBSERVED"):
            self.run_exchange(final="NOT_OBSERVED")

    def test_fcm_target_and_auth(self):
        with patch.object(push.http.client, "HTTPSConnection") as connection:
            http = connection.return_value
            http.getresponse.return_value.status = 200
            self.run_exchange()
            self.assertEqual(connection.call_args.args[0], "fcm.googleapis.com")
            calls = http.request.call_args_list
            self.assertEqual([json.loads(c.args[2])["validate_only"] for c in calls], [True, False])
            self.assertEqual(calls[0].args[1], "/v1/projects/ner-sentinel-pilot-test/messages:send")
            self.assertEqual(calls[0].args[3]["Authorization"], "Bearer fakeCredential")
            with self.assertRaises(push.Stop):
                push.request("fakeCredential", {"topic": "forbidden"}, False)
            self.assertEqual(http.request.call_count, 2)

    def test_403_does_not_expose_payload(self):
        with patch.object(push.http.client, "HTTPSConnection") as connection:
            http = connection.return_value
            http.getresponse.return_value.status = 403
            with self.assertRaisesRegex(push.Stop, "403") as raised:
                self.run_exchange()
            self.assertNotIn(ADDRESS, str(raised.exception))
            self.assertEqual(http.request.call_count, 1)
