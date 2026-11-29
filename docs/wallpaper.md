# Phone-to-TV wallpaper

The phone app previews a selected photo and allows replacing or removing
that selection. This is the local preview. The TV download and account
authorization flow are still pending.

Use AndroidX Activity's image-only `PickVisualMedia` contract. A compatible
phone can show backed-up photos when Google Photos is enabled as its
cloud media provider. The same contract can select local images when cloud
media is unavailable. Use the returned content URI and transfer only the
image the user confirms when implementing a local transfer option.

The requested TV-first flow uses Google's Photos Picker API. TezVizard
starts an authorized picking session and shows the picker link as a QR code.
The owner uses their phone to authorize and select. The TV downloads the
selected image and keeps a private local copy for Home, independently of
Xiaomi's wallpaper app. This path requires a configured OAuth client,
and the TV needs network access during selection and download. Replace
starts another picker session, while Remove deletes the local copy.
The Library API is limited to app-created content, so this design uses
explicit selection for each replacement.

- [Android Photo Picker and integration examples](https://developer.android.com/training/data-storage/shared/photo-picker)
- [Google Photos cloud media settings](https://support.google.com/photos/answer/14442861)
- [Google Photos API access changes](https://developers.google.com/photos/support/updates)
- [QR-based Google Photos picking](https://developers.google.com/photos/picker/guides/picking-experience)
