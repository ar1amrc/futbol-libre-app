# Plan Técnico — Spec 015: Fixes de vídeo en negro/modales, anti-popups, auto-unmute y modal en doble intento

## Resumen Arquitectónico
Se combina lógica pura testeada en `domain/` (`ExternalWindowPromptPolicy`, patrones de anuncio en `RequestFilter`, nueva Principal y catálogo de 17 espejos) con mejoras específicas para Amazon WebView (`SurfaceView` + scroll en `MainActivity` y `FullscreenScript`), transparencia de modales con vídeo + limpieza de capas invisibles `invoke_layer` + desmuteo automático en `web/`, y reutilización segura del overlay modal D-pad de `MainActivity` para enlaces externos en 2.º intento (Opción A).

---

## 1. Cambios en Capa Pura (`domain/`)

### `UrlValidator.kt`
- Actualizar `DEFAULT_HOME_URL = "https://tarjetaroja.pics/"`.

### `MirrorSelector.kt`
- Actualizar `BUILT_IN_MIRRORS` a **17** direcciones protegidas:
  1. `Principal`: `https://tarjetaroja.pics/`
  2. `Alternativa 1`: `https://futbol-libre.cam/`
  3. `Alternativa 2`: `https://futbolvivo.tv/`
  4. `Alternativa 3`: `https://futbollibregd.net/`
  5. `Alternativa 4`: `https://librefutbol.com.es/`
  6. `Alternativa 5`: `https://tarjetarojaonline.club/`
  7. `Alternativa 6`: `https://pirlotv.la/home.php`
  8. `Alternativa 7`: `https://pirlotvonline.co/`
  9. `Alternativa 8`: `https://www.pirlotvlive.click/`
  10. `Alternativa 9`: `https://rojadirectaenvivotv.uno/`
  11. `Alternativa 10`: `https://www.rojadirectatv.city/`
  12. `Alternativa 11`: `https://rojadirectaya.com/`
  13. `Alternativa 12`: `https://www.rojadirectv.co/`
  14. `Alternativa 13`: `https://pelotas.pro/`
  15. `Alternativa 14`: `https://futbol-libre.app/futbollibre`
  16. `Alternativa 15`: `https://vivogoal.space/`
  17. `Alternativa 16`: `https://vivogol.space/`

### `RequestFilter.kt`
- Añadir `"vivogol.space"` a `DEFAULT_ALLOWED_MIRROR_HOSTS` (17 hosts apex).
- Añadir `fun isKnownAdUrlPattern(rawUrl: String?): Boolean`:
  - Comprueba firmas en minúsculas de URL publicitaria/pop-under:
    - `sub3=invoke_layer`
    - `invoke_layer`
    - `/jump/next.php`
    - `/click?trvid=`
    - `click?trvid=`
- En `decideNavigation`, `decideNewWindow` y `decideMirrorEntryRedirect`:
  - Cuando `isAdBlockEnabled == true`, si `host` **no** pertenece a los espejos permitidos ni a `sessionAllowedHosts` y `isKnownAdUrlPattern(rawUrl)` es `true`, devolver `FilterDecision.BLOCK`.
- Añadir `fun isEligibleExternalLinkCandidate(rawUrl: String?, currentMainUrl: String?, isUserGesture: Boolean, isAdBlockEnabled: Boolean): Boolean`:
  - Exige `isUserGesture == true`, `UrlValidator.isAllowedHttpsUrl(rawUrl)`, host válido no bloqueado por `activeBlocklist` ni por `isKnownAdUrlPattern(rawUrl)`, y que no sea mismo sitio ni espejo/sesión ya permitido (es decir, su único motivo de bloqueo sería ser un dominio externo desconocido).

### `ExternalWindowPromptPolicy.kt` *(nuevo)*
- Constante `DOUBLE_CLICK_WINDOW_MS = 12_000L`.
- `data class ExternalAttemptState(val lastSiteRoot: String? = null, val lastAttemptMs: Long = 0L)`
- `data class PendingExternalLinkCandidate(val targetUrl: String, val rootMirrorUrl: String, val host: String)`
- `data class ExternalAttemptOutcome(val nextState: ExternalAttemptState, val promptCandidate: PendingExternalLinkCandidate?)`
- `fun onBlockedExternalAttempt(state: ExternalAttemptState, targetUrl: String?, nowMs: Long, dismissedHosts: Set<String>): ExternalAttemptOutcome`:
  - Extrae `rootUrl = MirrorRedirectPolicy.toRootMirrorUrl(targetUrl)`, `host = UrlValidator.extractHost(rootUrl)`, `siteRoot = UrlValidator.extractSiteRoot(rootUrl)`. Si falta alguno, resetea sin prompt.
  - Si `AdBlocklist.matchesHost(host, normalizedDismissed)` -> no preguntar, resetea estado.
  - Si `state.lastSiteRoot == siteRoot && (nowMs - state.lastAttemptMs) in 0..DOUBLE_CLICK_WINDOW_MS`:
    - Devuelve `ExternalAttemptOutcome(ExternalAttemptState(), PendingExternalLinkCandidate(targetUrl!!, rootUrl, host))`.
  - Si no:
    - Devuelve `ExternalAttemptOutcome(ExternalAttemptState(siteRoot, nowMs), null)`.

---

## 2. Lista de bloqueo y Scripts Web (`assets/`, `web/`)

### `assets/ad_blocklist.txt`
- Añadir al final bajo comentario `# Dominios popunder y click-hijack observados en Fire TV`:
  - `nznoaaa1.com`
  - `knowacaliforniafarmer.com`
  - `kettledroopingcontinuation.com`
  - `budgetezy.org`
  - `greatdexchange.com`
  - `bc.game`

