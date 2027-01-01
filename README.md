# SNAP! — A little camera, a lot of memories

SNAP! is a small native Android app with a pastel clay look. It turns your phone into a tiny instant camera: take a picture, watch it print onto a paper photo, and pin it on a memory wall. When you like your wall, save it as a picture and share it with your friends.

It is written in Kotlin with the Android framework only. There is no WebView, no AndroidX, and no Gradle. The whole app is drawn on one custom `Canvas` view.

## Features

- Live front camera preview inside a draggable clay camera, with a shutter button.
- Photos print out as paper prints with clay magnets. You can drag them, tap to select, double-tap to rotate, and tap the × to delete one.
- Clear the whole wall, with a confirm dialog.
- Little sounds for shutter, paper, clicks and saves. You can mute them.
- Save the wall as `my-little-memories.png` to `Pictures/SNAP` in your gallery.
- After saving, a "Saved!" card shows a preview of the picture. You can share it to WhatsApp, Instagram, Facebook, X or Reddit (when installed), or open the full Android share list.
- No internet permission. The app sends no data anywhere.

## Screenshots

![Welcome screen](screenshots/01-welcome.jpg) ![Live camera](screenshots/02-camera.jpg) ![Photo wall](screenshots/03-wall.jpg) ![Saved card](screenshots/04-saved.jpg)

## Requirements

- Windows with Git Bash (the build script is a bash script).
- Android SDK with build-tools 36.0.0 and platform android-37.0.
- Android Studio JBR (Java 25) and the Kotlin compiler 2.4.0 from Android Studio's Kotlin plugin.
- Python 3 (used to add `classes.dex` to the APK).

The paths to these tools are set at the top of `build-apk.sh`. Change them to match your machine, or set the `ANDROID_SDK`, `JAVA_HOME` and `KOTLIN_LIB` environment variables.

## Build

```bash
export SNAP_KEYSTORE_PASS='choose-a-password'
bash build-apk.sh
```

The script compiles resources, Kotlin and Java code, builds the dex, aligns and signs the APK, and writes `SNAP.apk` in this folder.

- On the first run, the script creates `keystore/snap.keystore` with your password. Keep this file safe and back it up. You need it to sign future updates.
- `keystore/` is listed in `.gitignore`. Never commit the keystore or the password.
- The script needs `aapt2`, `d8`, `zipalign` and `apksigner` from the Android SDK build-tools.

## Install

1. Copy `SNAP.apk` to your phone.
2. Open it on the phone, and allow "install unknown apps" if Android asks.
3. Open SNAP!, tap "LET'S START", and allow camera access.

The app needs Android 8.0 (API 26) or newer.

## Project layout

```
app/src/main/
  AndroidManifest.xml          app manifest, camera permission, share provider
  assets/fonts/                Fraunces and Nunito variable fonts
  res/                         icon, theme and sound files
  java/com/snap/memories/
    MainActivity.kt            window, camera permission, lifecycle
    SnapView.kt                app state, touch handling, save and share logic
    SnapDraw.kt                welcome screen, wall UI, dialogs and toast
    SnapWallDraw.kt            stage, camera, paper, photos and flash drawing
    SnapShareDraw.kt           "Saved!" preview card and app buttons
    Draw.kt                    colors, fonts, icons and drawing helpers
    ShareProvider.kt           read-only provider for sharing the saved picture
    CameraController.kt        Camera2 preview and frame capture
    SoundManager.kt            sound playback
    Models.kt, WallLayout.kt   data types and wall placement math
build-apk.sh                   manual build and sign script
```

## Privacy

SNAP! works fully offline. It has no internet permission and does not collect or send any data. Pictures stay on your phone. When you share a picture, it goes only to the app you pick in the share screen.
