# Blorek

Локальный DNS-фильтр для Android без root. Перехватывает DNS-запросы через локальный VPN, сверяет их со списками и блокирует рекламу и трекеры. Остальной трафик идёт напрямую.

**Версия:** 1.0.0  
**Android:** 7.0+ (minSdk 24)  
**APK:** [последний релиз](https://github.com/yusibovismail803-glitch/Blorek/releases/latest)

## Возможности

- Локальный VPN без root и без проксирования всего трафика.
- Блокировка доменов по обновляемым спискам: Hagezi Pro/TIF/Ultimate, OISD Small, AdGuard DNS, StevenBlack.
- DNS-over-TLS: AdGuard, Cloudflare, Quad9, NextDNS и другие.
- Кэш DNS с учётом TTL.
- Блокировка известных DoH/DoT-резолверов, чтобы приложения не обходили фильтр.
- Блокировка по IP/CIDR для рекламных SDK.
- Поддержка IPv6 для DNS.
- Режимы «все приложения» и «только выбранные приложения».
- Исключение приложений из VPN.
- Автообновление списков каждые 12 часов, 24 часа или раз в неделю.
- Русский, английский, испанский, немецкий, французский, украинский и китайский интерфейс.
- Уведомление с быстрым включением и выключением защиты.

## Скриншоты

| | |
|:---:|:---:|
| <img src="docs/screenshots/01.png" width="260" alt="Скриншот 1"> | <img src="docs/screenshots/02.png" width="260" alt="Скриншот 2"> |
| <img src="docs/screenshots/03.png" width="260" alt="Скриншот 3"> | <img src="docs/screenshots/04.png" width="260" alt="Скриншот 4"> |

## Сборка

Проект на Kotlin и Gradle: AGP 8.7.2, Kotlin 2.0.21, compileSdk 36. Без AndroidX и Compose.

После сборки APK лежит в:

```
app/build/outputs/apk/debug/app-debug.apk
```

APK прикладывается к каждому релизу.