### `web/FullscreenScript.kt`
- Guardar posición de scroll actual antes de pedir pantalla completa (`window.scrollX`, `window.scrollY`) si no se ha guardado aún en `window.__fecSavedScroll`, ejecutar `window.scrollTo(0, 0)` justo antes de `requestFullscreen()` y añadir `EXIT_FULLSCREEN_SCROLL_RESTORE_JS` para restaurar `(x, y)` al salir de pantalla completa cuando proceda.
- Añadir `PREPARE_SCROLL_FOR_FULLSCREEN_JS` ligero si hace falta al entrar desde fullscreen nativo.

### `web/TvLayoutStyleScript.kt`
- Mantener la corrección de cabecera/barra existente y ampliar con `RF-03`:
  - Buscar elementos `video, iframe` visibles con área suficiente (`>= 200x120`); recorrer su cadena de ancestros (`position: fixed/absolute` o clases `modal`/`overlay`/`popup`/`backdrop`) sin romper tamaño/posición del modal, forzando `background: transparent` / `background-color: transparent` en capas que cubran el vídeo para que en Fire TV el `NoPunchingSurfaceView` (`z = -2`) sea visible también dentro de modales.

### `web/AdOverlayNeutralizerScript.kt` *(nuevo)*
- Script idempotente en `try/catch`:
  - Limpia inmediatamente y con `MutationObserver` (con *debounce* ligero para no afectar rendimiento) overlays `position: fixed/absolute` que cubran gran parte de la pantalla (`>= 55%` ancho x `>= 55%` alto), con `z-index >= 100`, sin contener `<video>`, `<iframe>` de reproductor ni texto/controles útiles de la agenda (`innerText.trim().length == 0` y opacidad ~0 o `background` transparente), poniéndoles `pointer-events: none !important` y `display: none !important` (p. ej. capas de `invoke_layer` o `<a>` transparentes de pantalla completa).

### `web/AutoUnmuteScript.kt` *(nuevo)*
- Script idempotente `AUTO_UNMUTE_JS` en `try/catch`:
  - En `document` y en `iframe.contentDocument` del mismo origen (protegido con `try/catch` individual por si es cross-origin):
    - Para cada `<video>`: `v.muted = false; v.volume = 1.0`.
    - Buscar botones visibles (`button, [role="button"], .vjs-mute-control, [aria-label*="unmute" i], [aria-label*="silencio" i], [aria-label*="sonido" i]`) cuyo texto/`aria-label`/`title` coincida con patrones de desmuteo (`quitar silencio`, `activar sonido`, `activar audio`, `unmute`, `sound on`, `click to unmute`, `tap to unmute`, `mute` cuando tenga clase `muted`/`vjs-vol-0`) y que **no** sean enlaces `<a>` externos ni anuncios, llamando a `.click()` como máximo una vez por botón (`dataset.fecUnmuted = '1'`).

### `web/TvWebViewClient.kt` y `MainActivity.kt`
- En `TvWebViewClient`:
  - Añadir callback opcional `onBlockedExternalMainNavigation: (targetUrl: String) -> Unit = {}`.
  - Cuando `shouldOverrideUrlLoading` en `mainFrame` bloquee un clic con `request?.hasGesture() == true`, comprobar si `requestFilter.isEligibleExternalLinkCandidate(...)`: si lo es, invocar `onBlockedExternalMainNavigation(targetUrl)`.
  - En `onPageFinished`: notificar siempre a `MainActivity` para ejecutar tanto `TvLayoutStyleScript` como `AdOverlayNeutralizerScript` (cuando `isAdBlockEnabled`).
- En `MainActivity`:
  - `alignFullscreenSurfaceChild()` recursivo (`alignSurfaceViewsInHierarchy(webView)` y `alignSurfaceViewsInHierarchy(fullscreenContainer)`), invocado además en `postDelayed(150ms)` y `postDelayed(450ms)` tras entrar en pantalla completa y en `onPreDraw` mientras `tvWebChromeClient.isFullscreenActive` sea `true`.
  - Al entrar en pantalla completa: ejecutar `window.scrollTo(0, 0)` en JS y `webView.scrollTo(0, 0)`; al salir: restaurar scroll en WebView y DOM.
  - Programar `autoUnmuteRunnable` al añadirse `SurfaceView`/`TextureView`, al cargar página de canal y al entrar en pantalla completa (`600ms` y reintento a `1500ms`).
  - Reutilizar `redirectConfirmOverlay` con un estado `ModalMode` (`REDIRECT` vs `EXTERNAL_LINK`):
    - En `handleNewWindowRequest` y `onBlockedExternalMainNavigation`: si `FilterDecision.BLOCK` y `requestFilter.isEligibleExternalLinkCandidate(...)`, pasar por `ExternalWindowPromptPolicy.onBlockedExternalAttempt(...)`. Al 2.º intento dentro de 12 s, abrir el modal con título *"¿Abrir enlace externo del partido?"*, botones **Abrir y permitir**, **Bloquear**, **Cerrar**, ejecutando `RF-08`/`RF-09`/`RF-10`.

---

## Pruebas Unitarias (TDD) y Verificación
- Crear `ExternalWindowPromptPolicyTest.kt`.
- Actualizar `UrlValidatorTest.kt`, `MirrorSelectorTest.kt`, `RequestFilterTest.kt` (nueva Principal, 17 espejos incluyendo `vivogol.space`, patrones de URL publicitaria `invoke_layer`/`jump/next.php`/`click?trvid=`, elegibilidad de candidato externo).
- Verificar 0 imports prohibidos en `domain/`.
- Ejecutar `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug` y probar en el Fire TV real (`192.168.1.12:5555`).
