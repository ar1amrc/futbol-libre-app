# Tareas — Spec 013: Ventanas del mismo dominio y nuevo catálogo de direcciones

- [x] **T1 (TDD) — Pruebas unitarias en `domain/`**
  - Ampliar `UrlValidatorTest.kt` para validar `DEFAULT_HOME_URL = "https://futbol-libre.cam/"`, `extractSiteRoot`, `extractSiteRootFromHost` e `isSameSite` (incluyendo sufijos como `.com.es` y variantes `www.`).
  - Actualizar y ampliar `MirrorSelectorTest.kt` para verificar los 16 espejos predefinidos en orden exacto (con `https://vivogoal.space/` al final), protección de built-ins y normalización en `allowedHosts`.
  - Ampliar `RequestFilterTest.kt` con casos de `decideNewWindow` (gesto, esquema HTTPS, mismo sitio o espejo permitido como `vivogoal.space` desde `futbolvivo.tv`, dominio externo ajeno con/sin adblock activo, blocklist).

- [x] **T2 — Implementar `UrlValidator.kt`**
  - Actualizar `DEFAULT_HOME_URL` a `"https://futbol-libre.cam/"`.
  - Implementar `extractSiteRoot`, `extractSiteRootFromHost` e `isSameSite` en Kotlin puro.

- [x] **T3 — Actualizar `MirrorSelector.kt` y `RequestFilter.kt`**
  - Configurar las 16 direcciones en `BUILT_IN_MIRRORS` en el orden exacto indicado y normalizar `www.` en `allowedHosts`.
  - Actualizar `DEFAULT_ALLOWED_MIRROR_HOSTS` e implementar `decideNewWindow` en `RequestFilter.kt` permitiendo también hosts incluidos en `normalizedAllowedMirrors`.

- [x] **T4 — Interceptar nuevas ventanas en `TvWebChromeClient.kt` y `MainActivity.kt`**
  - Implementar `WebView` temporal de transporte en `TvWebChromeClient.onCreateWindow` con timeout de `2000 ms`, configuración restrictiva y `destroyPendingWindows()`.
  - Conectar `onNewWindowRequested` en `MainActivity.kt` pasando por `requestFilter.decideNewWindow(...)` y `loadSecureUrl(targetUrl)`, y llamar a `destroyPendingWindows()` en `onDestroy()`.

- [x] **T5 — Verificación automatizada**
  - Verificar ausencia de imports `android.*` en `app/src/main/java/com/futbolencasa/tv/domain/`.
  - Ejecutar `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug` y confirmar resultado en verde.

- [x] **T6 — Verificación en Fire TV (1080p, solo D-pad)**
  - Instalar APK debug en `192.168.1.11:5555` y verificar arranque directo con `https://futbol-libre.cam/`, listado completo de 16 espejos en Ajustes y carga de partidos que abren nueva ventana del mismo dominio o espejos permitidos (`vivogoal.space`).

- [x] **T7 — Cierre documental y subida**
  - Marcar `specs/013-ventanas-mismo-dominio-y-espejos/spec.md` como `completado`, actualizar `docs/constitution.md`, `docs/roadmap.md`, `CHANGELOG.md`, `README.md` y `MEMORY.md`, y hacer commit/push tras confirmación del usuario.
