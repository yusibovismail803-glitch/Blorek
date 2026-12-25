# Blorek

[![Latest release](https://img.shields.io/github/v/release/yusibovismail803-glitch/Blorek)](https://github.com/yusibovismail803-glitch/Blorek/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](#)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)](#)

Local DNS ad & tracker blocker for Android. No root required in VPN mode. It intercepts DNS queries on the device, checks them against blocklists, and blocks ads and trackers. Other traffic goes directly.

**Latest release:** [Download APK](https://github.com/yusibovismail803-glitch/Blorek/releases/latest) · **Android:** 8.0+ (minSdk 26) · **License:** MIT · [Privacy policy](docs/PRIVACY.md)

[Русская версия](README.ru.md)

## Features

- **VPN mode** — local VPN, no root, no full-traffic proxying, no account.
- **Private DNS mode** — system encrypted DNS for Android 9+.
- **Root mode** — edits `/system/etc/hosts` when root is available.
- **Blocklists** — Hagezi Pro / TIF / Ultimate, OISD, AdGuard DNS Filter, StevenBlack. Toggle each source and update on demand.
- **Encrypted DNS (DoT)** — AdGuard, Cloudflare, Quad9, Google, NextDNS; optional plain-DNS fallback with a clear warning.
- **DNS cache** — TTL-aware local cache.
- **Anti-bypass** — blocks known DoH/DoT resolvers and ad SDK IP ranges, preventing apps from skipping the filter.
- **IPv6 DNS** — optional IPv6 support inside the VPN.
- **Per-app control** — exclude apps from the VPN or filter only selected apps.
- **Schedule and pause** — pause protection for 5 minutes or turn filtering off during a daily time range.
- **Auto-update** — refresh lists every 12 hours, 24 hours, or weekly, with Wi-Fi-only and charging-only options.
- **Diagnostics** — checks protection mode, pause/schedule, lists, blocking, network, and DNS/DoT.
- **Backup** — export and import settings.
- **Home screen widget and Quick Settings tile.**
- **Appearance** — light/dark theme, orange/blue accents, and **Material You** dynamic colors on Android 12+.
- **7 languages** — English, Russian, Spanish, German, French, Ukrainian, Chinese.

## Screenshots

| | |
|:---:|:---:|
| <img src="docs/screenshots/01.png" width="260" alt="Screenshot 1"> | <img src="docs/screenshots/02.png" width="260" alt="Screenshot 2"> |
| <img src="docs/screenshots/03.png" width="260" alt="Screenshot 3"> | <img src="docs/screenshots/04.png" width="260" alt="Screenshot 4"> |

## How it works

Blorek starts a local VPN that routes only DNS traffic. Each DNS query is compared with the enabled blocklists; blocked domains are answered locally, while allowed queries are forwarded to the configured DNS server (or encrypted via DoT). Non-DNS traffic bypasses the VPN and goes straight to the network.

No data is sent to any external analytics or account service. Blocklists are downloaded from their public sources.

## Install

1. Download the latest `Blorek.*.apk` from [Releases](https://github.com/yusibovismail803-glitch/Blorek/releases/latest).
2. Allow installation from unknown sources if your browser asks.
3. Open Blorek, choose VPN mode, and grant the VPN permission once.

## Build

```sh
./gradlew assembleDebug
```

Or open the project in Android Studio. Kotlin + Gradle, AGP 8.7.2, Kotlin 2.0.21, compileSdk 36, minSdk 26. No AndroidX or Compose dependencies.

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

For a signed release build, create `keystore.properties` in the project root with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`, then run `./gradlew assembleRelease`.

## Contributing

Issues and pull requests are welcome. When reporting a bug, include the Android version, device model, selected protection mode, and steps to reproduce. For blocklist suggestions, include the domain and a short explanation.

## Credits and licenses

- App code: MIT License (see [LICENSE](LICENSE)).
- Blocklists: Hagezi (MIT), OISD (MIT), AdGuard DNS Filter (MIT), StevenBlack/hosts (MIT).
- Icons: Material Design Icons (Apache 2.0).
- Android platform libraries.

Blocklist data belongs to its respective maintainers; check their repositories before redistributing.
