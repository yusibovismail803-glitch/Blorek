# Blorek — memoria del proyecto

## Qué es
Bloqueador de anuncios y rastreadores para Android, sin AndroidX/Compose (solo API de Android).
Paquete `com.ejemplo.blorek` (vuelto al original el 20/12/2026), minSdk 24, target/compile 36, Kotlin 2.0.21, AGP 8.7.2.

## Modos
- **VPN local**: filtra solo DNS por UDP/53 en `10.101.0.0/24`; sin root; reenvía a DNS configurado,
  con 1.1.1.1 y 8.8.8.8 como respaldo. Servicio `ServicioBloqueo` con lectura bloqueante.
  Si DoT está activo, usa `ClienteDot` (TLS/853) y cae a DNS normal si falla.
- **DNS privado**: diálogo con pasos (ruta Samsung incluida) y botón que intenta
  `ACTION_PRIVATE_DNS_SETTINGS`, luego ajustes de conexiones/generales; copia el hostname DoT.
- **Root**: bind-mount de un hosts generado sobre `/system/etc/hosts`; detección sin pedir root.

## Interfaz
- `ActividadPrincipal`: panel, selector de modo, estadísticas, lista de bloqueos recientes,
  reglas propias (blanca/negra), actualización de listas, intro inicial.
- `ActividadAjustes`: tema (sistema/claro/oscuro), acento (naranja/azul), idioma,
  fuentes de listas, DNS, DoT (activar y proveedor), apps excluidas y acerca de.
- `ActividadApps`: lista de apps lanzables con búsqueda y selección para excluir del VPN.
- Temas propios en `values/estilos.xml` con atributos `blorek*`; recursos por idioma:
  `values` (inglés), `ru`, `es`, `de`, `fr`, `uk`, `zh`.

## Datos y motor
- Prefs `blorek` en `Ajustes.kt`; apps excluidas en `apps_excluidas`; DoT en `dot_activo`
  y `dot_proveedor` (por defecto activo, AdGuard).
- `MotorBloqueo`: set de dominios integrados + listas descargadas; coincidencia por sufijo;
  reglas blanca/negra; generación de hosts; `hayListas()` detecta si falta descargar.
- Fuentes (`DescargadorListas`): Hagezi Pro (activa), Hagezi TIF (activa), StevenBlack (inactiva).
  Descarga a `.tmp` y renombra al terminar.
- `ClienteDot`: DoT con TLS, verificación de host, protect/bind a la red física, AdGuard por
  defecto; una sola prueba simultánea y fallback a DNS normal durante la sesión.
- `ActividadPrincipal` descarga listas automáticamente al abrir si faltan y hay Wi-Fi, y avisa
  si no hay listas.
- `PaqueteRed`/`PaqueteDns`: parseo y construcción IPv4/UDP y respuestas DNS bloqueadas.
- Notificaciones con acciones encender/apagar (`ReceptorAcciones`).

## Estado
- Compilación debug correcta (12/12/2026) con DoT, autodescarga y aviso DNS:
  `app/build/outputs/apk/debug/app-debug.apk`.
- Manifest con permisos de VPN, FGS specialUse, notificaciones y `<queries>` de apps.

## Optimización batería/memoria (16/12/2026)
- `ActividadPrincipal`: refresco de UI de 1s a 3s.
- `ServicioBloqueo`: обновление уведомления 15с → 60с.
- Компиляция correcta: `app/build/outputs/apk/debug/app-debug.apk`.
- Probado en dispositivo (12/12/2026): en CATS no aparece publicidad y la recompensa
  «desbloquear por anuncio» se activó sin verlo; el filtrado DNS funciona.
  Falta probar DoT, autodescarga, exclusión de apps, idioma/tema y notificación.
- Usuario sin root (12/12/2026): usar VPN local o DNS privado; el modo root no aplica.
- DNS privado del sistema (12/12/2026): ya lo probó antes, no le funcionó y le cortó
  internet; volvió a «Automático». No insistir: usar VPN + DoT de Blorek.
- Diálogo de DNS privado mejorado y compilado (12/12/2026). En modo DNS con DoT
  activo, el botón pasa a «Перейти в VPN»; el DNS del sistema queda como opción neutral.
- `Settings.ACTION_PRIVATE_DNS_SETTINGS` no existe en el SDK: usar el string
  `"android.settings.PRIVATE_DNS_SETTINGS"`.
