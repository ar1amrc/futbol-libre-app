# Plan Técnico — Spec 006: Direcciones Alternativas y Ajustes en TV

## 1. Resumen Técnico
Esta spec implementa la gestión completa de direcciones alternativas y persistencia local para **Fútbol en Casa** siguiendo estrictamente la arquitectura por capas de `docs/architecture.md` y las reglas de `docs/constitution.md`:

- **Lógica pura en `domain/` (Kotlin puro, sin `import android.*`, 100 % TDD con JUnit 4)**:
  - Ampliación de `UrlValidator` para normalizar entradas del usuario (anteponiendo `https://` cuando falta prefijo, rechazando esquemas no HTTPS o entradas sin dominio válido) y generar claves canónicas de comparación sin duplicados.
  - Nuevo modelo `domain/model/Mirror.kt` y lógica pura en `domain/MirrorSelector.kt` para mantener los 3 espejos predefinidos protegidos, combinar direcciones personalizadas, resolver la activa con respaldo seguro a la principal, rotar cíclicamente y extraer los hosts permitidos.
  - Actualización dinámica y segura frente a hilos en `domain/RequestFilter.kt` (`@Volatile` sobre conjunto inmutable) para autorizar o revocar al instante dominios de espejos personalizados.
- **Persistencia defensiva en `data/`**:
  - Nuevo `data/MirrorRepository.kt` sobre `SharedPreferences` (`futbol_en_casa_prefs`), con bloques `try/catch` en lecturas y escrituras y tolerancia a datos corruptos.
- **Interfaz TV y cableado en `ui/` y `res/`**:
  - Nueva `ui/SettingsActivity.kt` (`"Direcciones y ajustes"`) 100 % navegable con D-pad, fondo opaco compatible con `Theme.FutbolEnCasa`, gestión de selección/alta/edición/borrado de URLs personalizadas y confirmación explícita antes de borrar.
  - Integración en `ui/MainActivity.kt`, menú rápido (`☰`), pantalla de error (`"Probar otra dirección"` e `"Ir al inicio"`) y sincronización automática del filtro y recarga selectiva al volver de ajustes.

---

## 2. Arquitectura y Cambios por Archivo

### Capa `domain/` (Kotlin puro, cero `android.*`)

1. **`app/src/main/java/com/futbolencasa/tv/domain/UrlValidator.kt`** *(ampliación retrocompatible)*:
   - `normalizeUserInputUrl(rawInput: String?): String?`:
     - Recorta espacios al inicio/fin; devuelve `null` si queda vacío o contiene espacios internos.
     - Si contiene `://` o un prefijo de esquema peligroso/no HTTPS (p. ej. `http://`, `javascript:`, `file:`, `intent:`, `data:`, `about:`), solo acepta `https://` (insensible a mayúsculas); cualquier otro esquema se rechaza devolviendo `null`.
     - Si no tiene esquema, antepone `https://`.
     - Valida con `java.net.URI`: exige `scheme == "https"`, `userInfo == null`, `host` no nulo ni vacío y con al menos un punto (`.`) para evitar cadenas accidentales como `"hola"`, reconstruyendo la URL con esquema y host en minúsculas y preservando ruta, query y fragment.
   - `canonicalKey(rawUrl: String?): String?`:
     - Devuelve clave canónica (`https://<host><ruta_normalizada><query><fragment>`) donde esquema y host están en minúsculas y la ruta vacía o `"/"` se normalizan igual para detectar duplicados (`https://FutbolVivo.TV/` ≡ `https://futbolvivo.tv`) y resolver la dirección activa sin falsos negativos.

2. **`app/src/main/java/com/futbolencasa/tv/domain/model/Mirror.kt`** *(nuevo)*:
   - `data class Mirror(val url: String, val label: String, val isBuiltIn: Boolean)`

