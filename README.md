# Fine Volume

[![CI](https://github.com/bisak/fine-volume/actions/workflows/ci.yml/badge.svg)](https://github.com/bisak/fine-volume/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/bisak/fine-volume)](https://github.com/bisak/fine-volume/releases/latest)
[![Android 13+](https://img.shields.io/badge/Android-13%2B-3ddc84)](#which-phones-work)
[![License: MIT](https://img.shields.io/github/license/bisak/fine-volume)](LICENSE)

Fine Volume makes the hardware volume buttons of a OnePlus phone move the media volume in smaller steps. It needs no root.

<p>
  <img src="docs/screenshots/main-dark.png" width="240" alt="Main screen in the dark theme: finer volume steps are on, 2 levels for each press">
  <img src="docs/screenshots/main-light.png" width="240" alt="Main screen in the light theme, with the step control and the list of apps to leave alone">
  <img src="docs/screenshots/setup.png" width="240" alt="Setup screen that shows how to turn the service on">
</p>

## Why

OxygenOS stores the media volume in 160 levels, but one press of a volume button moves it by 10 of them. The step is a fixed number in the system code, so no setting changes it. The slider on the screen can reach every level; the buttons cannot.

Fine Volume takes the button presses before the system uses them and moves the volume by a step that you choose. The default is 2 of 160 levels, which gives 80 presses from silent to full instead of 16.

## How it works

Fine Volume reads the buttons in two ways, because Android offers no single way that works with the screen on and off.

- **Screen on, lock screen included.** An accessibility service receives each press of a volume button and stops it there. Fine Volume then sets the new level and shows the phone's own volume panel. If you hold a button, the volume keeps moving until you let go.
- **Screen off, while sound plays.** An accessibility service gets no keys while the screen is off. Fine Volume registers a silent media session that asks the system to send the volume buttons to it. The session exists only while the screen is off and media plays.

OxygenOS blocks the normal way for an app to set the media volume, and Android 17 ignores volume changes from an app that is not on screen. Fine Volume sets the level through the media route instead, and needs two settings from a computer to do that in the background. The setup script applies them.

Fine Volume does no work while idle. It acts only on a press of a volume button or on a system event, such as the screen going off or an app coming to the front. It does not poll and it holds no wake lock.

### Phone cleaners

On OxygenOS, **Close all** in the recent apps screen stops every app that the phone's cleaner does not protect. An accessibility service is not protected, and Android can then wait from 10 seconds to a few minutes before it starts the service again. In that time the buttons use the phone's step.

Fine Volume runs its service as a foreground service, which the cleaner protects. On the OnePlus CPH2645, **Close all** and a swipe of the Fine Volume card both leave the service running, and the next press uses the small step. Fine Volume does not ask for the notification permission, so the foreground service shows no notification. Android can list Fine Volume among the active apps in Quick Settings.

## When Fine Volume leaves the buttons alone

Fine Volume decides at each press. It gives the press to the phone, unchanged, in these cases:

| Case | How Fine Volume sees it |
| --- | --- |
| A phone call rings or is active | The phone's audio mode. A ringing call never reaches Fine Volume: the phone silences the ring first. |
| An internet call, a ringtone or an alarm sounds | A sound of that kind is playing, in any app. |
| A camera or clock app is in front, or an app that you chose | The app whose window came to the front last. |
| An app casts to a TV or a speaker | The media session of that app. This needs notification access, see [Casting](#casting). |
| The phone did not accept the last change | Fine Volume reads the level back after each change. If the level did not move, it passes the press to the phone, so that the press still changes the volume. It then waits 15 seconds, then 1 minute, then 5 minutes before it tries again. |
| Fine Volume has an error or is not running | Android gives the press to the phone. |

Other rules that keep it safe:

- One hold raises the volume by a quarter of the range at most. Release and hold again to go further. A hold can always go down to silent.
- If you press both volume buttons together, nothing changes.
- With the screen off, Fine Volume changes the level only on a press that Android sends to it. It never corrects a level that something else set, such as the buttons of a headset.
- If another app's media session moves ahead while the screen is off, one press can use the phone's step. Fine Volume then moves its session to the front again.
- Play, pause and skip commands go to the player, not to the silent media session. This is tested with Android's own media commands on an emulator. It is not tested yet with a Bluetooth headset or a car.
- After Android restarts the service, Fine Volume asks Android which app was opened last, so the list of apps to leave alone works from the first press.

## Which phones work

A phone works when its media volume has more levels than the buttons use. Fine Volume checks this itself. On a phone where each press already moves one level, it shows a message and changes nothing.

| Device | System | Result |
| --- | --- | --- |
| OnePlus CPH2645 | OxygenOS 17 (Android 17) | Works with the phone speaker, screen on and off, and after **Close all**. Not tested yet: Bluetooth, a real phone call, casting. |

The app needs Android 13 or later.

To see the range of your phone, run this command. Then press a volume button once and run it again.

```bash
adb shell cmd media_session volume --stream 3 --get
```

If your phone is not in the table, please send a [device report](https://github.com/bisak/fine-volume/issues/new?template=device_report.yml).

## Set up

1. On the phone, turn on **USB debugging** in Developer options. Connect the phone to a computer that has [adb](https://developer.android.com/tools/adb).
2. Download `fine-volume-<version>.apk` and `setup.sh` from the [latest release](https://github.com/bisak/fine-volume/releases/latest) into one folder.
3. In that folder, run:

   ```bash
   sh setup.sh fine-volume-*.apk
   ```

The script needs a shell, so on Windows use Git Bash or WSL. If you build the app yourself (see [Build](#build)), the script is `scripts/setup.sh`.

The script installs the app and then changes these things on the phone:

| Change | Why |
| --- | --- |
| Grants `WRITE_SECURE_SETTINGS` | So that the app can turn its own accessibility service on with one tap. |
| Allows `CONTROL_AUDIO_PARTIAL` and `CONTROL_AUDIO` | So that Android 17 accepts volume changes while the app is not on screen. |
| Allows `RUN_ANY_IN_BACKGROUND`, adds the battery exemption, and sets `AUTO_REVOKE_PERMISSIONS_IF_UNUSED` to ignore | So that the phone does not stop the app or take its permissions away. |
| Allows `GET_USAGE_STATS` (usage access) | So that the app knows which app is in front right after Android restarts the service. It reads the last opened app once at each start, and nothing else. |
| Adds the Fine Volume service to the enabled accessibility services | So that the app receives the volume buttons. Other services stay enabled. |

Android starts an enabled accessibility service again by itself. On the OnePlus this was seen after a restart of the phone, after each update of the app, and after the app's process was stopped. The restart takes about 1 second after one stop, and longer when the app is stopped again and again.

Without a computer you can turn the service on in the phone's accessibility settings. The buttons then work with the screen on. The screen-off part needs the two `CONTROL_AUDIO` settings.

### Casting

While an app casts, the volume buttons must change the volume on the TV or speaker. Android shows the media sessions of other apps only to an app with notification access. Without that access Fine Volume cannot see a cast, and the buttons change the phone's media volume instead.

```bash
scripts/setup.sh --cast
```

Fine Volume reads no notifications. Its notification service disconnects as soon as Android connects it. The access is used for one question at each press: does the app that plays now play on another device?

## Use

- **Finer volume steps** turns the app on and off.
- **Levels for each press** sets the step, from 1 level up to the phone's own step.
- **Also when the screen is off** turns the screen-off part on and off.
- **Leave camera and clock apps alone** and **Other apps to leave alone** list the apps in which the buttons keep their normal job.

The screen of the app closes when you leave it. The service keeps running.

### Configure with adb

Send only the options that you want to change. The answer shows the current state. In the answer, `service=true` means that the accessibility service runs, and `protected=true` means that it runs as a foreground service.

```bash
adb shell am broadcast -n io.github.bisak.finevolume/.ConfigReceiver --ei step 2
```

| Option | Meaning |
| --- | --- |
| `--ez enabled` | App on or off |
| `--ei step` | Levels for each press |
| `--ez screen_off` | Screen-off part on or off |
| `--ez skip_defaults` | Leave camera and clock apps alone |
| `--es skipped` | Other apps to leave alone, as package names with commas between them |

### See what it does

Fine Volume can write each decision to the phone's log. The setting lasts until the phone restarts.

```bash
adb shell setprop log.tag.FineVolume DEBUG
```

```bash
adb logcat -s FineVolume
```

## Remove

To take back one permission, set it to its default. For example usage access:

```bash
adb shell appops set io.github.bisak.finevolume GET_USAGE_STATS default
```

To remove everything, uninstall the app. Android then drops its permissions, its accessibility service and its battery exemption.

```bash
adb uninstall io.github.bisak.finevolume
```

## Permissions

| Permission | Use |
| --- | --- |
| Accessibility service | Android sends every hardware key press to such a service. Fine Volume looks at the two volume buttons only and returns every other key at once. It also sees which app comes to the front. It cannot read the content of the screen, and it stores nothing. |
| `MODIFY_AUDIO_SETTINGS` | To set the media volume. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | To run the service as a foreground service, see [Phone cleaners](#phone-cleaners). |
| `WRITE_SECURE_SETTINGS` | To turn its own accessibility service on from the app. Granted over adb. |
| `PACKAGE_USAGE_STATS` | To read which app was opened last, once at each start of the service. Allowed over adb. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | To ask for the battery exemption on a phone that was set up without a computer. |
| Notification access | Optional, for [Casting](#casting). Fine Volume reads no notifications. |

Fine Volume does not have the internet permission. It sends nothing and it has no analytics.

## Troubleshooting

- **The script stops at the first `adb` command.** Check that `adb devices` lists the phone as `device`. Accept the USB debugging prompt on the phone.
- **`pm grant` or `appops` fails with a security error on a OnePlus, Oppo or realme phone.** In Developer options, turn on **Disable permission monitoring**, then run the script again.
- **The phone does not let you turn the service on by hand ("Restricted setting").** Open the app's page in the phone's settings, tap the menu at the top right, and choose **Allow restricted settings**. The setup script does not need this.
- **The buttons use the big step with the screen on.** Open Fine Volume. If it shows **Turn on**, the service is off: tap it. In an app that is on the list of apps to leave alone, the buttons keep the phone's step.
- **The buttons use the big step with the screen off.** This needs the two `CONTROL_AUDIO` settings from the setup script, and media that plays.
- **The small step stops after you close all apps.** Run the state command from [Configure with adb](#configure-with-adb). If it shows `protected=false`, the phone refused the foreground service. Please open a bug report with the log.

## Limits

- The first press after the screen goes off can still move 10 levels. Fine Volume takes the buttons a moment after the screen is off.
- With the screen off, the small step applies only while media plays, and for 5 seconds after it stops.
- Between a restart of the phone and the first unlock, the buttons use the phone's step.
- Shortcuts that use a volume button together with the power button (a screenshot, the power menu) also reach Fine Volume, because Android does not show the power button to an app. Android looks for the shortcut before Fine Volume gets the press, so the shortcut itself should still work; this is not confirmed. Fine Volume cannot hold back its own volume change, so the volume moves while the buttons are held. Fine Volume puts it back when the power menu opens, or, after volume down, when a new picture is saved within 3 seconds. It raises the volume this way by one step of the phone at most, because a picture from another app, or a screenshot by gesture, gives the same signal. The power menu case is tested on an emulator. The screenshot case is tested only with a picture added to the gallery. Neither is tested on OxygenOS with the real buttons, and the volume panel can be visible in such a screenshot.
- Fine Volume changes the media volume only. Ring, alarm and call volume keep the phone's steps.
- An app that uses the volume buttons itself, such as an e-book reader or a game, must be on the list of apps to leave alone.
- If the stream is muted and you press volume up, the level starts from the small step, not from the level before the mute.
- If you force-stop the app, Android turns the accessibility service off. Open Fine Volume and tap **Turn on**.
- The protection from phone cleaners is tested on one phone. A cleaner that also stops foreground services stops Fine Volume too. The buttons then use the phone's step until Android starts the service again.

## Build

You need JDK 17 or later and the Android SDK.

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The debug app is written to `app/build/outputs/apk/debug/`.

## Test

The rules that decide a press are plain Java in `Rules.java` and have unit tests. The rest is tested on an emulator with real key events, because `adb shell input keyevent` does not pass through an accessibility service.

```bash
ANDROID_SERIAL=emulator-5554 scripts/test/suite.sh
```

The suite installs the app with the setup script, creates a virtual keyboard on the emulator, and checks taps, holds, both buttons together, calls, alarms, the skip list, the screen-off part, a refused change, casting, a restart of the service, the power menu and a screenshot. Run it on an emulator only: it changes system settings. The `tone` module is its helper: it plays a quiet tone as a media app, an alarm, a call or a cast. The phone does not need it.

## License

[MIT](LICENSE)