- Ampliación (13/12/2026): bloqueo IP/CIDR (`BloqueadorIp` + `assets/ip_blocklist.txt`),
  caché DNS con TTL real, IPv6 solo para DNS (sin ruta por defecto), DoH/DoT por IP de
  resolutores conocidos, modo por app y autoactualización cada 12h/24h/semanal.
  Fuentes nuevas: Hagezi Pro/TIF/Ultimate (jsDelivr wildcard), OISD small, AdGuard DNS y
  StevenBlack; las URLs antiguas de Hagezi/OISD/AdGuard daban 404.
- DoH/DoT es bloqueo parcial: solo IPs de resolutores conocidos, no cualquier servidor
  cifrado; el tráfico general no se enruta al VPN.
- Compilación debug correcta (13/12/2026) tras la ampliación:
  `app/build/outputs/apk/debug/app-debug.apk` (1.2M). Antes fallaron comillas sin escapar
  en `textos.xml`, `seccion_fuentes` y el botón de licencias; ya corregidos.
- Aviso pendiente sin impacto: `ServicioBloqueo.kt` usa `hostAddress` nullable al crear
  rutas y `stopForeground(Boolean)` está obsoleto.
- Límite asumido por el usuario (13/12/2026): YouTube y similares con anuncios integrados
  o menciones dentro del vídeo no se pueden quitar por DNS/IP; eso requiere modificar la
  app o un bloqueador de segmentos, no Blorek.
- Fallo Google (13/12/2026): la lista IP incluía direcciones de Google (`64.233.165.*`,
  `142.251.15x.155`); se quitaron y la bloqueo por IP quedó desactivado por defecto.
  Si el usuario lo había activado a mano, debe apagarlo en Ajustes avanzados.
- Protección Google (13/12/2026): `MotorBloqueo` nunca bloquea dominios de Google/YouTube
  (google.com, googleapis, gstatic, googleusercontent, googlevideo, etc.), `BloqueadorIp`
  protege rangos de Google y `ServicioBloqueo` ya no bloquea DNS de Google en DoH/DoT.
- CATS: si no carga con VPN, excluir la app del VPN (Ajustes → приложения → исключённые);
  no se añadió una excepción fija porque el dominio real del juego no está confirmado.
- Notificaciones (13/12/2026): `ServicioBloqueo` y `Notificaciones` usan el idioma elegido
  en la app, no solo el del sistema.
- Arranque VPN (13/12/2026): la carga de listas ya no bloquea `establish()`; se hace en un
  ejecutor aparte después de levantar el túnel y `MotorBloqueo.cargar` evita recargar si ya
  está cargado (salvo `forzar=true` tras descargar listas).
- Google, refuerzo (13/12/2026): protección de dominios sin distinguir mayúsculas ni punto
  final; cubre `google.*` regionales, subdominios `.google.`, Gmail y Play. `BloqueadorIp`
  ya no crea rutas VPN que se solapen con rangos de Google, y se quitaron de la lista IP
  las direcciones de Google Cloud (34.x/35.x). Compilado en
  `app/build/outputs/apk/debug/app-debug.apk`.
- DNS global (13/12/2026): se reenvía la consulta completa conservando EDNS0 (antes se
  recortaba a la pregunta), se reintenta por TCP si la respuesta UDP viene truncada, las
  consultas usan un pool de 4 hilos en vez de uno solo, y DoT falla más rápido (1,5 s
  conexión, 2,5 s lectura). No se cachean respuestas truncadas. Compilación correcta
  (2m29s); falta probar en dispositivo y aún no se atiende DNS por TCP entrante del cliente.
- Sin excepciones ni avisos (13/12/2026), a petición del usuario: se eliminaron las listas
  de dominios/rangos protegidos, los textos que avisaban de posibles fallos y el nombre del
  proveedor en la interfaz. Bloqueo IP y DoH quedan activados por defecto, y las IP de DoH
  del proveedor antes excluido también se bloquean. Compilación correcta (1m46s);
  `app/build/outputs/apk/debug/app-debug.apk`. Puede romper apps o servicios; es lo pedido.
- Encabezado principal (13/12/2026): se quitó el subtítulo bajo el nombre de la app y el
  botón de ajustes usa una llave vertical propia (`drawable/ic_llave.xml`).
- Publicación (13/12/2026): versión 1.0.0 en GitHub
  `yusibovismail803-glitch/Blorek`; release `v1.0.0` con APK y capturas. El repositorio
  incluye README, `.gitignore` con `adjuntos/`, y usa `docs/screenshots/`.

