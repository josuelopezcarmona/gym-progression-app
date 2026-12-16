# Gym Progression Recorder

An Android app to record lifts and body measurements and see your progress over time.

## Status

Milestone 1: app skeleton. Bottom navigation (Home, Log, Progress, Body), a Settings screen with a kg/lb toggle, and a CI build. The other screens are placeholders.

## Tech

Kotlin, Jetpack Compose with Material 3, Navigation Compose, and DataStore for settings. Min Android 8.0 (API 26).

## Build

Open the folder in Android Studio, or run:

```
./gradlew assembleDebug        # builds app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # runs unit tests
```

Every pull request is built by GitHub Actions, and the debug APK is attached to the run as a downloadable artifact.

## Credits

The exercise catalog in `app/src/main/assets/exercise_catalog.json` comes from [Free Exercise DB](https://github.com/yuhonas/free-exercise-db), released into the public domain.
