import contextlib
import unittest
from unittest.mock import patch

import field_rehearsal as field
from device_push import Stop


def example():
    return {"report_id": "12345678-0000-4000-8000-000000000001",
            "client_report_id": "12345678-0000-4000-8000-000000000002",
            "device_id": "FIELD-TEST-example", "lat": 27.33, "lng": 88.61,
            "review_status": "PENDING", "offline_synced": True, "image_url": "test.png"}


class FieldRehearsalTest(unittest.TestCase):
    def test_isolated_backend_arguments(self):
        args = field.backend_args("java", "local.jar", 12345, "scratch")
        for arg in ("--spring.profiles.active=dev", "--server.address=127.0.0.1",
                    "--sentinel.push.enabled=false", "--sentinel.push.rehearsal=false",
                    "--sentinel.environment.enabled=false", "--sentinel.model.experimental-enabled=false"):
            self.assertIn(arg, args)
        self.assertTrue(any(a.startswith("--spring.datasource.url=jdbc:h2:mem:field_") for a in args))

    def test_report_only_from_separate_app(self):
        self.assertIsNone(field.check_report([]))
        self.assertEqual(field.check_report([example()]), example())
        for update in ({"device_id": "phone_001"}, {"lat": float("nan")}, {"image_url": None},
                       {"review_status": "VERIFIED"}, {"offline_synced": False},
                       {"client_report_id": "not-a-uuid"}):
            with self.subTest(update=update), self.assertRaises(Stop):
                field.check_report([{**example(), **update}])
        with self.assertRaisesRegex(Stop, "exactly one"):
            field.check_report([example(), example()])

    def test_mapping_refuses_existing_port(self):
        with patch.object(field, "mappings", return_value={field.DEVICE_PORT: "tcp:111"}), \
             patch.object(field, "run") as command, self.assertRaises(Stop):
            with field.connect(["adb"], 12345):
                self.fail("Existing mapping was reused")
        command.assert_not_called()

    def test_mapping_removed_only_if_owned(self):
        with patch.object(field, "mappings", side_effect=[{}, {field.DEVICE_PORT: "tcp:12345"}]), \
             patch.object(field, "run") as command:
            with field.connect(["adb"], 12345):
                pass
        self.assertEqual(command.call_args_list[0].args[0],
                         ["adb", "reverse", "--no-rebind", field.DEVICE_PORT, "tcp:12345"])
        self.assertEqual(command.call_args_list[1].args[0],
                         ["adb", "reverse", "--remove", field.DEVICE_PORT])

    def test_workflow_starts_disconnected_and_does_not_send_alert(self):
        state = {"connected": False}
        def api(port, resource):
            return [example()] if resource == "reports" and state["connected"] else []
        @contextlib.contextmanager
        def connect(adb, port):
            state["connected"] = True
            yield
            state["connected"] = False
        with patch.object(field, "api", side_effect=api), patch.object(field, "run"), \
             patch.object(field, "mappings", return_value={}), patch.object(field, "connect", connect), \
             patch.object(field, "verify_preview") as preview, patch("builtins.input", return_value=""):
            field.operation(["adb"], 12345)
        preview.assert_called_once_with(12345, example())
        self.assertFalse(state["connected"])
