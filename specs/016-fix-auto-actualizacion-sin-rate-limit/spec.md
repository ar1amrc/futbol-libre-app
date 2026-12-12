# Spec 016: Auto-actualización resiliente sin rate-limit de API GitHub

## Estado
`completado`

## Contexto y Objetivo
Al probar la comprobación de actualizaciones en un Android TV con `v1.3.0`, se identificaron dos motivos por los que el aviso automático puede no aparecer al arrancar:
1. Cuando la app sale a través de IPs compartidas (Cloudflare WARP o CGNAT de operador), `https://api.github.com/repos/ar1amrc/futbol-libre-app/releases/latest` puede responder `403 API rate limit exceeded` (límite de 60 peticiones/hora sin token). En cambio, `https://github.com/ar1amrc/futbol-libre-app/releases/latest` responde directamente con redirección `302` hacia `/releases/tag/vX.Y.Z` sin consumo de cuota REST.
2. Si al arrancar está visible la pantalla de error de carga o el usuario abre un menú/modal/pantalla completa mientras la comprobación termina en segundo plano, `UpdateChecker.shouldShowAutoPrompt(...)` suprimía el aviso y `UpdateFlowController` no lo volvía a ofrecer.

El objetivo de esta especificación es dotar al sistema de auto-actualización de un respaldo sin límite de API y de cola diferida en el visor, manteniendo toda la validación criptográfica (`SHA-256`) y la lista blanca estricta de dominios oficiales de GitHub.

## Usuarios e Historias de Usuario
- **Usuario de Fire TV / Android TV**: como espectador, quiero que la app detecte nuevas versiones aunque la API REST de GitHub devuelva error `403` por IP compartida o aunque la portada actual haya fallado al arrancar, mostrándome el aviso de actualización en cuanto cierre cualquier menú o modal activo.

## Requisitos Funcionales

- **RF-01 (Respaldo por redirección web sin límite de API)**: CUANDO `api.github.com` falle o devuelva distinto de `200` (p. ej. `403`), `GitHubUpdateClient.fetchLatestRelease` DEBERÁ consultar mediante `HEAD` sin redirecciones automáticas `https://github.com/ar1amrc/futbol-libre-app/releases/latest`, extraer el tag semántico con `UpdateChecker.parseReleaseTagFromRedirectUrl` validando host oficial `github.com`, y construir un `GitHubRelease` sintético mediante `UpdateChecker.buildFallbackRelease` con las URLs deterministas oficiales de `futbol-en-casa-vX.Y.Z.apk` y `SHA256SUMS.txt`.
- **RF-02 (Descarga robusta y verificación intacta)**: El sistema DEBERÁ ampliar a `25_000 ms` el `readTimeout` en la descarga del APK en `GitHubUpdateClient.downloadAndVerifyApk`, manteniendo obligatorias la validación de todos los saltos 3xx contra `ALLOWED_GITHUB_HOSTS` y la comprobación `SHA-256` contra `SHA256SUMS.txt`.
- **RF-03 (Aviso automático resiliente y en cola)**: El sistema DEBERÁ permitir mostrar el aviso automático de actualización incluso cuando `errorOverlay` esté visible (`UpdateChecker.shouldShowAutoPrompt`), y SI en el momento de recibir una actualización está abierto el menú rápido, modal de redirección/enlace, ajustes o vídeo a pantalla completa, `UpdateFlowController` DEBERÁ encolarla en `deferredAutoUpdate` y mostrarla mediante `showDeferredUpdateIfReady()` en cuanto el visor quede libre.

## Requisitos No Funcionales
- **Capa pura (`domain/`)**: `UpdateChecker` DEBERÁ permanecer 100 % en Kotlin puro sin importaciones `android.*` ni `org.json.*`.
- **TDD obligatorio**: `parseReleaseTagFromRedirectUrl`, `buildFallbackRelease` y el nuevo comportamiento de `shouldShowAutoPrompt` DEBERÁN contar con pruebas unitarias JUnit 4 en `UpdateCheckerTest.kt` en verde.
- **Seguridad defensiva**: Rechazar tags no semánticos, URLs no HTTPS o fuera de `github.com` en el parseo de redirección y en la construcción del respaldo.

## Casos Límite y Fuera de Alcance

### Casos límite contemplados
- Si el usuario pulsa **Más tarde**, **Omitir versión** o cierra el modal con *Atrás* (`isDismissedThisSession = true`), `deferredAutoUpdate` se limpia para no reaparecer en la misma sesión.
- Si `HEAD` a `/releases/latest` no devuelve 3xx o su cabecera `Location` apunta fuera de `github.com` o no contiene un tag `vX.Y.Z` estricto, el respaldo devuelve `null` de forma segura.

### Fuera de alcance
- Uso de tokens OAuth/PAT de GitHub embebidos en el cliente.
- Instalación silenciosa sin intervención del usuario (Android TV estándar requiere confirmación del instalador del sistema).
