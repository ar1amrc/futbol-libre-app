# Plan Técnico — Spec 011: Compatibilidad con Android TV / Google TV y TV Boxes

## 1. Resumen Técnico
Esta especificación prepara **Fútbol en Casa** para funcionar de forma fiable en todo **Android TV, Google TV y TV Boxes** sin introducir ninguna regresión en **Fire TV Stick 4K Plus**:

- **Lógica pura en `domain/` (Kotlin puro, cero `android.*` ni `org.json.*`, 100 % TDD JUnit 4)**:
  - `DevicePlatformPolicy.kt`: distingue Fire TV (`Amazon` / modelos `AFT*` / producto `FireTV`) frente a Android TV / Google TV / TV Boxes genéricos para seleccionar transparencia de `NoPunchingSurfaceView` vs fondos opacos en `Android System WebView`.
  - `BackLongPressPolicy.kt`: máquina de estados pura para abrir el menú rápido al mantener pulsado `Atrás` (`≥ 600 ms`), manteniendo la respuesta inmediata en pulsación corta y suprimiendo cualquier efecto secundario al soltar la tecla tras la apertura.
  - `DesktopUserAgent.kt`: refuerzo para limpiar tokens sueltos `wv` fuera de paréntesis en *User-Agents* de Google TV, Nvidia Shield, Xiaomi Mi Box y TV Boxes AOSP.
- **Controles universales, motor web resiliente, *overscan* y launcher TV en `ui/`, `res/` y `AndroidManifest.xml`**:
  - `KeyEventAdapter.kt` + `SettingsActivity.kt` + `BlocklistActivity.kt`: mapeo ampliado de teclas estándar (`INFO`, `SETTINGS`, `GUIDE`, `BOOKMARK`, `BUTTON_START`/`X`/`A`/`B`, `ESCAPE`, `F5`, `REFRESH`, teclas de color `PROG_RED`/`BLUE`/`YELLOW`).
  - `MainActivity.kt`: aplicación del perfil de plataforma, temporizador de `600 ms` para pulsación larga de `Atrás` y captura controlada si falta `WebView` del sistema.
  - `activity_settings.xml`, `activity_blocklist.xml`, `activity_main.xml`, `strings.xml`, `AndroidManifest.xml` y `UpdateFlowController.kt`: márgenes seguros contra *overscan* (`40dp` horizontales), pista breve de controles en `☰`, textos neutros (`"del televisor"`), banner explícito en `MainActivity` y cascada de ajustes de instalación (`ACTION_MANAGE_UNKNOWN_APP_SOURCES` → `ACTION_SECURITY_SETTINGS` → `ACTION_SETTINGS`).

---

## 2. Arquitectura y Cambios por Archivo

### Capa `domain/` (Kotlin puro, cero `android.*` ni `org.json.*`)

1. **`app/src/main/java/com/futbolencasa/tv/domain/DevicePlatformPolicy.kt`** *(nuevo)*:
   - `data class DeviceCompatibilityProfile(val isFireTv: Boolean, val requiresTransparentWebView: Boolean, val requiresFullscreenSurfaceAlignment: Boolean, val useOpaqueFullscreenBackdrop: Boolean)`
   - `object DevicePlatformPolicy`: `fun resolve(manufacturer: String?, model: String?, product: String? = null): DeviceCompatibilityProfile`:
     - Detecta Fire TV cuando `manufacturer` contiene `"amazon"` (ignorando mayúsculas) o cuando `model`/`product` empiezan por `"AFT"` o contienen `"firetv"` / `"fire tv"`.
     - Fire TV: `isFireTv = true`, `requiresTransparentWebView = true`, `requiresFullscreenSurfaceAlignment = true`, `useOpaqueFullscreenBackdrop = false`.
     - Android TV / Google TV / TV Box estándar: `isFireTv = false`, `requiresTransparentWebView = false`, `requiresFullscreenSurfaceAlignment = false`, `useOpaqueFullscreenBackdrop = true`.

