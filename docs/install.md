# Install TezVizard on your TV and phone

Download the **Launcher** and **Remote** APKs under **Assets**. The
launcher runs on Android TV and Google TV with Android 8.0 or newer.
The remote runs on Android phones with Android 8.0 or newer.
[GitHub Releases](https://github.com/RaghulXander/TezVizard/releases)

## Install the TV launcher

### From a computer with ADB

1. Install [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools)
   on your computer.
2. On the TV, open **Settings → About** and select **Build** repeatedly
   until Developer options appear. Enable **Wireless debugging** if your
   TV offers it. Older TVs may use **Network debugging** or expose ADB on
   the local network after enabling **USB debugging**.
3. Put the TV and computer on the same network. Use the connection
   address shown by the TV. If **Wireless debugging** offers pairing,
   first run `adb pair TV_IP:PAIRING_PORT` and enter the displayed code.
   The regular connection port may differ from the pairing port.
   Approve the debugging prompt on the TV.

```bash
adb connect TV_IP:ADB_PORT
adb devices
adb -s TV_IP:ADB_PORT install -r PATH_TO_LAUNCHER.apk
adb -s TV_IP:ADB_PORT shell am start -n dev.tezvizard.launcher/.MainActivity
```

Replace the address and APK path with your own. For an older TV that
exposes network ADB on port 5555, use that port. Once TezVizard opens,
test navigation, your apps, and HDMI inputs. To switch the Home button,
use **Set as Home** in TezVizard and follow the firmware-specific steps.
Turn off debugging on the TV when you finish using ADB.
[Home setup and recovery](launcher.md) · [Android ADB guide](https://developer.android.com/tools/adb)

### From a USB drive

If your TV supports USB sideloading, copy the Launcher APK to a USB drive.
Plug it into the TV, open the APK in a TV file manager, and follow the
installer prompt. If Android asks, allow **Install unknown apps** for
that file manager. Open **TezVizard TV** from the TV's app list.

## Install the phone remote

1. On your Android phone, open the downloaded Remote APK and select
   **Install**. If prompted, allow **Install unknown apps** for the browser
   or file manager opening the APK.
2. Open **TezVizard Remote**. Keep the phone and an awake TV on the same
   local Wi-Fi network.
3. Tap **Connect TV**, select the TV, and enter the six-character code on
   the TV. If discovery misses it, use **Enter IP address manually**.
   Compatible phones and TVs can also pair using Bluetooth HID.

For USB ADB installation instead, enable **USB debugging** on the phone,
authorize the computer, then run `adb -s PHONE_SERIAL install -r PATH_TO_REMOTE.apk`.
Use the phone's serial from `adb devices`.

[Phone pairing and troubleshooting](remote.md) · [Feature list](../features.md)
