# Spec 017 — Espejos remotos actualizables desde GitHub y comprobación automática de disponibilidad

- **Estado**: `completado`
- **Versión objetivo**: `1.5.0` (`versionCode = 12`)
- **Dependencias**: `003-bloqueo-anuncios`, `006-direcciones-alternativas`, `010-lista-bloqueo-actualizable`, `012-tunel-warp-wireguard`, `014-redirecciones-espejos-dinamicos`, `016-fix-auto-actualizacion-sin-rate-limit`

## Contexto y objetivo

Las direcciones de Fútbol Libre cambian o dejan de responder con frecuencia, y en España las operadoras bloquean temporalmente IPs/dominios cuando WARP está desconectado. Hasta ahora la lista estaba fijada en el código y su limpieza requería un escaneo manual.

Esta spec introduce:
1. **`https://futbolvivo.tv/` como dirección `Principal`** y el archivo fuente `app/src/main/assets/mirrors.txt` como catálogo base versionado (25 direcciones verificadas).
2. **Sincronización remota segura desde GitHub** (`raw.githubusercontent.com`, sin *rate limit* de API REST), automática cada 24 h y manual desde Ajustes, con caché local atómica y restauración a la lista incluida de serie.
3. **Comprobación automática de disponibilidad y redirecciones dentro de la app**, automática cada 24 h en segundo plano y manual desde Ajustes, con protección para no ocultar espejos válidos cuando WARP esté desconectado.
4. **Workflow diario/manual en GitHub Actions** (`update-mirrors.yml`) que ejecuta `scripts/check_mirrors.py` fuera de los bloqueos de operadoras españolas y actualiza `app/src/main/assets/mirrors.txt` automáticamente si hay cambios seguros.

## Requisitos (EARS)

### Catálogo base y dirección principal
- **REQ-017-01**: El sistema DEBE definir `https://futbolvivo.tv/` como `UrlValidator.DEFAULT_HOME_URL`, primer elemento (`Principal`) de `app/src/main/assets/mirrors.txt`, primer elemento de `MirrorSelector.BUILT_IN_MIRRORS` y primer host de `RequestFilter.DEFAULT_ALLOWED_MIRROR_HOSTS`.
- **REQ-017-02**: El sistema DEBE cargar el catálogo predefinido desde `app/src/main/assets/mirrors.txt` (ignorando líneas vacías y comentarios `#`, normalizando HTTPS y deduplicando por clave canónica), manteniendo `MirrorSelector.BUILT_IN_MIRRORS` como respaldo si el asset no puede leerse.

### Sincronización remota desde GitHub
- **REQ-017-03**: El sistema DEBE descargar la lista remota exclusivamente desde `https://raw.githubusercontent.com/ar1amrc/futbol-libre-app/main/app/src/main/assets/mirrors.txt`, validando cada redirección contra `UpdateChecker.ALLOWED_GITHUB_HOSTS`, con límite de `64 KB`, máximo `3` redirecciones HTTPS y sin descargar HTML.
- **REQ-017-04**: CUANDO la lista remota sea válida (sin HTML, `<= 64 KB` y al menos `1` URL HTTPS válida), el sistema DEBE guardarla de forma atómica en almacenamiento interno (`filesDir/remote_mirrors.txt`), actualizar `mirrors_last_sync_ms`, limpiar `hidden_dead_mirrors` cuando el contenido cambie y conservar intactas las direcciones personalizadas del usuario.
- **REQ-017-05**: SI la descarga remota falla o devuelve contenido inválido, el sistema DEBE mantener la lista activa previa sin perder datos ni lanzar excepciones no controladas.
- **REQ-017-06**: CUANDO hayan transcurrido al menos `24 h` desde `mirrors_last_sync_ms` (o no exista registro previo), el sistema DEBE sincronizar la lista remota en segundo plano al arrancar el visor sin bloquear la carga inicial.
- **REQ-017-07**: CUANDO el usuario pulse «Restaurar lista» en «Direcciones y ajustes», el sistema DEBE descartar la caché remota y las direcciones ocultas, volver al catálogo incluido en el APK y conservar las direcciones propias del usuario.

