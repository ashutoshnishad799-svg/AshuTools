# Ashutool

**A root toolkit for custom ROMs.** Watch your phone, control it, keep it tidy. One app.

Made by **Ashutosh Nishad** · Telegram [@ashutosh_07x](https://t.me/ashutosh_07x)
Free and open source, GNU GPL v3.0 or later.

---

## What it does

| | |
|---|---|
| **Monitor** | Live CPU, memory, battery, thermal and network. History graphs. Heat per app. |
| **Battery notification** | Current, temperature and time left. CPU and free RAM. Drain per hour and over 24 hours. Screen on and off with the battery each one used. Deep sleep and awake. Three styles: Standard, Minimal, Detailed. |
| **Control** | CPU governor and frequency, memory and swap, charging limit, app standby and background rules. |
| **Apps** | App manager (stop, clean, remove, restore). App lock with PIN, pattern or fingerprint. Hidden apps vault. App limits. Reels blocker. Firewall. |
| **Games** | Game launcher. Edge game bar with a tools panel: profiles, FPS, DND, popups, screen record, screenshot, 5G / 4G, clear RAM. |
| **Dynamic Island** | Optional, off by default. Calls, music, charging, recording and messages at the top of the screen. |
| **One-tap tools** | Screen off, torch, auto-rotate and boost as widgets, quick settings tiles and buttons. |
| **Calls and tiles** | Compact call banner. Quick settings tiles: 5G / 4G, sound mode, volume, CPU usage on screen, clean RAM, show touches. |
| **Widgets** | Nineteen home screen widgets: analog and digital clocks, calendar, weekday and date, world clock, system stats, battery, CPU, RAM, tools, a quote and a photo frame. Each one has its own look, including liquid glass. |
| **Looks** | Three styles: Liquid (bright glass over a colourful blurred glow), Glass (dark frosted glass, like MeeTube) and Frost (calm, light or dark). 8 accent colours, glass strength, corners, spacing, background. Customizable home. |
| **More tools** | Logs (app and kernel log), wakelocks, saved Wi-Fi passwords, and a search over every screen. |
| **Device health** | Battery health in percent and cycles, UFS or eMMC storage life, free space, RAM, an overall number. |
| **Backup** | Export and import your settings. |

More detail on every screen is in [app/README.md](app/README.md).

## Good to know

- **Stays alive.** Closing the app does not stop it. A tiny root helper starts the service again if the phone stops it, and it can be switched off.
- **Light on memory.** Nothing runs in the background that does not need to. The Dynamic Island and the accessibility service are optional, and switching them off really switches them off.
- **Private.** Nothing leaves your phone. The only thing that can use the internet is the optional Weather widget, and only after you turn it on (Open-Meteo for the weather, OpenStreetMap for a place name). While it is off, nothing is requested.

## Requirements

Android 8.0 or newer, rooted (Magisk or KernelSU).

## Install

Download the APK from the Releases page, install it, open it and grant root. Ashutool then grants itself the other permissions through root. If something is missing, Settings, Permissions shows what and fixes it.

## Build

```
gradle :app:assembleRelease
```

Needs JDK 17 and Gradle 9.7.1. The GitHub Actions workflow does exactly this. Without a signing key the release APK is signed with the debug key and runs as a *community build*.

<details>
<summary>Official signed release (maintainer)</summary>

1. Make a keystore once: `keytool -genkeypair -v -keystore release.jks -alias ashutool -keyalg RSA -keysize 4096 -validity 36500`
2. Add these repository secrets: `KEYSTORE_BASE64` (`base64 -w0 release.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
3. Add the repository variable `CERT_SHA256`: the SHA-256 of your certificate as lowercase hex without colons (from `keytool -list -v -keystore release.jks`).
4. Push a tag such as `v4.2.1`. The workflow builds, signs and publishes the APK with its checksum.

The app then shows *Official build* in About.

</details>

## Licence

GNU GPL v3.0 or later, with the additional terms in [NOTICE](NOTICE). In short: keep the author credit, mark a modified version as different from the original, and keep it open source under the same licence. Third party libraries keep their own licences.

## Contributing and support

See [CONTRIBUTING.md](CONTRIBUTING.md). Bugs: Settings, About, Copy debug info, then open an issue. Security problems: [SECURITY.md](SECURITY.md). Chat: [@ashutosh_07x](https://t.me/ashutosh_07x).
