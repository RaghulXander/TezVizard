#!/usr/bin/env python3
"""Read-only ADB inventory and memory reporting for Android TV."""

import argparse
from datetime import datetime, timezone
import json
import os
import re
from pathlib import Path
import subprocess
import sys
import tempfile


ROOT = Path(__file__).resolve().parent.parent
PROPERTIES = (
    "ro.product.model",
    "ro.product.name",
    "ro.build.version.release",
    "ro.build.fingerprint",
)


def adb(*args):
    result = subprocess.run(
        ["adb", *args], capture_output=True, text=True, encoding="utf-8",
        errors="replace", timeout=30, check=True,
        env={**os.environ, "MSYS2_ARG_CONV_EXCL": "*"},
    )
    return result.stdout


def shell(serial, *args):
    return adb("-s", serial, "shell", *args)


def device_properties(serial):
    if adb("-s", serial, "get-state").strip() != "device":
        raise ValueError("ADB target must be online and authorized.")
    properties = {}
    for name in PROPERTIES:
        value = shell(serial, "getprop", name)
        if len(value.splitlines()) != 1 or not value.strip():
            raise ValueError(f"Missing or invalid device property: {name}")
        properties[name] = value
    return properties


def connect(serial, network):
    if network:
        response = adb("connect", serial)
        if response.strip() not in {f"connected to {serial}", f"already connected to {serial}"}:
            raise ValueError(response.strip() or "ADB did not confirm the connection.")
    for name, value in device_properties(serial).items():
        print(f"{name}={value.strip()}")


def package_list(serial, *options, paths=False, allow_empty=False):
    output = shell(serial, "pm", "list", "packages", *options)
    pattern = r"package:/[^\r\n]+=[\w.]+" if paths else r"package:[\w.]+"
    lines = output.splitlines()
    if (not lines and not allow_empty) or any(
        not re.fullmatch(pattern, line, re.ASCII) for line in lines
    ):
        raise ValueError(f"Unexpected package inventory for {' '.join(options)}.")
    return output


def backup(serial, device_id):
    properties = device_properties(serial)
    captures = {
        **{f"{name}.txt": value for name, value in properties.items()},
        "packages-paths.txt": package_list(serial, "-f", paths=True),
        "packages-user-0.txt": package_list(serial, "--user", "0"),
        "disabled-user-0.txt": package_list(serial, "-d", "--user", "0", allow_empty=True),
    }
    destination = ROOT / "devices" / device_id / "captures"
    destination.mkdir(parents=True, exist_ok=True)
    timestamp = datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%SZ")
    with tempfile.TemporaryDirectory(prefix=".pending-", dir=destination) as pending:
        staging = Path(pending)
        for filename, output in captures.items():
            (staging / filename).write_text(output, encoding="utf-8")
        snapshot = destination / f"{timestamp}-{staging.name.removeprefix('.pending-')}"
        staging.rename(snapshot)
    print(snapshot)


def report(serial, json_output=False):
    properties = device_properties(serial)
    meminfo = shell(serial, "cat", "/proc/meminfo")
    names = ("MemTotal", "MemFree", "MemAvailable", "Cached", "SwapTotal", "SwapFree")
    fields = {
        name: int(value)
        for name, value in re.findall(r"^(\w+):\s+(\d+) kB$", meminfo, re.M)
        if name in names
    }
    if not {"MemTotal", "MemFree"} <= fields.keys():
        raise ValueError("ADB did not return usable memory statistics.")
    if json_output:
        print(json.dumps({
            "schemaVersion": 1,
            "capturedAt": datetime.now(timezone.utc).isoformat(),
            "device": {name: value.strip() for name, value in properties.items()},
            "memoryKiB": fields,
        }, indent=2))
    else:
        for name in names[:3]:
            if name in fields:
                print(f"{name}: {fields[name]} KiB")


def compare_reports(before_path, after_path):
    reports = [json.loads(path.read_text(encoding="utf-8")) for path in (before_path, after_path)]
    for sample in reports:
        if not isinstance(sample, dict) or sample.get("schemaVersion") != 1:
            raise ValueError("Expected a TezVizard JSON memory report.")
        device = sample.get("device")
        memory = sample.get("memoryKiB")
        if not isinstance(device, dict) or not all(
            isinstance(device.get(name), str) and device[name] for name in PROPERTIES
        ):
            raise ValueError("Report is missing device properties.")
        if not isinstance(memory, dict) or not {"MemTotal", "MemFree"} <= memory.keys():
            raise ValueError("Report is missing memory statistics.")
        if any(type(value) is not int or value < 0 for value in memory.values()):
            raise ValueError("Report contains invalid memory statistics.")

    before, after = reports
    old, new = before["memoryKiB"], after["memoryKiB"]
    if before["device"] != after["device"] or old["MemTotal"] != new["MemTotal"]:
        raise ValueError("Reports should be from the same device build and RAM configuration.")
    for name in ("MemAvailable", "MemFree", "Cached", "SwapTotal", "SwapFree"):
        if name in old and name in new:
            delta = new[name] - old[name]
            print(f"{name}: {old[name]} → {new[name]} KiB ({delta:+d} KiB)")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    for name in ("connect", "backup", "report"):
        command = commands.add_parser(name)
        command.add_argument("serial", help="exact ADB serial from adb devices")
        if name == "connect":
            command.add_argument("--network", action="store_true", help="connect to an explicit HOST:PORT")
        if name == "backup":
            command.add_argument("--device-id", default="mitv-4x", help="device capture folder name")
        if name == "report":
            command.add_argument("--json", action="store_true", help="write a comparable memory snapshot")
    compare = commands.add_parser("compare", help="compare two saved JSON memory snapshots locally")
    compare.add_argument("before", type=Path)
    compare.add_argument("after", type=Path)
    args = parser.parse_args()
    if args.command != "compare" and not re.fullmatch(r"[A-Za-z0-9_\[][A-Za-z0-9_.:\[\]%-]*", args.serial):
        parser.error("provide a valid ADB serial or network endpoint")
    try:
        if args.command == "connect":
            if args.network:
                endpoint = re.fullmatch(r"(?:[\w.-]+|\[[0-9A-Fa-f:]+\]):([0-9]{1,5})", args.serial)
                if not endpoint or not 1 <= int(endpoint[1]) <= 65535:
                    parser.error("--network requires HOST:PORT (bracket IPv6 addresses)")
            connect(args.serial, args.network)
        elif args.command == "backup":
            if not re.fullmatch(r"[a-z0-9]+(?:-[a-z0-9]+)*", args.device_id):
                parser.error("--device-id must use lowercase letters, digits and hyphens")
            backup(args.serial, args.device_id)
        elif args.command == "report":
            report(args.serial, args.json)
        else:
            compare_reports(args.before, args.after)
    except subprocess.CalledProcessError as error:
        print(error.stderr.strip() or error.stdout.strip() or str(error), file=sys.stderr)
        return 1
    except (OSError, subprocess.TimeoutExpired, ValueError) as error:
        print(f"TezVizard: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
