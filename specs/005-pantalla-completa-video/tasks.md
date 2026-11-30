# Tareas — Spec 005: Pantalla Completa Automática de Vídeo

- [x] **1. TDD — `AutoFullscreenPolicy` y `FullscreenTriggerResult` (`domain`)**
  Escribir `AutoFullscreenPolicyTest.kt` y luego implementar `AutoFullscreenPolicy.kt` y `FullscreenTriggerResult.kt` en Kotlin puro sin `import android.*`.
  *Hecho cuando*: `.\gradlew.bat testDebugUnitTest` pasa todos los escenarios anti-bucle, estados de menú/error/fullscreen y parseo de resultados JS.

- [x] **2. Script seguro de pantalla completa (`web/FullscreenScript.kt`)**
  Crear `FullscreenScript.kt` con la selección de `<video>`/`<iframe>` principal y el disparador transitorio `2x2 px` con autolimpieza (sin `@JavascriptInterface`).
  *Hecho cuando*: `.\gradlew.bat compileDebugKotlin` compila sin errores.

- [x] **3. Recursos y menú rápido adaptado a `540dp` (`res`)**
  Añadir cadenas en español en `strings.xml` y actualizar `activity_main.xml` con `ScrollView`, ancho `580dp`, botones compactos (`52dp`/`20sp`), `menuFullscreenNowButton` y `menuAutoFullscreenButton` cerrando el ciclo D-pad.
  *Hecho cuando*: los recursos compilan sin errores y la navegación D-pad del menú rápido es completa.

- [x] **4. Integración completa en `MainActivity.kt`**
  Conectar `AutoFullscreenPolicy`, `OnHierarchyChangeListener` con debounce de `350 ms`, `evaluateJavascript` + toque sintético en `(1f, 1f)`, reset en navegación/recarga, supresión al salir con *Atrás*, opciones del menú rápido y limpieza en `onDestroy`.
  *Hecho cuando*: `.\gradlew.bat assembleDebug` genera `app-debug.apk`.

- [x] **5. Verificación automática (tests, pureza de `domain` y lint)**
  Ejecutar `testDebugUnitTest`, `lintDebug`, `assembleDebug` y comprobar 0 `import android.` en `domain/`.
  *Hecho cuando*: todos los tests pasan, `lintDebug` reporta 0 errores y `domain` está libre de dependencias Android.

- [x] **6. Verificación manual en Fire TV**
  Instalar el APK con `adb install -r` y validar con el usuario RF-01..RF-09 en el Fire TV real.
  *Hecho cuando*: el usuario confirma el funcionamiento correcto en su Fire TV.

- [x] **7. Documentación y cierre de la spec**
  Actualizar `CHANGELOG.md` (`0.5.0`), `docs/roadmap.md` (`005-pantalla-completa-video` → `Completado`), `specs/005-pantalla-completa-video/spec.md` (`completado`), `README.md` y `MEMORY.md`.
  *Hecho cuando*: los 5 archivos reflejan el cierre de la spec `005`.
