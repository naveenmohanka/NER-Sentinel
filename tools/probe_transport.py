"""Private app sandbox transport over an already-authorized debugging connection."""
import re
import subprocess as sp
import time
from device_push import Stop


class PrivateProbe:
    def __init__(self, adb, package, session):
        if not re.fullmatch("[a-f0-9]{64}", session) or package != "com.kiit.nersentinel":
            raise Stop("Invalid test channel.")
        self.adb = adb
        self.package = package
        self.directory = "no_backup/ner_push_probe_" + session
        self.incoming = 0
        self.outgoing = 0
        self.process = None

    def shell(self, script, data=None):
        # All paths are generated from a strictly validated hex session.
        return sp.run([*self.adb, "shell", "-T", "run-as " + self.package + " sh -c '" + script + "'"],
                      input=data, capture_output=True, timeout=15)

    def __enter__(self):
        result = self.shell("mkdir -p " + self.directory)
        if result.returncode:
            raise Stop("Could not create the debug-only test directory.")
        return self

    def __exit__(self, *_):
        result = self.shell("rm -rf " + self.directory)
        if result.returncode:
            print("Temporary private test files could not be removed. Reconnect and repeat cleanup.", flush=True)

    def write(self, data):
        if not re.fullmatch(rb"[A-Za-z0-9._ -]{1,128}\n", data):
            raise Stop("Invalid probe command.")
        path = self.directory + "/command-" + str(self.outgoing)
        result = self.shell("cat > " + path + ".tmp && mv " + path + ".tmp " + path, data)
        if result.returncode:
            raise Stop("Could not write the device probe command.")
        self.outgoing += 1
        return len(data)

    def readline(self, limit=-1):
        path = self.directory + "/reply-" + str(self.incoming)
        deadline = time.monotonic() + 75
        while time.monotonic() < deadline:
            # Consume the atomic response in one adb command. Never display stdout.
            result = self.shell("if test -f " + path + "; then cat " + path + " && rm " + path + "; else exit 42; fi")
            if result.returncode == 0:
                self.incoming += 1
                return result.stdout[:limit] if limit >= 0 else result.stdout
            if result.returncode != 42:
                raise Stop("Could not read the device probe reply.")
            if self.process is not None and self.process.poll() is not None:
                raise Stop("Android instrumentation ended before replying.")
            time.sleep(0.35)
        raise Stop("Device probe reply timed out.")