2. **`app/src/main/java/com/futbolencasa/tv/domain/BackLongPressPolicy.kt`** *(nuevo)*:
   - `const val LONG_PRESS_THRESHOLD_MS = 600L`
   - `data class BackPressState(val isTracking: Boolean = false, val longPressTriggered: Boolean = false, val downAtMs: Long? = null)`
   - `enum class BackPressDecision { START_TIMER, OPEN_MENU, SHORT_PRESS_ACTION, PASS_THROUGH, IGNORE }`
   - `data class BackPressTransition(val state: BackPressState, val decision: BackPressDecision)`
   - `object BackLongPressPolicy`:
     - `onBackDown(state, isMenuOpen, isBlockingOverlayVisible, nowMs, repeatCount)`: si `isMenuOpen` o `isBlockingOverlayVisible` en `repeatCount == 0` devuelve `SHORT_PRESS_ACTION` inmediato; en repeticiones (`repeatCount > 0`) mientras sigue rastreando, dispara `OPEN_MENU` si `(nowMs - downAtMs) >= LONG_PRESS_THRESHOLD_MS`, o `IGNORE`; al primer `DOWN` inicia el rastreo (`START_TIMER`).
     - `onLongPressTimeout(state)`: si `isTracking && !longPressTriggered`, marca `longPressTriggered = true` y devuelve `OPEN_MENU`.
     - `onBackUp(state)`: si `longPressTriggered` reinicia el estado y devuelve `IGNORE`; si `isTracking` reinicia el estado y devuelve `SHORT_PRESS_ACTION`; en otro caso devuelve `PASS_THROUGH`.
     - `reset()`: estado limpio.

3. **`app/src/main/java/com/futbolencasa/tv/domain/DesktopUserAgent.kt`** *(refuerzo mínimo)*:
   - Añadir limpieza del token suelto `wv` (`Regex("\\bwv\\b")`) tras limpiar el bloque de plataforma y `Version/x.y` + `Mobile`.

---

### Capa `ui/`, `res/` y configuración

4. **`app/build.gradle.kts`** y **`app/src/main/AndroidManifest.xml`**:
   - Subir a `versionCode = 6` y `versionName = "1.0.0"`.
   - Añadir `android:banner="@drawable/banner"` explícito también en `<activity android:name=".ui.MainActivity" ... />` manteniendo el de `<application>`, `LEANBACK_LAUNCHER` + `LAUNCHER`, `leanback` y `touchscreen` (`required="false"`).

5. **`app/src/main/java/com/futbolencasa/tv/ui/KeyEventAdapter.kt`**:
   - Extender `fromKeyCode(keyCode: Int)` según `RF-03`:
     - `KEYCODE_DPAD_CENTER`, `KEYCODE_ENTER`, `KEYCODE_NUMPAD_ENTER`, `KEYCODE_BUTTON_A` → `RemoteKey.CENTER`
     - `KEYCODE_BACK`, `KEYCODE_ESCAPE`, `KEYCODE_BUTTON_B` → `RemoteKey.BACK`
     - `KEYCODE_MENU`, `KEYCODE_INFO`, `KEYCODE_SETTINGS`, `KEYCODE_GUIDE`, `KEYCODE_BOOKMARK`, `KEYCODE_BUTTON_START`, `KEYCODE_BUTTON_X` → `RemoteKey.MENU`
     - `KEYCODE_MEDIA_REWIND`, `KEYCODE_F5`, `KEYCODE_REFRESH`, `KEYCODE_PROG_RED` → `RemoteKey.REWIND`
     - `KEYCODE_MEDIA_FAST_FORWARD`, `KEYCODE_PROG_BLUE`, `KEYCODE_PROG_YELLOW` → `RemoteKey.FAST_FORWARD`

6. **`app/src/main/res/values/strings.xml`**, **`activity_main.xml`**, **`activity_settings.xml`** y **`activity_blocklist.xml`**:
   - En `strings.xml`: añadir `menu_shortcut_hint` (`"Menú: ☰ o mantener Atrás"`), `error_title_webview_missing` (`"Navegador del sistema no disponible"`) y `error_detail_webview_missing` (`"Este televisor no tiene Android System WebView disponible o está desactivado."`); cambiar `"del Fire TV"` → `"del televisor"` en `error_detail_network` y `update_error_network`.
   - En `activity_main.xml`: incluir `<TextView>` discreto (`menuShortcutHint`) debajo del título del menú rápido en `#D1E7DA` (`14sp`).
   - En `activity_settings.xml` y `activity_blocklist.xml`: cambiar `android:padding="28dp"` por `android:paddingHorizontal="40dp"` y `android:paddingVertical="28dp"` para proteger contra *overscan* (~5 %).

