# Plan Técnico — Spec 005: Pantalla Completa Automática de Vídeo

## 1. Resumen
Automatizar la entrada a pantalla completa cuando comienza la reproducción de un vídeo en el Fire TV Stick 4K Plus, evitando bucles al salir con el botón *Atrás*, y añadir al menú rápido (`☰`) el interruptor `"Pantalla completa auto: Activada / Desactivada"` junto con la acción manual `"Pantalla completa ahora"` dentro de un panel adaptado a la altura de `540dp` en 1080p.

## 2. Decisiones Técnicas

| Decisión | Elección | Alternativa descartada y motivo |
| :--- | :--- | :--- |
| Detección de vídeo real en Fire TV | `ViewGroup.OnHierarchyChangeListener` en el `WebView`: detecta cuando Amazon WebView añade un `SurfaceView` (`NoPunchingSurfaceView`) o `TextureView` hijo (con debounce `350 ms` de `AutoFullscreenPolicy.TRIGGER_DELAY_MS`) | Inyectar listeners JS dentro del `iframe` (bloqueado por Same-Origin Policy en reproductores de origen cruzado) |
| Activación de `requestFullscreen()` con gesto real | `evaluateJavascript` arma en el DOM un botón transparente `2x2 px` (`top:0; left:0;`, autolimpieza `1500 ms`) sobre `<video>` o `<iframe>` principal visible devolviendo `"ARMED"`, y `MainActivity` envía un toque sintético `MotionEvent` en `(1f, 1f)` | Llamar `el.requestFullscreen()` directo desde `evaluateJavascript` (rechazado por Chromium 152 sin gesto de usuario activo) o `@JavascriptInterface` (prohibido por constitución) |
| Política anti-bucle pura | `domain/AutoFullscreenPolicy.kt` y `FullscreenTriggerResult.kt` en Kotlin puro (`isEnabled = true`, `suppressedForCurrentPage`, `triggeredForCurrentPage`) | Mantener flags mutables dentro del DOM/JavaScript (riesgo de desincronización y bucles al recargar/navegar) |
| Menú rápido adaptado a `960x540 dp` | Envolver el contenido del menú en `ScrollView`, ampliar ancho a `580dp` y compactar botones a `minHeight="52dp"`, `20sp` y `marginTop="10dp"` (altura total `~520dp <= 540dp`) | Mantener 7 botones de `64dp` sin `ScrollView` (desbordarían los `540dp` verticales reales en Fire TV 1080p a 320 dpi) |

## 3. Archivos Afectados

- **Crear en `domain/`** (Kotlin puro, cero `import android.*`):
  - `app/src/main/java/com/futbolencasa/tv/domain/AutoFullscreenPolicy.kt`
  - `app/src/main/java/com/futbolencasa/tv/domain/FullscreenTriggerResult.kt`
- **Crear en `web/`**:
  - `app/src/main/java/com/futbolencasa/tv/web/FullscreenScript.kt`
- **Modificar en `ui/` y `res/`**:
  - `app/src/main/java/com/futbolencasa/tv/ui/MainActivity.kt`
  - `app/src/main/res/values/strings.xml`
  - `app/src/main/res/layout/activity_main.xml`
- **Crear tests JUnit 4 en `app/src/test/java/com/futbolencasa/tv/domain/`**:
  - `AutoFullscreenPolicyTest.kt`
- **Al cierre (tarea 7)**: `CHANGELOG.md`, `docs/roadmap.md`, `specs/005-pantalla-completa-video/spec.md`, `README.md`, `MEMORY.md`.

## 4. Diseño de Funciones Puras y Capas

### Capa `domain` (sin dependencias de Android)
- `AutoFullscreenState(val isEnabled: Boolean = true, val suppressedForCurrentPage: Boolean = false, val triggeredForCurrentPage: Boolean = false)`.
- `AutoFullscreenDecision(val shouldTrigger: Boolean, val nextState: AutoFullscreenState)`.
- `AutoFullscreenPolicy`:
  - `const val TRIGGER_DELAY_MS = 350L`
  - `onPlaybackDetected(state, isFullscreenActive, isMenuOpen, isErrorVisible): AutoFullscreenDecision`: dispara (`shouldTrigger = true` marcando `triggeredForCurrentPage = true`) únicamente si `state.isEnabled && !state.suppressedForCurrentPage && !state.triggeredForCurrentPage && !isFullscreenActive && !isMenuOpen && !isErrorVisible`.
  - `onManualFullscreenExit(state): AutoFullscreenState`: marca `suppressedForCurrentPage = true` para evitar reentradas en bucle en esa misma página/reproducción.
  - `onPageReset(state): AutoFullscreenState`: limpia `suppressedForCurrentPage = false` y `triggeredForCurrentPage = false` al cambiar de página o recargar.
  - `onToggleEnabled(state): AutoFullscreenState`: alterna `isEnabled` conservando el resto del estado.
- `FullscreenTriggerResult`:
  - `enum class FullscreenTriggerResult { ARMED, ALREADY_FULLSCREEN, NOT_FOUND }`
  - `fromJsResult(raw: String?): FullscreenTriggerResult`: limpia comillas JSON y espacios devolviendo `ARMED`, `ALREADY_FULLSCREEN` o `NOT_FOUND` (por defecto para `null` o desconocidos).

