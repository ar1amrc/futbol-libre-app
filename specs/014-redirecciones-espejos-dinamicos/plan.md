# Plan Técnico — Spec 014: Redirecciones de espejos dinámicos y confirmación en el visor

## Resumen Arquitectónico
La capa pura `domain/` define las reglas de entrada, autorización temporal en sesión y elegibilidad del modal (`MirrorRedirectPolicy` + ampliación de `RequestFilter`). La capa `web/` (`TvWebViewClient`) únicamente permite seguir hasta 3 saltos iniciales seguros y notifica la URL final cargada a `MainActivity`, que programa el modal D-pad tras `3000 ms` y ejecuta la acción elegida (**Agregar a direcciones**, **Bloquear** o **Cerrar**).

---

## Cambios en Capa Pura (`domain/`)

### 1. `app/src/main/java/com/futbolencasa/tv/domain/MirrorRedirectPolicy.kt` *(nuevo)*
- Constantes:
  - `MAX_ENTRY_REDIRECT_HOPS = 3`
  - `CONFIRM_MODAL_DELAY_MS = 3_000L`
- `data class PendingRedirectCandidate(val originMirrorUrl: String, val resolvedUrl: String, val resolvedHost: String)`
- `fun toRootMirrorUrl(rawUrl: String?): String?`:
  - Valida `UrlValidator.isAllowedHttpsUrl(rawUrl)`, extrae host en minúsculas y devuelve `"https://$host/"` (eliminando ruta, query, fragmento y puerto por defecto `:443`, preservando puerto explícito distinto de 443 si existiera).
- `fun shouldOfferConfirmation(originMirrorUrl: String?, finalUrl: String?, catalogAllowedHosts: Set<String>, dismissedHosts: Set<String>): PendingRedirectCandidate?`:
  - Normaliza `resolvedUrl = toRootMirrorUrl(finalUrl) ?: return null`.
  - Extrae `resolvedHost = UrlValidator.extractHost(resolvedUrl) ?: return null`.
  - Si `originMirrorUrl != null && UrlValidator.isSameSite(originMirrorUrl, resolvedUrl)`, devuelve `null` (redirección dentro del mismo sitio).
  - Normaliza `catalogAllowedHosts` y comprueba `AdBlocklist.matchesHost(resolvedHost, normalizedCatalogHosts)`: si ya pertenece al catálogo o a uno de sus subdominios, devuelve `null`.
  - Si `AdBlocklist.matchesHost(resolvedHost, dismissedHosts)` (ya descartado/gestionado en esta sesión), devuelve `null`.
  - Devuelve `PendingRedirectCandidate(originMirrorUrl.orEmpty(), resolvedUrl, resolvedHost)`.
- `fun shouldShowModalNow(isFullscreenVideo: Boolean, isMenuOpen: Boolean, isErrorVisible: Boolean, isUpdateVisible: Boolean, isSettingsOpen: Boolean): Boolean`:
  - Devuelve `true` solo si todos los flags bloqueantes son `false`.

### 2. `app/src/main/java/com/futbolencasa/tv/domain/RequestFilter.kt`
- Añadir `@Volatile private var sessionAllowedHosts: Set<String> = emptySet()`.
- Añadir métodos seguros:
  - `fun allowSessionHost(host: String?)`: normaliza con `AdBlocklist.normalizeDomain(host)` (y quita prefijo `www.` si queda dominio válido, usando la raíz de sitio o host normalizado) y lo añade a `sessionAllowedHosts`.
  - `fun revokeSessionHost(host: String?)`: elimina el host (y su versión sin `www.` / sitio raíz coincidente) de `sessionAllowedHosts`.
  - `fun clearSessionAllowedHosts()`: limpia `sessionAllowedHosts`.
- Actualizar `decideNavigation(...)` y `decideNewWindow(...)`:
  - El conjunto de hosts permitidos combina `normalizedAllowedMirrors + sessionAllowedHosts` para `isForMainFrame` y nuevas ventanas.
- Añadir `fun decideMirrorEntryRedirect(rawUrl: String?, isAdBlockEnabled: Boolean, currentHopCount: Int): FilterDecision`:
  - Si `currentHopCount >= MirrorRedirectPolicy.MAX_ENTRY_REDIRECT_HOPS` -> `BLOCK`.
  - Si `UrlValidator.isBlockedNavigationUrl(rawUrl)` -> `BLOCK`.
  - Extraer `host = UrlValidator.extractHost(rawUrl) ?: return FilterDecision.BLOCK`.
  - Si `isAdBlockEnabled && activeBlocklist.isBlocked(host)` -> `BLOCK`.
  - Devolver `FilterDecision.ALLOW`.

---

## Cambios en Capa Web (`web/`)

### 3. `app/src/main/java/com/futbolencasa/tv/web/TvWebViewClient.kt`
- Añadir callback opcional `private val onMirrorRedirectLoaded: (originUrl: String, finalUrl: String) -> Unit = { _, _ -> }`.
- Extender `fun prepareLoad(url: String, allowEntryRedirect: Boolean = false)`:
  - Guarda `entryMirrorUrl = url`, `entryRedirectActive = allowEntryRedirect`, `entryRedirectHops = 0`, `resolvedRedirectUrl = null`.
