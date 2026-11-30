# Plan Técnico — Spec 003: Bloqueo de Anuncios, Ventanas Emergentes y Redirecciones

## 1. Resumen
Incorporar en **Fútbol en Casa** el filtrado silencioso de dominios publicitarios y redirecciones externas, el bloqueo permanente de ventanas emergentes (`pop-ups`) y un interruptor temporal en el menú rápido (`☰`) para pausar o reactivar el bloqueador cuando sea necesario, manteniendo intacta la reproducción de vídeo en el Fire TV.

## 2. Decisiones Técnicas

| Decisión | Elección | Alternativa descartada y motivo |
| :--- | :--- | :--- |
| Coincidencia exacta por sufijo de dominio | `domain/AdBlocklist.kt` con `HashSet<String>` recorriendo dominios padre separados por `.` (`O(niveles)`, sin regex) | `endsWith` directo o expresiones regulares (falsos positivos tipo `myads.ejemplo.com` y mayor coste por petición) |
| Respeto a `blob:` y `data:` en subrecursos | En `RequestFilter.decideResource`, si `UrlValidator.extractHost(rawUrl)` es `null` (ej. segmentos MSE `blob:https://...`), devolver `FilterDecision.ALLOW` | Bloquear URLs sin host en `shouldInterceptRequest` (rompería la reproducción HLS/DASH) |
| Visibilidad entre hilos del estado | `@Volatile var isAdBlockEnabled = true` en `MainActivity` | `Boolean` simple sin `@Volatile` (`shouldInterceptRequest` corre en hilo de IO del `WebView`, mientras el menú alterna en el hilo UI) |
| Bloqueo de `pop-ups` | `setSupportMultipleWindows(true)` + `javaScriptCanOpenWindowsAutomatically = false` + `TvWebChromeClient.onCreateWindow()` devolviendo `false` | `setSupportMultipleWindows(false)` (haría que `window.open` o `target="_blank"` navegasen en el propio `WebView`) |
| Lista blanca de frame principal parametrizable | `RequestFilter` recibe `allowedMirrorHosts` por constructor (por defecto `futbol-libre.app`, `futbolvivo.tv`, `futbol-libre.cam`) | Dominios fijos dentro de `TvWebViewClient` (impediría reutilizarlo en `006-direcciones-alternativas`) |
| Lista conservadora y carga segura | `assets/ad_blocklist.txt` con ~70–90 dominios conocidos de publicidad/pop-unders/rastreo (sin CDNs de vídeo) cargada con `try/catch` en `data/BlocklistLoader.kt` (fallback a `AdBlocklist.empty()`) | Lista agresiva con CDNs genéricos (rompería reproductores) o lectura sin `try/catch` |
| Ancho del panel del menú rápido | Ampliar el panel de `420dp` a `520dp` | Mantener `420dp` (truncaría `"Bloqueo de anuncios: Activado"` a `24sp`) |

## 3. Archivos Afectados

- **Crear en `domain/`** (Kotlin puro, cero `import android.*`):
  - `app/src/main/java/com/futbolencasa/tv/domain/model/FilterDecision.kt` (`ALLOW`, `BLOCK`)
  - `app/src/main/java/com/futbolencasa/tv/domain/AdBlocklist.kt`
  - `app/src/main/java/com/futbolencasa/tv/domain/RequestFilter.kt`
- **Crear en `assets/` y `data/`**:
  - `app/src/main/assets/ad_blocklist.txt`
  - `app/src/main/java/com/futbolencasa/tv/data/BlocklistLoader.kt`
- **Modificar en `web/`, `ui/` y `res/`**:
  - `app/src/main/java/com/futbolencasa/tv/web/TvWebViewClient.kt`
  - `app/src/main/java/com/futbolencasa/tv/web/TvWebChromeClient.kt`
  - `app/src/main/java/com/futbolencasa/tv/ui/MainActivity.kt`
  - `app/src/main/res/values/strings.xml`
  - `app/src/main/res/layout/activity_main.xml`
- **Crear tests JUnit 4 en `app/src/test/java/com/futbolencasa/tv/domain/`**:
  - `AdBlocklistTest.kt`
  - `RequestFilterTest.kt`
- **Al cierre (tarea 8)**: `CHANGELOG.md`, `docs/roadmap.md`, `specs/003-bloqueo-anuncios/spec.md`, `README.md`, `MEMORY.md`.

## 4. Diseño de Funciones Puras y Capas

### Capa `domain` (sin dependencias de Android)
- `FilterDecision`: `enum class FilterDecision { ALLOW, BLOCK }`.
- `AdBlocklist`:
  - `fromLines(lines: Sequence<String>)` / `fromLines(lines: Iterable<String>)`: limpia espacios, descarta líneas vacías y comentarios (`#`), normaliza en minúsculas (`Locale.ROOT`), elimina punto final `.` y descarta entradas vacías.
  - `empty()`: devuelve una lista vacía.
  - `isBlocked(host: String?): Boolean`: normaliza el host (trim, minúsculas, sin punto final) y comprueba coincidencia exacta o de cualquier dominio padre saltando por cada `.`.
  - `val size: Int`.
