# Plan Técnico — Spec 017

## Arquitectura por capas

1. **Assets y fuente única**
   - `app/src/main/assets/mirrors.txt`: 25 URLs HTTPS en orden con `https://futbolvivo.tv/` como primera (`Principal`).
2. **Dominio puro Kotlin (`domain/`)**
   - `UrlValidator.kt`: `DEFAULT_HOME_URL = "https://futbolvivo.tv/"`.
   - `MirrorSelector.kt`: `BUILT_IN_MIRRORS` reordenado con `futbolvivo.tv` primero y parámetro por defecto `baseMirrors: List<Mirror> = BUILT_IN_MIRRORS` en los helpers de catálogo y mutación.
   - `RequestFilter.kt`: `"futbolvivo.tv"` primero en `DEFAULT_ALLOWED_MIRROR_HOSTS` y `isKnownAdUrlPattern` accesible en `companion object`.
   - `MirrorCatalogManager.kt` (nuevo): parsing, validación remota anti-HTML/tamaño, intervalos de auto-ejecución (24 h), mezcla de base remota/embebida + custom + ocultación de muertas con salvaguarda >= 1.
   - `MirrorHealthEvaluator.kt` (nuevo): clasificación de estados HTTP/red, sanitización de redirecciones descubiertas contra `AdBlocklist` y patrones de anuncios, política de protección WARP apagado y salvaguarda de catálogo no vacío.
3. **Datos (`data/`)**
   - `MirrorsLoader.kt` (nuevo): lector defensivo de `assets/mirrors.txt`.
   - `RemoteMirrorsClient.kt` (nuevo): cliente HTTPS acotado a `UpdateChecker.ALLOWED_GITHUB_HOSTS` (64 KB, 3 saltos).
   - `MirrorHealthChecker.kt` (nuevo): escáner paralelo (4 hilos, GET sin leer cuerpo, máx. 3 saltos HTTPS, timeouts 5 s/6 s).
   - `MirrorRepository.kt` (ampliado): caché atómica en `filesDir/remote_mirrors.txt`, preferencias `mirrors_last_sync_ms`, `mirrors_last_health_check_ms`, `hidden_dead_mirrors`, métodos `syncRemote`, `applyHealthPlan`, `restoreDefaultCatalog` y `getCatalogStatus`.
4. **UI TV (`ui/` y `res/`)**
   - `activity_settings.xml` + `strings.xml`: segunda fila compacta con `checkMirrorsButton`, `syncMirrorsButton`, `restoreMirrorsButton`.
   - `SettingsActivity.kt`: ejecución en `ExecutorService`, banners de estado, bloqueo de botones durante tarea, subtítulo enriquecido y cableado D-pad completo entre fila 1, fila 2 y filas de espejos.
   - `MainActivity.kt`: `maybeAutoSyncAndCheckMirrors()` al final de `startInitialViewerLoads()` en `mirrorsMaintenanceExecutor`, actualizando `RequestFilter` y recuperando `errorOverlay` si cambió la dirección activa.
5. **CI/CD automático**
   - `scripts/check_mirrors.py` + `.github/workflows/update-mirrors.yml`.

## Riesgos y mitigaciones
- **Falsos positivos por bloqueo ISP en España**: no ocultar por timeout ni por fallo masivo >50 % cuando WARP esté desconectado.
- **Rate limit de GitHub API en IPs compartidas de WARP**: usar `raw.githubusercontent.com` directamente (sin API REST).
- **Seguridad en redirecciones automáticas**: filtrar siempre destinos contra `AdBlocklist`, `isKnownAdUrlPattern` y exigir HTTPS válido.
- **No bloquear el arranque del visor**: toda sincronización y comprobación corre en `ExecutorService` separado y nunca interrumpe una reproducción activa.
