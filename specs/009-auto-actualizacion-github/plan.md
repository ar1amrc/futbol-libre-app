# Plan Técnico — Spec 009: Auto-actualización desde GitHub Releases

## 1. Resumen Técnico
Esta especificación añade comprobación, descarga verificada e instalación asistida de nuevas versiones desde las GitHub Releases oficiales (`ar1amrc/futbol-libre-app`) sin añadir librerías externas:

- **Lógica pura en `domain/` (Kotlin puro, cero `android.*` ni `org.json.*`, 100 % TDD JUnit 4)**:
  - Modelos inmutables (`domain/model/AppUpdate.kt`) y reglas de evaluación (`domain/UpdateChecker.kt`) para parseo/comparación de versiones semánticas (`X.Y.Z`), descarte de borradores/prelanzamientos, selección de APK y `SHA256SUMS.txt`, validación de hosts oficiales de GitHub, comprobación `SHA-256`, resumen legible de notas y reglas de no interrupción durante vídeo a pantalla completa.
- **Red y persistencia defensiva en `data/`**:
  - `data/UpdatePreferences.kt`: guarda la versión omitida (`skipped_update_version`) sobre `SharedPreferences` (`futbol_en_casa_prefs`) dentro de `try/catch`.
  - `data/GitHubUpdateClient.kt`: consulta `releases/latest` con `HttpsURLConnection`, valida manualmente cada redirección 3xx contra `ALLOWED_GITHUB_HOSTS` (impidiendo redirecciones abiertas o degradación a HTTP), descarga el APK a `cacheDir/updates/` limpiando descargas previas, verifica `SHA-256` en streaming y permite cancelación limpia.
- **UI TV compartida en `ui/` y `res/`**:
  - `res/layout/view_update_overlay.xml` + `ui/UpdateFlowController.kt`: componente modal reutilizable 100 % navegable con D-pad que gestiona aviso (`"Actualizar ahora"`, `"Más tarde"`, `"Omitir esta versión"`), descarga con barra de progreso y `"Cancelar"`, solicitud de permiso `REQUEST_INSTALL_PACKAGES`, apertura del instalador mediante `FileProvider` y búsquedas manuales desde `"Direcciones y ajustes"`.

---

## 2. Arquitectura y Cambios por Archivo

### Capa `domain/` (Kotlin puro, cero `android.*` ni `org.json.*`)

1. **`app/src/main/java/com/futbolencasa/tv/domain/model/AppUpdate.kt`** *(nuevo)*:
   - `SemanticVersion(val major: Int, val minor: Int, val patch: Int) : Comparable<SemanticVersion>`
   - `ReleaseAsset(val name: String, val downloadUrl: String, val sizeBytes: Long)`
   - `GitHubRelease(val tagName: String, val name: String, val body: String, val isDraft: Boolean, val isPrerelease: Boolean, val assets: List<ReleaseAsset>)`
   - `AvailableUpdate(val currentVersion: SemanticVersion, val newVersion: SemanticVersion, val tagName: String, val apkName: String, val apkUrl: String, val apkSizeBytes: Long, val checksumsUrl: String?, val releaseNotesSummary: String)`
   - `sealed class UpdateCheckOutcome`: `UpdateAvailable(update)`, `UpToDate(currentVersion, latestVersion)`, `Ignored(reason)`, `InvalidRelease`.