- `RequestFilter(private val blocklist: AdBlocklist, allowedMirrorHosts: Set<String> = DEFAULT_ALLOWED_MIRROR_HOSTS)`:
  - `DEFAULT_ALLOWED_MIRROR_HOSTS = setOf("futbol-libre.app", "futbolvivo.tv", "futbol-libre.cam")`.
  - `decideResource(rawUrl: String?, isAdBlockEnabled: Boolean): FilterDecision`: si `!isAdBlockEnabled` → `ALLOW`; extrae `host` con `UrlValidator.extractHost(rawUrl)`; si `host == null` (ej. `blob:`, `data:`) → `ALLOW`; si `blocklist.isBlocked(host)` → `BLOCK`, si no → `ALLOW`.
  - `decideNavigation(rawUrl: String?, isForMainFrame: Boolean, isAdBlockEnabled: Boolean): FilterDecision`:
    - Si `UrlValidator.isBlockedNavigationUrl(rawUrl)` (`http://`, `intent://`, `market://`, `file://`, `javascript:`, malformada) → siempre `BLOCK` incluso pausado.
    - Si `!isAdBlockEnabled` → `ALLOW`.
    - Extrae `host` normalizado; si `blocklist.isBlocked(host)` → `BLOCK`.
    - Si `isForMainFrame`: solo `ALLOW` si `host` coincide exactamente o es subdominio de algún dominio en `allowedMirrorHosts` (comprobando por límite de `.`); en caso contrario → `BLOCK`.
    - Si `!isForMainFrame` (`iframe` HTTPS de reproductor no listado en `blocklist`) → `ALLOW`.

### Capa `data` y `assets`
- `app/src/main/assets/ad_blocklist.txt`: lista conservadora (~70–90 dominios de anuncios, redes pop-under y rastreo con comentarios `#` por bloque), evitando CDNs genéricos o servidores de vídeo.
- `BlocklistLoader`: `fun load(context: Context): AdBlocklist` envuelto en `try/catch` leyendo `context.assets.open("ad_blocklist.txt")`, devolviendo `AdBlocklist.empty()` ante cualquier excepción.

### Capa `web`
- `TvWebViewClient`: recibe `requestFilter: RequestFilter` e `isAdBlockEnabled: () -> Boolean`.
  - `shouldOverrideUrlLoading(view, request)`: consulta `requestFilter.decideNavigation(url, request?.isForMainFrame ?: true, isAdBlockEnabled()) == FilterDecision.BLOCK`.
  - `shouldInterceptRequest(view, request)`: si `requestFilter.decideResource(url, isAdBlockEnabled()) == FilterDecision.BLOCK`, devuelve respuesta vacía `WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))`; si no, `null`.
- `TvWebChromeClient`: sobrescribe `onCreateWindow(...)` devolviendo siempre `false` para impedir apertura de ventanas o pestañas emergentes incluso cuando el bloqueador esté pausado.

### Capa `ui` y `res`
- `strings.xml`: añadir `menu_adblock_on` (`"Bloqueo de anuncios: Activado"`) y `menu_adblock_off` (`"Bloqueo de anuncios: Pausado"`).
- `activity_main.xml`: ampliar `quickMenuOverlay` contenedor interno a `520dp` y añadir `@+id/menuAdBlockButton` entre `menuHomeButton` y `menuExitButton` encadenado correctamente con `nextFocusUp` y `nextFocusDown`.
- `MainActivity.kt`:
  - `@Volatile private var isAdBlockEnabled: Boolean = true` (siempre activado al iniciar).
  - Carga `BlocklistLoader.load(this)` en `configureWebView()` e instancia `RequestFilter(blocklist)`.
  - Configura `settings.setSupportMultipleWindows(true)` y `settings.javaScriptCanOpenWindowsAutomatically = false`.
  - Actualiza la etiqueta de `menuAdBlockButton` al abrir o alternar, y al pulsar cambia `isAdBlockEnabled = !isAdBlockEnabled`, cierra el menú y recarga la página actual.

## 5. Estrategia de Pruebas y Verificación
1. **JUnit 4 (`.\gradlew.bat testDebugUnitTest`)**:
   - `AdBlocklistTest`: normalización (espacios, vacías, `#` comentarios, mayúsculas, punto final), coincidencia exacta, subdominios multinivel, rechazo de falsos positivos por sufijo sin punto (`myads.ejemplo.com` frente a `ads.ejemplo.com`) y `AdBlocklist.empty()`.
   - `RequestFilterTest`: `decideResource` con bloqueador activo/pausado, subdominios y respeto a `blob:`/`data:`; `decideNavigation` en frame principal (espejos y subdominios permitidos, redirección externa bloqueada activo y permitida HTTPS pausado), `iframe` externo HTTPS permitido salvo en lista de bloqueo, y esquemas no HTTPS siempre bloqueados incluso en pausa.
2. **Pureza de `domain`**: `Select-String` verificando 0 `import android.` en `domain/*.kt` y `domain/model/*.kt`.
3. **Lint y Build**: `.\gradlew.bat lintDebug` (0 errores) y `.\gradlew.bat assembleDebug`.
4. **Verificación manual en Fire TV (`adb install -r`)**: navegar la agenda y abrir partidos comprobando ausencia de pop-ups y redirecciones externas, reproducción correcta, interruptor temporal en `☰` y reinicio con bloqueador activo por defecto.

## 6. Riesgos y Mitigaciones
- **Falso positivo en un servidor de vídeo concreto**: lista conservadora sin CDNs genéricos + interruptor de pausa temporal accesible en el menú rápido (`☰`).
- **Redirecciones disparadas por JavaScript en la ventana principal**: interceptadas por `shouldOverrideUrlLoading` cuando `isForMainFrame == true`.
