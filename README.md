# RingCut

Cut up to 40 seconds from a song on your phone and use it as your ringtone. Fully offline: no internet permission, accounts, ads or trackers.

## Status

In development.

- Works: pick a song, trim with waveform and preview, save to Ringtones/, set as ringtone.
- Not built yet: end-to-end release check.

## Build and test

```bash
export JAVA_HOME=/snap/android-studio/current/jbr
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew connectedDebugAndroidTest   # needs a device; uninstalls the app afterwards
```
