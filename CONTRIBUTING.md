# Contributing

Bug reports, device reports and pull requests are welcome.

## Report a phone

The most useful contribution is a report of how Fine Volume behaves on your phone. Use the [device report](https://github.com/bisak/fine-volume/issues/new?template=device_report.yml) form.

## Build and test

You need JDK 17 or later and the Android SDK. Android Studio can open the project directly.

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

This is the same command that CI runs. Lint warnings and compiler warnings fail the build.

To install a build on a connected phone and set it up:

```bash
scripts/setup.sh app/build/outputs/apk/debug/app-debug.apk
```

The behaviour tests run on an emulator, never on a phone that you use: the suite changes system settings.

```bash
ANDROID_SERIAL=emulator-5554 scripts/test/suite.sh
```

## Code layout

The app is plain Java with no dependencies. All code is in `app/src/main/java/io/github/bisak/finevolume/`.

| File | Job |
| --- | --- |
| `Rules.java` | Every decision about a press: the target level, the hold limit, when to leave the buttons alone. No Android code. |
| `KeyService.java` | The accessibility service. Takes the volume buttons while the screen is on. |
| `SleepKeys.java` | The silent media session. Takes the volume buttons while the screen is off and media plays. |
| `Stepper.java` | Sets a level, reads it back, and pauses when the phone refuses. |
| `Volume.java` | The only code that reads and writes the media volume. |
| `Shield.java` | Runs the service as a foreground service, so that phone cleaners leave it alone. |
| `Front.java` | Which app was opened last, for the first press after a restart of the service. |
| `Skips.java` | The apps in which the buttons keep their normal job. |
| `Sessions.java`, `SessionAccess.java` | Sees a cast, when the user gave notification access. |
| `ConfigReceiver.java` | Configuration and state over adb. |
| `MainActivity.java` | The screen. |
| `Prefs.java` | Stored options. |

The `tone` module is a helper for the test suite. It is not part of the app.

## Rules for changes

- Fine Volume must fail open. If anything is wrong or unknown, the press goes to the phone unchanged. A press must never be lost and the volume must never jump up.
- A decision about a press goes in `Rules.java` with a unit test in `app/src/test`.
- No work while idle: no polling and no wake locks. The service acts on a key press or a system event only, and a timer may run only as a result of one.
- Do not add dependencies or the internet permission.
- A change to how keys are taken needs a run of the emulator suite and a test on a real phone with the real buttons. `adb shell input keyevent` does not pass through an accessibility service.

## Releases

Releases are signed on the maintainer's computer. The signing key is not in the repository and not in CI.

```bash
FINE_VOLUME_SIGNING=/path/to/signing.properties scripts/release.sh
```

`signing.properties` has the keys `storeFile`, `storePassword`, `keyAlias` and `keyPassword`.
