import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
from tempfile import TemporaryDirectory
import unittest


ROOT = Path(__file__).resolve().parents[1]
SERIAL = "tv.test:5555"
FAKE_ADB = r"""
import os
import sys

args = sys.argv[1:]
if args == ["connect", "tv.test:5555"]:
    print("connected to tv.test:5555")
    sys.exit(0)
assert args[:2] == ["-s", "tv.test:5555"], args
args = args[2:]
if args == ["get-state"]:
    print("device")
elif args[:2] == ["shell", "getprop"]:
    print({
        "ro.product.model": "Test TV",
        "ro.product.name": "test_product",
        "ro.build.version.release": "9",
        "ro.build.fingerprint": "test_fingerprint",
    }[args[2]])
elif args == ["shell", "pm", "list", "packages", "-f"]:
    print("package:/system/app/Example.apk=example.tv")
elif args == ["shell", "pm", "list", "packages", "--user", "0"]:
    print("package:example.tv")
elif args == ["shell", "pm", "list", "packages", "-d", "--user", "0"]:
    if os.getenv("TEZVIZARD_TEST_BAD_OUTPUT"):
        print("Error: unknown option")
elif args == ["shell", "cat", "/proc/meminfo"]:
    print("MemTotal: 2048000 kB\nMemFree: 409600 kB\nMemAvailable: 512000 kB")
else:
    sys.exit(f"Unexpected ADB command: {args}")
"""


@unittest.skipUnless(os.name == "posix", "fixture uses a POSIX executable")
class ToolkitTest(unittest.TestCase):
    def setUp(self):
        temp = TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.workspace = Path(temp.name).resolve()
        self.scripts = self.workspace / "scripts"
        shutil.copytree(ROOT / "scripts", self.scripts)
        fake_adb = self.workspace / "adb"
        fake_adb.write_text(f"#!{sys.executable}\n{FAKE_ADB}")
        fake_adb.chmod(0o755)

    def run_tool(self, command, *args, bad_output=False):
        return subprocess.run(
            ["bash", str(self.scripts / f"{command}.sh"), SERIAL, *args],
            capture_output=True, text=True, timeout=10,
            env={
                **os.environ,
                "PATH": f"{self.workspace}{os.pathsep}{os.environ['PATH']}",
                "TEZVIZARD_TEST_BAD_OUTPUT": "1" if bad_output else "",
            },
        )

    def test_connect_and_memory_report(self):
        result = self.run_tool("connect", "--network")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("ro.product.model=Test TV", result.stdout)
        result = self.run_tool("report")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("MemAvailable: 512000 KiB", result.stdout)

    def test_backup_preserves_empty_disabled_list(self):
        result = self.run_tool("backup")
        self.assertEqual(result.returncode, 0, result.stderr)
        snapshot = Path(result.stdout.strip())
        self.assertEqual(snapshot.parent, self.workspace / "devices/mitv-4x/captures")
        self.assertEqual((snapshot / "disabled-user-0.txt").read_text(), "")
        self.assertEqual((snapshot / "packages-user-0.txt").read_text(), "package:example.tv\n")
        self.assertEqual(
            (snapshot / "packages-paths.txt").read_text(),
            "package:/system/app/Example.apk=example.tv\n",
        )

    def test_invalid_inventory_produces_no_snapshot(self):
        result = self.run_tool("backup", bad_output=True)
        self.assertEqual(result.returncode, 1)
        self.assertFalse((self.workspace / "devices").exists())

    def test_compare_memory_reports_without_adb(self):
        result = self.run_tool("report", "--json")
        self.assertEqual(result.returncode, 0, result.stderr)
        before = self.workspace / "before.json"
        before.write_text(result.stdout)
        sample = json.loads(result.stdout)
        sample["memoryKiB"]["MemAvailable"] += 1024
        after = self.workspace / "after.json"
        after.write_text(json.dumps(sample))
        command = [sys.executable, str(self.scripts / "tezvizard.py"), "compare", str(before), str(after)]
        comparison = subprocess.run(command, capture_output=True, text=True, timeout=10)
        self.assertEqual(comparison.returncode, 0, comparison.stderr)
        self.assertIn("(+1024 KiB)", comparison.stdout)
        sample["device"]["ro.build.fingerprint"] = "different_build"
        after.write_text(json.dumps(sample))
        mismatch = subprocess.run(command, capture_output=True, text=True, timeout=10)
        self.assertEqual(mismatch.returncode, 1)
        self.assertIn("same device build", mismatch.stderr)


class ProfileTest(unittest.TestCase):
    def test_schema_and_device_profile(self):
        try:
            from jsonschema import Draft202012Validator
        except ImportError:
            self.skipTest("install jsonschema to run profile validation")
        schema = json.loads((ROOT / "profiles/schema.json").read_text())
        profile = json.loads((ROOT / "profiles/xiaomi-mitv-4x/profile.json").read_text())
        Draft202012Validator.check_schema(schema)
        validator = Draft202012Validator(schema)
        for path in (ROOT / "profiles").glob("*/profile.json"):
            with self.subTest(profile=path.parent.name):
                device_profile = json.loads(path.read_text())
                validator.validate(device_profile)
                names = [package["name"] for package in device_profile["packages"]]
                self.assertEqual(len(names), len(set(names)))
        profile["device"]["buildFingerprints"] = []
        profile["packages"].append({
            "name": "example.tv", "risk": "caution", "reason": "Unverified role",
            "breaks": "Unknown",
        })
        self.assertFalse(validator.is_valid(profile))
        profile["device"]["buildFingerprints"].append("test_fingerprint")
        validator.validate(profile)
        profile["packages"][-1]["risk"] = "unrecognized"
        self.assertFalse(validator.is_valid(profile))
