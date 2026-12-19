# clearclock

A clean alarm clock, timer, stopwatch and bedtime schedule for Android. No ads, no account, no internet permission.

<p>
  <img src="docs/screenshots/1-alarm.png" width="200" alt="Alarm list">
  <img src="docs/screenshots/2-ring.png" width="200" alt="Ringing alarm">
  <img src="docs/screenshots/3-timer.png" width="200" alt="Several timers running">
  <img src="docs/screenshots/4-stopwatch.png" width="200" alt="Stopwatch with laps">
</p>

## Features

- **Alarms:** repeat on chosen weekdays, own name, sound, vibration and snooze length per alarm. Alarms survive a restart, and a missed alarm leaves a notification.
- **Timers:** several at once, each with an optional name. Add a minute at any time.
- **Stopwatch:** laps with the fastest and slowest highlighted.
- **Bedtime:** a sleep schedule per night, reminders before bedtime, its own Do Not Disturb mode and a wake-up alarm. In the morning: a sunrise on the screen before the alarm, a one-tap "How do you feel?" with a weekly review, and a sleep cycle calculator.
- **Live notifications:** control running timers and the stopwatch from the lock screen.

The app is available in 16 languages and runs on Android 8.0 (API 26) and later.

## Build

These notes are for the developer. Building or running the code needs written permission, see [License](#license).

You need JDK 17 or later and the Android SDK. Open the project in Android Studio, or run:

```sh
./gradlew assembleDebug        # APK, also copied to apk/clearclock-debug.apk
./gradlew testDebugUnitTest    # unit tests
```

On Windows use `gradlew.bat`. Outside Android Studio, point `ANDROID_HOME` or `sdk.dir` in `local.properties` to your SDK.

`keystore/debug.keystore` is a throwaway key for debug builds only. To sign a release build, create a properties file with `storeFile`, `storePassword`, `keyAlias` and `keyPassword` outside the repository and point `appSigning.keystoreProperties` in `local.properties` to it. `storeFile` is relative to that file. Without the entry, release builds are unsigned.

`bundleRelease` copies the app bundle to `playStore.bundleDir` from `local.properties`, or to `apk/`, as `clearclock-<version>-<code>.aab`.

## Project layout

| Path | Content |
|---|---|
| `app/` | The app: Kotlin, Jetpack Compose, Room, DataStore |
| `app/src/main/java/de/privat/uhr/core/` | Time logic without Android dependencies, covered by unit tests |
| `docs/screenshots/` | The screenshots in this README |

The Kotlin packages keep the original name `de.privat.uhr`. The application ID is `eu.clearclock.app`. Some code comments are in German.

## License

Copyright (c) 2026 Timo Genzen. All rights reserved.

The source code is public so that anyone can read and check it. It is not open source: using, running, building, copying, changing or sharing it needs prior written permission from Timo Genzen. See [LICENSE](LICENSE), requests through the [contact form](https://clearclock.eu/contact.html).

The official app may of course be installed and used. Versions published earlier under the GPL-3.0 stay available under that license.
