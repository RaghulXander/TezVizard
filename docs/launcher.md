# TezVizard TV launcher

Home uses local banners and icons supplied by installed TV apps.
Use **Manage apps** to pin favorites or hide apps. **Continue**
shows up to six apps last launched from TezVizard, newest first. Opening
one lets that app restore its own session. Streaming services manage
their episode history and playback position. **Home layout** controls
tile size and whether the Continue row is visible. Hidden apps disappear
from All apps, Favorites, and Continue. Use **Show** in Manage apps to
bring one back. Newly installed TV apps appear in **All apps**.

The **All apps**, **Favorites**, and **Continue** tabs sit below the greeting
and stay visible while scrolling. Use **Continue** for recent apps and
unfinished titles.
Turn on **Home layout → Continue videos** and allow access to TV listings
to show unfinished titles shared through Android TV Watch Next. Each
compatible app can show up to five titles with matching thumbnail slots.
An app icon fills the slot when title art is unavailable. **Online thumbnails**
is off by default and downloads still images only for tiles that appear.
Apps that keep playback private still open from the regular Continue row.
Use **Clear from Continue** on an app's row to hide its current entries in
TezVizard. New playback progress can appear again. The streaming app
retains its own progress.
In **Manage apps → Reorder**, select a favorite, use **Up** or **Down** to
move it, and press **OK** again to finish. **Pin all** adds visible apps,
and **Unpin all** clears the Favorites list.
In **Home layout**, choose **Theme** for light or dark mode and **Color**
to cycle Ocean, Forest, and Ember. The welcome message uses the TV's local
time and shows a different line each day.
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

Open **Set as Home** beside **Wi-Fi** in TezVizard. If the TV provides a Home chooser,
select **TezVizard TV**. TezVizard registers as an Android Home app.

On the Mi TV 4X (MiTV-AXSO2) build we checked, Android accepted a
preferred Home component while continuing to resolve the physical Home
button to Google's launcher. To keep both launchers accessible, open
**Set as Home → Accessibility**, then enable **TezVizard Home redirect**.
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
**Memory** shows available RAM, clears TezVizard thumbnails or launcher
recents, and links to Android’s Apps screen for manually stopping an app.
Clearing launcher recents only removes the launcher’s list. **Low-memory
mode** uses smaller app icons and pauses wallpaper and video artwork while
keeping app shortcuts and Continue titles available.

TezVizard also enters low-memory mode when it receives a low-memory signal,
or when a foreground check finds available RAM at or below 100 MiB or
Android's device threshold, whichever is higher. A later foreground check
resumes artwork after memory recovers, unless you chose to keep low-memory
mode on. This releases TezVizard's own artwork without closing running apps.

Use **Home layout → Seasonal style** to customize the splash and welcome
panel. The default is **Off**. **Automatic** follows the TV's local date
when the launcher opens or returns to the foreground. It covers Black
Friday, Christmas, and New Year. Select Pongal, Holi, or Diwali manually
for your local observance. Presets use local colors and text and are
paused during low-memory mode.

**Network activity** beside the welcome panel shows the TV's current
download and upload rates across its network interfaces. It reads Android's
traffic counters without sending any data. Idle rates can read zero.
Hide the tile in **Home layout → Network activity**.
