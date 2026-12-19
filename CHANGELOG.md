# Changelog

All notable changes to this project are documented in this file.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project uses [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.1.0] - 2026-12-20

### Added

- Smaller steps for the hardware volume buttons on phones whose media volume has more levels than the buttons use. The step is 1 level up to the phone's own step.
- Screen on and lock screen: an accessibility service takes the volume buttons. Hold a button to keep moving.
- Screen off while media plays: a silent media session takes the volume buttons.
- The buttons keep their normal job during a call, while a ringtone or an alarm sounds, while an app casts, and in camera apps, clock apps and apps that you choose.
- If the phone refuses a change, the press goes to the phone and Fine Volume waits before it tries again.
- The service runs as a foreground service without a notification, so that the cleaner of OxygenOS does not stop it when you close all apps.
- Check for phones that already have small steps. The app changes nothing on such a phone.
- Setup script that installs the app and applies the adb settings.
- Configuration and state over adb.

[0.1.0]: https://github.com/bisak/fine-volume/releases/tag/v0.1.0