### Capa `web`
- `FullscreenScript.REQUEST_FULLSCREEN_JS`:
  - Si `document.fullscreenElement || document.webkitFullscreenElement` existe → devuelve `"ALREADY_FULLSCREEN"`.
  - Selecciona el mejor `<video>` visible (área `>= 200x120`) o el mayor `<iframe>` visible (área `>= 240x140`, añadiendo `allowfullscreen="true"` y `allow="fullscreen *"`).
  - Si no encuentra candidato válido → devuelve `"NOT_FOUND"`.
  - Si existe un disparador previo (`#fec-fs-trigger`) lo limpia; crea un botón fijo invisible (`2x2 px`, `top:0; left:0;`, `z-index:2147483647`, `opacity:0.001`) cuyo `click` invoca `requestFullscreen()`/`webkitRequestFullscreen()` con `.catch(() => {})` y se auto-elimina (con respaldo de `setTimeout` a `1500 ms`), devolviendo `"ARMED"`.

### Capa `ui` y `res`
- `strings.xml`: añadir `menu_auto_fullscreen_on` (`"Pantalla completa auto: Activada"`), `menu_auto_fullscreen_off` (`"Pantalla completa auto: Desactivada"`), `menu_fullscreen_now` (`"Pantalla completa ahora"`) y `fullscreen_video_not_found` (`"No se encontró vídeo en esta página"`).
- `activity_main.xml`: envolver el panel de `quickMenuOverlay` en `ScrollView` centrado (`width="580dp"`), ajustar los botones a `minHeight="52dp"`, `20sp` y `marginTop="10dp"`, y añadir `menuFullscreenNowButton` + `menuAutoFullscreenButton` cerrando el ciclo `nextFocusUp` / `nextFocusDown`.
- `MainActivity.kt`:
  - Estado `autoFullscreenState = AutoFullscreenState()` (inicia con `isEnabled = true`).
  - `webView.setOnHierarchyChangeListener`: cuando `child is SurfaceView || child is TextureView`, programa `scheduleAutoFullscreenCheck()` con `350 ms` de debounce; en `onChildViewRemoved` cancela si no quedan superficies activas.
  - En `TvWebViewClient.onPageStarted` (o `onPageFinished` si cambia URL) / `reloadCurrentPage()` / `loadSecureUrl()`: llama `onPageReset`.
  - En `executeAction(RemoteAction.ExitFullscreen)`: marca `autoFullscreenState = AutoFullscreenPolicy.onManualFullscreenExit(autoFullscreenState)` antes de salir de pantalla completa.
  - En `menuAutoFullscreenButton`: alterna `autoFullscreenState = AutoFullscreenPolicy.onToggleEnabled(...)`, actualiza etiqueta y cierra menú.
  - En `menuFullscreenNowButton`: cierra menú y ejecuta `triggerFullscreenRequest(showNotFoundHint = true)`.
  - `triggerFullscreenRequest(showNotFoundHint: Boolean)`: evalúa `FullscreenScript.REQUEST_FULLSCREEN_JS` en `webView`; si devuelve `ARMED`, despacha un toque sintético en `(1f, 1f)` sobre `webView`; si devuelve `NOT_FOUND` y `showNotFoundHint`, muestra `R.string.fullscreen_video_not_found`.
  - Cancelación limpia en `onDestroy()` y al abrir menú/error.

## 5. Estrategia de Pruebas y Verificación
1. **JUnit 4 (`.\gradlew.bat testDebugUnitTest`)**:
   - `AutoFullscreenPolicyTest`: estado inicial `isEnabled = true`; disparo único; bloqueo si desactivado, ya en fullscreen, menú abierto, error visible, ya disparado o suprimido; `onManualFullscreenExit` suprime reentrada; `onPageReset` restaura elegibilidad; `onToggleEnabled` alterna; `FullscreenTriggerResult.fromJsResult` cubre `"\"ARMED\""`, `"\"ALREADY_FULLSCREEN\""`, `"\"NOT_FOUND\""`, `"null"`, `null` y espacios.
2. **Pureza de `domain`**: `Select-String` comprobando 0 `import android.` en `domain/*.kt` y `domain/model/*.kt`.
3. **Lint y Build**: `.\gradlew.bat lintDebug` (0 errores) y `.\gradlew.bat assembleDebug`.
4. **Verificación manual en Fire TV (`adb install -r`)**: validar RF-01..RF-09 en el dispositivo real (entrada automática al reproducir partido, imagen 1920x1080 centrada, salida con *Atrás* sin bucle, reinicio al cambiar de partido o recargar, menú rápido legible con sus 7 opciones y aviso al pulsar `"Pantalla completa ahora"` en la agenda).

## 6. Riesgos y Mitigaciones
- **Restricciones en reproductor de origen cruzado o doble iframe**: `.catch(() => {})` garantiza degradación silenciosa, quedando disponibles tanto el icono del reproductor (con el puntero de `004`) como `"Pantalla completa ahora"`.
- **Aparición temprana de `SurfaceView` antes del montaje final del reproductor**: el debounce de `350 ms` absorbe cambios iniciales del DOM y se cancela si se abre menú, error o cambia de página.
