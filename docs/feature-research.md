# Feature research

| Reference | Ideas relevant to TezVizard |
| --- | --- |
| [CleanMyTV](https://github.com/wingedpanther/cleanmytv) | Device discovery, recovery records, a launcher APK on Releases, and optional animation settings. |
| [CleanYourTV](https://github.com/Gathin23/cleanyourtv) | Firmware-specific device review, a favorites dock, and documented launcher handover. |
| [tvOS Launcher](https://github.com/techgenius1/tvOS-Launcher) | App organization, a recents switcher, and targeted process controls. |
| [Tellyscope](https://github.com/man15h/tellyscope) | Phone-first setup and showing each proposed package change before applying it. |

TezVizard adds local app visibility controls and repeatable RAM snapshots.
Android reclaims cached processes when it needs RAM. Clearing all cached
apps can increase relaunch costs, and small before/after memory differences
can be normal. Compare the same TV in the same foreground app and idle
conditions, using available RAM and swap as context. [Android process lifecycle](https://developer.android.com/guide/components/activities/process-lifecycle)

## Product direction

Lightweight app grids already exist, and TV launchers such as Accueil and
LtvLauncher offer their own organization and personalization. TezVizard's
focus is the combination of an ad-free TV home and a paired phone remote.
Keep the normal flow simple on a 2 GB TV, offer controls for optional
artwork, and give users a clear way back to stock Home.
[Accueil](https://github.com/sway-agency/tv) ·
[LtvLauncher](https://github.com/leanbitlab-org/LtvLauncher)

1. Improve setup recovery. Explain Android's Home choice, reconnect a
   previously paired remote, and show where the user can fix a failed
   connection. Verify these flows by firmware.
2. Measure Home behavior on the Mi TV 4X. Record cold launch to usable
   navigation, warm Home return, and idle RAM with optional artwork off
   and on under repeatable conditions.
3. Make device reports actionable. Ask contributors for model, firmware,
   APK version, and reproduction steps through GitHub Issues. Keep personal
   and network details out of reports.

Use GitHub's per-APK download counts for the preview and Play Console
acquisitions if the app ships on Google Play. GitHub counts downloads,
including repeats. No in-app tracking is required for these metrics.
[GitHub release assets](https://docs.github.com/en/rest/releases/assets) ·
[Play Console statistics](https://support.google.com/googleplay/android-developer/answer/139628)
