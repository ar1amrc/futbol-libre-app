# Plan Técnico — Spec 016: Auto-actualización resiliente sin rate-limit

## Resumen de Diseño
Añadir respaldo sin cuota de API REST mediante redirección oficial de GitHub Releases (`github.com/.../releases/latest` -> `/releases/tag/vX.Y.Z`) en `domain/UpdateChecker.kt` y `data/GitHubUpdateClient.kt`, aumentar `readTimeout` de descarga de APK a `25 s`, y añadir cola diferida `deferredAutoUpdate` en `ui/UpdateFlowController.kt` conectada con `ui/MainActivity.kt` junto con habilitación del aviso automático sobre `errorOverlay`.

## Archivos a Modificar / Crear
1. **`app/src/test/java/com/futbolencasa/tv/domain/UpdateCheckerTest.kt`** (TDD primero):
   - Nuevos tests para `parseReleaseTagFromRedirectUrl` (válidas + rechazo de hosts inseguros, HTTP y tags inválidos) y `buildFallbackRelease` (URLs deterministas de APK y `SHA256SUMS.txt` integradas con `evaluateRelease`).
   - Ajuste en `summarizesLongNotesAndProtectsFullscreenAndOverlaysFromAutoPrompt` verificando que `isErrorVisible = true` permite mostrar el aviso.
2. **`app/src/main/java/com/futbolencasa/tv/domain/UpdateChecker.kt`**:
   - Añadir `DEFAULT_REPO_WEB_URL`, `parseReleaseTagFromRedirectUrl(locationUrl: String?)` y `buildFallbackRelease(tagName: String?, repoBaseUrl: String = DEFAULT_REPO_WEB_URL)`.
   - Actualizar `shouldShowAutoPrompt(...)` para permitir aviso cuando `isErrorVisible == true`.
3. **`app/src/main/java/com/futbolencasa/tv/data/GitHubUpdateClient.kt`**:
   - Separar `fetchLatestReleaseFromApi` y añadir `fetchLatestReleaseFromWebRedirect` (`HEAD`, `instanceFollowRedirects = false`) como fallback automático cuando la API devuelve `null`.
   - Parametrizar `readTimeoutMs` en `openValidatedConnection` y pasar `DOWNLOAD_READ_TIMEOUT_MS = 25_000` al descargar el APK.
4. **`app/src/main/java/com/futbolencasa/tv/ui/UpdateFlowController.kt` y `MainActivity.kt`**:
   - Guardar `deferredAutoUpdate` cuando el aviso automático llegue con un bloqueo UI temporal activo y exponer `showDeferredUpdateIfReady()`.
   - Invocar `showDeferredUpdateIfReady()` desde `onResume()` (controller), `closeQuickMenu()`, `closeRedirectConfirmModal(restoreFocus = true)` y `exitFullscreenVideo()` (`MainActivity`).
