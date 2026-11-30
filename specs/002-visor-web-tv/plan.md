# Plan Técnico — Spec 002: Visor Web para TV

## 1. Resumen
Sustituir la pantalla provisional de `001-setup-inicial` por un visor `WebView` a pantalla completa en versión de escritorio que carga directamente `https://futbol-libre.app/futbollibre`, mantiene la pantalla encendida, gestiona el mando a distancia (Atrás en historial, doble Atrás de 2 s para salir, menú rápido con `☰` y recarga rápida con `⏪`), bloquea esquemas distintos de HTTPS y descargas automáticas, y presenta una pantalla de error en español manejable con D-pad ante fallos del documento principal.

## 2. Decisiones Técnicas

| Decisión | Elección | Alternativa descartada y motivo |
| :--- | :--- | :--- |
| Validación de URLs | `java.net.URI` en `domain/UrlValidator.kt` (sin `android.net.Uri`) | `android.net.Uri` (acoplaría `domain` a Android y obligaría a usar Robolectric o tests instrumentados) |
| User-Agent de escritorio | `domain/DesktopUserAgent.kt` transforma el UA real del sistema sustituyendo `(Linux; Android ...)` por `(X11; Linux x86_64)` y eliminando `Mobile` y `Version/4.0`, con fallback a Chrome 131 desktop | UA fijo hardcodeado (puede desalinearse con la versión real de Chromium de Fire OS y activar bloqueos) |
| Política de teclas y doble Atrás | `domain/RemoteKeyMapper.kt` como función pura que recibe `ViewerKeyState` y `nowMs: Long` (ventana `2_000L`) y devuelve `KeyMappingResult(action, nextLastRootBackPressMs)` | Temporizador acoplado a `MainActivity` y `System.currentTimeMillis()` (difícil de testear de forma determinista) |
| Aviso de salida | `TextView` nativo (`exitHintBanner`) en `activity_main.xml` a `24sp` con cancelación limpia | `Toast.makeText` (tamaño pequeño e inconsistente sobre modo inmersivo en Fire OS 8) |
| Seguimiento de error en frame principal | `TvWebViewClient` actúa solo en `isForMainFrame`; `onReceivedSslError` siempre cancela y solo muestra error en URL principal; flag `mainFrameFailed` + `lastAttemptedUrl` para que reintentar funcione tras fallo inicial | Depender solo de `webView.reload()` (falla cuando la carga inicial nunca se completó) |
| Consumo de `ACTION_UP` en mando | En `dispatchKeyEvent`, si `BACK`, `MENU` o `REWIND` se consumen en `ACTION_DOWN`, también se consume su `ACTION_UP` correspondiente | Consumir solo `ACTION_DOWN` (dejaría pasar `ACTION_UP` a `Activity.onBackPressed()` cerrando la app al cerrar el menú o mostrar el aviso) |
| Pantalla siempre encendida | `WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON` en `MainActivity.onCreate` | Permiso `WAKE_LOCK` (innecesario y añade un permiso más en el manifiesto) |

## 3. Archivos Afectados

- **Crear en `domain/`** (Kotlin puro, cero `import android.*`):
  - `app/src/main/java/com/futbolencasa/tv/domain/UrlValidator.kt`
  - `app/src/main/java/com/futbolencasa/tv/domain/DesktopUserAgent.kt`
  - `app/src/main/java/com/futbolencasa/tv/domain/RemoteKeyMapper.kt`
  - `app/src/main/java/com/futbolencasa/tv/domain/model/RemoteKey.kt`
  - `app/src/main/java/com/futbolencasa/tv/domain/model/RemoteAction.kt`
- **Crear en `web/`**:
  - `app/src/main/java/com/futbolencasa/tv/web/WebError.kt`
  - `app/src/main/java/com/futbolencasa/tv/web/TvWebViewClient.kt`
  - `app/src/main/java/com/futbolencasa/tv/web/TvWebChromeClient.kt`
- **Crear / modificar en `ui/` y `res/`**:
  - Crear `app/src/main/java/com/futbolencasa/tv/ui/KeyEventAdapter.kt`
  - Modificar `app/src/main/java/com/futbolencasa/tv/ui/MainActivity.kt`
  - Modificar `app/src/main/res/layout/activity_main.xml`
  - Modificar `app/src/main/res/values/strings.xml` y `app/src/main/res/values/colors.xml`
  - Crear `app/src/main/res/drawable/tv_button_bg.xml`, `tv_panel_bg.xml` y `tv_hint_bg.xml`
- **Crear en `app/src/test/java/com/futbolencasa/tv/domain/`** (JUnit 4):
  - `UrlValidatorTest.kt`
  - `DesktopUserAgentTest.kt`
  - `RemoteKeyMapperTest.kt`