2. **`app/src/main/java/com/futbolencasa/tv/domain/UpdateChecker.kt`** *(nuevo)*:
   - `ALLOWED_GITHUB_HOSTS`: `api.github.com`, `github.com`, `objects.githubusercontent.com`, `release-assets.githubusercontent.com`, `raw.githubusercontent.com`.
   - `parseVersion(raw: String?): SemanticVersion?`: acepta `vX.Y.Z` o `X.Y.Z` y rechaza cadenas inválidas o con sufijos/prelanzamiento.
   - `isAllowedGitHubUrl(rawUrl: String?): Boolean`: exige `UrlValidator.isAllowedHttpsUrl(rawUrl)` y host coincidente con `ALLOWED_GITHUB_HOSTS`.
   - `evaluateRelease(currentVersionRaw, release, skippedVersionRaw, isManualCheck): UpdateCheckOutcome`:
     - Descarta `isDraft` e `isPrerelease` (`InvalidRelease`).
     - Exige `newVersion > currentVersion` (`UpToDate`).
     - Respeta `skippedVersionRaw` únicamente cuando `!isManualCheck` (`Ignored`).
     - Elige preferentemente `futbol-en-casa-v<version>.apk` o el primer activo `.apk` cuya URL pase `isAllowedGitHubUrl`, y captura `SHA256SUMS.txt` si existe con URL permitida (`InvalidRelease` si falta APK seguro).
   - `summarizeNotes(rawBody: String?, maxLines: Int = 7, maxChars: Int = 380): String`: limpia marcado Markdown básico y recorta para caber en pantalla TV `540dp`.
   - `parseExpectedSha256(checksumsContent: String?, targetAssetName: String): String?` y `verifySha256(expectedHex: String, actualHex: String): Boolean`.
   - `shouldShowAutoPrompt(isFullscreenVideo: Boolean, isMenuOpen: Boolean, isErrorVisible: Boolean, isSettingsOpen: Boolean, isDismissedThisSession: Boolean): Boolean`.

---

### Capa `data/`

3. **`app/src/main/java/com/futbolencasa/tv/data/UpdatePreferences.kt`** *(nuevo)*:
   - Gestiona `skipped_update_version` en `futbol_en_casa_prefs` con `try/catch` en lecturas y escrituras.

4. **`app/src/main/java/com/futbolencasa/tv/data/GitHubUpdateClient.kt`** *(nuevo)*:
   - `fetchLatestRelease(): GitHubRelease?`: consulta `https://api.github.com/repos/ar1amrc/futbol-libre-app/releases/latest` (`connectTimeout = 8_000`, `readTimeout = 10_000`, `Accept: application/vnd.github+json`), devolviendo `null` ante fallos de red, HTTP distinto de 200 o JSON corrupto (aislando `org.json.JSONObject` aquí en `data/`).
   - `openValidatedConnection(url: String, accept: String): HttpsURLConnection`: desactiva redirecciones automáticas (`instanceFollowRedirects = false`) y sigue manualmente hasta 5 saltos `301/302/303/307/308` validando cada cabecera `Location` con `UpdateChecker.isAllowedGitHubUrl(...)`.
   - `downloadAndVerifyApk(update: AvailableUpdate, updatesDir: File, isCancelled: () -> Boolean, onProgress: (Int) -> Unit): ApkDownloadResult`: limpia archivos anteriores en `updatesDir`, descarga `SHA256SUMS.txt` si existe para obtener la suma esperada, descarga el APK en temporal calculando `MessageDigest.getInstance("SHA-256")` en streaming, verifica el hash si hay suma esperada, borra parciales si se cancela o falla y renombra el archivo verificado al destino final.

---

### Configuración, Manifiesto y UI (`app/`, `res/`, `ui/`)

5. **`app/build.gradle.kts`**:
   - Habilitar `buildFeatures { buildConfig = true }` para leer `BuildConfig.VERSION_NAME` sin advertencias ni APIs deprecadas.
   - Subir a `versionCode = 4`, `versionName = "0.9.0"`.

6. **`app/src/main/AndroidManifest.xml`** y **`app/src/main/res/xml/file_paths.xml`** *(nuevo)*:
   - Añadir `<uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />`.
   - Declarar `<provider android:name="androidx.core.content.FileProvider" android:authorities="${applicationId}.fileprovider" android:exported="false" android:grantUriPermissions="true">` con `@xml/file_paths` (`<cache-path name="updates" path="updates/" />`).

