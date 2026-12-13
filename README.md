# RingCut

Cut 1 to 40 seconds from a song on your phone and use it as your ringtone. Fully offline: no internet permission, accounts, ads or trackers. The original song is only ever read.

## Download

**[RingCut 1.0.0 (APK)](https://github.com/rizzSheikh/Ringcut/releases/download/v1.0.0/RingCut-1.0.0.apk)**

Android 7.0 or newer. Open the file on your phone and allow installs from that source when asked.

## Screens

| Pick a song | Trim and play | Save with progress |
|:---:|:---:|:---:|
| <img src="docs/media/pick.gif" width="200" alt="Home screen, system file picker, then the song loading"> | <img src="docs/media/trim.gif" width="200" alt="Dragging the waveform handles, fine steps and playing the selection"> | <img src="docs/media/save.gif" width="200" alt="Progress bar while saving, then the Ringtone saved screen"> |

## What it does

- Pick a song with the system file picker.
- Trim it on a waveform, with handles or 0.1 s steps, and hear the selection.
- Save it to `Ringtones/` as M4A, or also set it as the phone ringtone.
- See the save's progress in a notification, then tap it to open the app.
- Trim from a home-screen widget, or long-press the app icon and choose "Trim music": both open a pop-up over the home screen.

Permissions: "Modify system settings" (only to set the ringtone), notifications on Android 13 and newer (optional) and, on Android 9 and older, storage (to save).

## Not checked yet

- Android 7–9 (the older save path).
- TalkBack on the trim handles, a real incoming call, dual-SIM phones.

## Build and test

```bash
export JAVA_HOME=/snap/android-studio/current/jbr
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew connectedDebugAndroidTest   # needs a device; changes the ringtone briefly, then restores it
./gradlew assembleRelease             # signed if keystore.properties exists; test it on a device after changing dependencies
```
