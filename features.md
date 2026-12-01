# TezVizard features

The TV launcher supports Android TV and Google TV on Android 8.0 and newer.
The companion supports Android phones on Android 8.0 and newer, with
Bluetooth HID requiring Android 9 or newer and compatible hardware.
An iOS companion is planned.

[Screenshot gallery](README.md#feature-gallery) ·
[APK downloads](https://github.com/RaghulXander/TezVizard/releases)

## TV launcher

| Feature | What you can do |
| --- | --- |
| Ad-free Home | Browse a D-pad-friendly grid with app logos and banners supplied by installed apps. Newly installed TV apps appear in All apps. |
| Sticky tabs | Switch between All apps, Favorites, and Continue from the bar below the welcome message. |
| Favorites and visibility | Pin and unpin individual apps or all visible apps, reorder favorites with the D-pad, and hide or show apps. |
| Recent apps | Reopen up to six apps recently launched from TezVizard. Streaming apps handle their own playback session. |
| Continue watching | With TV listings access, show up to five Watch Next entries per participating app. Matching rectangular slots use an app icon when title art is unavailable. Online artwork is optional. Clear an app's current entries from TezVizard's view. |
| Personalization | Set your display name, font, and tile size. Choose Light or Dark and the Ocean, Forest, or Ember accent. The greeting follows local time and includes a line that changes daily. |
| Clock and weather | Use the TV's time format and optionally display the current temperature for a city using Open-Meteo. |
| Live network activity | See current TV download and upload rates on Home using Android's local traffic counters. Hide the tile in Home layout. |
| Quick settings | Open Android Settings and, on supported firmware, the Wi-Fi settings page directly. |
| Home choice | Use Android's default Home chooser where supported. An optional Accessibility redirect can handle some firmware that keeps launching Google Home. A stock Home shortcut keeps the original launcher accessible. |
| Memory and performance | See available RAM, enable low-memory mode to use smaller icons and pause wallpaper and video artwork, clear launcher thumbnails and recents, and jump to Android's Apps screen. Clearing launcher recents removes shortcut history. |
| Wallpaper | Select a Google Photos image from your phone through a QR flow and a configured HTTPS wallpaper service. The TV keeps one photo for offline display and lets you replace or remove it. |

[TV app grid screenshot](docs/screenshots/tv-apps.png) ·
[Memory panel screenshot](docs/screenshots/tv-memory.png) ·
[TV setup and recovery](docs/launcher.md)

## Phone remote

| Feature | What you can do |
| --- | --- |
| Wi-Fi pairing | Discover a nearby TV on the same network, pair with a six-character code, or enter its IP address manually. The app remembers pairing and attempts to reconnect when opened. Requires Android TV Remote Service. |
| Bluetooth remote | Pair the phone as a Bluetooth HID device. Available keys and actions depend on the phone and the TV's keyboard mapping. |
| Navigation and playback | Use the directional pad and OK, Back, Home, Exit, and playback controls. The TV player determines seek behavior. |
| Volume, mute, and power | Adjust volume and toggle mute. Compatible Wi-Fi TVs report the volume level and mute state. Wi-Fi also supports Power on compatible TVs. |
| Google Assistant | Start Assistant on the TV. Compatible connections can send phone microphone audio to the paired TV after permission is granted. |
| Control editor | Add, remove, or reorder up to five control tiles, including TV Settings, Wi-Fi, Display, Sound, App Settings, Accessibility, and Home shortcuts. |
| App shortcut editor | Choose and reorder up to five app tiles, including YouTube, Prime Video, JioHotstar, Netflix, and Files. Opening them requires the matching TV app and supported Wi-Fi app links. |
| Two Home destinations | On compatible Wi-Fi connections, open TezVizard Home or use the separate Stock Home shortcut. |
| Appearance and personalization | Use Light, Dark, or the Android system theme and set a personal display name. |
| Wallpaper preview | Pick up to eight photos in the phone's preview gallery and open the TV wallpaper setup instructions. The TV wallpaper is selected separately through the QR flow. |

[Main remote screenshot](docs/screenshots/phone-remote.png) ·
[Editor screenshot](docs/screenshots/phone-customize.png) ·
[Pairing and setup](docs/remote.md) ·
[Wallpaper setup](docs/wallpaper.md)

## Desktop diagnostics

- Connect to an authorized TV by ADB, inventory installed and disabled
  packages, and save firmware and package state locally.
- Report available RAM and swap, then compare two saved reports. Use the
  device profiles to review package roles and documented recovery steps.
- Preview installed cleanup candidates, disable selected packages marked
  safe on matching firmware, and restore their original state from a local
  recovery file. The first tested profile covers four optional apps on the
  Xiaomi Mi TV 4X.

[ADB commands](README.md#adb-diagnostics) · [Debloat guide](docs/debloat.md) ·
[Device profiles](docs/profiles.md)

## Setup and support limits

- Google Photos wallpaper selection requires a deployed service and
  OAuth configuration. Live Google account verification is pending.
- Deep standby wake is outside the supported remote controls.
- Google Meet has a separate browser and USB-camera compatibility guide.

[Wallpaper service](wallpaper-service/README.md) ·
[Meet on a TV](docs/meet-on-tv.md) ·
[Tested and starter devices](README.md#device-coverage)
