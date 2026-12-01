# Tareas — Spec 010: Lista de Dominios de Bloqueo Actualizable

- [x] **1. TDD — Extensión de `AdBlocklist`, `RequestFilter` y `BlocklistManager` (`domain`, Kotlin puro)**
  Ampliar `AdBlocklistTest.kt` y `RequestFilterTest.kt`, crear `BlocklistManagerTest.kt` e implementar `AdBlocklist`, `RequestFilter` y `BlocklistManager` sin `import android.*` ni `org.json.*`.
  *Hecho cuando*: `.\gradlew.bat testDebugUnitTest` pasa todas las pruebas de normalización, anti-autobloqueo, validación remota, intervalo 24 h y actualización en caliente.

- [x] **2. Cliente HTTPS remoto y repositorio defensivo (`data/RemoteBlocklistClient.kt`, `data/BlocklistRepository.kt`)**
  Implementar descarga HTTPS acotada (`512 KB`, validación de redirecciones GitHub) en `RemoteBlocklistClient.kt` y persistencia segura (`filesDir` + `SharedPreferences` con `try/catch`) en `BlocklistRepository.kt`.
  *Hecho cuando*: `.\gradlew.bat compileDebugKotlin` compila sin errores y todas las operaciones de archivo/preferencias quedan protegidas con `try/catch`.

- [x] **3. Recursos TV y pantalla `"Lista de bloqueo"` (`res`, `AndroidManifest.xml`, `ui/BlocklistActivity.kt`)**
  Añadir cadenas en español en `strings.xml`, crear `res/layout/activity_blocklist.xml`, registrar `.ui.BlocklistActivity` en `AndroidManifest.xml` e implementar la gestión completa por D-pad (`Actualizar lista ahora`, `+ Añadir dominio`, `Borrar` y `Restaurar lista de serie`).
  *Hecho cuando*: `.\gradlew.bat compileDebugKotlin` compila sin errores y el layout es 100 % navegable con D-pad en `960×540 dp`.

- [x] **4. Acceso desde `"Direcciones y ajustes"` (`activity_settings.xml`, `SettingsActivity.kt`)**
  Reorganizar la cabecera de ajustes en 2 filas limpias para TV e incorporar el botón `"Lista de bloqueo"` abriendo `BlocklistActivity`.
  *Hecho cuando*: el menú de ajustes conserva foco D-pad completo sin recortes visuales.

- [x] **5. Integración en `MainActivity` y versión `0.10.0` (`app/build.gradle.kts`, `MainActivity.kt`)**
  Subir a `versionCode = 5` / `versionName = "0.10.0"`, usar `BlocklistRepository` al inicializar `RequestFilter`, lanzar sincronización silenciosa cada 24 h en segundo plano con actualización en caliente y re-sincronizar al regresar de ajustes.
  *Hecho cuando*: `.\gradlew.bat assembleDebug` y `assembleRelease` compilan sin errores.

- [x] **6. Verificación automática (tests, pureza de `domain`, `lintDebug`, APKs y firma)**
  Ejecutar `testDebugUnitTest`, `lintDebug`, `assembleDebug`, `assembleRelease`, verificar firma con `apksigner` y confirmar 0 `import android.` / `org.json.` en `domain/`.
  *Hecho cuando*: todos los tests pasan, `lintDebug` reporta 0 errores y los dos APKs quedan verificados.

- [x] **7. Verificación manual en Fire TV real**
  Instalar el APK `release` en el Fire TV y comprobar con el usuario la actualización remota, alta/borrado de dominios propios, protección de espejos y restauración de lista de serie usando solo el mando.
  *Hecho cuando*: el usuario confirma el funcionamiento correcto en su Fire TV.

- [x] **8. Documentación, cierre de la spec y subida a GitHub (`git push`)**
  Actualizar `CHANGELOG.md` (`0.10.0`), `specs/010-lista-bloqueo-actualizable/spec.md` (`completado`), `docs/roadmap.md` (`010-lista-bloqueo-actualizable` → `Completado`), `README.md` y `MEMORY.md`, comprobar `git status` (sin secretos ni keystores) y hacer commit + `git push`.
  *Hecho cuando*: toda la documentación refleja el cierre de `010` y está subida en `origin/main`.
