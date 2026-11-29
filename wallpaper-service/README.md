# TezVizard wallpaper service

A self-hosted Node.js 22+ service for selecting a Google Photos wallpaper
on a phone and delivering it to TezVizard Home. The phone handles browser
authorization and selection. The TV retrieves the photo over HTTPS and
keeps a private local copy.

## Configure Google

1. In a Google Cloud project you control, enable the **Google Photos Picker API**.
2. Configure the OAuth consent screen and add the accounts you plan to use
   as test users while the app is in testing.
3. Create a **Web application** OAuth client. Register the exact redirect
   URI `https://photos.example.com/oauth/callback`, using your public service
   hostname. Check Google's publishing and verification requirements before
   opening the service to other users.

[Google Photos Picker setup](https://developers.google.com/photos/picker/guides/get-started-picker) ·
[Google OAuth for web server applications](https://developers.google.com/identity/protocols/oauth2/web-server)

## Run the service

Set the following environment variables in your process manager or hosting
service. Keep the client secret on the service host.

| Variable | Value |
| --- | --- |
| `TEZVIZARD_PHOTOS_ORIGIN` | Public HTTPS origin, for example `https://photos.example.com` |
| `GOOGLE_PHOTOS_CLIENT_ID` | Web OAuth client ID |
| `GOOGLE_PHOTOS_CLIENT_SECRET` | Web OAuth client secret |
| `PORT` | Optional private listener port, defaults to `8787` |
| `HOST` | Optional bind address, defaults to `127.0.0.1` |

Run `npm --prefix wallpaper-service start` from the repository root.
Put it behind an HTTPS reverse proxy with a certificate trusted by both
the TV and phone. Route the origin root to the service. Use a single
service instance because selection sessions are kept in memory. For
shared hosting, rate-limit session creation and keep OAuth callback query
strings and Authorization headers out of access logs.

On TezVizard Home, choose **Wallpaper** and enter the HTTPS origin. Select
**Choose from Google Photos**, scan the QR code with your phone, approve
access, and choose one still photo. Once the TV confirms the save, return
to Home. Repeat to replace the image, or choose **Remove wallpaper**.

The service requests only the Photos Picker scope. It holds a short-lived
access token and one bounded image in memory per selection, then releases
them when the TV finishes, cancels, or the session expires. The APK has no
Google credentials. The stored TV wallpaper works offline.

## Local verification

```bash
node --test wallpaper-service/server.test.mjs
```

The local tests use a fake Google provider. Live verification needs the
configured account, HTTPS hostname, and a TV running the updated APK.
