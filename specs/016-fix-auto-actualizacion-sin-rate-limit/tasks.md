# Tareas — Spec 016: Auto-actualización resiliente sin rate-limit

- [x] **T1 (TDD) — Pruebas unitarias en `UpdateCheckerTest.kt`**
  - Añadir tests para `parseReleaseTagFromRedirectUrl` y `buildFallbackRelease`.
  - Actualizar aserción de `shouldShowAutoPrompt` con `isErrorVisible = true`.

- [x] **T2 — Implementar lógica pura en `UpdateChecker.kt`**
  - Añadir `DEFAULT_REPO_WEB_URL`, `parseReleaseTagFromRedirectUrl`, `buildFallbackRelease` y permitir `isErrorVisible` en `shouldShowAutoPrompt`.

- [x] **T3 — Implementar fallback web y timeout de descarga en `GitHubUpdateClient.kt`**
  - Añadir `fetchLatestReleaseFromWebRedirect` (`HEAD` sin redirección automática) tras fallo/403 de la API REST y elevar `DOWNLOAD_READ_TIMEOUT_MS = 25_000`.

- [x] **T4 — Cola diferida de aviso en `UpdateFlowController.kt` y `MainActivity.kt` + verificación automatizada**
  - Añadir `deferredAutoUpdate` y `showDeferredUpdateIfReady()` en `UpdateFlowController`, limpiarlo al descartar/descargar e invocarlo al volver al visor en `MainActivity`.
  - Comprobar `0` imports prohibidos en `domain/` y ejecutar `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug`.

- [x] **T5 — Cierre y release `v1.4.1` (tras confirmación del usuario)**
  - Subir versión a `1.4.1` (`versionCode = 11`), cerrar `spec.md`, sincronizar documentación/roadmap, hacer commit + tag `v1.4.1` y subir a GitHub.
