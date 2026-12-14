# Blorek

Local DNS ad & tracker blocker for Android. No root required. It routes DNS queries through a local VPN, checks them against blocklists, and blocks ads and trackers. Other traffic goes directly.

**Version:** 1.0.0  
**Android:** 7.0+ (minSdk 24)  
**APK:** [Latest release](https://github.com/yusibovismail803-glitch/Blorek/releases/latest)

## Features

- Local VPN mode with no root and no full-traffic proxying.
- Domain blocking with updatable lists: Hagezi Pro/TIF/Ultimate, OISD Small, AdGuard DNS, StevenBlack.
- DNS-over-TLS: AdGuard, Cloudflare, Quad9, NextDNS, and others.
- TTL-aware DNS cache.
- Blocking of known DoH/DoT resolvers to prevent apps from bypassing the filter.
- IP/CIDR blocking for ad SDKs.
- IPv6 support for DNS.
- "All apps" and "Selected apps only" modes.
- Per-app VPN exclusion.
- Automatic list updates every 12 hours, 24 hours, or weekly.
- UI in Russian, English, Spanish, German, French, Ukrainian, and Chinese.
- Notification with quick protection toggle.

## Screenshots

| | |
|:---:|:---:|
| <img src="docs/screenshots/01.png" width="260" alt="Screenshot 1"> | <img src="docs/screenshots/02.png" width="260" alt="Screenshot 2"> |
| <img src="docs/screenshots/03.png" width="260" alt="Screenshot 3"> | <img src="docs/screenshots/04.png" width="260" alt="Screenshot 4"> |

## Build

Kotlin + Gradle project: AGP 8.7.2, Kotlin 2.0.21, compileSdk 36. No AndroidX or Compose.

After build, the APK is located at:

```
app/build/outputs/apk/debug/app-debug.apk
```

The APK is attached to every release.
