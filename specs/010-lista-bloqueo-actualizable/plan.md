# Plan Técnico — Spec 010: Lista de Dominios de Bloqueo Actualizable

## 1. Resumen Técnico
Esta especificación permite mantener actualizada la lista de dominios de bloqueo de **Fútbol en Casa** sin compilar ni reinstalar la app, combinando:

- **Lógica pura en `domain/` (Kotlin puro, cero `android.*` ni `org.json.*`, 100 % TDD JUnit 4)**:
  - Ampliación retrocompatible de `AdBlocklist` (exponer conjunto de dominios, constructor `fromDomains` y filtrado `withoutProtectedMirrors`) y `RequestFilter` (`@Volatile` sobre `AdBlocklist` con `updateBlocklist(...)` en caliente).
  - Nuevo `domain/BlocklistManager.kt` con validación de listas remotas (tamaño máximo, rechazo de HTML, mínimo de dominios válidos), extracción y normalización de dominios introducidos a mano, protección anti-autobloqueo de espejos, fusión efectiva (`remota || de serie` + `personalizados`) y política automática de 24 horas.
- **Red y persistencia defensiva en `data/`**:
  - `data/RemoteBlocklistClient.kt`: descarga segura por HTTPS desde `raw.githubusercontent.com` con validación de redirecciones en `ALLOWED_GITHUB_HOSTS` y límite estricto de `512 KB`.
  - `data/BlocklistRepository.kt`: guarda la lista remota validada en `filesDir/remote_ad_blocklist.txt` y los dominios manuales + fecha de sincronización en `SharedPreferences` (`futbol_en_casa_prefs`), todo envuelto en `try/catch`.
- **Interfaz TV dedicada (`ui/BlocklistActivity.kt`) y sincronización automática en `MainActivity`**:
  - Acceso `"Lista de bloqueo"` dentro de `"Direcciones y ajustes"`, pantalla 100 % manejable con D-pad para actualizar bajo demanda, añadir/borrar dominios propios y restaurar la lista de serie, más sincronización automática silenciosa cada 24 horas al iniciar `MainActivity`.

---

## 2. Arquitectura y Cambios por Archivo

### Capa `domain/` (Kotlin puro, cero `android.*` ni `org.json.*`)

1. **`app/src/main/java/com/futbolencasa/tv/domain/AdBlocklist.kt`** *(ampliación retrocompatible)*:
   - Exponer `val domains: Set<String> get() = blockedDomains` y método `withoutProtectedMirrors(mirrorHosts: Set<String>): AdBlocklist`: descarta cualquier dominio bloqueado `d` que coincida con algún host de espejo o sea dominio padre de uno (`matchesHost(mirrorHost, setOf(d))`).
   - Añadir en `companion object`: `fun fromDomains(domains: Iterable<String>): AdBlocklist`.

2. **`app/src/main/java/com/futbolencasa/tv/domain/RequestFilter.kt`** *(modificación mínima)*:
   - Cambiar `blocklist` a `@Volatile private var activeBlocklist: AdBlocklist = blocklist` y añadir `fun updateBlocklist(newBlocklist: AdBlocklist)` para actualizar la lista en caliente de forma segura entre los hilos del `WebView` y el hilo UI.

