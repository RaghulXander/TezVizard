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

Good next contributions include favorite reordering, a non-destructive
launcher timing test, and TV input shortcuts verified on each build.
