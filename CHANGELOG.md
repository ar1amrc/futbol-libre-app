# Changelog

Todos los cambios relevantes de **Fútbol en Casa** se documentan en este archivo siguiendo el formato [Keep a Changelog](https://keepachangelog.com/es-ES/1.0.0/).

## [1.5.0] - 2026-12-20 — Espejos remotos desde GitHub, comprobación automática y futbolvivo.tv Principal

### Añadido
- Catálogo fuente `app/src/main/assets/mirrors.txt` con 25 direcciones HTTPS y carga defensiva en `data/MirrorsLoader.kt` (con `MirrorSelector.BUILT_IN_MIRRORS` como respaldo).
- Lógica pura en `domain/MirrorCatalogManager.kt` (`MirrorCatalogManagerTest`) y `domain/MirrorHealthEvaluator.kt` (`MirrorHealthEvaluatorTest`) para validación remota segura (`<= 64 KB`, anti-HTML), mezcla de catálogo base/remoto + propias + ocultas (`>= 1` siempre visible), clasificación HTTP/red (`2xx/403/405/429` vivas; `404/410/5xx/NXDOMAIN/SSL` caídas), filtrado de redirecciones contra `AdBlocklist` y `RequestFilter.isKnownAdUrlPattern`, y protección con WARP desconectado (no oculta timeouts ni oculta nada si falla `> 50 %`).
- Sincronización remota desde `raw.githubusercontent.com` (`data/RemoteMirrorsClient.kt`, lista blanca `ALLOWED_GITHUB_HOSTS`, sin *rate limit* de API REST) y escáner paralelo (`data/MirrorHealthChecker.kt`, 4 hilos, máx. 3 saltos HTTPS, timeouts `5 s`/`6 s`) integrados en `data/MirrorRepository.kt` con caché atómica `remote_mirrors.txt`.
- Segunda fila D-pad en **Direcciones y ajustes** (`activity_settings.xml`, `SettingsActivity.kt`) con **Comprobar direcciones**, **Actualizar desde GitHub** y **Restaurar lista**, subtítulo con conteo/estado y mantenimiento automático cada `24 h` en segundo plano desde `MainActivity.kt` (cambio automático si cae la dirección activa en pantalla de error).
- Script `scripts/check_mirrors.py` (stdlib Python 3, `--dry-run`, salvaguarda `< 3`) y workflow diario/manual `.github/workflows/update-mirrors.yml` (`06:00 UTC`, commit `[skip ci]` solo si cambia `mirrors.txt`).

### Cambiado
- Dirección **Principal** cambiada a `https://futbolvivo.tv/` (`UrlValidator.DEFAULT_HOME_URL`, `app/src/main/assets/mirrors.txt`, `MirrorSelector.BUILT_IN_MIRRORS`, `RequestFilter.DEFAULT_ALLOWED_MIRROR_HOSTS` y `docs/constitution.md`); `https://tarjetaroja.pics/` pasa a **Alternativa 1**.
- Versión actualizada a **`1.5.0`** (`versionCode = 12`) en `app/build.gradle.kts`.

## [1.4.1] - 2026-12-12 — Auto-actualización resiliente sin rate-limit de API GitHub

### Añadido
- Respaldo sin límite de cuota REST en `GitHubUpdateClient.fetchLatestReleaseFromWebRedirect` (`HEAD` sin redirecciones automáticas sobre `https://github.com/ar1amrc/futbol-libre-app/releases/latest`) junto con los helpers puros `UpdateChecker.parseReleaseTagFromRedirectUrl` y `UpdateChecker.buildFallbackRelease` (`UpdateCheckerTest`) manteniendo la lista blanca `ALLOWED_GITHUB_HOSTS` y la verificación `SHA-256`.
- Cola diferida `deferredAutoUpdate` y método `showDeferredUpdateIfReady()` en `ui/UpdateFlowController.kt` conectados al cierre del menú rápido, modal de redirección/enlace, salida de pantalla completa y `onResume()` en `MainActivity.kt`.

### Corregido y cambiado
- Habilitación del aviso automático de actualización cuando `errorOverlay` está visible (`UpdateChecker.shouldShowAutoPrompt`).
- Ampliación de `readTimeout` en la descarga del APK a `25_000 ms` (`DOWNLOAD_READ_TIMEOUT_MS`) en `GitHubUpdateClient.downloadAndVerifyApk`.
- Versión actualizada a **`1.4.1`** (`versionCode = 11`) en `app/build.gradle.kts`.

## [1.4.0] - 2026-12-12 — Fixes de vídeo en modales Fire TV, anti-popups, watchdog y 25 espejos activos

### Añadido
- Política pura en `domain/ExternalWindowPromptPolicy.kt` (`ExternalWindowPromptPolicyTest`) y filtro `RequestFilter.isEligibleExternalLinkCandidate` para ofrecer el modal TV Opción A tras doble intento manual en `<= 12 s` hacia enlaces externos legítimos no listados (**Abrir y permitir**, **Bloquear** o **Cerrar**).
- Neutralizador DOM/JS `web/AdOverlayNeutralizerScript.kt` con `MutationObserver` para ocultar capas transparentes `position: fixed/absolute` de alto `z-index` (`invoke_layer`), tarjetas flotantes publicitarias (`"1 new message"`, enlaces `_blank` a publicidad) y bloquear `window.open` hacia URLs publicitarias.
- Watchdog de arranque de carga (`10 s`) con barra de progreso inmediata en `MainActivity` para detectar bloqueos TCP silenciosos sin WARP y abrir la pantalla de error con acceso directo a **Activar túnel WARP**, **Probar otra dirección** y **Reintentar**.
- Catálogo predefinido actualizado y validado a **25 espejos activos** (`MirrorSelector`, `RequestFilter.DEFAULT_ALLOWED_MIRROR_HOSTS`, `docs/constitution.md`): se establecen `https://tarjetaroja.pics/` como **Principal**, se eliminan los 2 dominios caídos (`futbol-libre.cam` y `futbol-libre.app/futbollibre`) y se añaden los 10 destinos de redirección activos junto con `vivogol.space`.
- Ampliación de `assets/ad_blocklist.txt` con 27 nuevos dominios popunder/cargadores detectados en Fire TV y 15 firmas genéricas en `RequestFilter.AD_URL_SIGNATURES` (`sub3=invoke_layer`, `/jump/next.php`, `click?trvid=`, `/q3yj0q0s`, `&scrwidth=`, `/aclib.js`, `/script/suurl`, `js_build=iclick`, `/pixel/ase`, `/ut/hb.php`, `?uido=`, `&uido=`, `/invoke.js`, `/sfp.js`).

### Corregido y cambiado
- Unión aditiva (`embebida + remota válida + personalizada`) en `BlocklistManager.buildEffectiveBlocklist` (`BlocklistManagerTest`) y `BlocklistRepository`, evitando que la caché remota anule los nuevos bloqueos incluidos en el APK.
- Corrección completa de reproducción en modales de vídeo y pantalla completa en Fire TV (`web/TvLayoutStyleScript.kt`, `web/FullscreenScript.kt`, `ui/MainActivity.kt`): transparencia sobre `iframe`/`body`/`html`, eliminación temporal de `border-radius`/`box-shadow`/`clip-path`/`overflow: hidden`, ocultación temporal (`visibility: hidden`) de elementos hermanos fuera del modal abierto, bloqueo/restauración instantánea del scroll (incluidos contenedores internos), realineación recursiva de `SurfaceView`, preservación de `webView.visibility = View.VISIBLE` en fullscreen Fire TV y omisión de `requestFullscreen()` cuando el `iframe` ya ocupa `>= 92 %` del viewport.
- Versión actualizada a **`1.4.0`** (`versionCode = 10`) en `app/build.gradle.kts`.

## [1.3.0] - 2026-12-02 — Redirecciones de espejos dinámicos y confirmación en el visor

### Añadido
- Política pura en `domain/MirrorRedirectPolicy.kt` (`MirrorRedirectPolicyTest`) y extensión de `RequestFilter` (`decideMirrorEntryRedirect`, `sessionAllowedHosts`: `allowSessionHost`, `revokeSessionHost`, `clearSessionAllowedHosts`, `RequestFilterTest`) para seguir redirecciones iniciales de espejos dinámicos hasta un máximo de `3` saltos seguros (`https://` y fuera de `ad_blocklist.txt`) y autorizar temporalmente el destino durante la sesión.
- Seguimiento acotado de redirecciones de entrada en `web/TvWebViewClient.kt` desde `prepareLoad(..., allowEntryRedirect = true)` con notificación `onMirrorRedirectLoaded` al completar la carga.
- Modal TV manejable con D-pad (`redirectConfirmOverlay` en `activity_main.xml`, `strings.xml` y `MainActivity.kt`) tras `3000 ms` en la web redirigida con las acciones **Agregar a direcciones** (guarda URL raíz en `MirrorRepository`), **Bloquear** (añade a `BlocklistRepository`, revoca permiso de sesión y sale a la dirección Principal) y **Cerrar** / *Atrás* (mantiene la sesión sin modificar listas).

### Cambiado
- Versión actualizada a **`1.3.0`** (`versionCode = 9`) en `app/build.gradle.kts`.

## [1.2.0] - 2026-12-02 — Ventanas del mismo dominio, 16 espejos predefinidos y ajustes WARP/TV

### Añadido
- Apertura segura dentro del visor principal para enlaces que solicitan nueva ventana (`target="_blank"` / `window.open`) con gesto explícito del usuario (`TvWebChromeClient` con `WebView` temporal de transporte aislado sin JS y timeout de `2000 ms` + `MainActivity`), filtrada mediante `RequestFilter.decideNewWindow` y `UrlValidator.extractSiteRoot` / `isSameSite` cuando el destino es `https://`, no está bloqueado y pertenece al mismo dominio raíz o a un host de espejo permitido (p. ej. `futbolvivo.tv` → `vivogoal.space`).
- Ampliación del catálogo de direcciones predefinidas (`MirrorSelector`, `RequestFilter.DEFAULT_ALLOWED_MIRROR_HOSTS` y `docs/constitution.md`) a 16 sitios con `https://futbol-libre.cam/` como **Principal**, las 12 nuevas alternativas, `https://futbol-libre.app/futbollibre` (`Alternativa 14`) y `https://vivogoal.space/` (`Alternativa 15`), normalizando `www.` en los hosts permitidos.
- Script DOM/CSS `web/TvLayoutStyleScript.kt` para corregir el solapamiento de la barra superior de controles sobre la cabecera en pantalla no completa.
- Ampliación de la lista integrada `assets/ad_blocklist.txt` con 42 dominios adicionales de VAST, pre-roll de vídeo y overlays publicitarios.

### Corregido y cambiado
- Arranque secuencial del túnel WARP antes de la carga inicial en `MainActivity`, espera sincronizada de transición de red VPN/Wi‑Fi con `ConnectivityManager` y sonda de handshake en `data/WarpTunnelController.kt`, junto con logs de diagnóstico acotados a `BuildConfig.DEBUG`.
- Omisión de la dirección IPv6 en `domain/WireGuardConfigCodec.kt` cuando `AllowedIPs` no incluye rutas IPv6 para evitar tráfico/DNS muerto sobre túneles IPv4.
- Versión actualizada a **`1.2.0`** (`versionCode = 8`) en `app/build.gradle.kts`.

## [1.1.0] - 2026-12-01 — Túnel WireGuard (Cloudflare WARP) integrado

### Añadido
- Integración del motor oficial `com.wireguard.android:tunnel:1.0.20260102` + `coreLibraryDesugaring` ([ADR-004](docs/adr/004-tunel-wireguard-warp.md) y actualización de [constitution.md](docs/constitution.md)) sobre `VpnService` (`GoBackend$VpnService` con `foregroundServiceType="specialUse"`).
- Lógica pura en `domain/model/WarpProfile.kt` y `domain/WireGuardConfigCodec.kt` (`WireGuardConfigCodecTest`) para validación de claves Base64 de 32 bytes, endpoints Anycast/personalizados, parseo de `.conf` y generación con *split-tunneling* exclusivo (`IncludedApplications = com.futbolencasa.tv`).
- Persistencia defensiva local (`data/WarpRepository.kt`, sin secretos en repositorio ni logs), auto-registro gratuito en Cloudflare WARP (`data/WarpRegistrationClient.kt`) y controlador singleton `data/WarpTunnelController.kt`.
- Pantalla TV `"Túnel WARP (VPN)"` (`ui/WarpSettingsActivity.kt`, `activity_warp_settings.xml`) accesible desde `"Direcciones y ajustes"` con presets Anycast (`2408`, `500`, `1701`, `4500`, `162.159.193.1:2408`, `engage.cloudflareclient.com:2408`), endpoint personalizado, auto-registro en 1 clic, importador `.conf` y borrado de credenciales.
- Interruptor `"Túnel WARP"` en el menú rápido `☰`, botón `"Activar túnel WARP"` en la pantalla de error, memoria del último estado al abrir y apagado limpio al salir de la app (`MainActivity`).

### Cambiado
- Versión actualizada a **`1.1.0`** (`versionCode = 7`) en `app/build.gradle.kts`.

## [1.0.0] - 2026-12-01 — Compatibilidad con Android TV / Google TV y TV Boxes (Fase 2 completa)

### Añadido
- Perfil de compatibilidad de plataforma en `domain/DevicePlatformPolicy.kt` (`DevicePlatformPolicyTest`): mantiene transparencia y alineación de `NoPunchingSurfaceView` en Fire TV (`Fire OS`) y aplica fondo opaco (`@color/background` / `#000000`) en `Android System WebView` estándar (Android TV / Google TV / TV Boxes).
- Máquina de estados `domain/BackLongPressPolicy.kt` (`BackLongPressPolicyTest`) integrada en `MainActivity` para abrir el menú rápido manteniendo pulsado `Atrás` (`600 ms`) en mandos sin botón `☰`, preservando la pulsación corta y suprimiendo `ACTION_UP` tras la apertura.
- Mapeo ampliado en `KeyEventAdapter`, `SettingsActivity` y `BlocklistActivity` para mandos genéricos Android TV / Google TV / Smart TV / TV Box (`INFO`, `SETTINGS`, `GUIDE`, `BOOKMARK`, `ESCAPE`, `F5`, `REFRESH`, `PROG_RED`/`BLUE`/`YELLOW`, `BUTTON_A`/`B`/`X`/`START`).
- Recordatorio discreto `"Menú: ☰ o mantener Atrás"` en el menú rápido y captura controlada en `MainActivity` ante ausencia o desactivación de `Android System WebView`.

### Cambiado
- Refuerzo de `DesktopUserAgent` (limpieza de token `wv` en User-Agents Android TV / Google TV / Shield / Mi Box / AOSP TV Box), márgenes horizontales seguros contra *overscan* (`40dp`) en ajustes y lista de bloqueo, `android:banner` explícito en `MainActivity`, textos neutros (`"del televisor"`) y cascada de ajustes de permiso en `UpdateFlowController` (`ACTION_MANAGE_UNKNOWN_APP_SOURCES` → `ACTION_SECURITY_SETTINGS` → `ACTION_SETTINGS`).
- Versión actualizada a **`1.0.0`** (`versionCode = 6`) cerrando la Fase 2 del proyecto.

## [0.10.0] - 2026-12-01 — Lista de dominios de bloqueo actualizable

### Añadido
- Lógica pura en `domain/BlocklistManager.kt`, ampliación de `AdBlocklist` (`domains`, `fromDomains`, `withoutProtectedMirrors`) y actualización en caliente `@Volatile` en `RequestFilter.updateBlocklist(...)`, cubierta con pruebas unitarias JUnit 4 (`BlocklistManagerTest`, `AdBlocklistTest`, `RequestFilterTest`).
- Cliente HTTPS acotado (`data/RemoteBlocklistClient.kt`, límite `512 KB` y validación de redirecciones contra `ALLOWED_GITHUB_HOSTS`) y repositorio defensivo (`data/BlocklistRepository.kt`) con caché en `filesDir/remote_ad_blocklist.txt` y persistencia de dominios propios / última sincronización en `SharedPreferences` (`futbol_en_casa_prefs`).
- Pantalla TV `"Lista de bloqueo"` (`ui/BlocklistActivity.kt`, `res/layout/activity_blocklist.xml`) 100 % manejable con D-pad para actualizar bajo demanda, añadir/borrar dominios propios con protección anti-autobloqueo de espejos y restaurar la lista incluida de serie conservando los dominios personalizados.
- Sincronización automática silenciosa en segundo plano cada 24 horas al iniciar `MainActivity` y recarga en caliente del filtro al regresar de ajustes.

### Cambiado
- Cabecera de `"Direcciones y ajustes"` (`activity_settings.xml`, `SettingsActivity.kt`) reorganizada en 2 filas para dar acceso al botón `"Lista de bloqueo"`.
- Versión actualizada a `0.10.0` (`versionCode = 5`) en `app/build.gradle.kts`.

## [0.9.0] - 2026-11-30 — Auto-actualización desde GitHub Releases

### Añadido
- Lógica pura de comprobación de actualizaciones en `domain/` (`AppUpdate`, `UpdateChecker` con comparación semántica, descarte de *drafts*/*prereleases*, lista blanca estricta de hosts oficiales de GitHub, parseo/verificación `SHA-256` y política de no interrupción en vídeo a pantalla completa), cubierta con pruebas unitarias JUnit 4 (`UpdateCheckerTest`).
- Persistencia de versión omitida (`data/UpdatePreferences.kt`) y cliente HTTPS defensivo (`data/GitHubUpdateClient.kt`) con validación manual de cada redirección 3xx, limpieza de temporales en `cacheDir/updates/`, cálculo `SHA-256` en streaming y cancelación limpia.
- Panel modal reutilizable `res/layout/view_update_overlay.xml` y controlador `ui/UpdateFlowController.kt` 100 % navegables con D-pad, gestión de `REQUEST_INSTALL_PACKAGES` e instalación asistida mediante `FileProvider` (`res/xml/file_paths.xml`).
- Comprobación silenciosa en segundo plano al iniciar `MainActivity` y botón manual `"Buscar actualizaciones"` con versión instalada (`BuildConfig.VERSION_NAME`) en `"Direcciones y ajustes"` (`SettingsActivity`).

### Cambiado
- Habilitado `buildConfig = true` y versión actualizada a `0.9.0` (`versionCode = 4`) en `app/build.gradle.kts`.

## [0.8.0] - 2026-11-30 — Compilación automática (CI) y GitHub Releases

### Añadido
- Workflow de integración continua `.github/workflows/ci.yml` (`contents: read`, JDK 17, caché Gradle) que ejecuta pruebas unitarias, `lintDebug` y `assembleDebug` en cada `push`/`pull_request` a `main` publicando el APK de depuración como artefacto.
- Workflow de publicación `.github/workflows/release.yml` (disparo por etiqueta `v*` o manual) que valida coherencia entre etiqueta y `versionName`, verifica los 4 secretos de firma, ejecuta tests + `lint` + `assembleRelease`, comprueba la firma con `apksigner`, limpia el keystore temporal (`if: always()`) y publica `futbol-en-casa-vX.Y.Z.apk` junto con `SHA256SUMS.txt` en GitHub Releases.
- Guía operativa CI/CD en `docs/deployment.md`.

### Cambiado
- Permiso ejecutable (`100755`) fijado en `gradlew` y versión actualizada a `0.8.0` (`versionCode = 3`).

## [0.7.0] - 2026-11-30 — Nuevo icono adaptativo y banner TV

### Añadido
- Script reproducible `tools/generate-assets.py` (Python + Pillow) que genera el icono adaptativo en 5 densidades (`mipmap-mdpi` a `xxxhdpi` en WebP sin pérdida) y el banner horizontal TV (`320×180`) a partir de `docs/assets/nuevo-icono.webp`.
- Fondo vectorizado con degradado radial azul petróleo (`res/drawable/ic_launcher_background.xml`) y configuración de firma `release` segura mediante `keystore.properties` (ignorado por Git) o variables de entorno en `app/build.gradle.kts` (`versionCode = 2`, `versionName = "0.7.0"`).

### Cambiado
- Actualizados el icono adaptativo (`mipmap-anydpi/ic_launcher.xml`, `colors.xml`) y el banner de Android TV (`drawable-xhdpi/banner.png`) con la nueva identidad visual.
- Procedimiento SDD en `AGENTS.md` actualizado para incluir commit y `git push` a GitHub al cerrar cada spec completada.

### Eliminado
- Activos provisionales de Fase 0: `res/drawable/ic_launcher_foreground.xml` y `tools/generate-banner.ps1`.

## [0.6.0] - 2026-11-27 — Direcciones alternativas y ajustes en TV (MVP completo)

### Añadido
- Gestión pura de direcciones en `domain/` (`Mirror`, `MirrorSelector`, ampliación de `UrlValidator` con normalización HTTPS y clave canónica, y `RequestFilter.updateAllowedMirrorHosts` seguro entre hilos), cubierta con pruebas unitarias JUnit 4 (`MirrorSelectorTest`, ampliación de `UrlValidatorTest` y `RequestFilterTest`).
- Persistencia local defensiva en `data/MirrorRepository.kt` (`SharedPreferences` `futbol_en_casa_prefs` con `try/catch` y respaldo automático a las 3 direcciones predefinidas ante datos corruptos).
- Pantalla `"Direcciones y ajustes"` (`ui/SettingsActivity.kt`) 100 % navegable con D-pad para cambiar de espejo con un toque, distinguir la dirección activa y añadir, editar o eliminar direcciones personalizadas HTTPS con confirmación de borrado.
- Integración completa en `MainActivity`: memoria de la última dirección activa entre sesiones, acceso `"Direcciones y ajustes"` en el menú rápido (`☰`), `"Ir al inicio"` alineado con la dirección activa, sincronización en vivo del filtro de redirecciones y botón `"Probar otra dirección"` en la pantalla de error.

## [0.5.0] - 2026-11-27 — Pantalla completa automática de vídeo

### Añadido
- Lógica pura de automatización y protección anti-bucle en `domain/AutoFullscreenPolicy.kt` y `FullscreenTriggerResult.kt`, cubierta con pruebas unitarias JUnit 4 (`AutoFullscreenPolicyTest`).
- Script seguro `web/FullscreenScript.kt` (sin `@JavascriptInterface`) para localizar el reproductor principal (`<video>`/`<iframe>`) y activar pantalla completa mediante un disparador transitorio autolimpiable.
- Detección automática del inicio de reproducción en `MainActivity` (`OnHierarchyChangeListener` con debounce de `350 ms`), supresión anti-bucle al salir con *Atrás* restaurando el scroll previo y restablecimiento al cambiar de página o recargar.
- Opciones `"Pantalla completa ahora"` y `"Pantalla completa auto: Activada / Desactivada"` en el menú rápido (`☰`), adaptado con `ScrollView` y botones compactos para caber cómodamente en los `540dp` útiles del Fire TV.

## [0.4.0] - 2026-11-25 — Puntero virtual controlado con el mando

### Añadido
- Física pura del cursor en `domain/CursorController.kt` (centrado, clamping al redimensionar, aceleración progresiva por repetición y scroll vertical en bordes) y extensión de `RemoteKeyMapper`/`RemoteAction` (`ToggleCursor`, `MoveCursor`, `ClickCursor`).
- Vista `CursorOverlayView` transparente de alto contraste con onda visual de confirmación de clic, compatible con `NoPunchingSurfaceView` en Fire TV.
- Modo puntero opcional desactivado al arrancar, alternable desde el menú rápido (`☰`, `"Puntero: Desactivado / Activado"`) y con atajo directo en *Avance rápido* (`⏩`) con aviso breve.
- Clic sintético `MotionEvent` sobre el visor web y sobre reproductores en pantalla completa, auto-ocultación tras 5 segundos de inactividad o al entrar en vídeo a pantalla completa, y cesión automática del D-pad en menús y errores.
- Pruebas unitarias JUnit 4 (`CursorControllerTest` y ampliación de `RemoteKeyMapperTest`).

## [0.3.0] - 2026-11-25 — Bloqueo de anuncios, ventanas emergentes y redirecciones

### Añadido
- Lista conservadora de dominios publicitarios, pop-unders y rastreo en `assets/ad_blocklist.txt`, cargada con protección `try/catch` (`BlocklistLoader`).
- Filtrado puro en `domain/` (`AdBlocklist`, `RequestFilter`, `FilterDecision`) con coincidencia exacta por dominio/subdominio, lista blanca de espejos en el frame principal y respeto a recursos `blob:`/`data:` e `iframe`s HTTPS de reproductores.
- Bloqueo silencioso en `TvWebViewClient` (`shouldInterceptRequest` con respuesta vacía y `shouldOverrideUrlLoading`) y bloqueo permanente de ventanas emergentes (`setSupportMultipleWindows(true)` + `TvWebChromeClient.onCreateWindow = false`).
- Interruptor temporal `"Bloqueo de anuncios: Activado / Pausado"` en el menú rápido (`☰`) con estado `@Volatile` que arranca siempre activado y recarga la página al alternar.
- Pruebas unitarias JUnit 4 (`AdBlocklistTest`, `RequestFilterTest`).

## [0.2.0] - 2026-11-25 — Visor web para TV

### Añadido
- Visor `WebView` a pantalla completa en versión de escritorio (`DesktopUserAgent` derivado del motor real) cargando `https://futbol-libre.app/futbollibre`, con barra discreta de progreso y pantalla siempre encendida (`FLAG_KEEP_SCREEN_ON`).
- Navegación adaptada al mando Fire TV: retroceso por historial con *Atrás*, doble *Atrás* (2 s) con banner nativo para salir, menú rápido en `☰` (`Recargar`, `Ir al inicio`, `Salir`) y recarga directa en `⏪`.
- Pantalla de error en español manejable con D-pad ante fallos de red, HTTP 4xx/5xx o certificado SSL del documento principal.
- Controles de seguridad y reproducción: bloqueo de esquemas distintos de HTTPS y descargas automáticas, rechazo estricto de errores SSL, sin `addJavascriptInterface`, política `MediaPermissionPolicy` (`PROTECTED_MEDIA_ID` únicamente), cookies de terceros para reproductores y soporte de vídeo a pantalla completa alineado con `NoPunchingSurfaceView` en Amazon WebView de Fire TV.
- Pruebas unitarias JUnit 4 en `domain/` (`UrlValidatorTest`, `DesktopUserAgentTest`, `RemoteKeyMapperTest`, `MediaPermissionPolicyTest`).

## [0.1.0] - 2026-11-24 — Setup inicial

### Añadido
- Proyecto Android nativo en Kotlin con Gradle Kotlin DSL (`Gradle 8.13`, `AGP 8.13.2`, `Kotlin 2.0.21`, `minSdk 28` / `targetSdk 35`).
- Manifiesto preparado para Fire TV y Android TV (`LEANBACK_LAUNCHER`, banner `320x180`, icono adaptativo vectorial y sin pantalla táctil requerida).
- Pantalla provisional a pantalla completa inmersiva y en horizontal con el texto `"Preparando el visor…"`.
- Seguridad de red configurada con permiso único `INTERNET` y tráfico HTTP en texto claro bloqueado (`network_security_config.xml`).
- Prueba unitaria JUnit de ejemplo (`SetupSanityTest`) y script `tools/generate-banner.ps1` para generar el banner de TV.

### Eliminado
- Carpeta plantilla `tests/` en la raíz (las pruebas unitarias residen en `app/src/test/`).