3. **`app/src/main/java/com/futbolencasa/tv/domain/BlocklistManager.kt`** *(nuevo)*:
   - Constantes:
     - `REMOTE_BLOCKLIST_URL = "https://raw.githubusercontent.com/ar1amrc/futbol-libre-app/main/app/src/main/assets/ad_blocklist.txt"`
     - `AUTO_SYNC_INTERVAL_MS = 24L * 60L * 60L * 1000L`
     - `MAX_REMOTE_BYTES = 512 * 1024`
     - `MIN_VALID_REMOTE_DOMAINS = 10`
   - Modelos y resultados:
     - `enum class BlocklistDomainError { EMPTY, INVALID_FORMAT, DUPLICATE, PROTECTED_MIRROR, NOT_FOUND }`
     - `sealed class BlocklistMutationResult` (`Success(customDomains)` / `Failure(error)`)
     - `sealed class RemoteBlocklistValidationResult` (`Valid(normalizedText, domainCount)` / `Invalid`)
   - Funciones puras:
     - `shouldAutoSync(lastSyncEpochMs: Long?, nowEpochMs: Long, intervalMs: Long = AUTO_SYNC_INTERVAL_MS): Boolean`
     - `extractUserDomain(rawInput: String?): String?`: acepta dominio suelto o URL (`https://Ads.Ejemplo.COM/pop.js` → `ads.ejemplo.com`), valida etiquetas de hostname (sin espacios, sin `..`, sin puntos al extremo y al menos un punto).
     - `validateRemoteContent(rawContent: String?, mirrorHosts: Set<String>): RemoteBlocklistValidationResult`: rechaza contenido vacío, mayor a `MAX_REMOTE_BYTES`, contenido con trazas HTML (`<!doctype` / `<html`) o con menos de `MIN_VALID_REMOTE_DOMAINS` dominios válidos tras aplicar `withoutProtectedMirrors`, devolviendo el listado normalizado listo para guardar.
     - `buildEffectiveBlocklist(builtIn: AdBlocklist, cachedRemoteText: String?, customDomains: List<String>, mirrorHosts: Set<String>): AdBlocklist`: elige la lista base (caché remota si válida o `builtIn`), suma `customDomains` y aplica `withoutProtectedMirrors(mirrorHosts)`.
     - `addCustomDomain(...)` y `deleteCustomDomain(...)`: validan vacío, formato, duplicados (frente a personalizados y lista base activa) y espejos protegidos (`PROTECTED_MIRROR` si coincide con un espejo configurado o es su dominio padre).
     - `parseStoredCustomDomains(serialized: String?)` y `serializeCustomDomains(domains: List<String>)`.

---

### Capa `data/`

4. **`app/src/main/java/com/futbolencasa/tv/data/RemoteBlocklistClient.kt`** *(nuevo)*:
   - Descarga `BlocklistManager.REMOTE_BLOCKLIST_URL` con `HttpsURLConnection` (`connectTimeout = 8_000`, `readTimeout = 10_000`), validando la URL y cualquier redirección 3xx (máximo 3) con `UpdateChecker.isAllowedGitHubUrl(...)` y leyendo como máximo `MAX_REMOTE_BYTES + 1` bytes para abortar descargas excesivas sin saturar memoria.

5. **`app/src/main/java/com/futbolencasa/tv/data/BlocklistRepository.kt`** *(nuevo)*:
   - Persistencia defensiva (`try/catch` en todas las operaciones):
     - Lista base incluida: `BlocklistLoader.load(context)`.
     - Caché remota: `File(context.filesDir, "remote_ad_blocklist.txt")`.
     - `SharedPreferences` (`futbol_en_casa_prefs`): `blocklist_custom_domains` (`\n`) y `blocklist_last_sync_ms` (`Long`).
   - API pública: `getEffectiveBlocklist(mirrorHosts)`, `getStatus(mirrorHosts)`, `shouldAutoSync(nowMs)`, `syncRemote(mirrorHosts, nowMs)` (`RemoteSyncResult`: `Updated(totalDomains)` / `Unchanged(totalDomains)` / `Failed`), `addCustomDomain(...)`, `deleteCustomDomain(...)` y `restoreBuiltIn()`.

---

### Capa `ui/`, `res/` y configuración

6. **`app/build.gradle.kts`** y **`app/src/main/AndroidManifest.xml`**:
   - Subir a `versionCode = 5` y `versionName = "0.10.0"`.
   - Registrar `.ui.BlocklistActivity` (`exported="false"`, `sensorLandscape`, `configChanges=...`, `windowSoftInputMode="adjustResize|stateHidden"`).