- Ajustes de publicación (13/12/2026): `acerca_texto` apunta a
  `github.com/yusibovismail803-glitch/Blorek` en todos los locales. Paquete/`applicationId`
  renombrado a `com.yusibov.blorek` (instalación nueva, no actualiza sobre el paquete viejo).
  Añadida firma release en `app/build.gradle.kts` vía `keystore.properties` + `release.keystore`
  (ignorados por git); sin compilar en este turno.
- Tienda Orion (20/12/2026): el listado de Blorek mostraba versión `Latest` y tamaño `Varies`.
  La entrada en `RookieEnough/Orion-Data` (`apps.json`) tenía paquete viejo
  `com.ejemplo.blorek`, URL de v1.0.0 y datos sin resolver; el builder no bajaba los releases
  de `yusibovismail803-glitch/blorek` por el bug de ETags en la cola fría. El PR #4950 quedó
  cerrado a petición del usuario; abierta la issue #5068 «App Update - Blorek (Android)» con
  el JSON de la entrada corregida (v1.0.3 / 1.2 MB / `com.yusibov.blorek` / APK v1.0.3) y la
  nota del bug del builder. Camino de Orion: issue «App Update» + label `approved` + batch
  diario (~03:42 UTC), no PRs. Releases v1.0.2 y v1.0.3 ya publicadas.
- Paquete original (20/12/2026), a petición del usuario: se revirtió el paquete de
  `com.yusibov.blorek` a `com.ejemplo.blorek` (namespace, applicationId, fuentes movidas a
  `java/com/ejemplo/blorek`, acciones de intents) y se subió la versión a 1.0.4
  (`versionCode = 4`). La issue #5068 de Orion aún tiene `com.yusibov.blorek`; hay que
  actualizarla o cerrarla cuando se publique el APK 1.0.4. Sin compilar en este turno.
- YouTube/TikTok (20/12/2026): el servicio bloqueaba con `MotorBloqueo.coincide` y saltaba
  la lista de protección; además esta solo cubría parte de Google/YouTube y nada de TikTok,
  y los modificadores `$` de AdGuard se ignoraban. Ahora DNS y TCP usan
  `estaBloqueado`/`esProtegido` (Google/YouTube y dominios de TikTok/ByteDance), se saltan
  reglas `||...^$...`, se quitó la sección `TikTok Ads` de `ip_blocklist.txt`, se ampliaron
  los rangos IP protegidos, el pool DNS sube a 8 hilos y los tiempos de DoT/DNS a 2,5–4 s.
  Sin compilar en este turno.
- Causa general YouTube/TikTok (20/12/2026): el parser de listas ignoraba las reglas de
  excepción `@@`, y las reglas con ruta (`||dominio^/ruta`) bloqueaban el dominio entero;
  además el DoT por defecto era AdGuard DNS, que también filtra (incluía reglas de TikTok),
  así que la lista blanca local no podía desbloquear nada. Se añadieron excepciones `@@`,
  se descartan reglas con ruta/modificadores tras `^`, el proveedor DoT por defecto pasa a
  Cloudflare sin filtro, se añade NextDNS que faltaba en `ClienteDot`, el fallo de DoT se
  reintenta cada 60 s en vez de quedar desactivado para siempre, y el servicio vigila cambios
  de red (`NetworkCallback` + `setUnderlyingNetworks`). `TIEMPO_DNS_MS` baja a 2,5 s.
  Sin compilar en este turno.
- Publicación 1.0.4 (20/12/2026): compilación correcta (4m15s, APK debug
  `com.ejemplo.blorek` v1.0.4, 1,137,453 bytes); commit `5b3da7b`, tag `v1.0.4`, release
  GitHub con assets `Blorek.1.0.4.apk`. Actualizada la issue #5068 de Orion con el payload
  de v1.0.4 y el paquete `com.ejemplo.blorek`.
- Orion #5068 (20/12/2026): a petición del usuario se cerró la issue «App Update - Blorek
  (Android)» como `not planned`; borrarla no es posible con permisos de lectura.
- Preferencia del usuario (20/12/2026): suele escribir por dictado de voz; puede haber
  errores/typos o cifras imprecisas de memoria. Interpretar por contexto y no corregir de más.
