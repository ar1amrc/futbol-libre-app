# Plan Técnico — Spec 013: Ventanas del mismo dominio y nuevo catálogo de direcciones

## Resumen Arquitectónico
La lógica de decisión permanece 100 % en la capa pura `domain/` y la capa `web/`/`ui/` únicamente captura la URL destino de `onCreateWindow` mediante un `WebView` temporal aislado y la delega al visor principal si `RequestFilter.decideNewWindow` devuelve `FilterDecision.ALLOW`.

---

## Cambios en Capa Pura (`domain/`)

### 1. `app/src/main/java/com/futbolencasa/tv/domain/UrlValidator.kt`
- Actualizar `DEFAULT_HOME_URL = "https://futbol-libre.cam/"`.
- Añadir utilidades puras de dominio raíz y comparación de sitio:
  - `extractSiteRoot(rawUrl: String?): String?`
  - `extractSiteRootFromHost(host: String?): String?`
  - `isSameSite(urlA: String?, urlB: String?): Boolean`
- Regla de dominio raíz registrable sin dependencia externa:
  - Normalizar host (minúsculas, sin puntos en extremos).
  - Si termina en un sufijo público compuesto conocido de 2 etiquetas (`com.es`, `org.es`, `nom.es`, `edu.es`, `gob.es`, `co.uk`, `org.uk`, `com.ar`, `com.mx`, `com.co`, `com.pe`, `com.br`, `com.uy`, `com.cl`, `com.au`, `net.au`, etc.) y tiene al menos 3 etiquetas, tomar las últimas **3** etiquetas; en caso contrario, si tiene al menos 2 etiquetas, tomar las últimas **2** etiquetas.
  - `isSameSite(urlA, urlB)` verifica que ambas URLs tengan un root válido y sean exactamente iguales.

### 2. `app/src/main/java/com/futbolencasa/tv/domain/MirrorSelector.kt`
- Actualizar `BUILT_IN_MIRRORS` con las 16 direcciones protegidas en el orden exacto aprobado:
  1. `Principal` → `https://futbol-libre.cam/`
  2. `Alternativa 1` → `https://futbolvivo.tv/`
  3. `Alternativa 2` → `https://futbollibregd.net/`
  4. `Alternativa 3` → `https://librefutbol.com.es/`
  5. `Alternativa 4` → `https://tarjetaroja.pics/`
  6. `Alternativa 5` → `https://tarjetarojaonline.club/`
  7. `Alternativa 6` → `https://pirlotv.la/home.php`
  8. `Alternativa 7` → `https://pirlotvonline.co/`
  9. `Alternativa 8` → `https://www.pirlotvlive.click/`
  10. `Alternativa 9` → `https://rojadirectaenvivotv.uno/`
  11. `Alternativa 10` → `https://www.rojadirectatv.city/`
  12. `Alternativa 11` → `https://rojadirectaya.com/`
  13. `Alternativa 12` → `https://www.rojadirectv.co/`
  14. `Alternativa 13` → `https://pelotas.pro/`
  15. `Alternativa 14` → `https://futbol-libre.app/futbollibre`
  16. `Alternativa 15` → `https://vivogoal.space/`
- En `allowedHosts(mirrors: List<Mirror>): Set<String>`, extraer el host de cada URL y normalizar quitando un prefijo `www.` inicial (si tras quitarlo queda un host válido con punto) para permitir navegación fluida entre `www.ejemplo.tld`, `ejemplo.tld` y `sub.ejemplo.tld` y proteger el dominio raíz frente a la lista de bloqueo.

### 3. `app/src/main/java/com/futbolencasa/tv/domain/RequestFilter.kt`
- Actualizar `DEFAULT_ALLOWED_MIRROR_HOSTS` con los 16 hosts apex/normalizados correspondientes al catálogo predefinido.
- Añadir `decideNewWindow(...)`:
  ```kotlin
  fun decideNewWindow(
      targetUrl: String?,
      currentMainUrl: String?,
      isUserGesture: Boolean,
      isAdBlockEnabled: Boolean
  ): FilterDecision
  ```
  Reglas:
  1. Si `!isUserGesture` -> `BLOCK`.
  2. Si `UrlValidator.isBlockedNavigationUrl(targetUrl)` (no es `https://` válida) -> `BLOCK`.
  3. Si `isAdBlockEnabled`, extraer host; si `activeBlocklist.isBlocked(host)` -> `BLOCK`.
  4. Si `!UrlValidator.isSameSite(targetUrl, currentMainUrl) && !AdBlocklist.matchesHost(host, normalizedAllowedMirrors)` -> `BLOCK`.
  5. En otro caso -> `ALLOW`.

