# TezVizard TV launcher

Home uses local banners and icons supplied by installed TV apps.
Use **Manage apps** to pin favorites or hide apps. **Continue**
shows up to six apps last launched from TezVizard, newest first. Opening
one lets that app restore its own session. Streaming services manage
their episode history and playback position. **Home layout** controls
tile size and whether the Continue row is visible. Hidden apps disappear
from All apps, Favorites, and Continue. Use **Show** in Manage apps to
bring one back. Newly installed TV apps appear in **All apps**.

Turn on **Home layout → Continue videos** and allow access to TV listings
to show unfinished titles shared through Android TV Watch Next. Each
compatible app can show up to five titles with matching thumbnail slots.
An app icon fills the slot when title art is unavailable. **Online thumbnails**
is off by default and downloads still images only for tiles that appear.
Apps that keep playback private still open from the regular Continue row.
In **Manage apps → Reorder**, select a favorite, use **Up** or **Down** to
move it, and press **OK** again to finish. **Pin all** adds visible apps,
and **Unpin all** clears the Favorites list.
Choose **Theme** in Home layout to switch between light and dark palettes.
The TV clock follows the system time
format. Choose **Set weather** to enter a city and display its current
temperature using [Open-Meteo](https://open-meteo.com/).

Build the APK with `./gradlew :launcher:assembleDebug`. Use the TV's exact
ADB serial in place of `TV_SERIAL`.

```bash
adb -s TV_SERIAL install -r launcher/build/outputs/apk/debug/launcher-debug.apk
adb -s TV_SERIAL shell am start -n dev.tezvizard.launcher/.MainActivity
```

## Home buttons

Open **Default Home** in TezVizard. If the TV provides a Home chooser,
select **TezVizard TV**. TezVizard registers as an Android Home app.

On the Mi TV 4X (MiTV-AXSO2) build we checked, Android accepted a
preferred Home component while continuing to resolve the physical Home
button to Google's launcher. To keep both launchers accessible, open
**Default Home → Accessibility**, then enable **TezVizard Home redirect**.
If the TV opens its Settings menu, select **Device Preferences → Accessibility**.
It reacts to the stock Android TV Home activity coming to the foreground
and does not retrieve screen contents. Disable the service via the same
system menu to turn the redirect off. Firmware support varies.

The round **Stock Android TV Home** icon opens the original Google
launcher explicitly. Leave it installed and enabled if you use that
shortcut. The phone remote's **Home** button opens TezVizard via Wi-Fi
app link when the TV supports it. Its separate round icon opens stock
Home. With Bluetooth or a TV without app links, Home uses the TV's
default Home handling.

**Settings** opens system settings and **Wi-Fi** opens the network page
on firmware supporting Android's Wi-Fi settings action.
