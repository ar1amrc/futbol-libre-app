# Arquitectura del Sistema — Fútbol en Casa

## 1. Visión General
**Fútbol en Casa** es una aplicación Android de una sola `Activity` principal que aloja un `WebView` a pantalla completa para Fire TV Stick 4K Plus (Fire OS 8 / Android 11). La arquitectura se organiza en cuatro capas con dependencia unidireccional hacia el dominio:

- **`ui`**: `Activity`s, vistas superpuestas (cursor, error, menú) y adaptador de eventos de teclado Android hacia el dominio.
- **`web`**: `WebViewClient` y `WebChromeClient` finos que delegan toda decisión de filtrado y navegación en `domain`.
- **`data`**: acceso a `SharedPreferences` y lectura de archivos estáticos (`assets/`) encapsulados con `try/catch`.
- **`domain`**: lógica de negocio en Kotlin puro, sin importaciones de `android.*`, 100 % testeable de forma aislada mediante JUnit.

**Regla estricta de dependencias:** `domain` no importa nada de `android.*`. Las capas `ui`, `web` y `data` dependen de `domain`, nunca al revés.

## 2. Diagrama de Capas y Componentes

```mermaid
flowchart TD
    MA["MainActivity (ui)"] --> WVC["TvWebViewClient (web)"]
    MA --> WCC["TvWebChromeClient (web)"]
    MA --> COV["CursorOverlayView (ui)"]
    MA --> KEA["KeyEventAdapter (ui)"]
    MA --> RKM["RemoteKeyMapper (domain)"]
    MA --> CC["CursorController (domain)"]
    MA --> MR["MirrorRepository (data)"]
    SA["SettingsActivity (ui)"] --> MR
    WVC --> RF["RequestFilter (domain)"]
    RF --> AB["AdBlocklist (domain)"]
    RF --> UV["UrlValidator (domain)"]
    BL["BlocklistLoader (data)"] --> AB
    MR --> MS["MirrorSelector (domain)"]
    MR --> UV
```

## 3. Estructura de Carpetas
Paquete base y `applicationId`: `com.futbolencasa.tv`.

```text
app/
  src/main/
    AndroidManifest.xml                       # Spec 001
    assets/
      ad_blocklist.txt                        # Spec 003 (un dominio por línea, # comentarios)
    java/com/futbolencasa/tv/
      ui/
        MainActivity.kt                       # Spec 001 (esqueleto), 002 (WebView y flujo principal)
        SettingsActivity.kt                   # Spec 006
        CursorOverlayView.kt                  # Spec 004
        KeyEventAdapter.kt                    # Spec 002 / 004
      web/
        TvWebViewClient.kt                    # Spec 002 (básico), 003 (filtrado)
        TvWebChromeClient.kt                  # Spec 003 (pop-ups), 005 (fullscreen vídeo)
      data/
        MirrorRepository.kt                   # Spec 006
        BlocklistLoader.kt                    # Spec 003
      domain/
        UrlValidator.kt                       # Spec 002
        AdBlocklist.kt                        # Spec 003
        RequestFilter.kt                      # Spec 003
        MirrorSelector.kt                     # Spec 006
        CursorController.kt                   # Spec 004
        RemoteKeyMapper.kt                    # Spec 004
        model/
          Mirror.kt                           # Spec 006
          RemoteKey.kt                        # Spec 004
          RemoteAction.kt                     # Spec 004
          FilterDecision.kt                   # Spec 003
    res/
      drawable/                               # Spec 001 (icono y banner 320x180)
      values/strings.xml                      # Spec 001 (textos en español)
      xml/network_security_config.xml         # Spec 001
  src/test/java/com/futbolencasa/tv/domain/   # Specs 001-006 (tests JUnit de cada clase de domain)
```

## 4. Modelo de Datos

