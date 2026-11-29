# Contribute to TezVizard

Bug reports, accessibility improvements, translations, and device profiles
are welcome. Open an issue before proposing a change that affects default
Home, device permissions, or package state across models.

## Add a TV model

1. On a TV you own or have permission to test, capture a baseline with
   `./scripts/backup.sh TV_SERIAL --device-id brand-model`.
2. Add `profiles/brand-model/profile.json` using the
   [profile schema](profiles/schema.json). Start with an empty package
   array and document the model, build, and evidence in a short README.
3. Record each observed package ID once. Explain its role, expected impact,
   and confidence on that exact build. Validate any proposed package change
   and its restore action before marking the entry safe.
4. Report Home, D-pad, keyboard, HDMI/tuner, Wi-Fi, and audio/ARC results
   where applicable. Include what you tested and what you could not verify.

Captures stay local by default. In a public issue, share only the needed
build and package evidence. Remove personal names, account data, app
history, device serials, and network addresses from attachments.

## Verify your change

Use Python 3.9 or newer. Install `jsonschema` in a local virtual environment
to validate every profile in the test suite.

```bash
python3 -m unittest discover -s tests
node --test wallpaper-service/server.test.mjs
./gradlew :launcher:assembleDebug :remote:assembleDebug
```

Android builds use JDK 17 and SDK Platform 35. Test TV UI changes with a
D-pad and keep a path back to the original Home. Link upstream projects for
reference and include license notices for any redistributed code or assets.
