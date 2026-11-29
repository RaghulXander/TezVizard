# TezVizard

<img src="docs/assets/tezvizard-tv-logo.svg" alt="TezVizard TV logo" width="72"> <img src="docs/assets/tezvizard-remote-logo.svg" alt="TezVizard Remote logo" width="72">

![TezVizard. A cleaner Android TV home, illustrated with a TV and phone.](docs/assets/tezvizard-social-preview.jpg)

An ad-free Home app, a phone companion, and read-only ADB diagnostics for
Android TV and Google TV. Built first for the Xiaomi Mi TV 4X 50-inch.

**Platform support:** The TV launcher and phone remote are available on
Android 8.0 and later. An iOS companion is planned for a future release.

[APK downloads](https://github.com/RaghulXander/TezVizard/releases) ·
[Feature gallery](#feature-gallery) ·
[Full feature list](features.md) ·
[Installation and Home recovery](docs/launcher.md) ·
[Contribute](CONTRIBUTING.md)

## Download and try

Download the launcher and phone remote APKs under **Assets** in the
[v0.1.0 preview release](https://github.com/RaghulXander/TezVizard/releases/tag/v0.1.0).

| APK | Install on | Features |
| --- | --- | --- |
| `TezVizard-launcher-v0.1.0.apk` | Android TV or Google TV, Android 8.0+ | D-pad app grid, favorites, app hiding, recent app shortcuts, and personalization |
| `TezVizard-remote-v0.1.0.apk` | Android phone, Android 8.0+ | Full-screen remote, nearby Wi-Fi TV selection, Bluetooth HID on compatible devices, and light and dark themes |

On a computer with Android Platform-Tools, install the launcher as a
regular app first. Set `TV_SERIAL` to the entry from `adb devices`.

```bash
adb -s "$TV_SERIAL" install TezVizard-launcher-v0.1.0.apk
adb -s "$TV_SERIAL" shell am start -n dev.tezvizard.launcher/.MainActivity
```

Check apps, remote navigation, Settings, and HDMI inputs before switching
Home. Some OEM firmware prioritizes its own launcher, including the
tested Mi TV 4X build. See [the Home and recovery guide](docs/launcher.md)
before making package or default-Home changes.

## Permissions and privacy

The TV launcher and phone remote work together over your local Wi-Fi after
PIN pairing. Weather, online artwork, and Google Photos setup can contact
external services when enabled. Google Photos wallpapers use the optional
[self-hosted service](wallpaper-service/README.md).

| Optional Android access | Feature |
| --- | --- |
| TV listings | Show Continue titles that participating streaming apps publish to Android TV's Watch Next feed. |
| Accessibility on TV | Redirect Home on supported firmware if Android keeps choosing the stock launcher. |
| Nearby devices on phone | Pair over Bluetooth on compatible devices. |
| Microphone on phone | Send voice input when you use the Assistant control. |

TezVizard requests neither Usage Access nor Modify System Settings. Recent
app shortcuts come from launches within TezVizard, and the Settings and
Wi-Fi buttons open Android's own screens. Neither app includes an analytics
SDK. [Phone remote setup](docs/remote.md)

## Feature gallery

### TV Launcher

#### App library, Favorites, and Continue

![TezVizard on a Mi TV 4X with an app grid, Favorites and Continue tabs, and shortcuts to Settings, Wi-Fi, and Home setup](docs/screenshots/tv-apps.png)

Browse installed apps with the TV remote, pin and reorder favorites, or
hide apps you rarely use. Continue brings together recent app launches and
titles from streaming apps that publish to Android TV's Watch Next feed.
Home also supports a personalized greeting, clock, optional weather,
selectable accents, and wallpaper.

#### Memory and performance

![Available RAM, low-memory mode, and launcher recents controls](docs/screenshots/tv-memory.png)

Check available RAM, enable low-memory mode to reduce artwork and icon
overhead, and clear TezVizard's thumbnail cache or recent-app list.

[TV setup and Home recovery](docs/launcher.md)

### Phone Remote

#### Main remote screen

<img src="./docs/screenshots/phone-remote.png" alt="Main TezVizard phone remote showing Wi-Fi connection, directional pad, volume, mute, app shortcuts, and playback controls" width="320">

Control navigation, playback, volume, and mute. Open streaming apps from
the shortcut row.

Pair on local Wi-Fi with a PIN, enter the TV's IP manually, or use
Bluetooth HID on compatible devices. The phone app supports light and
dark themes. [Phone remote setup](docs/remote.md)

#### Remote layout editor

<img src="./docs/screenshots/phone-customize.png" alt="TezVizard Remote editor showing Controls and Apps tabs with tiles you can add, remove, and rearrange" width="320">

Rearrange controls and app shortcuts. Add TV Settings, Wi-Fi, TezVizard
Home, or Stock Home.

Captured on physical devices with personal display names removed. The
screenshots show development builds and may include changes after v0.1.0.

## Device coverage

The launcher targets Android TV and Google TV on Android 8.0 and newer.
Home button behavior and vendor package roles vary by firmware. The generic
capture toolkit can inventory any authorized Android TV with ADB access.

| Model | TezVizard status |
| --- | --- |
| [Xiaomi Mi TV 4X 50-inch (MiTV-AXSO2)](profiles/xiaomi-mitv-4x/) | Hardware-tested as a launcher preview on Android 9, build 6432. Package notes and recovery evidence available. |
| [Xiaomi Mi TV 4A (MiTV-MOOQ1)](profiles/xiaomi-mitv-4a/) | Starter profile and reference. Hardware contributor needed. |
| [TCL 55-inch G10 (2023, US)](profiles/tcl-g10/) | Starter profile and reference. Hardware contributor needed. |
| [OnePlus TV D00 (Dubai)](profiles/oneplus-tv-d00/) | Starter profile and reference. Hardware contributor needed. |
| [Lumio Vision 7](profiles/lumio-vision-7/) | Starter profile with a community build reference and Home, tuner, and casting notes. |
| [Lumio Vision 7 II](profiles/lumio-vision-7-ii/) and [Vision 9](profiles/lumio-vision-9/) | Starter profiles. Hardware contributors needed. |

## ADB diagnostics

Install Android Platform-Tools and Python 3.9 or newer. Use an authorized
ADB connection and the serial from `adb devices`. For a TV exposing ADB at
a TCP address, `./scripts/connect.sh HOST:PORT --network` connects to that
explicit endpoint.

```bash
./scripts/connect.sh "$TV_SERIAL"
./scripts/backup.sh "$TV_SERIAL" --device-id brand-model
./scripts/report.sh "$TV_SERIAL" --json > before.json
# Repeat under the same conditions after your change.
./scripts/report.sh "$TV_SERIAL" --json > after.json
python3 scripts/tezvizard.py compare before.json after.json
```

Use the matching `.ps1` entry points in PowerShell. Backups contain the
model, firmware, APK paths, installed packages, and disabled packages.
Captures stay local by default. JSON reports include available RAM and
swap when exposed by the TV. Android already reclaims cached apps as
needed, so the toolkit measures memory without a bulk process killer.
[Performance notes and feature research](docs/feature-research.md)

Profiles record firmware-specific package reviews for manual changes.
The current CLI inventories and reports. Automated disable and restore
commands are still planned. [Profile format and protected services](docs/profiles.md)

## Build and contribute

Open the repo in Android Studio or use the Gradle wrapper with JDK 17 and
Android SDK Platform 35.

```bash
./gradlew :launcher:assembleDebug :remote:assembleDebug
python3 -m unittest discover -s tests
```

[Contribution guide](CONTRIBUTING.md) ·
[Submit a device profile](https://github.com/RaghulXander/TezVizard/issues/new?template=device-profile.md) ·
[Release signing and publication](docs/releasing.md) ·
[Wallpaper integration](docs/wallpaper.md) · [Meet on a TV](docs/meet-on-tv.md)

## Credits and license

- Xiaomi research and recovery references [Android TV Makeover](https://github.com/kulwantnagi/android-tv-makeover), [Claude-TV](https://github.com/vishalsingh2972/Claude-TV), and [tv-home](https://github.com/mihirgupta0900/tv-home).
- Launcher and debloat workflow references [CleanYourTV](https://github.com/Gathin23/cleanyourtv), [CleanMyTV](https://github.com/wingedpanther/cleanmytv), and [Universal Android Debloater Next Generation](https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation).
- Android TV remote protocol references [dadb](https://github.com/mobile-dev-inc/dadb) and [androidtvremote2](https://github.com/tronikos/androidtvremote2).
- [Atkinson Hyperlegible](https://github.com/google/fonts/tree/main/ofl/atkinsonhyperlegible) and [Barlow](https://github.com/google/fonts/tree/main/ofl/barlow) are bundled with their SIL Open Font License notices. App marks shown in screenshots identify installed third-party apps.

TezVizard source is available under the [MIT License](LICENSE).
