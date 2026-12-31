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
- `ServicioBloqueo`: notification update 15s → 60s.
- Compilation correct: `app/build/outputs/apk/debug/app-debug.apk`.
- Probado en dispositivo (12/12/2026): en CATS no aparece publicidad y la recompensa
  «desbloquear por anuncio» se activó sin verlo; el filtrado DNS funciona.
  Falta probar DoT, autodescarga, exclusión de apps, idioma/tema y notificación.
- Usuario sin root (12/12/2026): usar VPN local o DNS privado; el modo root no aplica.
- DNS privado del sistema (12/12/2026): ya lo probó antes, no le funcionó y le cortó
  internet; volvió a «Automático». No insistir: usar VPN + DoT de Blorek.
- Diálogo de DNS privado mejorado y compilado (12/12/2026). En modo DNS con DoT
  active, the button changes to «Go to VPN»; the system DNS remains as neutral option.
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
- CATS: if it doesn't load with VPN, exclude the app from VPN (Settings → apps → excluded);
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
- Ajustes 1.0.5 (20/12/2026): en «About app» dos botones nuevos: «Other projects
  by the developer» → `github.com/yusibovismail803-glitch?tab=repositories` y «Star
  on GitHub» → `github.com/yusibovismail803-glitch/Blorek`; textos en los 8 locales.
- Publicación 1.0.5 (20/12/2026): compilación correcta (4m22s y 2m04s incremental, APK debug
  `com.ejemplo.blorek` v1.0.5, `versionCode = 5`, 1,243,481 bytes, SHA-256
  `23caafe8...`). Commit `09e2db0`, tag `v1.0.5`, release GitHub con asset
  `Blorek.1.0.5.apk`, subido a `main`.
- Schedule (21/12/2026), a petición del usuario y sin publicar versión: nueva tarjeta
  «Schedule» in Settings to disable filtering daily in a time interval (includes
  cruce de medianoche); claves `horario_activo`/`horario_inicio`/`horario_fin`,
  `Ajustes.enHorarioSilencio`, estado separado `Estado.horarioSilencio`, comprobación por
  minuto en el servicio, notificación y estado principal «Schedule pause», textos en
  los 8 locales. La versión sigue en 1.0.5. Compilación correcta (21/12/2026, 3m15s):
  `app/build/outputs/apk/debug/app-debug.apk` (1.2 MB, SHA-256 `8df8214a...`); sin publicar.
- Diagnostics (21/12/2026), a petición del usuario y sin publicar versión: nueva pantalla
  «Diagnostics» (`ActividadDiagnostico`, access from home and Settings) with real-time check
  of protection mode, pause/Schedule, block lists, ad blocking,
  red, DoT/Private DNS/DNS UDP y resumen con errores y avisos; textos en los 8 locales.
  La versión sigue en 1.0.5. Sin compilar en este turno.
- Fixes per comments (21/12/2026): DNS/DoT — card rebuilt (first DoT server,
  then backup regular DNS), understandable descriptions added, line «currently in use»,
  switch `dot_fallback` (enabled by default) and rejection of hidden backups
  1.1.1.1/8.8.8.8; TCP requests also go via DoT. Main screen shows blocking
  IP/DoH/DoT in VPN description; labels of expanded blocks clarified. Percentage calculated with
  decimal and signed «from requests», last blocks grouped with `×N`.
  Schedule reformulated: indicated that in the interval filtering is off. Texts
  updated in 8 locales. No compilation; version 1.0.5.
- DNS mode (21/12/2026): removed showing «DoT enabled for VPN / go to VPN» when choosing DNS;
  when switching to DNS, the Private DNS window opens with a button to system settings,
  the main button in this mode is always «Open Private DNS». Removed unused strings
  `desc_dns_dot`/`dot_dns_*`. No compilation; version 1.0.5.