```mermaid
classDiagram
    class Mirror {
        +String url
        +String label
        +Boolean isBuiltIn
    }
    class RemoteKey {
        <<enumeration>>
        UP
        DOWN
        LEFT
        RIGHT
        CENTER
        BACK
        MENU
        PLAY_PAUSE
        REWIND
        FAST_FORWARD
        OTHER
    }
    class RemoteAction {
        <<sealed>>
    }
    class MoveCursor {
        +Float dx
        +Float dy
    }
    class Click
    class GoBack
    class OpenMenu
    class Reload
    class PassThrough
    class FilterDecision {
        <<enumeration>>
        ALLOW
        BLOCK
    }

    RemoteAction <|-- MoveCursor
    RemoteAction <|-- Click
    RemoteAction <|-- GoBack
    RemoteAction <|-- OpenMenu
    RemoteAction <|-- Reload
    RemoteAction <|-- PassThrough
```

### Persistencia en `SharedPreferences`
- **Archivo**: `futbol_en_casa_prefs` (gestionado por `MirrorRepository` con `try/catch`).
- **`custom_mirrors`**: `String` con URLs personalizadas separadas por salto de línea (`\n`).
- **`active_mirror_url`**: `String` con la URL del espejo activo actualmente.
- **Espejos predefinidos en código** (no se persisten en preferencias):
  1. `https://futbol-libre.app/futbollibre` (principal)
  2. `https://futbolvivo.tv/`
  3. `https://futbol-libre.cam/`
- **Recuperación ante fallos**: cualquier lectura inválida, corrupta o fuera de formato HTTPS válido se ignora y hace fallback a la dirección principal.

## 5. Flujos Críticos

### Arranque y Filtrado de Peticiones

```mermaid
sequenceDiagram
    participant U as Usuario
    participant MA as MainActivity
    participant MR as MirrorRepository
    participant WV as WebView / TvWebViewClient
    participant RF as RequestFilter

    U->>MA: Abre la app
    MA->>MR: getActiveMirror()
    MR-->>MA: Mirror válido (o principal por defecto)
    MA->>WV: loadUrl(mirror.url)
    WV->>RF: decideNavigation(url, isForMainFrame)
    RF-->>WV: ALLOW / BLOCK
    WV->>RF: decideResource(host)
    RF-->>WV: ALLOW / BLOCK (respuesta vacía si BLOCK)
```

1. **Arranque**: `MainActivity` consulta el espejo activo a `MirrorRepository` (que usa `MirrorSelector` y `UrlValidator`) y carga la URL en el `WebView`.
2. **Filtrado de subpeticiones (`shouldInterceptRequest`)**: consulta `RequestFilter.decideResource(host)`. Si el host o cualquiera de sus dominios padre coincide con `AdBlocklist` (coincidencia por sufijo de dominio), devuelve una respuesta vacía.
3. **Navegación (`shouldOverrideUrlLoading`)**:
   - Esquemas distintos de `http` o `https` (`intent:`, `market:`, `javascript:`, `file:`, `data:`) se bloquean siempre.
   - Si `isForMainFrame == true`, solo se permite navegar a hosts pertenecientes a los dominios de los espejos configurados (incluidos sus subdominios).
   - Las navegaciones de `iframe` (reproductores incrustados de terceros) se permiten salvo que su dominio esté en `AdBlocklist`.
4. **Ventanas emergentes y descargas**: `setSupportMultipleWindows(true)` con `TvWebChromeClient.onCreateWindow` devolviendo siempre `false`; `DownloadListener` no operativo para impedir descargas automáticas de archivos o APKs.

### Mando a Distancia y Cursor Virtual
1. `KeyEventAdapter` (`ui`) traduce el `KeyEvent` de Android a `RemoteKey`.
2. `RemoteKeyMapper` (`domain`, función pura que recibe el estado de modo como parámetro) decide la `RemoteAction`.
3. **Mapeo provisional** (se cerrará definitivamente en las specs `002` y `004`):
   - **D-pad (Arriba/Abajo/Izquierda/Derecha)**: mover el cursor (con aceleración al mantener pulsado).
   - **CENTER / OK**: clic sintético en la posición actual del cursor (`MotionEvent` `ACTION_DOWN` + `ACTION_UP` sobre el `WebView`).
   - **BACK**: retroceder en el historial del `WebView`; en la raíz pide confirmación antes de salir.
   - **MENU (`☰`)**: abrir menú superpuesto (Recargar, Cambiar dirección, Ajustes, Salir).
   - **REWIND (`⏪`)**: recargar la página actual.
   - **PLAY_PAUSE**: pasar el evento directamente al `WebView`.