3. **`app/src/main/java/com/futbolencasa/tv/domain/MirrorSelector.kt`** *(nuevo)*:
   - `BUILT_IN_MIRRORS`:
     1. `Mirror(url = "https://futbol-libre.app/futbollibre", label = "Principal", isBuiltIn = true)`
     2. `Mirror(url = "https://futbolvivo.tv/", label = "Alternativa 1", isBuiltIn = true)`
     3. `Mirror(url = "https://futbol-libre.cam/", label = "Alternativa 2", isBuiltIn = true)`
   - `enum class MirrorValidationError { EMPTY, INVALID_OR_INSECURE, DUPLICATE, PROTECTED_BUILT_IN, NOT_FOUND }`
   - `sealed class MirrorMutationResult`:
     - `data class Success(val customUrls: List<String>, val updatedActiveUrl: String?, val savedMirror: Mirror?) : MirrorMutationResult()`
     - `data class Failure(val error: MirrorValidationError) : MirrorMutationResult()`
   - Funciones puras:
     - `parseStoredCustomUrls(serialized: String?): List<String>` y `serializeCustomUrls(urls: List<String>): String` (separador `\n`, descartando líneas vacías o inválidas sin lanzar excepciones).
     - `buildCatalog(rawCustomUrls: List<String>): List<Mirror>`: antepone `BUILT_IN_MIRRORS` y añade las URLs personalizadas válidas no duplicadas (usando el host en minúsculas como `label`).
     - `resolveActiveMirror(mirrors: List<Mirror>, savedActiveUrl: String?): Mirror`: busca coincidencia por `canonicalKey` y hace fallback a Principal (`BUILT_IN_MIRRORS.first()`).
     - `next(mirrors: List<Mirror>, currentUrl: String?): Mirror`: avanza cíclicamente `(index + 1) % mirrors.size` (o devuelve el primero si no se encuentra).
     - `allowedHosts(mirrors: List<Mirror>): Set<String>`: extrae el conjunto de hosts en minúsculas de todo el catálogo.
     - `addCustomMirror(rawCustomUrls, rawInput)`: normaliza/valida HTTPS, comprueba duplicados frente a predefinidas y personalizadas y devuelve la nueva lista.
     - `editCustomMirror(rawCustomUrls, currentActiveUrl, originalUrl, rawNewInput)`: impide editar predefinidas (`PROTECTED_BUILT_IN`), valida la nueva URL, impide duplicados respecto al resto de la lista y, si la editada coincidía con `currentActiveUrl`, devuelve su nueva URL en `updatedActiveUrl`.
     - `deleteCustomMirror(rawCustomUrls, currentActiveUrl, targetUrl)`: impide borrar predefinidas (`PROTECTED_BUILT_IN`), elimina la coincidencia y, si coincidía con `currentActiveUrl`, devuelve la URL Principal en `updatedActiveUrl`.

4. **`app/src/main/java/com/futbolencasa/tv/domain/RequestFilter.kt`** *(modificación mínima)*:
   - Cambiar `normalizedAllowedMirrors` a `@Volatile private var` inicializado con `Set` inmutable y añadir `fun updateAllowedMirrorHosts(allowedMirrorHosts: Set<String>)` para actualizar los dominios permitidos en caliente de forma segura entre hilos (`WebView` I/O y UI).

---

### Capa `data/`

5. **`app/src/main/java/com/futbolencasa/tv/data/MirrorRepository.kt`** *(nuevo)*:
   - Usa `SharedPreferences` (`"futbol_en_casa_prefs"`, `MODE_PRIVATE`) con claves `"custom_mirrors"` y `"active_mirror_url"` (y flag interno `"pending_reload"` para indicar si el usuario seleccionó/alteró la dirección activa desde ajustes).
   - Toda lectura y escritura va encapsulada en `try/catch (e: Exception)` degradando de forma segura a los 3 espejos predefinidos y la URL Principal.
   - Operaciones expuestas: `getMirrors()`, `getActiveMirror()`, `setActiveMirror(url, markPendingReload = false)`, `selectNextMirror(currentUrl)`, `getAllowedHosts()`, `addCustomMirror(rawInput)`, `editCustomMirror(originalUrl, rawNewInput)`, `deleteCustomMirror(targetUrl)` y `consumePendingReload()`.

---

### Capa `ui/`, `res/` y `AndroidManifest.xml`

6. **`app/src/main/AndroidManifest.xml`**:
   - Registrar `.ui.SettingsActivity` con `android:exported="false"`, `android:screenOrientation="sensorLandscape"`, `android:configChanges="keyboard|keyboardHidden|navigation|orientation|screenLayout|screenSize|smallestScreenSize|uiMode"` y `android:windowSoftInputMode="adjustResize|stateHidden"`.

7. **`app/src/main/res/`**:
   - `res/drawable/tv_button_active_bg.xml`: selector visual con borde verde destacado para distinguir la dirección activa en la lista TV.
   - `res/layout/activity_settings.xml`: diseño horizontal adaptado a `960x540 dp` con fondo opaco `@color/background` (`#0B3D20`):
     - Cabecera con título `"Direcciones y ajustes"`, botón `"+ Añadir dirección"` y botón `"Volver al visor"`.
     - `ScrollView` con lista vertical de tarjetas/filas: botón principal de cada espejo (con etiqueta + URL + distintivo `"Activa"` cuando corresponda) y, únicamente en los personalizados, botones `"Editar"` y `"Borrar"`.
     - `editorOverlay` (modal centrado con `ScrollView` para que el teclado en pantalla del Fire TV no oculte los controles): título (`"Añadir dirección"` / `"Editar dirección"`), `EditText` (`inputType="textUri"`, `importantForAutofill="no"`, `imeOptions="actionDone"`), texto inline de error en rojo claro y botones `"Guardar"` / `"Cancelar"`.
     - `deleteConfirmOverlay` (modal de confirmación): `"¿Eliminar esta dirección?"`, URL a borrar y botones `"Eliminar"` / `"Cancelar"`.
   - `res/layout/activity_main.xml`:
     - En `errorOverlay`: añadir botón `"Probar otra dirección"` (`errorNextMirrorButton`) entre `"Reintentar"` e `"Ir al inicio"`, manteniendo foco cíclico horizontal y `retryButton` enfocado inicialmente.
     - En `quickMenuOverlay`: añadir botón `"Direcciones y ajustes"` (`menuSettingsButton`) después de `"Ir al inicio"` y ajustar ligeramente altura mínima (`46dp`) y margen (`8dp`) de los 8 botones para mantener todo el menú visible sin recortes en `540dp` dentro del `ScrollView`.
   - `res/values/strings.xml` y `res/values/colors.xml`: cadenas en español para ajustes, errores de validación, confirmación de borrado, aviso de cambio de espejo (`"Cambiando a %1$s"`) y color de error inline (`#FCA5A5`).

