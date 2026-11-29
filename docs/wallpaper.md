# Google Photos wallpaper

Choose **Wallpaper** in TezVizard Home and enter the HTTPS address of a
[configured wallpaper service](../wallpaper-service/README.md). Select
**Choose from Google Photos**, then scan the QR code on your phone. Your
phone authorizes the session and picks one photo. The TV downloads the
photo from the service and stores it as its Home background.

TezVizard keeps one wallpaper on the TV. Selecting another photo replaces
it. **Remove wallpaper** deletes the saved copy. The wallpaper stays
visible offline, independently of Xiaomi's wallpaper app. The phone app
also has a separate local photo preview.

Google's limited-input TV authorization flow does not allow the Photos
Picker scope. This implementation uses web authorization on the phone,
followed by a Picker session. You choose which photo to share each time.
[Google TV OAuth scopes](https://developers.google.com/identity/protocols/oauth2/limited-input-device#allowedscopes) ·
[Photos Picker for TVs](https://developers.google.com/photos/picker/guides/picking-experience)

The service and Android client are in this repo. Live Google account and
TV verification still require a deployed OAuth configuration.