### Comprobación automática dentro de la app
- **REQ-017-08**: El sistema DEBE sondear las direcciones en paralelo con un máximo de `4` hilos, timeouts acotados (`5 s` conexión / `6 s` lectura) y seguimiento manual de hasta `3` redirecciones HTTPS, sin descargar el cuerpo de respuesta.
- **REQ-017-09**: El sistema DEBE clasificar respuestas HTTP `200..299`, `403`, `405` y `429` como `ALIVE`; respuestas `404`, `410`, `5xx`, resto de `>= 400`, `UnknownHostException` y `SSLException` como `DEAD`; y `SocketTimeoutException`, `ConnectException` u otras `IOException` como `TIMEOUT_OR_BLOCKED`.
- **REQ-017-10**: CUANDO una dirección redirija a un nuevo dominio HTTPS distinto al sitio origen, el sistema DEBE añadir automáticamente su URL raíz (`https://host/`) al catálogo y a los hosts permitidos únicamente si NO está bloqueada en `AdBlocklist`, NO coincide con `RequestFilter.isKnownAdUrlPattern` y NO existe ya en el catálogo ni en los hosts permitidos.
- **REQ-017-11**: CUANDO WARP esté conectado, el sistema DEBE ocultar las direcciones predefinidas/remotas y eliminar las personalizadas con estado `DEAD` o `TIMEOUT_OR_BLOCKED`.
- **REQ-017-12**: MIENTRAS WARP esté desconectado, el sistema NO DEBE ocultar ni eliminar direcciones por estado `TIMEOUT_OR_BLOCKED`; además, SI `(deadCount + timeoutCount) * 2 > totalChecked`, el sistema NO DEBE ocultar ni eliminar ninguna dirección y DEBE marcar `skippedHidingDueToWarpOff = true` para avisar al usuario en TV.
- **REQ-017-13**: El sistema DEBE garantizar siempre que quede al menos `1` dirección visible en el catálogo; SI la dirección activa es ocultada o eliminada durante la comprobación, DEBE cambiar automáticamente la dirección activa a la primera dirección visible restante.
- **REQ-017-14**: CUANDO hayan transcurrido al menos `24 h` desde `mirrors_last_health_check_ms`, el sistema DEBE ejecutar la comprobación en segundo plano al iniciar el visor (tras conectar WARP si `autoConnect` está activado). SI la dirección activa cambia y el visor está mostrando la pantalla de error, DEBE recargar automáticamente la nueva dirección activa sin interrumpir vídeos en reproducción.

### Interfaz TV en «Direcciones y ajustes»
- **REQ-017-15**: La pantalla «Direcciones y ajustes» (`SettingsActivity`) DEBE incluir una segunda fila compacta navegable con D-pad con los botones «Comprobar direcciones», «Actualizar desde GitHub» y «Restaurar lista», manteniendo operativa la primera fila y el listado de direcciones.
- **REQ-017-16**: El subtítulo de «Direcciones y ajustes» DEBE mostrar la dirección activa, el conteo de direcciones visibles (e indicar si hay ocultas o se usa lista remota) y la versión de la app.

### Automatización en GitHub Actions
- **REQ-017-17**: El repositorio DEBE incluir `scripts/check_mirrors.py` (solo biblioteca estándar de Python 3, con opción `--dry-run`) que valide `app/src/main/assets/mirrors.txt` contra `app/src/main/assets/ad_blocklist.txt`, mantenga vivas (`2xx/403/405/429`), añada redirecciones limpias, elimine caídas definitivas tras reintento y aborte sin modificar el archivo si sobreviven menos de `3` direcciones.
- **REQ-017-18**: El workflow `.github/workflows/update-mirrors.yml` DEBE ejecutarse diariamente (`06:00 UTC`) y de forma manual (`workflow_dispatch`), haciendo commit/push únicamente cuando `app/src/main/assets/mirrors.txt` cambie, con sufijo `[skip ci]`.

## Criterios de aceptación y verificación
1. `0` imports prohibidos (`android.`, `org.json.`, `com.wireguard.`) en `app/src/main/java/com/futbolencasa/tv/domain/`.
2. `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug` en verde (`0` fallos en tests y `0` errores de Lint).
3. `python -m py_compile scripts/check_mirrors.py` sin errores.
4. Verificación manual en Fire TV (`192.168.1.12:5555`) navegando exclusivamente con D-pad.