- Optimización 1.0.5 (20/12/2026): `ClienteDot` reutiliza hasta 4 conexiones DoT/TLS
  persistentes (se limpian al cambiar de red o parar); pool DNS baja de 8 a 4 hilos y se
  elimina un executor de 4 hilos sin uso; `procesarPaquete` lee cabeceras IP/puerto sin
  copiar IP y solo crea objetos UDP/TCP para DNS; `BloqueadorIp.coincidir` admite offset;
  buffer UDP reciclado por hilo; decisiones de `MotorBloqueo` en caché de 2048 entradas
  invalidada al recargar reglas; notificación cada 5 min y solo si cambian los contadores;
  `cargarConfiguracion()` sale del hilo principal; el servicio se detiene con `stopSelf()`
  al apagarse/fallar; se quitó el doble guardado de caché al detener.
- Ajustes 1.0.5 (20/12/2026): en «О приложении» dos botones nuevos: «Другие проекты
  разработчика» → `github.com/yusibovismail803-glitch?tab=repositories` y «Поставить
  звезду на GitHub» → `github.com/yusibovismail803-glitch/Blorek`; textos en los 8 locales.
- Publicación 1.0.5 (20/12/2026): compilación correcta (4m22s y 2m04s incremental, APK debug
  `com.ejemplo.blorek` v1.0.5, `versionCode = 5`, 1,243,481 bytes, SHA-256
  `23caafe8...`). Commit `09e2db0`, tag `v1.0.5`, release GitHub con asset
  `Blorek.1.0.5.apk`, subido a `main`.
- Расписание (21/12/2026), a petición del usuario y sin publicar versión: nueva tarjeta
  «Расписание» en Ajustes para desactivar el filtrado cada día en un intervalo (incluye
  cruce de medianoche); claves `horario_activo`/`horario_inicio`/`horario_fin`,
  `Ajustes.enHorarioSilencio`, estado separado `Estado.horarioSilencio`, comprobación por
  minuto en el servicio, notificación y estado principal «Пауза по расписанию», textos en
  los 8 locales. La versión sigue en 1.0.5. Compilación correcta (21/12/2026, 3m15s):
  `app/build/outputs/apk/debug/app-debug.apk` (1.2 MB, SHA-256 `8df8214a...`); sin publicar.
- Диагностика (21/12/2026), a petición del usuario y sin publicar versión: nueva pantalla
  «Диагностика» (`ActividadDiagnostico`, acceso desde inicio y Ajustes) con comprobación
  real de modo de protección, pausa/расписание, listas de bloqueo, bloqueo de anuncios,
  red, DoT/Private DNS/DNS UDP y resumen con errores y avisos; textos en los 8 locales.
  La versión sigue en 1.0.5. Sin compilar en este turno.
- Исправления по замечаниям (21/12/2026): DNS/DoT — карточка перестроена (сначала DoT-сервер,
  затем резервный обычный DNS), добавлены понятные описания, строка «сейчас используется»,
  переключатель `dot_fallback` (по умолчанию включён) и отказ от скрытых резервных
  1.1.1.1/8.8.8.8; TCP-запросы тоже идут через DoT. Главный экран показывает блокировку
  IP/DoH/DoT в описании VPN; подписи расширенных блоков уточнены. Процент считается с
  десятичной и подписан «от запросов», последние блокировки группируются с `×N`.
  Расписание переформулировано: указано, что в интервале фильтрация выключена. Тексты
  обновлены в 8 локалях. Без компиляции; версия 1.0.5.
- Режим DNS (21/12/2026): убран показ «DoT включён для VPN / перейти в VPN» при выборе DNS;
  при переключении на DNS открывается окно Private DNS с кнопкой перехода в системные
  настройки, основная кнопка в этом режиме всегда «Открыть Private DNS». Удалены неиспользуемые
  строки `desc_dns_dot`/`dot_dns_*`. Без компиляции; версия 1.0.5.