7. **`app/src/main/res/layout/view_update_overlay.xml`**, **`activity_main.xml`**, **`activity_settings.xml`** y **`values/strings.xml`**:
   - Panel modal `updateOverlay` centrado (`640dp` en `ScrollView`), con cambio limpio de contenido y foco entre estados: actualización disponible (`"Actualizar ahora"`, `"Más tarde"` / `"Cerrar"`, `"Omitir esta versión"`), descarga en progreso (`ProgressBar` + `"Cancelar"`), permiso de instalación necesario (`"Abrir ajustes de permiso"` + `"Cancelar"`) y error (`"Reintentar"` + `"Cerrar"`).
   - Incluir `view_update_overlay` en ambos layouts (`activity_main.xml` y `activity_settings.xml`), añadir versión actual + botón `"Buscar actualizaciones"` en `activity_settings.xml` (cabecera con navegación D-pad completa) y todas las cadenas en español en `strings.xml`.

8. **`app/src/main/java/com/futbolencasa/tv/ui/UpdateFlowController.kt`** *(nuevo)*, **`MainActivity.kt`** y **`SettingsActivity.kt`**:
   - `UpdateFlowController` encapsula el hilo en segundo plano (`ExecutorService`), `Handler(Looper.getMainLooper())`, confinamiento de foco detrás de `updateOverlay`, cancelación con *Atrás*, comprobación de `canRequestPackageInstalls()`, retorno desde ajustes de permisos (`onResume()`) e inicio del instalador del sistema vía `FileProvider.getUriForFile(...)`.
   - `MainActivity`: lanza `checkAutoUpdate()` al arrancar de forma silenciosa y no bloqueante, respetando vídeo a pantalla completa, menú rápido, error o ajustes abiertos.
   - `SettingsActivity`: muestra `Versión X.Y.Z` y conecta `"Buscar actualizaciones"` con retroalimentación clara (`"Buscando actualizaciones…"`, `"Ya tienes la última versión"`, panel si hay nueva versión, o aviso si no hay conexión).

---

## 3. Estrategia TDD y Verificación
1. **Tests JUnit 4 (`app/src/test/java/com/futbolencasa/tv/domain/UpdateCheckerTest.kt`)**:
   - Parseo y ordenación de versiones (`0.9.0` < `0.10.0`, rechazo de `-beta`/vacío/basura).
   - Descarte de *drafts* y *prereleases*.
   - Prioridad de `futbol-en-casa-vX.Y.Z.apk`, detección de `SHA256SUMS.txt` y rechazo si falta APK o la URL no es HTTPS oficial de GitHub.
   - Respeta versión omitida en modo automático y la ignora en comprobación manual.
   - `isAllowedGitHubUrl` (acepta `github.com`, `api.github.com`, `objects.githubusercontent.com`, `release-assets.githubusercontent.com`; rechaza `http://`, `evil.com`, `github.com.evil.com`).
   - `parseExpectedSha256` y `verifySha256` (insensible a mayúsculas, coincidencia exacta por nombre de archivo).
   - `summarizeNotes` y `shouldShowAutoPrompt` (bloqueado en fullscreen, menú, error, ajustes o sesión pospuesta).
2. **Pureza y compilación**:
   - 0 `import android.` ni `import org.json.` en `domain/`.
   - `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleRelease` en verde + verificación `apksigner`.
3. **Verificación manual en Fire TV real**:
   - Probar en Fire TV real el botón `"Buscar actualizaciones"`, la comprobación silenciosa sin conexión y el flujo de actualización real contra GitHub Releases.

---

## 4. Riesgos y Mitigaciones
- **Redirecciones 302 en descargas de GitHub Releases**: mitigado con seguimiento manual de redirecciones validando cada destino en `ALLOWED_GITHUB_HOSTS`.
- **Diferencia entre instalación `debug` y `release` al actualizar**: si en una prueba de desarrollo se intenta actualizar un APK `debug` con uno `release` de GitHub, Android rechazará el cambio de firma; se probará con compilación `release` coherente con la clave del repositorio.
- **Interrupciones durante vídeo**: mitigado comprobando `shouldShowAutoPrompt` antes de mostrar el panel automático tanto al recibir respuesta de red como al ocultar overlays.
