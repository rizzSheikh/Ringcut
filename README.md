# RingCut

Cut 1 to 40 seconds from a song on your phone and use it as your ringtone. Fully offline: no internet permission, accounts, ads or trackers. The original song is only ever read.

**[Watch the demo video](docs/demo.mp4)** (48 s, no sound)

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
./gradlew assembleRelease             # unsigned; test it on a device after changing dependencies
```
