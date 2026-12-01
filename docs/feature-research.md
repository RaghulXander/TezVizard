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

CleanMyTV offers several TV focus styles and reads Continue titles from
Android's Watch Next feed. TezVizard uses the same OS feed as a source
and groups titles by app, with a fallback to opening the app if a title
link fails. Both approaches depend on the publisher sharing entries.
[CleanMyTV documentation and releases](https://github.com/wingedpanther/cleanmytv/releases) ·
[Watch Next API](https://developer.android.com/reference/android/media/tv/TvContract.WatchNextPrograms)

The TV layout follows Android's guidance for viewing at a distance:
readable labels, an overscan margin, visible D-pad focus, and a bounded
number of columns. Barlow identifies the brand while app labels respect
the user's font selection. The phone layout uses the same visual cues
with a compact dial, larger labels, and brief press feedback. The design
references informed spacing, contrast, and feedback without adding assets
or dependencies.
[Android TV adaptive design](https://developer.android.com/develop/adaptive-apps/guides/tv/build-adaptive-apps-for-tv) ·
[UI UX Pro Max](https://github.com/nextlevelbuilder/ui-ux-pro-max-skill) ·
[Taste Skill](https://github.com/Leonxlnx/taste-skill)

### Release verification

Run the same scenarios on the 2 GB Android 9 Mi TV, a modern Google TV,
and an Android phone. Test TV readability from the couch on a 43-inch
or larger display. Include 1080p and 4K output, both themes, physical
D-pad navigation, warm Home return, and narrow and landscape phone layouts.

- Use an installed release-mode build and run repeated cold and warm
  launches on each TV. Track first draw and the launcher-ready marker
  separately. TezVizard reports fully drawn once app discovery completes.
- Start a streaming app from All apps, return to Home, then time both
  Continue entry and title launch. Record whether the title opened
  directly, fell back to the app, or was missing from Watch Next.
- Compare launcher PSS and system available RAM at the same idle point
  with low-memory mode off and on. Test with the same apps, wallpaper,
  and Continue history. A single free-RAM reading can fluctuate as Android
  reclaims cached processes.

[Android startup measurement](https://developer.android.com/topic/performance/issues/launch-time) ·
[Android TV memory guidance](https://developer.android.com/training/tv/playback/memory) ·
[Android 14 background process limits](https://developer.android.com/about/versions/14/behavior-changes-all#killbackgroundprocesses)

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
