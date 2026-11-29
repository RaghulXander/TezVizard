# Phone remote

## Wi-Fi

1. Keep the phone and an awake Android TV on the same local network.
2. Open TezVizard, select **Connect TV**, and choose your TV by name under **Wi-Fi**.
3. Enter the six-character code shown on the TV. The phone remembers the pairing and tries to reconnect when you reopen the app.
4. If the TV isn't listed, choose **Enter IP address manually** and enter the TV's local IPv4 address.

Wi-Fi uses Android TV Remote v2 and requires Android TV Remote Service on
the TV. The phone keeps its private key in Android Keystore and pins the
TV's public key after successful pairing.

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
[Android Bluetooth HID Device reference](https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice)
