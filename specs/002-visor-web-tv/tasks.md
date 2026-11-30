# Tareas — Spec 002: Visor Web para TV

- [x] **1. TDD — Validación de URLs y User-Agent de escritorio (`domain`)**
  Escribir `UrlValidatorTest.kt` y `DesktopUserAgentTest.kt` y luego implementar `UrlValidator.kt` y `DesktopUserAgent.kt` en Kotlin puro sin `import android.*`.
  *Hecho cuando*: `.\gradlew.bat testDebugUnitTest` pasa con todos los casos positivos y límite de URLs y User-Agent.

- [x] **2. TDD — Modelo y política de teclas del mando (`domain`)**
  Escribir `RemoteKeyMapperTest.kt` y luego implementar `RemoteKey.kt`, `RemoteAction.kt` y `RemoteKeyMapper.kt`.
  *Hecho cuando*: `.\gradlew.bat testDebugUnitTest` pasa con todos los escenarios de mando y la ventana de doble Atrás (2000 ms).

- [x] **3. Clientes del visor web (`web`) y adaptador de teclas (`ui`)**
  Implementar `WebError.kt`, `TvWebViewClient.kt`, `TvWebChromeClient.kt` y `KeyEventAdapter.kt`.
  *Hecho cuando*: `.\gradlew.bat compileDebugKotlin` finaliza sin errores.

- [x] **4. Recursos visuales y layout TV (`res`)**
  Añadir cadenas en español en `strings.xml`, colores en `colors.xml`, drawables de foco TV (`tv_button_bg.xml`, `tv_panel_bg.xml`, `tv_hint_bg.xml`) y actualizar `activity_main.xml`.
  *Hecho cuando*: los recursos compilan sin errores y todos los textos están externalizados en español.

- [x] **5. Integración completa en `MainActivity.kt`**
  Conectar `WebView` (modo escritorio, HTTPS, sin `addJavascriptInterface`, sin descargas, `FLAG_KEEP_SCREEN_ON`), clientes web, `KeyEventAdapter`, `RemoteKeyMapper`, gestión de foco D-pad, aviso de doble Atrás y limpieza en `onDestroy`.
  *Hecho cuando*: `.\gradlew.bat assembleDebug` genera `app-debug.apk`.

- [x] **6. Verificación automática (tests, pureza de `domain` y lint)**
  Ejecutar `testDebugUnitTest`, `lintDebug`, `assembleDebug` y comprobar que `domain` no contiene ningún `import android.*`.
  *Hecho cuando*: todos los tests pasan, `lintDebug` reporta 0 errores y `domain` está libre de dependencias Android.

- [x] **7. Verificación manual en Fire TV**
  Guiar al usuario en `adb install -r` y validar RF-01..RF-12 y los casos límite con el mando real.
  *Hecho cuando*: el usuario confirma el comportamiento correcto en su Fire TV.

- [x] **8. Documentación y cierre de la spec**
  Actualizar `CHANGELOG.md` (`0.2.0`), `docs/roadmap.md` (`002-visor-web-tv` → `Completado`), `specs/002-visor-web-tv/spec.md` (`completado`), `README.md` y `MEMORY.md`.
  *Hecho cuando*: los 5 archivos reflejan el cierre de la spec `002`.
