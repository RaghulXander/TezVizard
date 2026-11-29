# Publish preview APKs

The [release workflow](../.github/workflows/release.yml) builds both release
APKs from a version tag, signs them, checks the signatures, and attaches
SHA-256 checksums to a draft GitHub prerelease. Review the draft before
publishing it.

## Configure signing once

Create a dedicated Android release keystore and keep an offline backup.
Use the same key for later previews so Android can install them as updates.
Add these repository secrets in GitHub Actions settings:

| Secret | Value |
| --- | --- |
| `ANDROID_RELEASE_KEYSTORE_BASE64` | Base64-encoded keystore file |
| `ANDROID_RELEASE_STORE_PASSWORD` | Keystore password |
| `ANDROID_RELEASE_KEY_ALIAS` | Signing key alias |
| `ANDROID_RELEASE_KEY_PASSWORD` | Signing key password |

Local debug builds use a different certificate. Android may require
removing a debug build before installing the signed preview, which clears
that app's local preferences. Restore stock Home first if the debug launcher
is the default.

## Publish a tag

Update `versionName` and increase `versionCode` in both Android application
modules for later releases. Push the reviewed source and a version tag such
as `v0.1.0`. After the workflow succeeds, open the draft in Releases, review
the notes, and publish it. The public assets are `tezvizard-launcher.apk`,
`tezvizard-remote.apk`, and `SHA256SUMS.txt`.

[Android app signing](https://developer.android.com/studio/publish/app-signing)
