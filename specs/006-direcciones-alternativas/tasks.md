# Tareas — Spec 006: Direcciones Alternativas y Ajustes en TV

- [x] **1. TDD — Extensión de `UrlValidator` y `RequestFilter` (`domain`)**
  Ampliar `UrlValidatorTest.kt` y `RequestFilterTest.kt` e implementar `normalizeUserInputUrl`, `canonicalKey` y `updateAllowedMirrorHosts` en Kotlin puro sin `import android.*`.
  *Hecho cuando*: `.\gradlew.bat testDebugUnitTest` pasa todos los casos nuevos de normalización, duplicados canónicos y actualización dinámica de hosts.

- [x] **2. TDD — `Mirror` y `MirrorSelector` (`domain`)**
  Crear `MirrorSelectorTest.kt` y luego implementar `domain/model/Mirror.kt` y `domain/MirrorSelector.kt` (3 predefinidas protegidas, parseo tolerante, resolución activa con fallback, rotación cíclica y alta/edición/borrado de personalizadas).
  *Hecho cuando*: todos los tests de `MirrorSelectorTest` pasan en verde.

- [x] **3. Persistencia defensiva (`data/MirrorRepository.kt`)**
  Implementar `MirrorRepository.kt` sobre `SharedPreferences` (`futbol_en_casa_prefs`) con `try/catch`, serialización de personalizadas, persistencia de la dirección activa y bandera de recarga pendiente.
  *Hecho cuando*: `.\gradlew.bat compileDebugKotlin` compila sin errores y ninguna lectura/escritura queda sin `try/catch`.

- [x] **4. Recursos TV y pantalla `"Direcciones y ajustes"` (`res`, `AndroidManifest.xml`, `ui/SettingsActivity.kt`)**
  Añadir cadenas, color de error inline, `tv_button_active_bg.xml`, `activity_settings.xml`, registrar `SettingsActivity` en `AndroidManifest.xml` e implementar la pantalla 100 % manejable con D-pad (lista, indicador activo, alta/edición inline y confirmación de borrado).
  *Hecho cuando*: `.\gradlew.bat compileDebugKotlin` compila sin errores y el layout tiene navegación completa por D-pad y foco visible.

- [x] **5. Integración en `MainActivity`, menú rápido y pantalla de error (`activity_main.xml`, `MainActivity.kt`)**
  Añadir `"Direcciones y ajustes"` en `☰`, `"Probar otra dirección"` en `errorOverlay`, carga inicial desde `MirrorRepository.getActiveMirror()`, sincronización dinámica de `RequestFilter` y recarga selectiva al volver de ajustes.
  *Hecho cuando*: `.\gradlew.bat assembleDebug` genera `app-debug.apk`.

- [x] **6. Verificación automática (tests, pureza de `domain`, lint y APK)**
  Ejecutar `testDebugUnitTest`, `lintDebug`, `assembleDebug` y comprobar 0 `import android.` en `domain/`.
  *Hecho cuando*: todos los tests pasan, `lintDebug` reporta 0 errores y `domain` está libre de dependencias Android.

- [x] **7. Verificación manual en Fire TV**
  Instalar el APK con `adb install -r` y validar con el usuario RF-01..RF-12 navegando solo con el mando en el Fire TV real.
  *Hecho cuando*: el usuario confirma el funcionamiento correcto en su Fire TV.

- [x] **8. Documentación y cierre de la spec y del MVP (`0.6.0`)**
  Actualizar `CHANGELOG.md` (`0.6.0`), `docs/roadmap.md` (`006-direcciones-alternativas` → `Completado`), `specs/006-direcciones-alternativas/spec.md` (`completado`), `README.md` y `MEMORY.md`.
  *Hecho cuando*: todos los documentos reflejan el cierre de la spec `006` y de la Fase 1 del MVP.
