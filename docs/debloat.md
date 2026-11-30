# Reversible Android TV cleanup

TezVizard's Python CLI works with ADB on macOS, Windows, and Linux. It
matches the TV's exact build fingerprint before previewing or applying a
profile. The first cleanup profile covers the Xiaomi Mi TV 4X on build 6432.
It supports Google Play Music, Google Play Movies, Google Play Games, and
Analiti. Preview can also show packages under review and what disabling
each would affect.

Install Python 3.9 or newer and connect an authorized TV using the
[ADB setup steps](install.md#from-a-computer-with-adb). Run these commands
from the repo root. Use `python` on Windows if `python3` is unavailable.

```bash
python3 scripts/tezvizard.py debloat-preview TV_SERIAL xiaomi-mitv-4x
python3 scripts/tezvizard.py debloat-apply TV_SERIAL xiaomi-mitv-4x com.google.android.music --recovery mitv.tezvizard-recovery.json
python3 scripts/tezvizard.py debloat-restore TV_SERIAL mitv.tezvizard-recovery.json
```

Replace `TV_SERIAL` with the entry from `adb devices`. To disable more
than one app, list the desired package IDs before `--recovery`. Use a new
recovery filename for each batch and keep it local. The record contains a
device identifier, the firmware fingerprint, and the original package
states. Restore can use the TV's new ADB address if it changes.

Apply verifies the selected packages, writes recovery data before changing
anything, then disables the selected apps for Android user 0. App data
stays on the TV. Previously disabled apps are skipped. If the connection
drops partway through, reconnect and use the same recovery record. Run
one cleanup session at a time per TV.

The CLI applies packages marked `safe`. Xiaomi analytics, recommendation
services, and other packages marked `caution` remain visible in preview
for review. Stock Home, PatchWall, and core TV services are protected by
the Mi TV 4X profile. Package cleanup can remove unwanted apps from Home.
Stock Google Home can continue to show its own sponsored content.
[Stock Android TV Home settings](https://support.google.com/androidtv/answer/6121336)

[Device profiles](profiles.md) · [CleanMyTV reference](https://github.com/wingedpanther/cleanmytv) ·
[Universal Android Debloater NG reference](https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation)
