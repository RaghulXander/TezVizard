# Phone remote

## Wi-Fi

1. Keep the phone and an awake Android TV on the same local network.
2. Open TezVizard, select **Connect TV**, and choose your TV by name under **Wi-Fi**.
3. Enter the six-character code shown on the TV. The phone remembers the pairing and tries to reconnect when you reopen the app.
4. If the TV isn't listed, choose **Enter IP address manually** and enter the TV's local IPv4 address.

Wi-Fi uses Android TV Remote v2 and requires Android TV Remote Service on
the TV. The phone keeps its private key in Android Keystore and pins the
TV's public key after successful pairing.

The remote includes a directional pad, Back, Home, Exit, volume and
playback controls. The volume meter appears when the TV reports its
level and range over Wi-Fi. The TV player decides the skip interval. Wi-Fi adds
Power and Google Assistant. TVs that negotiate voice input can use the
phone's microphone after permission is granted. Tap again to finish, or
recording ends after ten seconds. Voice audio goes to the paired TV.

The YouTube, Prime Video, JioHotstar, Netflix, and Files shortcuts require
the matching TV app, TezVizard TV, and Wi-Fi app-link support on the TV.
Bluetooth remotes use the TV's Bluetooth keyboard mappings.
Shortcut tiles use the original Android app icon if that app is installed
on the phone. Otherwise, the shortcut shows a labeled generic icon.
TV Home uses the banners or icons supplied by apps installed on the TV.

On compatible Wi-Fi connections, **Home** opens TezVizard TV. The round
**Stock Android TV Home** icon opens Google's original launcher. Both
require the updated TezVizard TV app.
The shortcuts next to Power also open **TV settings** and **TV Wi-Fi**.
The editor also offers Display, Sound, App settings, and Accessibility.
If the TV has no direct page for a shortcut, it opens its main Settings.
Use **Edit** on the remote to add or remove tiles in **Controls** or
**Apps**. Hold and drag an active tile to move it, then choose **Done** to
save. Each group holds up to five shortcuts. The directional pad stays in
place. A highlighted mute button indicates a mute state reported by the TV.

## Bluetooth

1. Open **Connect TV → Bluetooth → Make phone discoverable**. Allow Nearby devices if Android asks.
2. On the TV, open **Remotes & Accessories → Add accessory** and pair with your phone.
3. In TezVizard, choose **Refresh paired devices**, then select your TV. If the devices are already paired, use **Show paired devices** if prompted.

Bluetooth uses the phone's HID Device profile on Android 9 or later. The
TV must support Bluetooth keyboards and the phone must expose HID Device.
Home, Back, and media key behavior depends on the TV's keyboard mapping.
Bluetooth compatibility varies by phone and TV. The remote connection
closes when the app goes into the background and can reconnect when you
reopen it. Deep standby wake is outside the supported controls.

Use the menu to open **Wallpapers**, **Personalize**, or **Appearance**.
Appearance supports **Light**, **Dark**, and the Android system setting.

[Wi-Fi protocol reference](https://github.com/tronikos/androidtvremote2) ·
[Android Bluetooth HID Device reference](https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice) ·
[Material Symbols by Google](https://developers.google.com/fonts/docs/material_symbols)