- En `shouldOverrideUrlLoading(view, request)`:
  - Si `isMainFrame && entryRedirectActive && (request?.isRedirect == true || request?.hasGesture() == false)`:
    - Evaluar `requestFilter.decideMirrorEntryRedirect(targetUrl, isAdBlockEnabled(), entryRedirectHops)`.
    - Si es `FilterDecision.ALLOW`:
      - Incrementar `entryRedirectHops`.
      - Extraer host de `targetUrl` y llamar a `requestFilter.allowSessionHost(host)`.
      - Guardar `resolvedRedirectUrl = targetUrl`.
      - En `BuildConfig.DEBUG`, registrar en `Log.d(TAG, ...)`.
      - Devolver `false` para que el `WebView` siga la redirección.
- En `onPageFinished(view, url)`:
  - Si `url == "about:blank"`, ignorar.
  - Desactivar `entryRedirectActive = false` una vez asentada la carga inicial.
  - Capturar `val redirectedFinalUrl = resolvedRedirectUrl` y `val originUrl = entryMirrorUrl`; si `!mainFrameFailed && redirectedFinalUrl != null && originUrl != null`:
    - Limpiar `resolvedRedirectUrl = null` y notificar `onMirrorRedirectLoaded(originUrl, url ?: redirectedFinalUrl)`.

---

## Cambios en Capa UI (`ui/`, `res/`)

### 4. `app/src/main/res/layout/activity_main.xml` y `app/src/main/res/values/strings.xml`
- Añadir overlay modal `redirectConfirmOverlay` en `activity_main.xml` (encima de `webView`, por debajo de `exitHintBanner`):
  - `redirectConfirmTitle`: `"¿Esta es la página que querías cargar?"`
  - `redirectConfirmDetail`: muestra la redirección detectada (`"%1$s redirigió a %2$s"`).
  - Contenedor horizontal de 3 botones navegables con D-pad (`tv_button_bg`, foco cíclico/bloqueado en los extremos):
    1. `redirectAddButton`: `"Agregar a direcciones"`
    2. `redirectBlockButton`: `"Bloquear"`
    3. `redirectCloseButton`: `"Cerrar"`

### 5. `app/src/main/java/com/futbolencasa/tv/ui/MainActivity.kt`
- Registrar `dismissedRedirectHosts = mutableSetOf<String>()`, `pendingRedirectCandidate: PendingRedirectCandidate?`, y `redirectPromptRunnable`.
- Limpiar `requestFilter.clearSessionAllowedHosts()` y cancelar el modal/runnable cuando el usuario carga un espejo explícitamente desde home, "Probar otra dirección" o tras cambiar de dirección en Ajustes (`loadSecureUrl(url, isMirrorEntry = true)`).
- En `onMirrorRedirectLoaded(originUrl, finalUrl)`:
  - Evaluar `MirrorRedirectPolicy.shouldOfferConfirmation(originUrl, finalUrl, mirrorRepository.getAllowedHosts(), dismissedRedirectHosts)`.
  - Si devuelve candidato válido, programar `redirectPromptRunnable` tras `MirrorRedirectPolicy.CONFIRM_MODAL_DELAY_MS` (`3000 ms`).
- En `showRedirectConfirmModal(candidate)`:
  - Comprobar `MirrorRedirectPolicy.shouldShowModalNow(...)`; si hay otro overlay activo o fullscreen, no interrumpir.
  - Mostrar `redirectConfirmOverlay`, bloquear foco del `WebView` (`updateWebViewFocusability`) y pedir foco en `redirectAddButton`.
- Acciones de los 3 botones:
  - **Agregar a direcciones**: `mirrorRepository.addCustomMirror(candidate.resolvedUrl)` -> actualizar `requestFilter.updateAllowedMirrorHosts(...)` y `requestFilter.updateBlocklist(...)`, añadir `candidate.resolvedHost` a `dismissedRedirectHosts`, cerrar modal, mostrar aviso (`"Dirección añadida a la lista"` / si ya existía `"La dirección ya estaba en la lista"`).
  - **Bloquear**: `blocklistRepository.addCustomDomain(candidate.resolvedHost, mirrorRepository.getAllowedHosts())` -> `requestFilter.revokeSessionHost(candidate.resolvedHost)`, `requestFilter.updateBlocklist(...)`, añadir a `dismissedRedirectHosts`, cerrar modal, mostrar aviso (`"Dirección bloqueada"`), y salir de la página recién bloqueada llamando a `escapeBlockedRedirectPage()`.
  - **Cerrar** (o *Atrás* en `dispatchKeyEvent` cuando `redirectConfirmOverlay.visibility == View.VISIBLE`): añadir `candidate.resolvedHost` a `dismissedRedirectHosts`, cerrar modal y devolver foco al `WebView`.
- Cancelar `redirectPromptRunnable` en `onPause`, `onDestroy`, apertura de menú rápido `☰`, pantalla de error, diálogo de actualización o entrada en pantalla completa.

---

## Pruebas Unitarias (TDD) y Verificación
- **`MirrorRedirectPolicyTest.kt`** *(nuevo)*: `toRootMirrorUrl`, `shouldOfferConfirmation` (mismo sitio, host ya en catálogo, host descartado, redirección externa válida con subpath/query), `shouldShowModalNow`.
- **`RequestFilterTest.kt`**: `decideMirrorEntryRedirect` (saltos `0..2` permitidos, salto `>= 3` bloqueado, esquema no HTTPS bloqueado, host en blocklist bloqueado aun en salto `0`), `allowSessionHost`/`revokeSessionHost`/`clearSessionAllowedHosts` tanto para `decideNavigation` como para `decideNewWindow`.
- Ejecutar `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug` y verificar en el Fire TV real el caso `https://futbollibregd.net/` → `https://futbollibrelat.net/`.