8. **`app/src/main/java/com/futbolencasa/tv/ui/SettingsActivity.kt`** *(nuevo)*:
   - Mantiene `FLAG_KEEP_SCREEN_ON` y modo inmersivo.
   - Renderiza dinámicamente las filas del catálogo actual, enlaza foco D-pad (`nextFocusLeft`/`Right`/`Up`/`Down`) de forma predecible y conserva el foco en el elemento lógico tras editar/añadir/borrar.
   - Maneja `KeyEvent.KEYCODE_BACK`: cierra primero `editorOverlay` o `deleteConfirmOverlay` si están abiertos antes de cerrar la pantalla.

9. **`app/src/main/java/com/futbolencasa/tv/ui/MainActivity.kt`**:
   - Inicializa `MirrorRepository` y `RequestFilter(BlocklistLoader.load(this), mirrorRepository.getAllowedHosts())`.
   - En `onCreate()`: carga `mirrorRepository.getActiveMirror().url`.
   - En `"Ir al inicio"` (menú rápido y pantalla de error): carga `mirrorRepository.getActiveMirror().url`.
   - En `"Direcciones y ajustes"`: cierra el menú rápido y abre `SettingsActivity`.
   - En `"Probar otra dirección"` (`errorNextMirrorButton`): avanza con `mirrorRepository.selectNextMirror(lastAttemptedUrl)`, muestra aviso breve con `showTemporaryHint(getString(R.string.mirror_switched_hint, nextMirror.label))` y carga `nextMirror.url`.
   - En `onResume()`: sincroniza `requestFilter.updateAllowedMirrorHosts(mirrorRepository.getAllowedHosts())` y, si `mirrorRepository.consumePendingReload()` o cambió la URL activa vigente respecto a la activa previa al abrir ajustes, carga `mirrorRepository.getActiveMirror().url` (evitando recargar si el usuario solo abrió y salió con *Atrás* sin cambios).

---

## 3. Estrategia TDD y Verificación

1. **Pruebas unitarias (`app/src/test/java/com/futbolencasa/tv/domain/`)**:
   - `UrlValidatorTest.kt`: añadir tests para `normalizeUserInputUrl` (con/sin `https://`, mayúsculas, rutas conservadas, rechazo de vacío/espacios/`http://`/`javascript:`/`file://`/`intent:`/dominio sin punto/`userInfo`) y `canonicalKey`.
   - `RequestFilterTest.kt`: añadir tests para `updateAllowedMirrorHosts` (permite un espejo nuevo añadido y lo vuelve a bloquear al retirarlo).
   - `MirrorSelectorTest.kt` *(nuevo)*: probar 3 predefinidas protegidas, parseo/serialización resistente a líneas corruptas, `resolveActiveMirror` con coincidencia canónica y fallback a Principal, rotación cíclica `next`, `allowedHosts`, añadir (con y sin `https://`), rechazar duplicados/inválidos, editar personalizada (incluyendo si era la activa), borrar personalizada (incluyendo retorno a Principal si era la activa) y rechazo `PROTECTED_BUILT_IN` sobre las 3 predefinidas.
2. **Pureza de `domain/`**: confirmar 0 `import android.` en `app/src/main/java/com/futbolencasa/tv/domain/`.
3. **Compilación y lint**: ejecutar `$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'; .\gradlew.bat testDebugUnitTest lintDebug assembleDebug`.
4. **Verificación manual en Fire TV**: instalar APK por ADB y recorrer exclusivamente con el D-pad del mando los requisitos RF-01..RF-12.

---

## 4. Riesgos y Mitigaciones
- **Transparencia global de `Theme.FutbolEnCasa`**: `SettingsActivity` hereda el tema de aplicación transparente (necesario en `MainActivity` para el vídeo de Amazon WebView). Mitigación: asignar `android:background="@color/background"` a la raíz de `activity_settings.xml`.
- **Concurrencia en `RequestFilter`**: `shouldInterceptRequest` corre en hilos secundarios de `WebView` mientras `MainActivity` actualiza espejos en el hilo UI. Mitigación: referencia `@Volatile` a `Set` inmutable en `RequestFilter`.
- **Teclado virtual de Fire TV tapando controles**: Mitigación: `adjustResize|stateHidden` en `AndroidManifest.xml` y `ScrollView` envolviendo el panel de edición.
- **Deprecación de `startActivityForResult` en `targetSdk 35` con `lint` estricto**: Mitigación: evitar `startActivityForResult` coordinando la recarga y sincronización mediante `MirrorRepository` en `onResume()`.
