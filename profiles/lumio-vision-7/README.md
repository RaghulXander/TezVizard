# Lumio Vision 7

Community starter profile. Lumio lists Google TV on Android 14 for its
current Vision lineup. Record the actual version, screen size, model year,
and fingerprint from your unit. [Lumio TV FAQ](https://lumio.co.in/faq)

```bash
./scripts/backup.sh "$TV_SERIAL" --device-id lumio-vision-7
adb -s "$TV_SERIAL" shell cmd package query-activities --brief --user 0 -a android.intent.action.MAIN -c android.intent.category.HOME
```

One community-tested 55-inch Vision 7 reported device `khardi`, product
`KTC_LUMIO_4K_EU_23GV1`, and build ID `UKRA.251202.032`. That build ID
helps identify the sample. A TezVizard profile review still needs the
full `ro.build.fingerprint`, package inventory, and hardware checks.

That report identifies `com.realtek.tv` as the tuner app and
`com.google.android.apps.tv.launcherx` as stock Home. It also reports
that setup can reclaim Home when the stock launcher is disabled, and
that setup is involved in Wi-Fi or casting on some configurations.
Keep those packages enabled during the TezVizard preview. Check HDMI,
tuner, Wi-Fi, casting, voice search, and the TL;DR remote shortcut when
reviewing Home behavior. [CleanYourTV Vision 7 report](https://github.com/Gathin23/cleanyourtv/blob/main/examples/lumio-vision-7/debloat.txt)

See the [device contribution guide](../../CONTRIBUTING.md).
