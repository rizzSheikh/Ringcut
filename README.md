# RingCut

Cut up to 40 seconds from a song on your phone and use it as your ringtone. Fully offline: no internet permission, accounts, ads or trackers.

## Status

In development.

- Works: home screen with the file picker (picking does not open the editor yet); editor and result screens with sample data.
- Not built yet: navigation between screens, audio loading, cutting, saving.

## Build and test

```bash
export JAVA_HOME=/snap/android-studio/current/jbr
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew connectedDebugAndroidTest   # needs a device; uninstalls the app afterwards
```