7. **`app/src/main/java/com/futbolencasa/tv/ui/SettingsActivity.kt`**, **`BlocklistActivity.kt`** y **`UpdateFlowController.kt`**:
   - Extraer `isBackEquivalentKeyCode(keyCode)` (en `KeyEventAdapter`: `KEYCODE_BACK`, `KEYCODE_ESCAPE`, `KEYCODE_BUTTON_B`) y aplicarlo en `SettingsActivity` y `BlocklistActivity` para cerrar modales o salir con `ESC` / `BUTTON_B`.
   - En `UpdateFlowController.openUnknownSourcesSettings()`: probar en cascada `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES` → `Settings.ACTION_SECURITY_SETTINGS` → `Settings.ACTION_SETTINGS` capturando excepciones entre pasos.

8. **`app/src/main/java/com/futbolencasa/tv/ui/MainActivity.kt`**:
   - Resolver `deviceProfile = DevicePlatformPolicy.resolve(Build.MANUFACTURER, Build.MODEL, Build.PRODUCT)`.
   - En `setContentView(...)`: capturar fallos de inicialización de `WebView` (`AndroidRuntimeException` / `MissingWebViewPackageException`) mostrando un layout de error limpio en español con botón `Salir` enfocable con D-pad (`showMissingWebViewError()`).
   - Aplicar `deviceProfile`: si `requiresTransparentWebView` (`Fire TV`), mantener `webView.setBackgroundColor(Color.TRANSPARENT)` + `fullscreenContainer` transparente + `alignFullscreenSurfaceChild()`; en Android TV / Google TV (`useOpaqueFullscreenBackdrop`), aplicar `@color/background` al `webView` y `Color.BLACK` a `fullscreenContainer`.
   - En `dispatchKeyEvent(...)`: manejar `RemoteKey.BACK` con `BackLongPressPolicy` + `backLongPressRunnable` a `600 ms` sobre `mainHandler` (cancelando en `onPause()`, `onDestroy()` y cuando se abra/cierre un overlay).

---

## 3. Estrategia TDD y Verificación
1. **Pruebas JUnit 4 (`app/src/test/java/com/futbolencasa/tv/domain/`)**:
   - `DevicePlatformPolicyTest.kt` *(nuevo)*: Fire TV (`Amazon` / `AFTKA` / `AFTS`), Chromecast con Google TV, Nvidia Shield, Xiaomi Mi Box y TV Box AOSP genérico.
   - `BackLongPressPolicyTest.kt` *(nuevo)*: pulsación corta (< 600 ms), timeout a los 600 ms, liberación tras apertura por pulsación larga (suprimida), repeticiones de teclado y prioridad cuando el menú está abierto o hay overlay bloqueante.
   - `DesktopUserAgentTest.kt` *(ampliación)*: UAs de Chromecast/Google TV, Nvidia Shield, Xiaomi Mi Box y TV Box AOSP con token `; wv)`.
2. **Verificación automática y emulador/dispositivo**:
   - Confirmar 0 `import android.` ni `import org.json.` en `domain/`.
   - Ejecutar `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleRelease` y verificar `apksigner`.
   - Comprobar AVDs disponibles con `emulator -list-avds` (y probar en emulador Android TV 1080p si existe uno configurado) e instalar `app-release.apk` (`v0.11.0`) en el Fire TV Stick 4K Plus real para confirmar cero regresiones y probar la pulsación larga de `Atrás`, pista en el menú, textos neutros y márgenes de ajustes.

---

## 4. Riesgos y Mitigaciones
- **Regresión en Fire TV (`NoPunchingSurfaceView`)**: mitigado aislando el comportamiento Fire TV mediante `deviceProfile.isFireTv == true` con los mismos colores y alineación ya validados.
- **Conflicto entre pulsación corta y larga de `Atrás`**: mitigado ejecutando el cierre del menú en `ACTION_DOWN` cuando ya está abierto y bloqueando cualquier acción en `ACTION_UP` una vez alcanzado el umbral de `600 ms`.
- **Mandos Bluetooth / TV Box sin repetición `repeatCount > 0`**: mitigado con `mainHandler.postDelayed(backLongPressRunnable, 600L)` además de soportar `repeatCount > 0`.