- **Al cierre (tarea 8)**: `CHANGELOG.md`, `docs/roadmap.md`, `specs/002-visor-web-tv/spec.md`, `README.md`, `MEMORY.md`.

## 4. Diseño de Funciones Puras y Capas

### Capa `domain` (sin dependencias de Android)
- `UrlValidator`:
  - `const val DEFAULT_HOME_URL = "https://futbol-libre.app/futbollibre"`
  - `isAllowedHttpsUrl(rawUrl: String): Boolean` (valida sintaxis con `java.net.URI`, esquema `https` exacto ignorando mayúsculas y `host` no nulo/no vacío).
  - `extractHost(rawUrl: String): String?` (normaliza en minúsculas).
  - `isBlockedNavigationUrl(rawUrl: String): Boolean` (`!isAllowedHttpsUrl(rawUrl)` — bloquea `http://`, `intent://`, `market://`, `file://`, `javascript:`, `data:` o malformadas).
  - `isHttpErrorStatus(statusCode: Int): Boolean` (`statusCode >= 400`).
- `DesktopUserAgent`:
  - `toDesktop(defaultUa: String): String`: si `defaultUa` está en blanco o no contiene `Mozilla/`, devuelve el UA fallback de Chrome 131 Linux x86_64; si ya es escritorio válido sin tokens móviles, preserva y normaliza espacios; si es Android/WebView, reemplaza el bloque `(Linux; Android ...)` por `(X11; Linux x86_64)` y elimina `Mobile` y `Version/4.0`, conservando el resto (incluyendo `Chrome/<versión>`).
- `RemoteKey` enum: `UP, DOWN, LEFT, RIGHT, CENTER, BACK, MENU, PLAY_PAUSE, REWIND, FAST_FORWARD, OTHER`.
- `RemoteAction` sealed: `NavigateBack`, `WarnExit`, `ExitApp`, `OpenMenu`, `CloseMenu`, `Reload`, `PassThrough`.
- `RemoteKeyMapper`:
  - `data class ViewerKeyState(val isMenuOpen: Boolean, val isErrorVisible: Boolean, val canGoBack: Boolean, val lastRootBackPressMs: Long?)`
  - `data class KeyMappingResult(val action: RemoteAction, val nextLastRootBackPressMs: Long?)`
  - `fun map(key: RemoteKey, state: ViewerKeyState, nowMs: Long, exitWindowMs: Long = 2_000L): KeyMappingResult`:
    - Si `state.isMenuOpen`: `BACK` o `MENU` → `CloseMenu` (reseteando `lastRootBackPressMs = null`), el resto → `PassThrough`.
    - Si `state.isErrorVisible`: `MENU` → `OpenMenu`, `REWIND` → `Reload`, el resto (incluido `BACK` con lógica de doble Atrás o navegación D-pad sobre los botones de error) respeta la prioridad: `BACK` sigue la regla raíz/salir si no hay historial o `NavigateBack` si lo hay, `UP/DOWN/LEFT/RIGHT/CENTER` → `PassThrough` para que el D-pad mueva el foco entre `"Reintentar"` e `"Ir al inicio"`.
    - En visor normal: `MENU` → `OpenMenu`; `REWIND` → `Reload`; `BACK` con `canGoBack == true` → `NavigateBack` (limpiando `lastRootBackPressMs`); `BACK` sin historial → si `lastRootBackPressMs != null` y `nowMs - lastRootBackPressMs in 0..exitWindowMs` → `ExitApp`, en caso contrario → `WarnExit` guardando `nowMs`; el resto → `PassThrough`.

### Capa `web`
- `WebError`: sealed (`Network(val errorCode: Int)`, `Http(val statusCode: Int)`, `Ssl`, `InvalidUrl`).
- `TvWebViewClient`: callback para inicio/fin de carga, barra de progreso y error del frame principal. Mantiene `lastAttemptedUrl` y `mainFrameFailed`.
  - `shouldOverrideUrlLoading`: bloquea mediante `UrlValidator.isBlockedNavigationUrl(url)`.
  - `onPageStarted` (si `url == lastAttemptedUrl` o navegación principal): limpia `mainFrameFailed` y notifica carga.
  - `onReceivedError` y `onReceivedHttpError`: solo actúan cuando `request.isForMainFrame` (y en HTTP cuando `UrlValidator.isHttpErrorStatus(statusCode)`); marcan `mainFrameFailed = true` y notifican `WebError`.
  - `onReceivedSslError`: siempre ejecuta `handler.cancel()`; muestra `WebError.Ssl` si la URL corresponde al documento principal.
  - `onPageFinished`: oculta indicador de carga y mantiene visible el overlay de error si `mainFrameFailed == true`.
