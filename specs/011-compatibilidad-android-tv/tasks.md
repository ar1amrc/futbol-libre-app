# Tareas — Spec 011: Compatibilidad con Android TV / Google TV y TV Boxes

- [x] **1. TDD — `DevicePlatformPolicy`, `BackLongPressPolicy` y refuerzo de `DesktopUserAgent` (`domain`, Kotlin puro)**
  Crear `DevicePlatformPolicyTest.kt` y `BackLongPressPolicyTest.kt`, ampliar `DesktopUserAgentTest.kt` con User-Agents Android TV/Google TV/TV Box e implementar `DevicePlatformPolicy`, `BackLongPressPolicy` y el refuerzo de `DesktopUserAgent` sin `import android.*` ni `org.json.*`.
  *Hecho cuando*: `.\gradlew.bat testDebugUnitTest` pasa todas las pruebas nuevas y existentes en verde.

- [x] **2. Mapeo ampliado de mandos TV (`KeyEventAdapter`, `SettingsActivity`, `BlocklistActivity`)**
  Ampliar `KeyEventAdapter.fromKeyCode` con teclas de Google TV / Android TV / Smart TV / TV Box (`INFO`, `SETTINGS`, `GUIDE`, `BOOKMARK`, `ESCAPE`, `F5`, `REFRESH`, `PROG_RED/BLUE/YELLOW`, `BUTTON_A/B/X/START`), añadir `isBackEquivalentKeyCode` y aplicarlo en `SettingsActivity` y `BlocklistActivity`.
  *Hecho cuando*: `.\gradlew.bat compileDebugKotlin` compila sin errores y `ESC`/`BUTTON_B` cierran ajustes y modales igual que `BACK`.

- [x] **3. Recursos TV, *overscan*, manifiesto y cascada de ajustes (`strings.xml`, layouts, `AndroidManifest.xml`, `UpdateFlowController`)**
  Añadir la pista `menu_shortcut_hint` al menú rápido, textos neutros (`"del televisor"`) y error de `WebView` ausente en `strings.xml`; ajustar `paddingHorizontal="40dp"` en `activity_settings.xml` y `activity_blocklist.xml`; declarar `android:banner` en `MainActivity`; añadir la cascada `ACTION_MANAGE_UNKNOWN_APP_SOURCES` → `ACTION_SECURITY_SETTINGS` → `ACTION_SETTINGS` en `UpdateFlowController`.
  *Hecho cuando*: `.\gradlew.bat lintDebug` no reporta errores en recursos ni manifiesto y el menú rápido cabe sin recortes en `960×540 dp`.

- [x] **4. Integración en `MainActivity` y versión `1.0.0` (`app/build.gradle.kts`, `MainActivity.kt`)**
  Subir a `versionCode = 6` / `versionName = "1.0.0"`, aplicar `DevicePlatformPolicy` (transparencia en Fire TV y fondo opaco en Android TV estándar), integrar `BackLongPressPolicy` (`600 ms` manteniendo `Atrás`) y capturar de forma segura una posible ausencia del motor `WebView` al arrancar.
  *Hecho cuando*: `.\gradlew.bat assembleDebug` y `assembleRelease` compilan sin errores manteniendo intacto el comportamiento de Fire TV.

- [x] **5. Verificación automática (tests, pureza de `domain`, `lintDebug`, APKs, firma y emulador)**
  Ejecutar `testDebugUnitTest`, `lintDebug`, `assembleDebug`, `assembleRelease`, verificar firma con `apksigner`, confirmar 0 `import android.` / `org.json.` en `domain/` y comprobar si hay emulador Android TV disponible (`emulator -list-avds`).
  *Hecho cuando*: todas las pruebas pasan, `lintDebug` reporta 0 errores y los dos APKs quedan verificados.

- [x] **6. Verificación manual en Fire TV real (y emulador Android TV si existe AVD)**
  Instalar el APK `release` (`1.0.0`) en el Fire TV real y comprobar con el usuario la ausencia de regresiones (vídeo fullscreen, cursor, listas, ajustes) más la apertura del menú manteniendo pulsado `Atrás` (`~600 ms`), la línea de ayuda del menú y los márgenes de ajustes.
  *Hecho cuando*: el usuario confirma el funcionamiento correcto en su Fire TV.

- [x] **7. Cierre de Spec 011 y Fase 2 (`CHANGELOG`, `roadmap`, `spec`, `README`, `MEMORY`) y subida a GitHub (`git push`)**
  Actualizar `CHANGELOG.md` (`1.0.0`), `specs/011-compatibilidad-android-tv/spec.md` (`completado`), `docs/roadmap.md` (`011` → `Completado` y Fase 2 → `Completada`), `README.md` y `MEMORY.md`, comprobar `git status` (sin secretos ni keystores) y hacer commit + `git push`.
  *Hecho cuando*: toda la documentación refleja el cierre de `011` y Fase 2, y está subida en `origin/main`.
