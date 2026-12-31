import contextlib
import io
import re
import subprocess
import unittest
from unittest.mock import patch
import device_push as push
from probe_transport import PrivateProbe

SESSION = 'a' * 32 + 'b' * 32
ADDRESS = 'fake_test_address_123456'
ID = '12345678-1111-2222-3333-123456789abc'


class PrivateTransportTest(unittest.TestCase):
    def test_exchange_without_socket_or_public_token(self):
        commands = []
        replies = iter([f"READY {SESSION[32:]}\n".encode(), f"DEVICE {ID} 1800000000000 {ADDRESS}\n".encode()])
        def adb(args, input=None, **kwargs):
            script = args[-1]
            commands.append((script, input))
            if "then cat" in script:
                return subprocess.CompletedProcess(args, 0, next(replies), b'')
            return subprocess.CompletedProcess(args, 0, b'', b'')
        with patch("probe_transport.sp.run", side_effect=adb), patch.object(push, "request") as request, contextlib.redirect_stdout(io.StringIO()) as output:
            with PrivateProbe(["adb", "-s", "fake"], push.PACKAGE, SESSION) as stream:
                push.exchange(stream, SESSION, "synthetic", False)
        self.assertEqual([data for _, data in commands if data is not None],
            [SESSION[:32].encode() + b"\n", push.PROJECT.encode() + b"\n", b"STOP\n"])
        self.assertEqual(request.call_count, 1)
        self.assertTrue(request.call_args.args[2])
        self.assertIn("rm -rf no_backup/ner_push_probe_" + SESSION, commands[-1][0])
        self.assertNotIn(ADDRESS, output.getvalue())
        self.assertTrue(all(ADDRESS not in command for command, _ in commands))

    def test_interrupted_device_cleans_private_directory(self):
        with patch("probe_transport.sp.run") as adb:
            adb.return_value.returncode = 0
            with self.assertRaisesRegex(push.Stop, "Invalid probe command"):
                with PrivateProbe(["adb"], push.PACKAGE, SESSION) as stream:
                    stream.write(b"unexpected;command\n")
            self.assertIn("rm -rf no_backup/ner_push_probe_" + SESSION, adb.call_args.args[0][-1])

    def test_diagnostics_only_classify_failure(self):
        with contextlib.redirect_stdout(io.StringIO()) as output:
            push.diagnostic(io.BytesIO(b"INSTRUMENTATION_STATUS: probeStage=HANDSHAKE_OK\n"
                b"java.lang.SecurityException: credential-not-for-logs\n"))
        self.assertIn("HANDSHAKE_OK", output.getvalue())
        self.assertIn("SecurityException", output.getvalue())
        self.assertNotIn("credential-not-for-logs", output.getvalue())

    def test_missing_reply_and_ended_instrumentation(self):
        from unittest.mock import Mock
        with patch("probe_transport.sp.run") as adb:
            adb.return_value.returncode = 42
            stream = PrivateProbe(["adb"], push.PACKAGE, SESSION)
            stream.process = Mock()
            stream.process.poll.return_value = 0
            with self.assertRaisesRegex(push.Stop, "ended before replying"):
                stream.readline(8192)
