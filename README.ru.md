# Blorek

[![Последний релиз](https://img.shields.io/github/v/release/yusibovismail803-glitch/Blorek)](https://github.com/yusibovismail803-glitch/Blorek/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](#)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)](#)

Локальный блокировщик рекламы и трекеров для Android на уровне DNS. В режиме VPN root не нужен. Blorek перехватывает DNS-запросы на телефоне, проверяет их по спискам и блокирует рекламу и трекеры. Остальной трафик идёт напрямую.

**Последний релиз:** [Скачать APK](https://github.com/yusibovismail803-glitch/Blorek/releases/latest) · **Android:** 8.0+ (minSdk 26) · **Лицензия:** MIT · [Политика конфиденциальности](docs/PRIVACY.md)

[English version](README.md)

## Возможности

- **Режим VPN** — локальный VPN без root, без проксирования всего трафика и без аккаунта.
- **Приватный DNS** — системный шифрованный DNS для Android 9+.
- **Режим Root** — правит `/system/etc/hosts`, если есть root.
- **Списки блокировки** — Hagezi Pro / TIF / Ultimate, OISD, AdGuard DNS Filter, StevenBlack. Каждый источник можно включить отдельно и обновить вручную.
- **Шифрованный DNS (DoT)** — AdGuard, Cloudflare, Quad9, Google, NextDNS; резервный обычный DNS можно выключить.
- **Кэш DNS** — локальный кэш с учётом TTL.
- **Защита от обхода** — блокировка известных DoH/DoT-серверов и IP-диапазонов рекламных SDK.
- **IPv6 в DNS** — поддержка IPv6 внутри VPN.
- **По приложениям** — исключить приложения из VPN или фильтровать только выбранные.
- **Расписание и пауза** — пауза на 5 минут или отключение фильтрации на заданное время каждый день.
- **Автообновление** — каждые 12 часов, 24 часа или раз в неделю; только по Wi-Fi и/или при зарядке.
- **Диагностика** — проверка режима защиты, паузы/расписания, списков, блокировки, сети, DNS и DoT.
- **Резервная копия** — экспорт и импорт настроек.
- **Виджет на главном экране и плитка быстрых настроек.**
- **Оформление** — светлая/тёмная тема, оранжевый/синий акцент и **Material You** (цвета обоев) на Android 12+.
- **7 языков** — русский, английский, испанский, немецкий, французский, украинский, китайский.

## Скриншоты

| | |
|:---:|:---:|
| <img src="docs/screenshots/01.png" width="260" alt="Скриншот 1"> | <img src="docs/screenshots/02.png" width="260" alt="Скриншот 2"> |
| <img src="docs/screenshots/03.png" width="260" alt="Скриншот 3"> | <img src="docs/screenshots/04.png" width="260" alt="Скриншот 4"> |

## Как это работает

Blorek поднимает локальный VPN, который пропускает через себя только DNS-трафик. Каждый DNS-запрос сверяется с включёнными списками: заблокированные домены получают локальный ответ, разрешённые уходят на выбранный DNS-сервер или шифруются через DoT. Остальной трафик идёт мимо VPN напрямую.

Данные не отправляются во внешнюю аналитику и не привязаны к аккаунту. Списки блокировки скачиваются из их публичных источников.

## Установка

1. Скачайте последний `Blorek.*.apk` в разделе [Releases](https://github.com/yusibovismail803-glitch/Blorek/releases/latest).
2. Разрешите установку из неизвестных источников, если браузер спросит.
3. Откройте Blorek, выберите режим VPN и один раз разрешите VPN.

## Сборка

```sh
./gradlew assembleDebug
```

Или откройте проект в Android Studio. Kotlin + Gradle, AGP 8.7.2, Kotlin 2.0.21, compileSdk 36, minSdk 26. Без AndroidX и Compose.

APK появится в `app/build/outputs/apk/debug/app-debug.apk`.

Для подписанной release-сборки создайте `keystore.properties` в корне проекта с `storeFile`, `storePassword`, `keyAlias` и `keyPassword` и выполните `./gradlew assembleRelease`.

## Участие

Issues и pull requests приветствуются. В багрепорте укажите версию Android, модель устройства, выбранный режим защиты и шаги воспроизведения. Для предложений по спискам — сам домен и короткое пояснение.

## Лицензии и благодарности

- Код приложения: лицензия MIT (см. [LICENSE](LICENSE)).
- Списки блокировки: Hagezi (MIT), OISD (MIT), AdGuard DNS Filter (MIT), StevenBlack/hosts (MIT).
- Иконки: Material Design Icons (Apache 2.0).
- Библиотеки платформы Android.

Данные списков принадлежат их авторам; перед распространением проверьте условия в их репозиториях.
