# Tareas — Spec 004: Puntero Virtual Controlado con el Mando

- [x] **1. TDD — `CursorController` (`domain`)**
  Escribir `CursorControllerTest.kt` y luego implementar `CursorController.kt` en Kotlin puro sin `import android.*`.
  *Hecho cuando*: `.\gradlew.bat testDebugUnitTest` pasa todos los casos de centrado, límites, aceleración y scroll en bordes.

- [x] **2. TDD — Extensión de `RemoteAction` y `RemoteKeyMapper` (`domain`)**
  Ampliar `RemoteKeyMapperTest.kt` y luego actualizar `RemoteAction.kt` y `RemoteKeyMapper.kt` (`ToggleCursor`, `MoveCursor`, `ClickCursor`, `isCursorEnabled`, `repeatCount`).
  *Hecho cuando*: `.\gradlew.bat testDebugUnitTest` pasa todos los escenarios previos y nuevos del mando.

- [x] **3. Vista del puntero (`ui/CursorOverlayView.kt`)**
  Implementar `CursorOverlayView` con flecha de alto contraste, fondo transparente, onda breve de confirmación de clic y notificación de cambio de tamaño.
  *Hecho cuando*: `.\gradlew.bat compileDebugKotlin` compila sin errores.

- [x] **4. Recursos y layout (`res`)**
  Añadir cadenas en español en `strings.xml` y actualizar `activity_main.xml` con `CursorOverlayView` y `menuCursorButton` en el ciclo D-pad del menú rápido.
  *Hecho cuando*: los recursos compilan sin errores y la navegación D-pad del menú es cerrada.

- [x] **5. Integración completa en `MainActivity.kt`**
  Conectar `isCursorEnabled` (arranca `false`), alternancia desde `☰` y `⏩` con aviso breve, movimiento acelerado con `repeatCount`, clic sintético `MotionEvent` sobre `webView` o `fullscreenContainer`, scroll en bordes (bloqueado en fullscreen), auto-ocultación a los 5 s y al entrar en fullscreen, y limpieza en `onDestroy`.
  *Hecho cuando*: `.\gradlew.bat assembleDebug` genera `app-debug.apk`.

- [x] **6. Verificación automática (tests, pureza de `domain` y lint)**
  Ejecutar `testDebugUnitTest`, `lintDebug`, `assembleDebug` y comprobar 0 `import android.` en `domain/`.
  *Hecho cuando*: todos los tests pasan, `lintDebug` reporta 0 errores y `domain` está libre de dependencias Android.

- [x] **7. Verificación manual en Fire TV**
  Instalar el APK con `adb install -r` y validar con el usuario RF-01..RF-10 y los casos límite con el mando real.
  *Hecho cuando*: el usuario confirma el comportamiento correcto del puntero en su Fire TV.

- [x] **8. Documentación y cierre de la spec**
  Actualizar `CHANGELOG.md` (`0.4.0`), `docs/roadmap.md` (`004-cursor-mando` → `Completado`), `specs/004-cursor-mando/spec.md` (`completado`), `README.md` y `MEMORY.md`.
  *Hecho cuando*: los 5 archivos reflejan el cierre de la spec `004`.