- Build 1.0.5 (21/12/2026): main screen restored (`ActividadPrincipal` and layout) after partial code loss; build successful, debug APK `app/build/outputs/apk/debug/app-debug.apk`, 1 367 000 bytes, SHA-256 `7dbd3d69...`; version 1.0.5, no publication.
- Publication 1.0.6 (22/12/2026): build successful (1m59s), debug APK `com.ejemplo.blorek` v1.0.6, `versionCode = 6`, 1 192 899 bytes, SHA-256 `bd631968...`; commit `8ee1a6f`, tag `v1.0.6`, GitHub release «Blorek 1.0.6» with asset `Blorek.1.0.6.apk`, uploaded to `main`.
- Publication 1.0.7 (22/12/2026): APK provided by user (`adjuntos/Blorek.1.0.7.apk`, versionCode 7, own domain rules and 7-day statistics); re-signed with `androiddebugkey` from `/data/data/com.termux/files/home/.android/debug.keystore` (same certificate SHA-256 `E7FC...` as 1.0.6) for installation over the previous version; `apksigner` check successful, APK content unchanged. GitHub Release «Blorek 1.0.7» latest, asset `Blorek.1.0.7.apk` (1 232 985 bytes, SHA-256 `ba1cb7de...`), tag `v1.0.7`; sources in repo remain 1.0.6.
- Material You, README and license (25/12/2026): added `material` accent (Material You) — themes `Tema.Blorek.Claro.Material`/`Oscuro.Material`, colors `material_*` in `values` (orange fallback) and `values-v31/colores.xml` (dynamic `@android:color/system_accent1/neutral*`); option in Settings, strings `acento_material` in 7 locales. Fixed text/dot color on home for light theme. Added `LICENSE` (MIT), new `README.md` (EN) and `README.ru.md`, description and topics updated via `gh repo edit`. No compilation and no publication.
- Material You build (25/12/2026): build successful (3m17s), APK debug `com.ejemplo.blorek` 1.0.6 (versionCode 6), 1 420 012 bytes, SHA-256 `352dd05f...`; copy in root `Blorek.1.0.6.apk`, original in `app/build/outputs/apk/debug/app-debug.apk`. No publication.
- Version 1.0.8 (25/12/2026): `versionCode = 8`, `versionName = "1.0.8"`; build successful (53s), APK debug `com.ejemplo.blorek` 1.0.8, 1 195 363 bytes, SHA-256 `f5a3df15...`; copy in root `Blorek.1.0.8.apk`, original in `app/build/outputs/apk/debug/app-debug.apk`. No publication.
- Fix title «Últimos bloqueos» (25/12/2026): in the log card baselineAligned removed, vertical centering added, includeFontPadding and bottom margins on title and the «Clear» button («р» not cut off, less space at top). No build.
- Home screen (25/12/2026): removed «Settings» card; instead separate cards «Block lists» (`textoListas` + `botonActualizar`) and «Diagnostics» (`diagnostico_subtitulo` + `botonDiagnostico`). Verified with `aapt2 compile`. No build.
- Build 1.0.8 with new home screen (25/12/2026): successful in 1m24s, debug APK `com.ejemplo.blorek` 1.0.8 (versionCode 8), 1 197 174 bytes, SHA-256 `ff5e45f4...`; copy in root `Blorek.1.0.8.apk`. No publication.
- IzzyOnDroid prep (25/12/2026): added Fastlane metadata en-US/ru-RU (`fastlane/metadata/android`), changelog 8, 192×192 icon and 4 screenshots 800×1600; added `gradlew` and `gradle-wrapper.properties` (Gradle 8.10.2), `gradle-wrapper.jar` extracted from local Gradle; optional `debugAsRelease` flag added to `app/build.gradle.kts` (only when local `keystore.properties` exists) for release signing and debuggable off; `.hefesto/` added to `.gitignore`; READMEs updated to `./gradlew`.
- Release build 1.0.8 for IzzyOnDroid (25/12/2026): build successful (7m57s), `app/build/outputs/apk/debug/app-debug.apk` 972 210 bytes, versionCode 8/versionName 1.0.8, SHA-256 `76fa16988b9c9908d21c9408603e6f74bc17dc4bb9c3543f93a7961e4b76d213`; verified: not debuggable, signature v2 with release key `CN=Blorek` SHA-256 `fa7136ae...` (matches `release.keystore`); copy in root `Blorek.1.0.8.apk`. Publication: waiting for commit/tag/release.
- Publication 1.0.8 (25/12/2026): commit `65b9966`, tag `v1.0.8`, GitHub release «Blorek 1.0.8» with asset `Blorek.1.0.8.apk` (972 210 bytes, SHA-256 `76fa1698...`), signed with release key `CN=Blorek`; branch `main` pushed. IzzyOnDroid application not yet submitted (needs Codeberg account).
- IzzyOnDroid application submitted (25/12/2026): issue #1236 «Blorek» by Isterminator, https://codeberg.org/IzzyOnDroid/repodata/issues/1236; all fields filled, labels `app-request`, `needs/llm-check`, status open, awaiting review.
- Orion Store (25/12/2026): Blorek is already in the Orion-Data catalog (`id: blorek`); the Orion version updates automatically from GitHub releases (user confirmed); the old `downloadUrl` to `v1.0.0` in `apps.json` is no reason to say users get the old version; there are no stats on Orion clients, GitHub asset v1.0.0 — 137 downloads, v1.0.7 — 26, v1.0.8 — 1; IzzyOnDroid Blorek not yet accepted.
- RuStore and minSdk (25/12/2026): RuStore rules specify minimum supported Android version 8.0; Blorek has `minSdk 24` (Android 7.0), so for publication it may be necessary to raise it to 26; the user considers Android 7 support a plus, need to explain the difference between «supports 8+» and «minimum supported version not lower than 8.0».
- Preparing 1.0.9 (25/12/2026): at user request raised `minSdk 26`, `versionCode 9`, `versionName "1.0.9"`; added bilingual privacy policy `docs/PRIVACY.md` and button `botonPoliticaPrivacidad` in Settings (`politica_privacidad` string in 7 locales); added adaptive icon `mipmap-anydpi-v26/ic_launcher(.round).xml` with foreground from previous design, RuStore icon 512×512 `store/rustore/icon_512.png`; updated READMEs, fastlane descriptions and changelog 9 (en-US/ru-RU). Verified `aapt2 compile` and `aapt2 link`; APK build not started.
- UI adaptation 1.0.9 (25/12/2026): added `values/dimens.xml`, `values-sw320dp/dimens.xml`, `values-sw600dp/dimens.xml`; `Pantalla.kt` limits content width to 680dp centered on wide/foldable/tablet screens and accounts for system bars/display cutout on Android 15+; Settings theme moved to a vertical list, app selection row and buttons rebuilt without clipping on narrow screens, main header/buttons/stats adapt to size, numbers auto-shrink. Verified `aapt2 compile` and `aapt2 link`; APK build not started.
- Publication 1.0.9 (25/12/2026): build successful (6m41s), `app/build/outputs/apk/debug/app-debug.apk` 1 260 310 bytes, versionCode 9/versionName 1.0.9, minSdk 26; verified: not debuggable, signature v2 with release key `CN=Blorek` SHA-256 `fa7136ae...`; copy in root `Blorek.1.0.9.apk` SHA-256 `b682ca53a15faa77453be8750ffece05da2020ff8163fa6460f97707b144ffd8`. Publication: commit `c5ac658`, tag `v1.0.9`, GitHub release «Blorek 1.0.9» with asset `Blorek.1.0.9.apk`, branch `main` pushed.
- Key rotation (25/12/2026): releases 1.0.0–1.0.7 signed with debug key `androiddebugkey` (`~/.android/debug.keystore`, SHA-256 `e7fc063a...`), 1.0.8–1.0.9 with release key `blorek` (`release.keystore`, SHA-256 `fa7136ae...`). Verified signature in `/tmp` via `apksigner rotate` + `--lineage` + `--rotation-min-sdk-version 28`: API 26–27 see old debug certificate, API 28+ — new `CN=Blorek`; Orion Store in `AppTracker.clash` allows overlapping signature histories. For updating old installations a new release with lineage is needed; on Android 8 installed 1.0.8/1.0.9 (new key) still require reinstallation.
- Publication 1.0.10 with rotation (25/12/2026): GitHub releases v1.0.8 and v1.0.9 removed (tags and commits kept) so that 1.0.0–1.0.7 can move to 1.0.10; version 1.0.10 (versionCode 10), build 3m49s; APK signed with rotation (v2 debug for API 26–27, v3 release+lineage for API 28+), 1 265 054 bytes, SHA-256 `0b3de2450b2c0994128f2e6453d99dff7bf5cfc2ef28d3b0ed8c710289660b0d`; copy `Blorek.1.0.10.apk`; checked with apksigner (v2/v3 yes, v3.1 no, API 26–27 — debug, API 28+ — `CN=Blorek`, minSdk 26, not debuggable). Publication: commit `996b2c4`, tag `v1.0.10`, GitHub release https://github.com/yusibovismail803-glitch/Blorek/releases/tag/v1.0.10 with asset `Blorek.1.0.10.apk`. Old local copies 1.0.8/1.0.9 deleted.
- Rotation signing for future releases (25/12/2026): use `apksigner sign` with two `--ks` (`androiddebugkey` from `~/.android/debug.keystore`, then `blorek` from `release.keystore`) and `--lineage /tmp/rotation.lin` (recreated via `apksigner rotate` from these same keys), `--rotation-min-sdk-version 28`, v1=false, v2=true, v3=true. For RuStore 1.0.10 will be the first version; in subsequent versions do not change signature while Android 8 is needed.
- Restoration of 1.0.8/1.0.9 (25/12/2026): at user request releases v1.0.8 and v1.0.9 restored with exact APKs from `/tmp/blorek-sigs` (SHA-256 `76fa1698...` and `b682ca53...`), but with `latest=false`; v1.0.10 remains `Latest` (checked `/releases/latest`). Local copies `Blorek.1.0.8.apk` and `Blorek.1.0.9.apk` returned. Reason: with 1.0.10 only Android 8 with release signature does not update; on Android 9+ 1.0.8/1.0.9 update via lineage.
- Icons (26/12/2026): at user request the previous app icon restored — removed adaptive `mipmap-anydpi-v26/ic_launcher(.round).xml`, `mipmap-*/ic_launcher_foreground.png` and color `icono_fondo_adaptativo`; launcher again uses the previous blue-gradient PNGs; `drawable/ic_tile.xml` redrawn with logo (white shield with diagonal cut, `fillType=evenOdd`) for quick settings tile; in manifest `TileServicio` got `android:icon="@drawable/ic_tile"` and `android:label="@string/nombre_app"`. XML checked, icon previews viewed; build not started.
- Native Rust core (26/12/2026): added crate `rust/blorek-core` (no external dependencies) with modules `reglas`, `dns`, `ip`, `cache`, `jni`; implements domain/exception rules, DNS parser and blocked/error/truncated/TTL responses, CIDR IPv4/IPv6 and big-endian serialized DNS cache. JNI exports `Java_com_ejemplo_blorek_NucleoRust_nativa*`; `NucleoRust.kt` loads `libblorek_core` and returns `null`/`false` for Kotlin fallback. Integrated with fallback in `MotorBloqueo`, `PaqueteDns`, `BloqueadorIp` and `CacheDns` (new persistence `cache_serializado` with migration from old format). Compiled `libblorek_core.so` for `arm64-v8a`, `armeabi-v7a`, `x86_64` and `x86` in `app/src/main/jniLibs` with official Rust 1.75.0 (`/opt/rust-official/dist`) and clang/lld wrappers `/opt/blorek-ndk/bin/*-clang` over sysroot `/opt/blorek-ndk/sysroot-all`; official rust-std in `/opt/rust-android-1.75` was incompatible with system rustc (E0514). Verified: `cargo test` 14/14, JNI test on JVM (queries, responses, IP, cache), Kotlin+JNI wrapper test, and full Kotlin source compilation with `kotlin-compiler-embeddable` 2.0.21; - Publication 1.0.11 (27/12/2026): version 1.0.11 (versionCode 11), debug build with integrated Rust core (arm64-v8a, armeabi-v7a, x86, x86_64); commit `2636ad6`, tag `v1.0.11`, GitHub release https://github.com/yusibovismail803-glitch/Blorek/releases/tag/v1.0.11 with asset `Blorek.1.0.11.apk`.
- Дизайн с настраиваемым фоном (30/12/2026): добавлены `FondoAnimado.kt` (`Choreographer`+`Canvas`, режимы `clasico`/`estrellas`/`nieve`/`aurora`/`burbujas`, honors reduced motion), настройки `Ajustes.fondo`/`fondoIntensidad` и `ic_fondo.xml`; кнопка `botonFondo` в `ActividadPrincipal`, селектор и ползунок в `ActividadAjustes`, полупрозрачные карточки и новые атрибуты тем, строки `fondo_*` в 8 локалях; также исправлен адаптер `ActividadPerfiles`. Проверено `aapt2 compile`/`link` (`RES_OK`) и полная компиляция Kotlin 2.0.21 (`KOTLIN_OK`); сборка APK не запускалась.
- Нижняя навигация и переключатели (30/12/2026): добавлены `nav_inferior.xml` и `Navegacion.kt` с тремя вкладками — защита (`ActividadPrincipal`), настройки блокировки (`ActividadBloqueo : ActividadAjustes`) и настройки приложения; убрана старая карточка/ключ настройки Navigation Bar; все `CheckBox` в настройках и списке приложений заменены на `Switch`, `Pantalla.adaptar` учитывает нижнюю панель и системные отступы; переведены все 273 строки в `ru/es/de/fr/uk/zh`, добавлена белорусская локаль `values-be` и пункт «Беларуская» в выборе языка. Проверено: полный аудит локалей (0 missing/extra/format), `aapt2 compile`/`link` (`RES_OK`) и компиляция Kotlin 2.0.21 (`KOTLIN_OK`); сборка APK не запускалась.
- Поправка по языку (30/12/2026): по уточнению пользователя белорусская локаль была добавлена случайно из-за голосового ввода; `values-be` и пункт «Беларуская» удалены, остались 7 локалей (`ru/es/de/fr/uk/zh` + базовый английский).
- Сборка после навигации (30/12/2026): сборка успешна (6m17s), debug APK `app/build/outputs/apk/debug/app-debug.apk`, `com.ejemplo.blorek` 1.0.11 (versionCode 11), 2 984 491 байт, SHA-256 `7bb5964b8bfe6051ed3dc755023d697181c868d76a67406ef437b45deb3ba544`; в APK локали `de/es/fr/ru/uk/zh` без `be`; без публикации.
- Навигационная панель «жидкое стекло» (30/12/2026): откатили ошибочный фоновый режим `FONDO_LIQUIDO`/`fondo_liquido`/`GotasLiquida` из `FondoAnimado.kt`, `Ajustes.kt` и всех локалей; старые сохранённые значения фона `liquido` теперь сбрасываются на `estrellas`. `nav_inferior.xml` переделана в плавающую скруглённую панель (`navInferior`/`navContenedor`/`navGlass`/`navTabs`), добавлен `BarraNavGlass.kt` со стилями `liquido`/`cristal`/`negro`/`tema`, скользящей активной каплей, растяжением/overshoot, интерполяцией цветов и ripple/scale-откликом; `Navegacion.kt` анимирует переход между вкладками, `Pantalla.kt` больше не добавляет верхний inset нижней панели. В `seccionApariencia` добавлен выбор стиля панели (живое переключение без пересоздания), ключи `nav_estilo_*` в 7 локалях (теперь 279 строк). Проверено: `aapt2 compile`/`link` (`RES_OK`), полная компиляция Kotlin 2.0.21 (`KOTLIN_OK`), аудит локалей 7×279 без дублей; сборка APK не запускалась.
- Сборка «жидкой» навигации (30/12/2026): сборка успешна (6m29s), debug APK `app/build/outputs/apk/debug/app-debug.apk`, `com.ejemplo.blorek` 1.0.11 (versionCode 11), 2 987 063 байт, SHA-256 `9630d8c3f38c879544b5c4ce93c61697279d246f0c879533f7312c17a92424bb`; без публикации.
- Исправление навигации (30/12/2026): по жалобе на плохой вид при нажатии и лаги/странности при переключении вкладок убрана анимация «переезда» капли между Activity (новая вкладка сразу выделяется корректно), удалены ripple и масштабирование всей вкладки; остался лёгкий scale иконки при нажатии, `Navegacion.kt` больше не хранит глобальный аниматор. В режиме настроек защиты пропускается настройка скрытых секций оформления, фона, языка и «О приложении». Проверено `aapt2 compile`/`link` (`RES_OK`) и компиляция Kotlin 2.0.21 (`KOTLIN_OK`); APK не собиралась.
- Дополнительный аудит навигации (30/12/2026): найдено и исправлено перекрытие вкладок стеклом (`navGlass` с elevation 8dp рисовался поверх `navTabs`, теперь у `navTabs` elevation 9dp); для стиля `negro` добавлены светлые неактивные и контрастные активные цвета, для светлых стилей активный акцент затемняется до контраста ≥4.5; смена стиля теперь одновременно плавно меняет цвета иконок/текста, корректно перенацеливается при быстром переключении и обновляется в `ActividadPrincipal.onResume` после возврата из настроек; подписи вкладок автоматически уменьшаются при крупном шрифте; на широких экранах панель ограничена той же шириной 680dp, что и контент. Проверено: `aapt2 compile`/`link` (`RES_OK`), Kotlin 2.0.21 без предупреждений (`KOTLIN_OK`), локали 7×279 без пропусков/дублей, `git diff --check` без ошибок.
- Сборка после аудита навигации (30/12/2026): сборка успешна (6m14s), debug APK `app/build/outputs/apk/debug/app-debug.apk`, `com.ejemplo.blorek` 1.0.11 (versionCode 11), 2 987 143 байт, SHA-256 `1e179686fb55888b405ca2de9de9526ccfb6793b173bc7c3a3b08ebdf7f7e1`; в APK локали `de/es/fr/ru/uk/zh`; без публикации.
- Прозрачность и плавный переход вкладок (30/12/2026): в `BarraNavGlass.kt` немного повышена непрозрачность всех стилей и добавлен позиционный `animPosicion`/`animarPosicionHasta`; `Navegacion.kt` передаёт предыдущую вкладку через Intent extra, после layout плавно переезжает каплей и меняет цвета иконок/подписей за 320 мс, обрабатывает `onNewIntent` в `ActividadPrincipal` и сохраняет переход при `recreate()` из-за смены темы/языка; `ActividadAjustes` получила `onResume` с запуском перехода, в `ActividadPrincipal.onResume` смена стиля теперь анимируется. Проверено: `aapt2 compile`/`link` (`RES_OK`), компиляция Kotlin 2.0.21 (`KOTLIN_OK`), локали 7×279 без пропусков/дублей, `git diff --check` без ошибок; APK не собиралась.
- Сборка с плавной навигацией (30/12/2026): сборка успешна (6m2s), debug APK `app/build/outputs/apk/debug/app-debug.apk`, `com.ejemplo.blorek` 1.0.11 (versionCode 11), 3 003 527 байт, SHA-256 `c4a0aaec421419c078456193c4fdf2083d4aaf00f75b569111eb8ffdbbab0331`; без публикации.
- Плавный переход в обе стороны (30/12/2026): по жалобе, что из настроек приложения в настройки блокировки капля перескакивает без плавности, запуск анимации перенесён на следующий кадр после первой отрисовки (`postOnAnimation`), чтобы тяжёлый первый кадр Blocking не съедал время анимации; в `ActividadAjustes` добавлен `onNewIntent` с `setIntent` и повторным запуском перехода. Проверено компиляцией Kotlin 2.0.21 (`KOTLIN_OK`) и `git diff --check`; APK не собиралась.
- Сборка с плавным переходом в обе стороны (30/12/2026): сборка успешна (5m19s), debug APK `app/build/outputs/apk/debug/app-debug.apk`, `com.ejemplo.blorek` 1.0.11 (versionCode 11), 3 003 527 байт, SHA-256 `ae9c5678e1f63c1c2ec3e94e9ff6e91e55c4ef70b2c629d64a8375c346d9e2e3`; без публикации.
- Исправление залипания вкладки и новая кнопка (31/12/2026): найдена причина «индикатор остаётся на старой вкладке» — `OnPreDrawListener` снимался с `ViewTreeObserver`, полученного до привязки окна; после merge он оказывался мёртвым, слушатель оставался на реальном observer и перезапускал анимацию каждый кадр. Теперь снятие идёт через актуальный `barra.viewTreeObserver`, есть защита от повторного запуска и `transicionesPendientes`. Главная кнопка `botonPrincipal` заменена на кастомный `BotonEncendido` (градиент, свечение, глянец, иконка питания, плавное нажатие, адаптивный размер текста, состояние `encendido`); высота увеличена до 64/58/70dp. Проверено `aapt2 compile`/`link` (`RES_OK`), Kotlin 2.0.21 (`KOTLIN_OK`), `git diff --check`; APK не собиралась. Пользователь приложил картинку, но модель её не видит — если это референс кнопки, попросить описать.
- Сборка после исправления вкладки и новой кнопки (31/12/2026): сборка успешна (6m6s), debug APK `app/build/outputs/apk/debug/app-debug.apk`, `com.ejemplo.blorek` 1.0.11 (versionCode 11), 3 003 535 байт, SHA-256 `3f30b2fd4380e9518b56e54ae05189353461274ad76414b251436fe4b2957542`; без публикации.
- Плавность навигации и доработка кнопки (31/12/2026): в `BarraNavGlass` шейдеры фона и индикатора закешированы (раньше `LinearGradient`/`RadialGradient` создавались каждый кадр, из-за чего были аллокации и микрофризы), для индикатора используется локальная матрица, убраны аллокации `RectF` в цикле halo. В `ActividadAjustes.onCreate` настраиваются только секции текущего экрана (настройки или блокировка), а не скрытые. `BotonEncendido` получил более сочный градиент, светящуюся круглую подложку под иконкой питания, тень текста; состояние `encendido` усиливает свечение. Проверено `aapt2 compile`/`link` (`RES_OK`), Kotlin 2.0.21 (`KOTLIN_OK`), `git diff --check`; APK не собиралась. Картинку пользователя модель по-прежнему не видит.
- Фиолетовый акцент и квадратная кнопка включения (31/12/2026): по описанию пользователя `BotonEncendido` переделана из широкой pill-кнопки в крупную квадратную скруглённую подложку с большой круглой кнопкой питания (круг + линия сверху), фиолетовым свечением/градиентом и короткой подписью под кругом; состояние `encendido` усиливает свечение и меняет цвет иконки/подписи. Из главной карточки убраны длинный `estadoDetalle` и поле в `ActividadPrincipal`, оставлена компактная строка статуса; размеры кнопки `lado_boton_principal` 232/216/280dp. Добавлен фиолетовый акцент (`violeta`/`violeta_claro`, темы `Tema.Blorek.Claro.Violeta`/`Oscuro.Violeta`), он выбран по умолчанию в `Ajustes.acento`, добавлен вариант в настройках и строки `acento_violeta` в 7 локалях. Проверено: `aapt2 compile`/`link` (`RES_OK`), Kotlin 2.0.21 (`KOTLIN_OK`), `git diff --check`; APK не собиралась.
- Сборка с фиолетовой кнопкой (31/12/2026): сборка успешна (6m2s), debug APK `app/build/outputs/apk/debug/app-debug.apk`, `com.ejemplo.blorek` 1.0.11 (versionCode 11), 3 004 135 байт, SHA-256 `0834a51d75ca91054c12c54a39ec8bb2431c6797085ee1900c466d509de1ff27`; без публикации.
- Одна подложка под круглой кнопкой (31/12/2026): по уточнению пользователя убраны внешний halo и круглая светящаяся подушка вокруг кнопки питания; осталась одна квадратная скруглённая подложка, её градиент и рамка теперь окрашиваются выбранным акцентом (`blorekAcento`/`blorekAcentoClaro`), круг и иконка сохранены. Проверено `aapt2 compile`/`link` (`RES_OK`), Kotlin 2.0.21 (`KOTLIN_OK`), `git diff --check`; APK не собиралась.
- Сборка с одной подложкой кнопки (31/12/2026): сборка успешна (5m35s), debug APK `app/build/outputs/apk/debug/app-debug.apk`, `com.ejemplo.blorek` 1.0.11 (versionCode 11), 3 004 135 байт, SHA-256 `0b88aa2a75cbf9875d8217ef3cd1a480d89f27fd13734797d2ba35416394d8a8`; без публикации.
- Сборка круглой кнопки (31/12/2026): в `BotonEncendido.kt` исправлены Kotlin-операторы `and`/`or` в `conAlfa`; сборка успешна (4m39s), debug APK `app/build/outputs/apk/debug/app-debug.apk`, `com.ejemplo.blorek` 1.0.11 (versionCode 11), 3 004 975 байт, SHA-256 `7c5c3683831a53108356e9cb53b6e08e58932e5e80925b83ef3d8f8cef72640b`; без публикации.
- Исправление «Пакет недействителен (например, повреждён)» (31/12/2026): APK из ручной/скриптовой сборки с Rust-ядром имел `extractNativeLibs=false`, но `lib/*/libblorek_core.so` и `resources.arsc` были Stored без выравнивания (не 4096/4 байта), `zipalign` в Linux не запускается (нужен /lib64/ld-linux-x86-64.so.2). Сделан выровненный APK `Blorek-1.0.11-ispravlen.apk` (данные .so и resources.arsc по 4096, пересобран zip на Python, подписан `apksigner` ключом `CN=Blorek`, v2/v3; 3 025 927 байт, SHA-256 `930652f6225e99d6732da707204223b377ad2ab4456daa5c349148db9248deaf`), проверен `apksigner verify`; при следующих сборках с нативными библиотеками выравнивать APK перед подписью.
- Повторная жалоба на установку (31/12/2026): `adjuntos/Newblorek-updated__1_.apk` (сборка 11:06, подпись Android Debug) снова не выровнена: `lib/*/libblorek_core.so` Stored со смещением не кратно 4096 при `extractNativeLibs=false`, поэтому Android снова пишет «пакет недействителен». Штатный вывод Hefesto `app/build/outputs/apk/debug/app-debug.apk` выровнен корректно (`.so` по 4096, `resources.arsc` по 4) и подписан `CN=Blorek`; выровненная пересборка — `Blorek-1.0.11-ispravlen.apk`. Готовое решение для пользователя: устанавливать из корня проекта через «Файлы», а не из чата.
- Защита от невыровненных сборок (31/12/2026): `adjuntos/Newblorek-updated__2_.apk` снова без выравнивания `.so` (сборка не через AGP). В `app/src/main/AndroidManifest.xml` в `<application>` добавлен `android:extractNativeLibs="true"`, чтобы будущие APK с нативными библиотеками не зависели от 4096-выравнивания; существующий выровненный APK — `Blorek-1.0.11-ispravlen.apk`.
- Прокрутка под навигацией и удаление Material You (31/12/2026): по примеру из `Newblorek-updated__8_.apk` в `actividad_principal.xml` и `actividad_ajustes.xml` `include` навигации вынесен из вертикального `LinearLayout` в корневой `FrameLayout` с `layout_gravity="bottom"`, у `ScrollView` включён `clipToPadding=false`, у `contenidoPantalla` `paddingBottom="96dp"`; в `nav_inferior.xml` отступы уменьшены до 10/6/10/8dp. В `Pantalla.kt` `limitarAncho` сохраняет вертикальную гравитацию для `FrameLayout.LayoutParams`, чтобы панель оставалась внизу на широких экранах. Вариант Material You убран: удалены `acentoMaterial` из `ActividadAjustes.kt` и `actividad_ajustes.xml`, темы `Tema.Blorek.*.Material`, палитра `material_*` (включая `values-v31/colores.xml`), строки `acento_material` в 7 локалях; сохранённое значение `material` в `Ajustes.acento` сбрасывается на `violeta`. README и fastlane-описания обновлены. Проверено: `aapt2 compile`/`link` (`RES_OK`), компиляция изменённых файлов Kotlin 2.0.21 (`KOTLIN_OK`), локали 7×281 без пропусков/дублей, `git diff --check`; APK не собиралась.
- Сборка с прокруткой под навигацией (31/12/2026): сборка успешна (5m43s), debug APK `app/build/outputs/apk/debug/app-debug.apk`, `com.ejemplo.blorek` 1.0.11 (versionCode 11), 1 953 279 байт, SHA-256 `ba3eaf0a6dbf8cc3b46fe6b6ad3ef46314ddfbbd70801f1622a0f659a131e250`; подписан `CN=Blorek` (v2), без публикации.
- Последняя сборка в корне (31/12/2026): свежий APK из `app/build/outputs/apk/debug/app-debug.apk` (SHA-256 `ba3eaf0a...`) скопирован в `Blorek.1.0.11.apk` для установки через «Файлы»; старый `Blorek-1.0.11-ispravlen.apk` оставлен.
- Подписи antigravity и нашей сборки (31/12/2026): `adjuntos/blorek-updated__4_.apk` (и `Newblorek-updated__8*`) подписаны ключом `CN=Android Debug` SHA-256 `1c9c53af...`, а наш `Blorek.1.0.11.apk` — `CN=Blorek` SHA-256 `fa7136ae...`; поверх antigravity-версии наш APK не установится без удаления старой версии.
- Версия antigravity с переводом (31/12/2026): перенесены изменения главной из antigravity-APK — кнопка `lado_boton_principal` 156dp (216/280 для sw320/sw600), отступ 20dp, крупный статус `estadoGrande` и подсказка `pistaEstado` под кнопкой; статус берётся из существующих `estado_*`, подсказки `pista_encender`/`pista_apagar`/`pista_abrir_dns` добавлены во все 7 локалей (теперь 284 строки, без пропусков). В `nav_inferior.xml` явно прозрачный фон; прокрутка под панелью в блокировке/настройках и удаление Material You сохранены. Сборка успешна (5m45s), APK 1 954 795 байт, SHA-256 `76b08c9c653c24f3c57c238f3012508aaa7a06388d6fef7fde6914a4b2ed1352`, скопирован в `Blorek.1.0.11.apk`.
- Ротационная подпись 1.0.11 (31/12/2026): собрана свежая lineage `/tmp/rotation-blo.lin` из debug-ключа `androiddebugkey` (SHA-256 `e7fc063a...`, для API 26–27) и release-ключа `blorek` (SHA-256 `fa7136ae...`, для API 28+), `--rotation-min-sdk-version 28`, v1=false/v2=true/v3=true/v4=false; `Blorek.1.0.11.apk` переподписан, SHA-256 `e626ad8bd0a751e2ea03b44c9df859809f14fb454d313e959bd8faf3ef1d69f8` (1 961 507 байт), проверено `apksigner verify` для API 26–27 (Android Debug) и API 28+ (CN=Blorek). Старый `/tmp/rotation.lin` не использовать — в нём другой старый сертификат.
- Точная синхронизация с antigravity (31/12/2026): восстановлены `BotonEncendido.onDraw` (простой круг + иконка питания), `BarraNavGlass.onDraw` (старая glass-отрисовка без `dibujarEstilo`), `Ajustes.acento` (default `"violeta"`), `Ajustes.estilo("material")`, Material You (`acentoMaterial`, цвета `material_*`, темы `Tema.Blorek.*.Material`), `Pantalla.limitarAncho`, `Notificaciones`; главная без `estadoGrande`/`pistaEstado`; в `actividad_ajustes.xml` include навигации возвращён внутрь вертикального `LinearLayout` после `ScrollView`, без `clipToPadding`, с `paddingBottom=@dimen/margen_inferior`, `acentoMaterial` и скрытой секцией стиля. Сверено с эталоном: таблица ресурсов совпадает полностью (3139 строк), XML `actividad_principal` и `actividad_ajustes` совпадают по структуре/атрибутам, DEX 175 из 178 классов совпадает; оставшиеся 3 (`ActividadPrincipal`, `BarraNavGlass`, `BotonEncendido`) отличаются только порядком загрузки полей/регистрами при той же логике. Сборка успешна (3m39s), `Blorek.1.0.11.apk` переподписан ротационно, SHA-256 `8ac67c34725acdd2e8ce4a826dfc4a5c84096c3de10e2db647346d3f4686757d` (1 961 507 байт); проверено: API 26–27 — Android Debug `e7fc063a...` (v2), API 28+ — `CN=Blorek` `fa7136ae...` (v3), v1/v3.1/v4 выключены.
- Возврат правок после antigravity (31/12/2026): убран Material You из выбора акцента (`acentoMaterial` из `ActividadAjustes.kt`/layout, `acento_material` из 7 локалей, темы `Tema.Blorek.*.Material`, цвета `material_*`, удалён `values-v31/colores.xml`; `Ajustes.acento` сводит неизвестное и `material` к `violeta`); в `actividad_ajustes.xml` include навигации снова поверх `ScrollView` в корневом `FrameLayout` с `layout_gravity="bottom"`, `clipToPadding=false` и `paddingBottom="96dp"`, как в главной, чтобы в настройках и блокировке контент прокручивался под панелью и не было пустой вырезанной полосы. Проверено: XML валиден, `git diff --check` без ошибок; APK не собиралась.
- Источники блоклистов без описаний (31/12/2026): из `configurarFuentes()` убраны строки статуса под каждым переключателем, из `DescargadorListas.Fuente` удалено поле `descripcionRes`, из всех 7 локалей удалены `fuente_*_desc` и `fuente_estado_*` (по 9 строк на локаль); в разделе остались только названия источников с переключателями. XML валиден, `git diff --check` без ошибок; APK не собиралась.
- Сборка с правками (31/12/2026): APK собран после удаления Material You, исправления нижней панели и очистки источников блоклистов (Gradle 6m07s, успешно); `app-debug.apk` 1 946 819 байт переподписан ротационно через `/opt/android-sdk/build-tools/36.0.0/apksigner` (в PATH `apksigner` отсутствует) с `/tmp/rotation-blo.lin`; `Blorek.1.0.11.apk` 1 953 315 байт, SHA-256 `2372f658acec1562686d20862ce19d0e852c950b111f8e9b8ba0275f24e4275b`; проверено: API 26–27 — Android Debug `e7fc063a...` (v2), API 28+ — CN=Blorek `fa7136ae...` (v3).
- Анимация кнопки и переводы (31/12/2026): `BotonEncendido` теперь рисует внутри круга 28 частиц «рекламы/мусора» (баннеры, скрапы, крестики), при включении появляется звезда и мусор затягивается в неё по спирали, при выключении звезда взрывается и мусор расходится обратно; анимация через `postOnAnimation`, останавливается вне окна; значок питания остался сверху. Размер кнопки уменьшен: 132dp (sw320), 168dp (sw600), 108dp (default). Уведомления: цвет изменён на синий `#2F6BFF`, добавлены `setColorized(true)` и `lightColor` канала. Локализация: единственные захардкоженные русские строки в `actividad_principal.xml` заменены на `principal_estado_off`/`principal_pista_encender`, добавлены все 7 локалей (по 274 ключа). XML валиден, `git diff --check` без ошибок; APK не собиралась.
- Сборка с анимацией кнопки (31/12/2026): сборка успешна (6m08s), debug APK `app/build/outputs/apk/debug/app-debug.apk` 1 950 091 байт; переподписан ротационно через `/opt/android-sdk/build-tools/36.0.0/apksigner` с `/tmp/rotation-blo.lin`; `Blorek.1.0.11.apk` 1 957 411 байт, SHA-256 `78d5a74b1f05405647901415f9f4da5cfc1b7803bfa62852f69ccec25d703e66`; проверено: API 26–27 — Android Debug `e7fc063a...` (v2), API 28+ — CN=Blorek `fa7136ae...` (v3).
- Возврат кнопки (31/12/2026): по просьбе пользователя `BotonEncendido.kt` и размеры `lado_boton_principal` (156/216/280dp) возвращены к версии из точки `c6d1952` до анимации мусора/звезды; синие уведомления и переводы оставлены. APK не собиралась.
- C++-ядро (31/12/2026): в `app/src/main/cpp` добавлены `nucleo.h`, `nucleo.cpp`, `jni.cpp` и `CMakeLists.txt`; на C++ перенесены DNS wire format (`leerConsulta`, `respuestaBloqueada`, `respuestaError`, `respuestaTruncada`, `ttlMinimo`, `conId`) и IP CIDR-матчинг (`RangosIp`), без STL и исключений (собственные `Buffer`, `malloc/realloc`, `pthread_mutex_t`). Добавлен `NucleoCpp.kt` с загрузкой `libblorek_cpp` и fallback; `PaqueteDns`, `CacheDns.conId` и `BloqueadorIp` переключены на `NucleoCpp`, DNS/IP-методы и JNI-обёртки удалены из `NucleoRust.kt`/Rust, модули `dns.rs` и `ip.rs` удалены. `libblorek_cpp.so` собраны под 4 ABI через `/opt/blorek-ndk` (arm64 19 008, armv7 16 248, x86 18 264, x86_64 18 104 байт; LOAD 0x4000). Rust пересобран официальным 1.75.0 (`cargo test` 6/6) для 4 ABI (arm64 503 472, armv7 348 460, x86 516 052, x86_64 489 248 байт; LOAD 0x4000, JNI-символы только rules/cache). Проверено: host-тест C++ (`OK`), полная компиляция Kotlin 2.0.21 (`exit=0`), `git diff --check`; APK не собиралась.
- Сборка APK с C++-ядром (31/12/2026): сборка успешна (5m56s), `app/build/outputs/apk/debug/app-debug.apk` 1 954 516 байт; в APK все 4 ABI с `libblorek_core.so` и `libblorek_cpp.so`; переподписан ротационно через `apksigner` с `--next-signer` между debug- и release-ключами (без него ошибка «v2 signing enabled but the oldest signer… missing») и `/tmp/rotation-blo.lin`; `Blorek.1.0.11.apk` 1 961 804 байт, SHA-256 `7fee53480cacbbab5a2fa24bc7ec882cb96825b90f926893376ddb706b94a3e5`; проверено: API 26–27 — Android Debug `e7fc063a...` (v2), API 28+ — CN=Blorek `fa7136ae...` (v2/v3, v3.1/v4 off), `apksigner verify` — Verifies.
- Publicación 1.1.0 (31/12/2026): `versionCode 12`, `versionName "1.1.0"`, политика конфиденциальности обновлена до 1.1.0, добавлены `fastlane/.../changelogs/12.txt` (en-US, ru-RU), восстановлен и обновлён `README.ru.md`; сборка успешна (4m18s), `Blorek.1.1.0.apk` 1 961 804 байт, SHA-256 `a266845ffb22c7a26b90f4492cdb5fdfda6a79eeb0d2e1951a724b62a993fc71`; подпись ротационная (API 26–27 — Android Debug `e7fc063a...`, API 28+ — CN=Blorek `fa7136ae...`, v2/v3, v3.1/v4 off); commit `2e85840`, tag `v1.1.0`, GitHub release https://github.com/yusibovismail803-glitch/Blorek/releases/tag/v1.1.0 с ассетом `Blorek.1.1.0.apk`.
- Статус защиты и диагностика (31/12/2026): на главном экране нижние строки `principalEstado`/`principalPista` теперь синхронизированы с состоянием (включено/выключено/пауза/root) и подсказкой «Нажмите, чтобы отключить»/«Нажмите, чтобы включить»; в русском и украинском `estado_off` и `principal_estado_off` заменены на «Защита не включена»/«Захист не увімкнено», во все 7 локалей добавлена строка `principal_pista_apagar` (теперь 275 строк). Карточка диагностики удалена с главного экрана, поле и обработчик `botonDiagnostico` убраны из `ActividadPrincipal`, `botonPerfiles` вынесена в отдельную карточку; диагностика осталась только в настройках блокировки (`seccionDiagnostico` в `ActividadAjustes`/`ActividadBloqueo`). Проверено: XML валиден, локали 7×275 без пропусков/дублей, `aapt2 compile --dir app/src/main/res` успешно (52 файла), `git diff --check`; APK не собиралась.
- Кнопка «Профили» убрана (31/12/2026): с главного экрана удалена карточка с `botonPerfiles`, из `ActividadPrincipal` убраны поле, привязка и обработчик перехода в `ActividadPerfiles`; сам экран профилей и строки оставлены. Проверено: XML валиден, `aapt2 compile` успешно, `git diff --check`; APK не собиралась.
- Publicación 1.1.1 (31/12/2026): `versionCode 13`, `versionName "1.1.1"`, политика конфиденциальности и fastlane-changelogs 13 (en-US/ru-RU) обновлены; сборка успешна (7m01s), `app/build/outputs/apk/debug/app-debug.apk` 1 954 508 байт; подписан ротационно через `/opt/android-sdk/build-tools/36.0.0/apksigner` с `/tmp/rotation-blo.lin` и `--next-signer` (API 26–27 — Android Debug `e7fc063a...` v2, API 28+ — CN=Blorek `fa7136ae...` v3, v1/v3.1/v4 off); `Blorek.1.1.1.apk` 1 961 804 байт, SHA-256 `41f106a0c717150e0b671497c98ea3fc5a96d051b913533171757f9b50490dcb`; `apksigner verify --print-certs` подтвердил подписи; commit `0ec56c2`, tag `v1.1.1`, GitHub release https://github.com/yusibovismail803-glitch/Blorek/releases/tag/v1.1.1 с ассетом `Blorek.1.1.1.apk`.
