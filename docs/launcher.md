# TezVizard TV launcher

Home uses local banners and icons supplied by installed TV apps.
Use **Edit favorites** to pick the apps shown by default. **Continue**
shows up to six apps last launched from TezVizard, newest first. Opening
one lets that app restore its own session. Streaming services manage
their episode history and playback position. **Home layout** controls
tile size and whether the Continue row is visible. Its **App visibility**
option hides apps from both the grid and Continue row. Open the same menu
to show them again. Newly installed TV apps appear in **All apps**. Use
**Edit favorites** to add one to the Favorites view.

Build the APK with `./gradlew :launcher:assembleDebug`. Use the TV's exact
ADB serial in place of `TV_SERIAL`.

```bash
adb -s TV_SERIAL install -r launcher/build/outputs/apk/debug/launcher-debug.apk
adb -s TV_SERIAL shell am start -n dev.tezvizard.launcher/.MainActivity
```

Use the physical remote to try navigation, open a favorite app, and verify
you can get to Settings and inputs. TezVizard registers as a Home option.
If Android shows a Home app chooser during preview, select the stock Home
until you are ready to switch. First record the Home component reported by Android.

```bash
adb -s TV_SERIAL shell cmd package resolve-activity --brief --user 0 -a android.intent.action.MAIN -c android.intent.category.HOME
```

Take the component from the last line and save it as `STOCK_HOME` for
recovery. On the captured Mi TV 4X it was
`com.google.android.tvlauncher/.MainActivity`. When ready to switch:

```bash
adb -s TV_SERIAL shell cmd package set-home-activity --user 0 dev.tezvizard.launcher/.Home
```

Press Home and verify the selected launcher, inputs, Settings, and Wi-Fi.
The stock launcher and PatchWall stay installed and enabled. This launcher
avoids loads initiated by its own Home screen. App-specific ads and
background activity from other packages are controlled separately by those
apps or the firmware.

To restore stock Home, replace `STOCK_HOME` with the saved component.

```bash
adb -s TV_SERIAL shell cmd package set-home-activity --user 0 STOCK_HOME
```

Check that Home opens the stock launcher. If firmware rejects the switch,
use the TV's Home app selector if available.

On the captured MiTV-AXSO2 build, `set-home-activity` reports success but
Android still resolves Home to Google's priority-2 activity. TezVizard
remains available as an app on that firmware. A further Home trial would
require temporarily disabling Google Home and verifying the physical Home
button, inputs, and Settings with a recovery command ready.