7. **`app/src/main/res/layout/activity_settings.xml`** y **`SettingsActivity.kt`**:
   - Reorganizar la cabecera de ajustes en 2 filas limpias para `960×540 dp` (Fila 1: título/subtítulo + `Volver al visor`; Fila 2: `+ Añadir dirección`, `Lista de bloqueo` y `Buscar actualizaciones`) y enlazar el foco D-pad completo.
   - Al pulsar `Lista de bloqueo`, abrir `BlocklistActivity`.

8. **`app/src/main/res/layout/activity_blocklist.xml`**, **`values/strings.xml`** y **`ui/BlocklistActivity.kt`** *(nuevos)*:
   - Fondo opaco `@color/background`, resumen con total de dominios activos, origen (`Lista incluida de serie` o `Lista remota`) y fecha formateada si aplica.
   - Botonera horizontal (`Actualizar lista ahora`, `+ Añadir dominio`, `Restaurar lista de serie`, `Volver`).
   - `ScrollView` con los dominios personalizados del usuario y botón `Borrar` en cada fila (o mensaje `"No has añadido dominios propios."` si está vacía).
   - Panel modal para añadir dominio (`EditText`, texto de error inline en español, `Guardar` / `Cancelar`) y modal de confirmación para restaurar la lista de serie.

9. **`app/src/main/java/com/futbolencasa/tv/ui/MainActivity.kt`**:
   - Inicializar `BlocklistRepository` y `RequestFilter(blocklistRepository.getEffectiveBlocklist(allowedHosts), allowedHosts)`.
   - Al regresar de `SettingsActivity` (`onResume()`), llamar también a `requestFilter.updateBlocklist(blocklistRepository.getEffectiveBlocklist(allowedHosts))` para aplicar al instante cualquier alta/borrado/actualización/restauración.
   - Al arrancar (`onCreate()`), si `blocklistRepository.shouldAutoSync()`, lanzar sincronización remota en un `ExecutorService` dedicado de un hilo y, si devuelve `Updated`, llamar a `requestFilter.updateBlocklist(...)` en caliente sin interrumpir al usuario; cerrar el executor en `onDestroy()`.

---

## 3. Estrategia TDD y Verificación
1. **Pruebas JUnit 4 (`app/src/test/java/com/futbolencasa/tv/domain/`)**:
   - `AdBlocklistTest.kt`: probar `withoutProtectedMirrors` (exacto y dominio padre).
   - `RequestFilterTest.kt`: probar `updateBlocklist` permitiendo y bloqueando en caliente.
   - `BlocklistManagerTest.kt` *(nuevo)*: probar intervalo de 24 h (`shouldAutoSync`), `extractUserDomain` (dominio suelto, URL con ruta/puerto/mayúsculas y entradas inválidas), `validateRemoteContent` (lista válida con exclusión automática de espejos vs HTML/vacío/exceso/pocos dominios), `buildEffectiveBlocklist` y alta/borrado en lista personalizada (`EMPTY`, `INVALID_FORMAT`, `DUPLICATE`, `PROTECTED_MIRROR`, `NOT_FOUND`).
2. **Pureza y compilación**:
   - Confirmar 0 `import android.` ni `import org.json.` en `domain/`.
   - Ejecutar `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleRelease` y comprobar firma `apksigner`.
3. **Verificación manual en Fire TV real**:
   - Probar navegación D-pad en `Direcciones y ajustes → Lista de bloqueo`, botón `"Actualizar lista ahora"`, alta/borrado de un dominio propio, protección al intentar añadir `futbol-libre.app` y `"Restaurar lista de serie"`.

---

## 4. Riesgos y Mitigaciones
- **Lista remota HTML o corrupta por error de red/proxy**: mitigado comprobando tamaño (`≤ 512 KB`), descartando respuestas HTML y exigiendo `≥ 10` dominios válidos antes de guardar en caché.
- **Autobloqueo de los espejos del usuario**: mitigado aplicando `withoutProtectedMirrors` tanto en la validación remota/manual como en `buildEffectiveBlocklist`.
- **Concurrencia entre descarga y carga de peticiones en `WebView`**: mitigado mediante referencia `@Volatile` a `AdBlocklist` inmutable en `RequestFilter`.