- `TvWebChromeClient`: actualiza el progreso de carga (0–100) en `onProgressChanged`.

### Capa `ui` y Recursos (`res`)
- `KeyEventAdapter`: traduce `KeyEvent.keyCode` (`KEYCODE_BACK`, `KEYCODE_MENU`, `KEYCODE_MEDIA_REWIND`, `KEYCODE_DPAD_*`, `KEYCODE_DPAD_CENTER`/`KEYCODE_ENTER`, etc.) a `RemoteKey`.
- `MainActivity`:
  - Mantiene `FLAG_KEEP_SCREEN_ON` y modo inmersivo (`hideSystemBars()`).
  - Configura `WebView`: `javaScriptEnabled = true` (`@SuppressLint("SetJavaScriptEnabled")`), `domStorageEnabled = true`, `mediaPlaybackRequiresUserGesture = false`, `allowFileAccess = false`, `allowContentAccess = false`, `mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW`, `useWideViewPort = true`, `loadWithOverviewMode = true`, `userAgentString = DesktopUserAgent.toDesktop(...)`, `DownloadListener` vacío (sin descargas) y sin `addJavascriptInterface`.
  - Carga `UrlValidator.DEFAULT_HOME_URL` validando antes con `isAllowedHttpsUrl`.
  - Gestiona `dispatchKeyEvent` consumiendo tanto `ACTION_DOWN` como `ACTION_UP` de teclas mapeadas a acciones distintas de `PassThrough`.
  - Al mostrar `errorOverlay` enfoca `retryButton`; al abrir `quickMenuOverlay` enfoca `menuReloadButton`; al cerrar restaura el foco al `WebView` y reaplica `hideSystemBars()`.
  - Libera limpiamente el `WebView` en `onDestroy()` (parar carga, desvincular clientes, remover del contenedor y `destroy()`).
- `activity_main.xml`: `FrameLayout` raíz con `webView`, `ProgressBar` horizontal superior (`loadingBar`, `6dp`), `errorOverlay` (`errorTitle`, `errorDetail`, `retryButton`, `errorHomeButton`), `quickMenuOverlay` (`menuReloadButton`, `menuHomeButton`, `menuExitButton`) y `exitHintBanner`. Drawables `tv_button_bg.xml`, `tv_panel_bg.xml` y `tv_hint_bg.xml` con contraste alto y borde de foco muy visible a 1080p.

## 5. Estrategia de Pruebas y Verificación
1. **Pruebas unitarias JUnit 4** (`$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'; .\gradlew.bat testDebugUnitTest`):
   - `UrlValidatorTest`: `https` válido, `http`, `intent://`, `market://`, `file://`, `javascript:`, `data:`, vacío/malformado, `extractHost`, códigos HTTP `200`/`399`/`400`/`404`/`500`.
   - `DesktopUserAgentTest`: UA típico Fire TV (`Android`, `wv`, `Mobile`, `Version/4.0`), UA vacío/inválido (fallback), UA ya escritorio.
   - `RemoteKeyMapperTest`: menú abierto (`BACK`, `MENU`, D-pad), pantalla error visible (`MENU`, `REWIND`, `BACK`, D-pad), visor normal (`BACK` con historial, `BACK` raíz 1ª vez, 2ª vez en `0..2000 ms`, 2ª vez a `2001 ms`, salto de reloj negativo, `MENU`, `REWIND`, otras teclas).
2. **Pureza de `domain`**: `Select-String -Path app/src/main/java/com/futbolencasa/tv/domain/*.kt, app/src/main/java/com/futbolencasa/tv/domain/model/*.kt -Pattern 'import android\.'` debe devolver 0 coincidencias.
3. **Lint y Build**: `.\gradlew.bat lintDebug` (0 errores) y `.\gradlew.bat assembleDebug`.
4. **Verificación manual en Fire TV Stick 4K Plus** (`adb install -r`): comprobar RF-01..RF-12 y casos límite.

## 6. Riesgos y Mitigaciones
- **Anuncios y ventanas emergentes durante la prueba de `002`**: el bloqueador de anuncios y pop-ups se implementa en la spec `003-bloqueo-anuncios`. En la prueba manual de `002` nos centraremos en la carga de la agenda en vista escritorio, el uso del mando (`☰`, `⏪`, Atrás / doble Atrás), el mantenimiento de pantalla encendida y la pantalla de error offline.
- **Tecla Menú (`☰`) del mando Fire TV**: habitualmente envía `KEYCODE_MENU`; `REWIND` (`⏪`) proporciona además recarga directa y validaremos `KEYCODE_MENU` en el dispositivo real durante la tarea 7.
