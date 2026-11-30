# Ashutool

**Root toolkit for custom ROMs.** CPU, memory, battery, charging, thermal, app control, app lock, hide, network,
games, calls and more, in one app with a glass look.

Made by **Ashutosh Nishad** - Telegram [@ashutosh_07x](https://t.me/ashutosh_07x)

Free and open source, GNU GPL v3.0 or later. See [LICENSE](LICENSE) and [NOTICE](NOTICE).

## What it does
- **Monitor:** live CPU, memory, battery, thermal and network numbers, history graphs, app heat.
- **Control:** CPU governor and frequency, memory and swap, charging limit, app standby and background rules.
- **Apps:** app limits, reels blocker, app lock with PIN, pattern or fingerprint, hidden apps vault, firewall.
- **Games:** game launcher, edge game bar with three profiles (standard, performance, battery saver), FPS meter, game mode (nothing is automatic until you turn it on), screen recording, a glass side panel with game tools (5G / 4G, sound mode, volume panel, DND, popups, clear RAM, screenshot, record and more).
- **Dynamic Island (optional, off by default, asks before it is switched on):** a small black shape at the top of the screen, over every app, that grows into a card that goes nearly edge to edge. It shows calls (caller name, Answer, Decline), music and video (cover, wave, seek bar, controls), charging and low battery, a running screen recording (with Stop), sound mode and notifications. A light coloured **edge** (Aurora, Rainbow, Accent, Flow) and three kinds of motion (Bouncy, Smooth, Snappy). The window never changes size and only the area of the island can be touched, so it stays smooth and never blocks what is under it. Tap to open, swipe up to close, swipe sideways for the next song or the next thing, press and hold to open the app.
  Eight themes, edge effects, four shapes, four animation feels, fully adjustable size and place. With two things at once the second is a small bubble, tap it to swap.
- **Calls:** compact call banner with the caller's name and floating call controls while you play.
- **Quick settings tiles:** 5G / 4G (instant, shows 5G or 4G on the tile), Sound (ring, vibrate and silent in one tile) and Volume (opens the Ashutool volume panel in three sizes). Optional network speed in the status bar.
- **Battery notification:** level, current and watts, CPU and free RAM, drain per hour and over 24 hours, screen on and off with the percent of battery each used, deep sleep, time left, and more, each with its own switch. Full or Minimal style.
- **Looks:** 19 themes, Nebula by default, glass strength, optional animated background, optional real blur on Android 12 and newer.
- **Backup:** export and import your settings.

More detail is in [app/README.md](app/README.md).

## Requirements
- Android 8.0 or newer, rooted (Magisk or KernelSU). The Dynamic Island needs permission to draw over other apps, which root grants.
- No internet permission. Ashutool does not send any data anywhere.

## Install
Download the APK from the Releases page, install it, open it and grant root. Ashutool then grants itself the
other permissions through root. If something is missing, Settings, Permissions shows what and fixes it.

## Build
```
gradle :app:assembleRelease
```
Needs JDK 17 and Gradle 9.7.1 (the GitHub Actions workflow does exactly this). Without a signing key the release APK
is signed with the debug key, so it installs and runs as a *community build*.

### Official signed release (maintainer)
1. Make a keystore once: `keytool -genkeypair -v -keystore release.jks -alias ashutool -keyalg RSA -keysize 4096 -validity 36500`
2. Add these repository secrets: `KEYSTORE_BASE64` (`base64 -w0 release.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
3. Add the repository variable `CERT_SHA256`: the SHA-256 of your certificate as lowercase hex without colons
   (from `keytool -list -v -keystore release.jks`).
4. Push a tag such as `v2.0.0`. The workflow builds, signs and publishes the APK with its checksum.

The app then shows *Official build* in About when it was signed with that key.

## Credits
- **Dynamic Island:** the idea and the design are inspired by **[Smart Island](https://github.com/agupta07505/SmartIsland)** by Animesh Gupta
  ([agupta07505](https://github.com/agupta07505)), GNU GPL v3.0 ([Telegram](https://telegram.me/SmartIslandApp)). The island of Ashutool is
  written for Ashutool and is much smaller. Thank you, and please star the original.
- Libraries: Jetpack Compose, AndroidX, Kotlin, kotlinx.coroutines, libsu and HiddenApiBypass (Apache License 2.0).

## Credit, licence and modified copies
Ashutool is open source and you are welcome to learn from it, fix it and build on it. In return the licence
asks for three things, spelled out in [NOTICE](NOTICE):

1. Keep the author credit (name and Telegram id) in the source headers and on the About screen.
2. Mark your version as different from the original and do not present it as mine.
3. Keep your version open source under the same licence.

A copy of the app that removes the author credit breaks the licence, and the app itself will refuse to run in
that case. Release builds are also shrunk and renamed with R8, which makes taking the app apart and
repackaging it harder. No app can be made impossible to modify, and the source is open on purpose,
so the real protection is the licence. If you copy the work, give credit.

This is the author's statement of intent, not legal advice.

## Contributing and support
See [CONTRIBUTING.md](CONTRIBUTING.md). Bugs: Settings, About, Copy debug info, then open an issue.
Security problems: [SECURITY.md](SECURITY.md). Chat: [@ashutosh_07x](https://t.me/ashutosh_07x).
