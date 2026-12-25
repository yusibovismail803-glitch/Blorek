# Политика конфиденциальности Blorek / Blorek Privacy Policy

Дата вступления в силу: 25 декабря 2026 г. · Версия приложения: 1.0.10
Effective date: December 25, 2026 · App version: 1.0.10

## Русский

### Коротко
Blorek не создаёт аккаунтов, не показывает рекламу, не использует аналитику и не отправляет сведения о вас или вашем устройстве на серверы разработчика. Настройки и статистика блокировок хранятся только на вашем устройстве.

### Какие данные обрабатываются на устройстве
- **Настройки приложения:** выбранный режим защиты, тема, язык, DNS-серверы, списки, расписание, исключённые приложения и другие параметры. Хранятся локально в приватном хранилище приложения.
- **Статистика блокировок:** количество DNS-запросов и заблокированных доменов. Хранится локально и не передаётся разработчику.
- **Список установленных приложений:** используется только на устройстве для выбора приложений, исключённых из VPN или фильтруемых отдельно. Названия и список приложений никуда не отправляются.
- **Сетевой трафик:** в VPN-режиме Blorek обрабатывает только DNS-запросы на устройстве. Остальной трафик не проходит через приложение и не проксируется.
- **Резервное копирование Android:** если на устройстве включено системное резервное копирование, Android может сохранить локальные настройки приложения в выбранное вами хранилище (например, аккаунт Google). Разработчик Blorek к этому резервному копированию доступа не имеет.

### Сетевые соединения
- **DNS-запросы** отправляются выбранному вами DNS-серверу: системному, обычному DNS (например, Cloudflare, Google, Quad9, AdGuard) или шифрованному DNS (DoT). Эти запросы видны соответствующему DNS-провайдеру в объёме, обычном для DNS. Вы можете выбрать провайдера или использовать системный Private DNS на Android 9+.
- **Списки блокировки** скачиваются по HTTPS из публичных источников: Hagezi и StevenBlack через GitHub/CDN jsDelivr, OISD (`oisd.nl`), AdGuard DNS Filter (GitHub Pages). Как при любом скачивании по сети, эти сервисы видят IP-адрес вашего устройства и стандартные заголовки запроса.
- Blorek не использует собственный сервер, не отправляет телеметрию, отчёты о сбоях, рекламные идентификаторы и не отслеживает использование приложения.

### Разрешения
- **Интернет и состояние сети** — загрузка списков и работа DNS.
- **VPN (VpnService)** — локальная фильтрация DNS в VPN-режиме.
- **Уведомления** — статус защиты и управление паузой.
- **Автозапуск после перезагрузки** — восстановление защиты, если она была включена.
- **Специальное использование foreground service** — поддержание VPN-защиты.

### Передача третьим лицам
Разработчик не продаёт и не передаёт данные третьим лицам. Запросы к DNS-провайдерам и серверам со списками блокировки являются технически необходимыми для работы функций приложения и регулируются политиками конфиденциальности этих сервисов.

### Дети
Blorek не предназначен для сбора данных о детях и не собирает персональные данные пользователей.

### Изменения
Актуальная версия политики публикуется в репозитории проекта: https://github.com/yusibovismail803-glitch/Blorek/blob/main/docs/PRIVACY.md. При существенных изменениях дата вступления в силу будет обновлена.

### Контакты
Вопросы по конфиденциальности: https://github.com/yusibovismail803-glitch/Blorek/issues

## English

### Summary
Blorek creates no accounts, shows no ads, uses no analytics and does not send information about you or your device to the developer's servers. Settings and blocking statistics stay on your device.

### Data processed on your device
- **App settings:** protection mode, theme, language, DNS servers, blocklists, schedule, excluded apps and other preferences. Stored locally in the app's private storage.
- **Blocking statistics:** counts of DNS queries and blocked domains. Stored locally and not sent to the developer.
- **Installed apps list:** used only on the device to choose apps excluded from the VPN or filtered separately. App names and the list are never uploaded.
- **Network traffic:** in VPN mode Blorek processes only DNS queries on the device. Other traffic does not pass through the app and is not proxied.
- **Android backup:** if system backup is enabled on your device, Android may back up local app settings to the storage you selected (for example, your Google account). The Blorek developer has no access to that backup.

### Network connections
- **DNS queries** are sent to the DNS server you choose: system DNS, plain DNS (for example Cloudflare, Google, Quad9, AdGuard) or encrypted DNS (DoT). Those queries are visible to the corresponding DNS provider to the extent normal for DNS. You can choose the provider or use system Private DNS on Android 9+.
- **Blocklists** are downloaded over HTTPS from public sources: Hagezi and StevenBlack via GitHub/jsDelivr CDN, OISD (`oisd.nl`), AdGuard DNS Filter (GitHub Pages). As with any network download, those services see your device's IP address and standard request headers.
- Blorek has no server of its own, sends no telemetry, crash reports or advertising identifiers, and does not track app usage.

### Permissions
- **Internet and network state** — downloading blocklists and DNS operation.
- **VPN (VpnService)** — local DNS filtering in VPN mode.
- **Notifications** — protection status and pause control.
- **Start after reboot** — restoring protection if it was enabled.
- **Special-use foreground service** — keeping VPN protection running.

### Sharing with third parties
The developer does not sell or share data with third parties. Requests to DNS providers and blocklist servers are technically necessary for the app's features and are governed by those services' privacy policies.

### Children
Blorek is not intended to collect data about children and does not collect personal data from users.

### Changes
The current policy is published in the project repository: https://github.com/yusibovismail803-glitch/Blorek/blob/main/docs/PRIVACY.md. If material changes are made, the effective date will be updated.

### Contact
Privacy questions: https://github.com/yusibovismail803-glitch/Blorek/issues