- Сборка 1.0.5 (21/12/2026): восстановлен главный экран (`ActividadPrincipal` и layout) после потери части кода; сборка успешна, APK debug `app/build/outputs/apk/debug/app-debug.apk`, 1 367 000 байт, SHA-256 `7dbd3d69...`; версия 1.0.5, без публикации.
- Publicación 1.0.6 (22/12/2026): compilación correcta (1m59s), APK debug `com.ejemplo.blorek` v1.0.6, `versionCode = 6`, 1 192 899 bytes, SHA-256 `bd631968...`; commit `8ee1a6f`, tag `v1.0.6`, release GitHub «Blorek 1.0.6» с asset `Blorek.1.0.6.apk`, subido a `main`.
- Publicación 1.0.7 (22/12/2026): APK предоставлен пользователем (`adjuntos/Blorek.1.0.7.apk`, versionCode 7, новые свои правила доменов и статистика за 7 дней); переподписан ключом `androiddebugkey` из `/data/data/com.termux/files/home/.android/debug.keystore` (тот же сертификат SHA-256 `E7FC...`, что у 1.0.6) для установки поверх предыдущей версии; проверка `apksigner` успешна, содержимое APK не менялось. Release GitHub «Blorek 1.0.7» latest, asset `Blorek.1.0.7.apk` (1 232 985 байт, SHA-256 `ba1cb7de...`), tag `v1.0.7`; исходники в репозитории остаются 1.0.6.
- Material You, README и лицензия (25/12/2026): добавлен акцент `material` (Material You) — темы `Tema.Blorek.Claro.Material`/`Oscuro.Material`, цвета `material_*` в `values` (оранжевый запасной) и `values-v31/colores.xml` (динамические `@android:color/system_accent1/neutral*`); опция в Ajustes, строки `acento_material` в 7 локалях. Поправлены цвет текста/точки на главной для светлой темы. Добавлены `LICENSE` (MIT), новые `README.md` (EN) и `README.ru.md`, описание и topics обновлены через `gh repo edit`. Без компиляции и без публикации.
- Сборка Material You (25/12/2026): сборка успешна (3m17s), APK debug `com.ejemplo.blorek` 1.0.6 (versionCode 6), 1 420 012 байт, SHA-256 `352dd05f...`; копия в корне `Blorek.1.0.6.apk`, оригинал в `app/build/outputs/apk/debug/app-debug.apk`. Без публикации.
- Версия 1.0.8 (25/12/2026): `versionCode = 8`, `versionName = "1.0.8"`; сборка успешна (53s), APK debug `com.ejemplo.blorek` 1.0.8, 1 195 363 байт, SHA-256 `f5a3df15...`; копия в корне `Blorek.1.0.8.apk`, оригинал в `app/build/outputs/apk/debug/app-debug.apk`. Без публикации.
- Правка заголовка «Последние блокировки» (25/12/2026): в карточке registro убран baselineAligned, добавлено вертикальное центрирование, includeFontPadding и нижние отступы у заголовка и кнопки «Очистить» (не обрезается «р», меньше пустоты сверху). Без сборки.
- Главный экран (25/12/2026): убрана карточка «Настройки»; вместо неё отдельные карточки «Списки блокировки» (`textoListas` + `botonActualizar`) и «Диагностика» (`diagnostico_subtitulo` + `botonDiagnostico`). Проверено aapt2 compile. Без сборки.
- Сборка 1.0.8 с новым главным экраном (25/12/2026): успешно за 1m24s, APK debug `com.ejemplo.blorek` 1.0.8 (versionCode 8), 1 197 174 байт, SHA-256 `ff5e45f4...`; копия в корне `Blorek.1.0.8.apk`. Без публикации.
- Подготовка IzzyOnDroid (25/12/2026): добавлены Fastlane-метаданные en-US/ru-RU (`fastlane/metadata/android`), changelog 8, иконка 192×192 и 4 скриншота 800×1600; добавлены `gradlew` и `gradle-wrapper.properties` (Gradle 8.10.2), `gradle-wrapper.jar` извлечён из локального Gradle; в `app/build.gradle.kts` добавлен необязательный флаг `debugAsRelease` (только при наличии локального `keystore.properties`) для release-подписи и отключения debuggable; `.hefesto/` добавлен в `.gitignore`; README обновлены на `./gradlew`.
- Release-сборка 1.0.8 для IzzyOnDroid (25/12/2026): сборка успешна (7m57s), `app/build/outputs/apk/debug/app-debug.apk` 972 210 байт, versionCode 8/versionName 1.0.8, SHA-256 `76fa16988b9c9908d21c9408603e6f74bc17dc4bb9c3543f93a7961e4b76d213`; проверено: не debuggable, подпись v2 сертификатом release-ключа `CN=Blorek` SHA-256 `fa7136ae...` (совпадает с `release.keystore`); копия в корне `Blorek.1.0.8.apk`. Публикация: ожидает commit/tag/release.
- Publicación 1.0.8 (25/12/2026): commit `65b9966`, tag `v1.0.8`, release GitHub «Blorek 1.0.8» con asset `Blorek.1.0.8.apk` (972 210 байт, SHA-256 `76fa1698...`), подписан release-ключом `CN=Blorek`; ветка `main` отправлена. Заявка в IzzyOnDroid ещё не отправлена (нужен аккаунт Codeberg).
- Заявка IzzyOnDroid подана (25/12/2026): issue #1236 «Blorek» от Isterminator, https://codeberg.org/IzzyOnDroid/repodata/issues/1236; все поля заполнены, метки `app-request`, `needs/llm-check`, статус open, ожидает проверки.
- Orion Store (25/12/2026): Blorek уже есть в каталоге Orion-Data (`id: blorek`); версия в Orion обновляется автоматически из GitHub-релизов (пользователь подтвердил), старый `downloadUrl` на `v1.0.0` в `apps.json` — не повод говорить, что пользователям отдаётся старая версия; статистики по клиентам Orion нет, GitHub asset v1.0.0 — 137 скачиваний, v1.0.7 — 26, v1.0.8 — 1; IzzyOnDroid Blorek ещё не принят.
- RuStore и minSdk (25/12/2026): в правилах RuStore указана минимальная поддерживаемая версия Android 8.0; у Blorek `minSdk 24` (Android 7.0), поэтому для публикации, возможно, придётся поднять до 26; пользователь считает поддержку Android 7 плюсом, нужно объяснить разницу между «поддерживает 8+» и «минимальная поддерживаемая версия не ниже 8.0».
- Подготовка 1.0.9 (25/12/2026): по просьбе пользователя подняты `minSdk 26`, `versionCode 9`, `versionName "1.0.9"`; добавлена двуязычная политика `docs/PRIVACY.md` и кнопка `botonPoliticaPrivacidad` в Ajustes (строка `politica_privacidad` в 7 локалях); добавлена адаптивная иконка `mipmap-anydpi-v26/ic_launcher(.round).xml` с foreground из прежнего дизайна, RuStore-иконка 512×512 `store/rustore/icon_512.png`; обновлены README, fastlane-описания и changelog 9 (en-US/ru-RU). Проверено `aapt2 compile` и `aapt2 link`; сборка APK не запускалась.
- Адаптация интерфейса 1.0.9 (25/12/2026): добавлены `values/dimens.xml`, `values-sw320dp/dimens.xml`, `values-sw600dp/dimens.xml`; `Pantalla.kt` ограничивает ширину контента 680dp по центру на широких/складных/планшетных экранах и учитывает system bars/display cutout на Android 15+; тема в Ajustes переведена в вертикальный список, строка выбора приложений и кнопки перестроены без обрезки на узких экранах, главный заголовок/кнопки/статистика адаптируются по размеру, числа автоуменьшаются. Проверено `aapt2 compile` и `aapt2 link`; сборка APK не запускалась.
- Publicación 1.0.9 (25/12/2026): сборка успешна (6m41s), `app/build/outputs/apk/debug/app-debug.apk` 1 260 310 байт, versionCode 9/versionName 1.0.9, minSdk 26; проверено: не debuggable, подпись v2 сертификатом release-ключа `CN=Blorek` SHA-256 `fa7136ae...`; копия в корне `Blorek.1.0.9.apk` SHA-256 `b682ca53a15faa77453be8750ffece05da2020ff8163fa6460f97707b144ffd8`. Публикация: commit `c5ac658`, tag `v1.0.9`, release GitHub «Blorek 1.0.9» с asset `Blorek.1.0.9.apk`, ветка `main` отправлена.
- Rotación de clave (25/12/2026): releases 1.0.0–1.0.7 подписаны debug-ключом `androiddebugkey` (`~/.android/debug.keystore`, SHA-256 `e7fc063a...`), 1.0.8–1.0.9 — release-ключом `blorek` (`release.keystore`, SHA-256 `fa7136ae...`). Проверена в `/tmp` подпись через `apksigner rotate` + `--lineage` + `--rotation-min-sdk-version 28`: API 26–27 видят старый debug-сертификат, API 28+ — новый `CN=Blorek`; Orion-Store в `AppTracker.clash` допускает пересечение историй подписей. Для обновления старых установок нужен новый релиз с lineage; на Android 8 установленные 1.0.8/1.0.9 (новый ключ) всё равно требуют переустановки.
- Publicación 1.0.10 con rotación (25/12/2026): удалены GitHub-релизы v1.0.8 и v1.0.9 (теги и коммиты оставлены), чтобы 1.0.0–1.0.7 могли перейти на 1.0.10; версия 1.0.10 (versionCode 10), сборка 3m49s; APK подписан ротацией (v2 debug для API 26–27, v3 release+lineage для API 28+), 1 265 054 байт, SHA-256 `0b3de2450b2c0994128f2e6453d99dff7bf5cfc2ef28d3b0ed8c710289660b0d`; копия `Blorek.1.0.10.apk`; проверено apksigner (v2/v3 yes, v3.1 no, API 26–27 — debug, API 28+ — `CN=Blorek`, minSdk 26, не debuggable). Публикация: commit `996b2c4`, tag `v1.0.10`, release GitHub https://github.com/yusibovismail803-glitch/Blorek/releases/tag/v1.0.10 с asset `Blorek.1.0.10.apk`. Старые локальные копии 1.0.8/1.0.9 удалены.
- Подпись ротацией для будущих релизов (25/12/2026): использовать `apksigner sign` с двумя `--ks` (`androiddebugkey` из `~/.android/debug.keystore`, затем `blorek` из `release.keystore`) и `--lineage /tmp/rotation.lin` (пересоздаётся через `apksigner rotate` из этих же ключей), `--rotation-min-sdk-version 28`, v1=false, v2=true, v3=true. Для RuStore 1.0.10 будет первой версией; в следующих версиях подпись не менять, пока нужен Android 8.
- Restauración de 1.0.8/1.0.9 (25/12/2026): по просьбе пользователя релизы v1.0.8 и v1.0.9 восстановлены с точными APK из `/tmp/blorek-sigs` (SHA-256 `76fa1698...` и `b682ca53...`), но с `latest=false`; v1.0.10 остаётся `Latest` (проверено `/releases/latest`). Локальные копии `Blorek.1.0.8.apk` и `Blorek.1.0.9.apk` возвращены. Причина: с 1.0.10 не обновляются только Android 8 с release-подписью; на Android 9+ 1.0.8/1.0.9 обновляются через lineage.
- Иконки (26/12/2026): по просьбе пользователя возвращена прежняя иконка приложения — удалены адаптивные `mipmap-anydpi-v26/ic_launcher(.round).xml`, `mipmap-*/ic_launcher_foreground.png` и цвет `icono_fondo_adaptativo`, лаунчер снова использует прежние сине-градиентные PNG; `drawable/ic_tile.xml` перерисован под логотип (белый щит с диагональным вырезом, `fillType=evenOdd`) для плитки быстрых настроек, в манифесте `TileServicio` получил `android:icon="@drawable/ic_tile"` и `android:label="@string/nombre_app"`. XML проверен, превью иконок просмотрено; сборка не запускалась.
- Núcleo nativo Rust (26/12/2026): добавлен крейт `rust/blorek-core` (sin dependencias externas) con módulos `reglas`, `dns`, `ip`, `cache`, `jni`; implementa reglas de dominios/excepciones, parser DNS y respuestas bloqueadas/error/truncada/TTL, CIDR IPv4/IPv6 y caché DNS serializada big-endian. JNI exporta `Java_com_ejemplo_blorek_NucleoRust_nativa*`; `NucleoRust.kt` carga `libblorek_core` y devuelve `null`/`false` para fallback a Kotlin. Integrado con fallback en `MotorBloqueo`, `PaqueteDns`, `BloqueadorIp` y `CacheDns` (nueva persistencia `cache_serializado` con migración del formato antiguo). Compilados `libblorek_core.so` para `arm64-v8a`, `armeabi-v7a`, `x86_64` y `x86` en `app/src/main/jniLibs` con Rust oficial 1.75.0 (`/opt/rust-official/dist`) y wrappers clang/lld `/opt/blorek-ndk/bin/*-clang` sobre sysroot `/opt/blorek-ndk/sysroot-all`; los rust-std oficiales en `/opt/rust-android-1.75` no eran compatibles con el rustc del sistema (E0514). Verificado: `cargo test` 14/14, prueba JNI en JVM (consultas, respuestas, IP, caché), prueba del wrapper Kotlin+JNI y compilación completa de fuentes Kotlin con `kotlin-compiler-embeddable` 2.0.21; APK no compilado, la versión sigue 1.0.10.
