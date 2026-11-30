# Tareas — Spec 003: Bloqueo de Anuncios, Ventanas Emergentes y Redirecciones

- [x] **1. TDD — `FilterDecision` y `AdBlocklist` (`domain`)**
  Escribir `AdBlocklistTest.kt` y luego implementar `FilterDecision.kt` y `AdBlocklist.kt` en Kotlin puro sin `import android.*`.
  *Hecho cuando*: `.\gradlew.bat testDebugUnitTest` pasa todos los casos de normalización, comentarios, subdominios y ausencia de falsos positivos.

- [x] **2. TDD — `RequestFilter` (`domain`)**
  Escribir `RequestFilterTest.kt` y luego implementar `RequestFilter.kt`.
  *Hecho cuando*: `.\gradlew.bat testDebugUnitTest` pasa todos los escenarios de subrecursos, `blob:`, navegación principal, `iframe`, pausa y esquemas bloqueados.

- [x] **3. Lista de dominios y `BlocklistLoader` (`assets` + `data`)**
  Crear `app/src/main/assets/ad_blocklist.txt` con una lista conservadora y `BlocklistLoader.kt` con manejo seguro `try/catch`.
  *Hecho cuando*: el archivo de dominios está estructurado y `.\gradlew.bat compileDebugKotlin` compila sin errores.

- [x] **4. Integración en capa `web` (`TvWebViewClient` y `TvWebChromeClient`)**
  Conectar `RequestFilter` en `shouldOverrideUrlLoading` y `shouldInterceptRequest` (respuesta vacía en `BLOCK`) y bloquear pop-ups devolviendo `false` en `onCreateWindow`.
  *Hecho cuando*: `.\gradlew.bat compileDebugKotlin` finaliza sin errores.

- [x] **5. Interruptor en menú rápido y `MainActivity` (`ui` + `res`)**
  Añadir cadenas en `strings.xml`, actualizar `activity_main.xml` (ancho `520dp` y `menuAdBlockButton` en ciclo D-pad) e integrar `BlocklistLoader`, `@Volatile isAdBlockEnabled`, `setSupportMultipleWindows(true)` y alternancia con recarga en `MainActivity.kt`.
  *Hecho cuando*: `.\gradlew.bat assembleDebug` genera `app-debug.apk`.

- [x] **6. Verificación automática (tests, pureza de `domain` y lint)**
  Ejecutar `testDebugUnitTest`, `lintDebug`, `assembleDebug` y verificar que `domain/` no contiene `import android.*`.
  *Hecho cuando*: todos los tests pasan, `lintDebug` reporta 0 errores y `domain` está libre de dependencias Android.

- [x] **7. Verificación manual en Fire TV**
  Instalar el APK con `adb install -r` y validar con el usuario bloqueo de anuncios/pop-ups/redirecciones, reproducción intacta e interruptor temporal en `☰`.
  *Hecho cuando*: el usuario confirma el comportamiento correcto en su Fire TV.

- [x] **8. Documentación y cierre de la spec**
  Actualizar `CHANGELOG.md` (`0.3.0`), `docs/roadmap.md` (`003-bloqueo-anuncios` → `Completado`), `specs/003-bloqueo-anuncios/spec.md` (`completado`), `README.md` y `MEMORY.md`.
  *Hecho cuando*: los 5 archivos reflejan el cierre de la spec `003`.
