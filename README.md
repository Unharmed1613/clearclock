# clearclock

A clean alarm clock, timer and stopwatch for Android. No ads, no account, no internet permission.

<p>
  <img src="branding/out/screenshots/en-US/1-alarm.png" width="200" alt="Alarm list">
  <img src="branding/out/screenshots/en-US/2-ring.png" width="200" alt="Ringing alarm">
  <img src="branding/out/screenshots/en-US/3-timer.png" width="200" alt="Several timers running">
  <img src="branding/out/screenshots/en-US/4-stopwatch.png" width="200" alt="Stopwatch with laps">
</p>

## Features

- **Alarms:** repeat on chosen weekdays, own name, sound, vibration and snooze length per alarm. Alarms survive a restart, and a missed alarm leaves a notification.
- **Timers:** several at once, each with an optional name. Add a minute at any time.
- **Stopwatch:** laps with the fastest and slowest highlighted.
- **Live notifications:** control running timers and the stopwatch from the lock screen.

The app is available in English and German and runs on Android 8.0 (API 26) and later.

## Build

You need JDK 17 or later and the Android SDK. Open the project in Android Studio, or run:

```sh
./gradlew assembleDebug        # APK, also copied to apk/clearclock-debug.apk
./gradlew testDebugUnitTest    # unit tests
```

On Windows use `gradlew.bat`. Outside Android Studio, point `ANDROID_HOME` or `sdk.dir` in `local.properties` to your SDK.

`keystore/debug.keystore` is a throwaway key for debug builds only. To sign a release build, create `keystore/app-signing.properties` with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`. `storeFile` is relative to the project root. Without the file, `assembleRelease` produces an unsigned APK.

## Project layout

| Path | Content |
|---|---|
| `app/` | The app: Kotlin, Jetpack Compose, Room, DataStore |
| `app/src/main/java/de/privat/uhr/core/` | Time logic without Android dependencies, covered by unit tests |
| `branding/` | Icon, screenshots and the scripts that render them |
| `store-listing/` | Google Play texts |
| `privacy/` | Privacy policy |

The Kotlin packages keep the original name `de.privat.uhr`. The application ID is `eu.clearclock.app`. Some code comments are in German.

## License

clearclock is licensed under the [GNU General Public License v3.0](LICENSE).

The font Inter (`branding/source/Inter.ttf`) is licensed under the [SIL Open Font License 1.1](branding/source/Inter-LICENSE.txt). It is used for the store graphics only and is not part of the app.
