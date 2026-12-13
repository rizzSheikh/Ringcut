# RingCut

Cut up to 40 seconds from a song on your phone and use it as your ringtone. Fully offline: no internet permission, accounts, ads or trackers.

## Status

In development.

- Works: all three screens and navigation between them, with sample data.
- Not built yet: preview, cutting, saving. Song loading and waveform exist but are not wired to the editor yet.

## Build and test

```bash
export JAVA_HOME=/snap/android-studio/current/jbr
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew connectedDebugAndroidTest   # needs a device; uninstalls the app afterwards
```