---

## Cambios en Capa Web y UI (`web/`, `ui/`)

### 4. `app/src/main/java/com/futbolencasa/tv/web/TvWebChromeClient.kt`
- Añadir parámetro `private val onNewWindowRequested: (String) -> Unit = {}`.
- Mantener registro de `WebView` de transporte activos (`pendingTransportWebViews`) y `Handler(Looper.getMainLooper())` para limpiarlos automáticamente.
- En `onCreateWindow(view, isDialog, isUserGesture, resultMsg)`:
  - Si `!isUserGesture || view == null || resultMsg == null`, devolver `false`.
  - Crear un `WebView` temporal (`transportWebView`) con `context` de la `Activity`/vista, `javaScriptEnabled = false`, `allowFileAccess = false`, `allowContentAccess = false`, `mixedContentMode = MIXED_CONTENT_NEVER_ALLOW` y un `WebViewClient` propio que:
    - En `shouldOverrideUrlLoading(webView, request)` captura `request?.url?.toString()`, si no es `"about:blank"` llama a `disposeTransportWebView(transportWebView)` y luego a `onNewWindowRequested(url)`, devolviendo `true`.
    - En `onPageStarted(webView, url, favicon)` actúa como respaldo si una navegación no pasó por `shouldOverrideUrlLoading` (ignorando `"about:blank"`), destruye el transporte e invoca `onNewWindowRequested(url)`.
  - Programar timeout de `2000 ms` para destruir `transportWebView` si no llega ninguna URL navegable.
  - Asignar `(resultMsg.obj as? WebView.WebViewTransport)?.webView = transportWebView`, llamar a `resultMsg.sendToTarget()` y devolver `true`.
- Exponer `fun destroyPendingWindows()` para cancelar callbacks y destruir cualquier transporte vivo desde `MainActivity.onDestroy()`.

### 5. `app/src/main/java/com/futbolencasa/tv/ui/MainActivity.kt`
- Conectar `onNewWindowRequested` en `TvWebChromeClient`:
  - Obtener `currentUrl = tvWebViewClient.currentMainUrl ?: webView.url`.
  - Evaluar `val decision = requestFilter.decideNewWindow(targetUrl = targetUrl, currentMainUrl = currentUrl, isUserGesture = true, isAdBlockEnabled = isAdBlockEnabled)`.
  - Registrar en `BuildConfig.DEBUG` (`Log.d(TAG, "onNewWindowRequested decision=$decision target=$targetUrl main=$currentUrl")`).
  - Si `decision == FilterDecision.ALLOW`, invocar `loadSecureUrl(targetUrl)`.
- En `MainActivity.onDestroy()`, invocar `tvWebChromeClient.destroyPendingWindows()` antes de destruir `webView`.

---

## Pruebas y Documentación

### 6. Pruebas Unitarias (TDD)
- `UrlValidatorTest.kt`: verificar nuevo `DEFAULT_HOME_URL`, `extractSiteRoot`, `isSameSite` (apex vs `www.`, subdominios, sufijos compuestos como `librefutbol.com.es` vs `otro.com.es`, distintos dominios, URLs inválidas/`about:blank`).
- `MirrorSelectorTest.kt`: verificar orden y contenido exacto de las 15 direcciones predefinidas, que `allowedHosts` normaliza `www.` sin romper hosts normales, y que `next`, `resolveActiveMirror`, `deleteCustomMirror` y `editCustomMirror` siguen pasando.
- `RequestFilterTest.kt`: verificar `decideNewWindow` (permite mismo dominio raíz con gesto, bloquea sin gesto, bloquea HTTP/`intent:`/`about:blank`, bloquea dominio externo aunque el bloqueador esté pausado, bloquea host listado en `AdBlocklist`).

### 7. Documentación al cerrar la spec
- Actualizar `docs/constitution.md` (sección "Direcciones predefinidas"), `docs/roadmap.md`, `CHANGELOG.md` y `MEMORY.md`.

## Verificación Planificada
1. Comprobar que `domain/` no contiene importaciones `android.*`.
2. Ejecutar `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug` y verificar 0 fallos.
3. Instalar en el Fire TV (`192.168.1.11:5555`) y probar con D-pad: arranque con la nueva Principal (`futbol-libre.cam`), desplazamiento completo por los 15 espejos en Ajustes y apertura de enlace en nueva ventana del mismo dominio sin pop-ups externos.
