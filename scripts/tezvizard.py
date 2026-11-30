#!/usr/bin/env python3
"""ADB inventory, memory reporting, and reversible cleanup for Android TV."""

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


def cleanup_profile(serial, profile_id):
    if not re.fullmatch(r"[a-z0-9]+(?:-[a-z0-9]+)*", profile_id):
        raise ValueError("Use a profile folder name from profiles/.")
    fingerprint = device_properties(serial)["ro.build.fingerprint"].strip()
    path = ROOT / "profiles" / profile_id / "profile.json"
    profile = json.loads(path.read_text(encoding="utf-8"))
    if fingerprint not in profile["device"]["buildFingerprints"]:
        raise ValueError(f"{profile_id} does not cover this TV firmware: {fingerprint}")
    return fingerprint, {item["name"]: item for item in profile["packages"]}


def cleanup_device_id(serial):
    device_id = shell(serial, "settings", "--user", "0", "get", "secure", "android_id").strip()
    if not re.fullmatch(r"[0-9a-fA-F]{16}", device_id):
        raise ValueError("The TV did not provide a usable device ID for recovery.")
    return device_id


def cleanup_package_state(serial, name):
    if not re.fullmatch(r"[A-Za-z][A-Za-z0-9_]*(?:\.[A-Za-z0-9_]+)+", name):
        raise ValueError(f"Invalid Android package name: {name}")
    dump = shell(serial, "dumpsys", "package", name)
    users = re.findall(r"^\s+User 0: ([^\r\n]+)$", dump, re.M)
    if len(users) != 1:
        raise ValueError(f"Unable to confirm the user 0 state of {name}.")
    fields = dict(re.findall(r"\b(\w+)=([^\s]+)", users[0]))
    state = fields.get("enabled")
    if fields.get("installed") != "true" or state not in {"0", "1", "2", "3", "4"}:
        raise ValueError(f"{name} is unavailable for cleanup on user 0.")
    return int(state)


def cleanup_candidates(serial, profile_id):
    _, packages = cleanup_profile(serial, profile_id)
    installed = set(package_list(serial, "--user", "0").splitlines())
    disabled = set(package_list(serial, "-d", "--user", "0", allow_empty=True).splitlines())
    for name, item in packages.items():
        entry = f"package:{name}"
        if item["risk"] == "never-touch" or entry not in installed:
            continue
        status = "already disabled" if entry in disabled else "enabled"
        print(f'{name} [{item["risk"]}, {status}]')
        print(f'  {item["reason"]} {item["breaks"]}')


def cleanup_apply(serial, profile_id, recovery_path, names):
    fingerprint, packages = cleanup_profile(serial, profile_id)
    device_id = cleanup_device_id(serial)
    states = {}
    for name in dict.fromkeys(names):
        if packages.get(name, {}).get("risk") != "safe":
            raise ValueError(f"{name} is not marked safe on the matching profile.")
        state = cleanup_package_state(serial, name)
        if state in (0, 1):
            states[name] = state
        else:
            print(f"{name}: already disabled or unavailable. Skipped.")
    if not states:
        return
    record = {
        "schemaVersion": 1, "profile": profile_id, "fingerprint": fingerprint,
        "deviceId": device_id, "states": states,
    }
    # Save the original states before making any changes. Keep an existing
    # recovery file available if the operator reruns the same command.
    with recovery_path.open("x", encoding="utf-8") as handle:
        json.dump(record, handle, indent=2)
        handle.write("\n")
        handle.flush()
        os.fsync(handle.fileno())
    print(f"Recovery record: {recovery_path}", flush=True)
    for name, original in states.items():
        if cleanup_package_state(serial, name) != original:
            raise ValueError(f"{name} changed after review. Use the recovery record for prior changes.")
        shell(serial, "pm", "disable-user", "--user", "0", name)
        if cleanup_package_state(serial, name) != 3:
            raise ValueError(f"Could not verify {name} was disabled. The recovery record is available.")
        print(f"{name}: disabled for user 0.")


def cleanup_restore(serial, recovery_path):
    record = json.loads(recovery_path.read_text(encoding="utf-8"))
    if not isinstance(record, dict) or record.get("schemaVersion") != 1:
        raise ValueError("Expected a TezVizard cleanup recovery record.")
    profile_id = record.get("profile")
    states = record.get("states")
    if not isinstance(profile_id, str) or not isinstance(states, dict) or not states:
        raise ValueError("Recovery record is missing its profile or original package states.")
    fingerprint, packages = cleanup_profile(serial, profile_id)
    if (record.get("fingerprint") != fingerprint
            or record.get("deviceId") != cleanup_device_id(serial)):
        raise ValueError("This recovery record belongs to a different TV or firmware.")
    if any(packages.get(name, {}).get("risk") != "safe"
           or type(state) is not int or state not in (0, 1) for name, state in states.items()):
        raise ValueError("Recovery record contains an invalid package or state.")
    for name, original in states.items():
        current = cleanup_package_state(serial, name)
        if current != 3:
            print(f"{name}: current state is not disabled-user. Skipped.")
            continue
        command = "default-state" if original == 0 else "enable"
        shell(serial, "pm", command, "--user", "0", name)
        if cleanup_package_state(serial, name) != original:
            raise ValueError(f"Could not verify the original state of {name}.")
        print(f"{name}: original state restored.")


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
    preview = commands.add_parser("debloat-preview", help="review installed packages on a matching TV profile")
    preview.add_argument("serial", help="exact ADB serial from adb devices")
    preview.add_argument("profile", help="device profile folder name")
    apply = commands.add_parser("debloat-apply", help="disable explicitly selected safe packages")
    apply.add_argument("serial", help="exact ADB serial from adb devices")
    apply.add_argument("profile", help="device profile folder name")
    apply.add_argument("packages", nargs="+", help="package IDs from the preview")
    apply.add_argument("--recovery", type=Path, required=True, help="new local recovery JSON file")
    restore = commands.add_parser("debloat-restore", help="restore original package states")
    restore.add_argument("serial", help="exact ADB serial from adb devices")
    restore.add_argument("recovery", type=Path, help="recovery JSON file written by apply")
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
        elif args.command == "debloat-preview":
            cleanup_candidates(args.serial, args.profile)
        elif args.command == "debloat-apply":
            cleanup_apply(args.serial, args.profile, args.recovery, args.packages)
        elif args.command == "debloat-restore":
            cleanup_restore(args.serial, args.recovery)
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
