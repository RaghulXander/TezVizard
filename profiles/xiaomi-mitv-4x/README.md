# Xiaomi Mi TV 4X 50-inch 4K

The 29 November 2026 capture reported model `MiTV-AXSO2`, product
`dangalUHD`, Android 9, and build
`Xiaomi/dangalUHD/dangalUHD:9/PI/6432:user/release-keys`.
All profile entries appear in both the APK path inventory and the user 0
package list. The review covers 39 of 122 packages.

The Xiaomi references describe different models and builds. They helped
identify likely telemetry, content, and recommendation packages. Xiaomi
analytics was the first candidate for a one-package trial. MiTVStat shares
Android's system UID on this build and was tested separately.
The profile protects the stock launchers, PatchWall, and core services.
A package earns the `safe` rating after its impact is checked on this build.

## First telemetry trial

On 29 November 2026, Xiaomi TV Analytics was disabled for user 0 and
the owner confirmed the TV still worked after the requested smoke check.
Available RAM moved from 555 MiB to 558 MiB immediately after the change.
Longer-term performance and telemetry effects are unverified.
Recovery files are in the local capture `20261129T064312Z-roqx0nem`.

## MiTVStat trial

On 29 November 2026, MiTVStat was disabled for user 0 in a separate batch.
ADB confirmed the expected disabled-package list. Available RAM moved from
404 MiB to 401 MiB immediately after the change. The TV smoke check is
pending. Recovery files are in the local capture `20261129T064451Z-cl9tqpk7`.

## Optional apps trial

On 29 November 2026, Google Play Music, Google Play Movies, Google Play
Games, and Analiti were disabled for user 0 with the owner's approval.
ADB confirmed all four state changes. Recovery files are in local capture
`20261129T065530Z-hch22dsr`. The owner confirmed the TV worked after
the requested smoke check.

## Home screen baseline

On 29 November 2026, Android resolved HOME to
`com.google.android.tvlauncher/.MainActivity`. One ADB sample measured
about 95 MiB PSS for that launcher and 23 MiB PSS for PatchWall
(`com.mitv.tvhome.atv`). These are point-in-time memory measurements.
Preview download volume has yet to be measured.

If this build exposes the controls, turn off video and audio previews and
hide unused channels in **Settings → Device Preferences → Home screen**.
Google documents that sponsored suggestions can still appear in stock Home.
[Android TV Home screen settings](https://support.google.com/androidtv/answer/6121336)

- [Android TV Makeover MiTV-AXSO0 profile](https://github.com/kulwantnagi/android-tv-makeover/blob/main/profiles/xiaomi-mitv-axso0.txt)
- [Claude-TV Mi TV 4A profile](https://github.com/vishalsingh2972/Claude-TV/blob/main/examples/xiaomi-mi-tv-4a/debloat.txt)
- [Claude-TV MiTV-AXSO0 profile](https://github.com/vishalsingh2972/Claude-TV/blob/main/examples/xiaomi-mitv-axso0/debloat.txt)

## PatchWall trial

On 29 November 2026, PatchWall was disabled for user 0 at the owner's
request. Google Android TV Home resolved as the default before and after
the change. ADB could no longer resolve PatchWall's activity. The owner
confirmed the Mi button does nothing and shows no error. PatchWall and
Hotstar rows and top banners were still visible in Google Home.
Recovery files are in local
capture `20261129T071157Z-_7xmlxih`.
