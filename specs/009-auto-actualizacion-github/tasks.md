# Tareas — Spec 009: Auto-actualización desde GitHub Releases

- [x] **1. TDD — `AppUpdate` y `UpdateChecker` (`domain`, Kotlin puro)**
  Crear `UpdateCheckerTest.kt` y luego implementar `domain/model/AppUpdate.kt` y `domain/UpdateChecker.kt` sin `import android.*` ni `org.json.*`.
  *Hecho cuando*: `.\gradlew.bat testDebugUnitTest` pasa todas las pruebas de versiones semánticas, evaluación de releases, hosts permitidos de GitHub, `SHA-256` y `shouldShowAutoPrompt`.

- [x] **2. Persistencia defensiva y cliente HTTPS GitHub (`data/UpdatePreferences.kt`, `data/GitHubUpdateClient.kt`)**
  Implementar `UpdatePreferences.kt` sobre `SharedPreferences` (`try/catch`) y `GitHubUpdateClient.kt` con validación estricta de redirecciones HTTPS a dominios oficiales de GitHub, descarga en `cacheDir/updates/`, cálculo `SHA-256` en streaming y cancelación limpia.
  *Hecho cuando*: `.\gradlew.bat compileDebugKotlin` compila sin errores y el cliente valida redirecciones y `SHA-256`.

- [x] **3. Permisos, `FileProvider`, `BuildConfig` y versión `0.9.0`**
  Activar `buildConfig = true` y subir a `versionCode = 4` / `versionName = "0.9.0"` en `app/build.gradle.kts`; añadir `REQUEST_INSTALL_PACKAGES`, `FileProvider` en `AndroidManifest.xml` y `res/xml/file_paths.xml`.
  *Hecho cuando*: el manifiesto y `BuildConfig.VERSION_NAME` compilan sin errores en `compileSdk 35`.

- [x] **4. Recursos TV y controlador `UpdateFlowController` (`res`, `ui/UpdateFlowController.kt`)**
  Crear `res/layout/view_update_overlay.xml`, añadir cadenas en español en `strings.xml` e implementar `ui/UpdateFlowController.kt` (aviso D-pad, barra de progreso, cancelación con *Atrás*, gestión de permiso `canRequestPackageInstalls()` y apertura del instalador).
  *Hecho cuando*: `.\gradlew.bat compileDebugKotlin` compila sin errores y todos los estados del overlay son 100 % manejables con D-pad.

- [x] **5. Integración en `MainActivity` y `SettingsActivity`**
  Conectar comprobación silenciosa al arranque en `MainActivity.kt` (respetando fullscreen/menú/error), añadir `"Buscar actualizaciones"` y versión instalada en `activity_settings.xml` + `SettingsActivity.kt`, e incluir `view_update_overlay` en ambos layouts manteniendo intacta la transparencia del visor de vídeo.
  *Hecho cuando*: `.\gradlew.bat assembleDebug` y `assembleRelease` compilan sin errores.

- [x] **6. Verificación automática (tests, pureza de `domain`, `lintDebug`, APKs y firma)**
  Ejecutar `testDebugUnitTest`, `lintDebug`, `assembleDebug`, `assembleRelease`, verificar firma con `apksigner` y confirmar 0 `import android.` / `org.json.` en `domain/`.
  *Hecho cuando*: todos los tests pasan, `lintDebug` reporta 0 errores y los dos APKs quedan verificados.

- [x] **7. Verificación manual en Fire TV real**
  Instalar el APK `release` en el Fire TV (`192.168.1.11:5555`) y comprobar con el usuario la búsqueda manual, arranque sin fallos offline y panel D-pad / flujo de actualización.
  *Hecho cuando*: el usuario confirma el funcionamiento correcto en su Fire TV.

- [x] **8. Documentación, cierre de la spec y subida a GitHub (`git push`)**
  Actualizar `CHANGELOG.md` (`0.9.0`), `specs/009-auto-actualizacion-github/spec.md` (`completado`), `docs/roadmap.md` (`009-auto-actualizacion-github` → `Completado`), `README.md` y `MEMORY.md`, comprobar `git status` (sin secretos ni keystores) y hacer commit + `git push`.
  *Hecho cuando*: toda la documentación refleja el cierre de `009` y está subida en `origin/main`.