4. **Cursor**: `CursorController` (`domain`) calcula la nueva posición dentro de los límites de pantalla, la aceleración y el desplazamiento (scroll) al alcanzar los bordes; `CursorOverlayView` (`ui`) dibuja el puntero sobre el `WebView`.

### Pantalla Completa de Vídeo y Errores de Red
1. **Pantalla completa de vídeo**: `TvWebChromeClient` implementa `onShowCustomView` y `onHideCustomView` para montar la vista del vídeo a pantalla completa en modo inmersivo. La activación automática al comenzar la reproducción (p. ej. inyección JS escuchando eventos `play`) conlleva riesgo técnico por reproductores en `iframe` de origen cruzado y se abordará específicamente en la spec `005`.
2. **Errores de red / caída de espejo**: `onReceivedError` y `onReceivedHttpError` en el frame principal muestran una capa de error en español con las opciones **Reintentar** y **Probar otra dirección** (`MirrorSelector.next`).

## 6. Integraciones Externas
- Webs de los espejos configurados y los reproductores que estas incrustan.
- API pública de GitHub Releases (`github.com` / `api.github.com` / `raw.githubusercontent.com`) para comprobación de actualizaciones (`009`) y lista de bloqueo remota (`010`).
- Registro gratuito de Cloudflare WARP (`api.cloudflareclient.com`, enviando solo la clave pública local) y túnel WireGuard oficial (`com.wireguard.android:tunnel`, [ADR-004](adr/004-tunel-wireguard-warp.md)) gestionado por `WarpTunnelController` (`012`), más la pantalla TV `WarpSettingsActivity` y `WireGuardConfigCodec` en `domain`.
- No existe backend propio ni sistema de analítica o telemetría.

## 7. Configuración de Plataforma
- **SDK**: `minSdk = 28`, `compileSdk = 35`, `targetSdk = 35`.
- **Permisos**: `INTERNET`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `REQUEST_INSTALL_PACKAGES` y servicio VPN `GoBackend$VpnService` (`BIND_VPN_SERVICE` / `specialUse` con *split-tunneling* exclusivo de `com.futbolencasa.tv`).
- **Manifiesto TV**: `android.software.leanback` (`required="false"`), `android.hardware.touchscreen` (`required="false"`), filtros `LEANBACK_LAUNCHER` y `LAUNCHER`, `android:banner` (`320x180`), orientación `sensorLandscape`, tema sin barra de acción y modo inmersivo.
- **Seguridad de red**: `network_security_config.xml` con `cleartextTrafficPermitted="false"`.
- **Configuración `WebView`**: `javaScriptEnabled = true`, `domStorageEnabled = true`, `mediaPlaybackRequiresUserGesture = false`, `allowFileAccess = false`, sin `addJavascriptInterface`.
- **Versiones de herramientas**: las versiones exactas de AGP, Kotlin, Gradle y JDK se fijarán en `specs/001-setup-inicial/plan.md` según el entorno instalado en el PC.

## 8. Estrategia de Pruebas
- Toda la lógica en `domain` se cubre con pruebas unitarias **JUnit 4** en `app/src/test/java/com/futbolencasa/tv/domain/`.
- Las capas `ui` y `web` no utilizan tests instrumentados en v1; se verifican manualmente navegando exclusivamente con D-pad en un emulador de Android TV (1080p) o en el Fire TV Stick 4K Plus real.

## 9. Riesgos Conocidos
- **Cambios en las webs espejo**: modificaciones de dominio o estructura obligan a actualizar las URLs desde los ajustes de la app.
- **Reproductores en `iframe` de otro origen**: las políticas de mismo origen pueden restringir la automatización JS de pantalla completa.
- **Falsos positivos de bloqueo**: una lista demasiado agresiva puede romper reproductores; se mitigará con una lista conservadora y mantenible.
- **Rendimiento en Fire TV Stick**: el `WebView` del sistema puede consumir memoria elevada en páginas pesadas; conviene evitar sobrecarga en la interfaz nativa.
