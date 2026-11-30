# Plan Técnico — Spec 004: Puntero Virtual Controlado con el Mando

## 1. Resumen
Incorporar un puntero virtual opcional manejado con el mando a distancia del Fire TV, desactivado al abrir la app y activable desde el menú rápido (`☰`) o mediante el atajo *Avance rápido* (`⏩`). Mientras esté activo, las flechas D-pad mueven el cursor con aceleración progresiva, `OK` envía un clic sintético en su posición sobre el visor web o el reproductor a pantalla completa, los bordes superior e inferior realizan scroll vertical en la página, y el puntero se oculta visualmente tras 5 segundos de inactividad o al entrar en vídeo a pantalla completa.

## 2. Decisiones Técnicas

| Decisión | Elección | Alternativa descartada y motivo |
| :--- | :--- | :--- |
| Física y lógica pura del cursor | `domain/CursorController.kt` con `CursorState`, `CursorDirection` y `CursorStepResult` en Kotlin puro (`BASE_STEP_PX = 24f`, `ACCEL_PER_REPEAT_PX = 4f`, `MAX_STEP_PX = 72f`, `SCROLL_STEP_PX = 120`, `INACTIVITY_HIDE_MS = 5_000L`) | Calcular posiciones y aceleración dentro de `View` / `Handler` (acoplaría lógica a Android y no sería testeable con JUnit) |
| Mapeo unificado de teclas | Extender `domain/RemoteKeyMapper.kt` (`isCursorEnabled`, `repeatCount`) y `RemoteAction` (`ToggleCursor`, `MoveCursor`, `ClickCursor`), cediendo D-pad cuando hay menú o error | Lógica separada de teclado para cursor en `MainActivity` (duplicaría estados y prioridades) |
| Repetición continua solo en direcciones | En `MainActivity.dispatchKeyEvent`, procesar `repeatCount >= 0` para flechas en modo puntero; resto de acciones solo con `repeatCount == 0` | Permitir repetición en `ToggleCursor`/`ClickCursor`/`BACK` (provocaría alternancias o múltiples clics accidentales) |
| Clic sintético con `MotionEvent` | Despachar `ACTION_DOWN` + `ACTION_UP` (`InputDevice.SOURCE_TOUCHSCREEN`, reciclados tras envío) sobre `fullscreenContainer` o `webView` | Inyección JS `document.elementFromPoint().click()` (falla en `iframe`s de origen cruzado) |
| Compatibilidad con `SurfaceView` en Fire TV | `CursorOverlayView` con fondo transparente (`isFocusable = false`, `isClickable = false`), sobre `fullscreenContainer`, y bloqueo de `webView.scrollBy` en pantalla completa | Permitir scroll en bordes durante pantalla completa (desplazaría `NoPunchingSurfaceView` en `z = -2` cortando el vídeo) |
| Reutilización de `exitHintBanner` | Usar el banner inferior existente tanto para doble *Atrás* como para `"Puntero activado"` / `"Puntero desactivado"` | Añadir un segundo `TextView` flotante (duplicaría vistas y lógica de temporizador) |

## 3. Archivos Afectados

- **Crear / modificar en `domain/`** (Kotlin puro, cero `import android.*`):
  - Crear `app/src/main/java/com/futbolencasa/tv/domain/CursorController.kt`
  - Modificar `app/src/main/java/com/futbolencasa/tv/domain/model/RemoteAction.kt`
  - Modificar `app/src/main/java/com/futbolencasa/tv/domain/RemoteKeyMapper.kt`
- **Crear / modificar en `ui/` y `res/`**:
  - Crear `app/src/main/java/com/futbolencasa/tv/ui/CursorOverlayView.kt`
  - Modificar `app/src/main/java/com/futbolencasa/tv/ui/MainActivity.kt`
  - Modificar `app/src/main/res/layout/activity_main.xml`
  - Modificar `app/src/main/res/values/strings.xml`
- **Crear / ampliar tests JUnit 4 en `app/src/test/java/com/futbolencasa/tv/domain/`**:
  - Crear `CursorControllerTest.kt`
  - Ampliar `RemoteKeyMapperTest.kt`
- **Al cierre (tarea 8)**: `CHANGELOG.md`, `docs/roadmap.md`, `specs/004-cursor-mando/spec.md`, `README.md`, `MEMORY.md`.

## 4. Diseño de Funciones Puras y Capas

### Capa `domain` (sin dependencias de Android)
- `CursorDirection`: `enum class CursorDirection { UP, DOWN, LEFT, RIGHT }`.
- `CursorState(val x: Float, val y: Float, val width: Int, val height: Int)`: coordenadas actuales y dimensiones de la vista.
- `CursorStepResult(val state: CursorState, val scrollYDelta: Int)`: nuevo estado dentro de límites y desplazamiento vertical sugerido.
- `CursorController`:
  - Constantes: `BASE_STEP_PX = 24f`, `ACCEL_PER_REPEAT_PX = 4f`, `MAX_STEP_PX = 72f`, `SCROLL_STEP_PX = 120`, `INACTIVITY_HIDE_MS = 5_000L`.
  - `center(width: Int, height: Int): CursorState`: sitúa el puntero en `(width / 2f, height / 2f)` con dimensiones no negativas.
  - `resize(state: CursorState, newWidth: Int, newHeight: Int): CursorState`: actualiza tamaño y recorta `(x, y)` al nuevo rango `[0, max(0, size - 1)]` (si el tamaño previo era `0`, centra).
  - `stepSize(repeatCount: Int): Float`: `min(MAX_STEP_PX, BASE_STEP_PX + max(0, repeatCount) * ACCEL_PER_REPEAT_PX)`.
  - `move(state: CursorState, direction: CursorDirection, repeatCount: Int = 0): CursorStepResult`: mueve según dirección, recorta a bordes (`LEFT`/`RIGHT` se detienen sin scroll; si `UP` intenta bajar de `0f` devuelve `scrollYDelta = -SCROLL_STEP_PX`; si `DOWN` intenta superar `height - 1` devuelve `scrollYDelta = SCROLL_STEP_PX`); si `width <= 0 || height <= 0` devuelve estado seguro sin scroll.
- `RemoteAction`: añadir `data object ToggleCursor : RemoteAction()`, `data class MoveCursor(val direction: CursorDirection, val repeatCount: Int) : RemoteAction()`, `data object ClickCursor : RemoteAction()`.
- `ViewerKeyState`: añadir `val isCursorEnabled: Boolean = false`.
- `RemoteKeyMapper.map(key: RemoteKey, state: ViewerKeyState, nowMs: Long, exitWindowMs: Long = DEFAULT_EXIT_WINDOW_MS, repeatCount: Int = 0): KeyMappingResult`:
  - `isMenuOpen` → `BACK`/`MENU` cierran menú (`CloseMenu`), el resto `PassThrough` (cede D-pad a botones).
  - `isFullscreenVideo && key == BACK` → `ExitFullscreen`.
  - `FAST_FORWARD` → si `!state.isErrorVisible` devuelve `ToggleCursor` conservando `lastRootBackPressMs`; en error → `PassThrough`.
  - `MENU` → `OpenMenu`; `REWIND` → `Reload`; `BACK` → `mapBackKey`.
  - Si `state.isCursorEnabled && !state.isErrorVisible`:
    - `UP/DOWN/LEFT/RIGHT` → `MoveCursor(direction, repeatCount)` conservando `lastRootBackPressMs`.
    - `CENTER` → `ClickCursor` conservando `lastRootBackPressMs`.
  - El resto → `PassThrough` conservando `lastRootBackPressMs`.

### Capa `ui` y `res`
- `CursorOverlayView`: vista ligera no enfocable ni clickable (`isFocusable = false`, `isClickable = false`), dibujando una flecha de alto contraste (borde oscuro `#111827`, relleno blanco `#FFFFFF`, centro verde `#16A34A`) en `(x, y)` y una onda breve (`~180 ms`) al llamar `showClickFeedback()`. Expone `onSizeChangedCallback: ((Int, Int) -> Unit)?`.
- `activity_main.xml`:
  - Colocar `CursorOverlayView` (`@+id/cursorOverlay`, `match_parent`, `visibility="gone"`) por encima de `fullscreenContainer` y `loadingBar`, y por debajo de `errorOverlay`, `quickMenuOverlay` y `exitHintBanner`.
  - Añadir `@+id/menuCursorButton` entre `menuHomeButton` y `menuAdBlockButton` dentro de `quickMenuOverlay`, actualizando la cadena `nextFocusUp` / `nextFocusDown`.
- `strings.xml`: añadir `menu_cursor_on` (`"Puntero: Activado"`), `menu_cursor_off` (`"Puntero: Desactivado"`), `cursor_enabled_hint` (`"Puntero activado"`), `cursor_disabled_hint` (`"Puntero desactivado"`).
- `MainActivity.kt`:
  - `isCursorEnabled = false` al iniciar; `cursorState = CursorController.center(0, 0)`.
  - Alternancia desde `menuCursorButton` (cambia estado, actualiza etiqueta y cierra menú) y desde `FAST_FORWARD` (cambia estado, actualiza etiqueta y muestra `showTemporaryHint(...)`).
  - Al activar el puntero: centra en el tamaño actual de `cursorOverlay` (si no está en fullscreen, lo hace visible y programa ocultación a los 5 s; si está en fullscreen, lo mantiene oculto hasta pulsar una flecha u `OK`).
  - Al mover o pulsar `OK`: muestra `cursorOverlay`, actualiza posición, reinicia el temporizador de inactividad de 5 s; en los bordes verticales (solo si `!isFullscreenActive`) ejecuta `webView.scrollBy(0, result.scrollYDelta)`.
  - `performSyntheticClick(x, y)`: envía `MotionEvent.obtain(..., ACTION_DOWN, x, y, ...)` y `ACTION_UP` (`InputDevice.SOURCE_TOUCHSCREEN`) al contenedor destino (`fullscreenContainer` si `isFullscreenActive`, si no `webView`) y recicla ambos eventos.
  - En `enterFullscreenVideo`: oculta `cursorOverlay` visualmente sin cambiar `isCursorEnabled`.
  - En `onDestroy`: cancela todos los `Runnable` pendientes del `Handler`.

## 5. Estrategia de Pruebas y Verificación
1. **JUnit 4 (`.\gradlew.bat testDebugUnitTest`)**:
   - `CursorControllerTest`: `center`, `resize` con clamping y tamaño previo cero, paso base (`repeatCount = 0`), aceleración progresiva y límite `MAX_STEP_PX`, detención en bordes izquierdo/derecho (`scrollYDelta == 0`), scroll negativo en borde superior y positivo en borde inferior, dimensiones `0x0` seguras.
   - `RemoteKeyMapperTest`: puntero desactivado deja pasar D-pad/CENTER; puntero activado mapea D-pad a `MoveCursor` con `repeatCount` y `CENTER` a `ClickCursor`; `FAST_FORWARD` alterna en visor y en fullscreen pero pasa en menú y en error; menú/error ceden D-pad aunque el puntero esté activo; `BACK`, `MENU` y `REWIND` intactos con puntero activo.
2. **Pureza de `domain`**: `Select-String` comprobando 0 `import android.` en `domain/*.kt` y `domain/model/*.kt`.
3. **Lint y Build**: `.\gradlew.bat lintDebug` (0 errores) y `.\gradlew.bat assembleDebug`.
4. **Verificación manual en Fire TV (`adb install -r`)**: comprobar RF-01..RF-10 y casos límite (activación desde `☰` y `⏩`, movimiento fluido y acelerado, clic sobre reproductor, scroll en bordes, auto-ocultación a los 5 s y en vídeo a pantalla completa, recuperación al pulsar flecha en fullscreen).

## 6. Riesgos y Mitigaciones
- **Velocidad o aceleración del puntero en TV real**: constantes centralizadas en `CursorController` para ajuste inmediato tras la prueba en Fire TV.
- **Tecla `⏩` en distintos mandos Fire TV**: en Fire OS envía `KEYCODE_MEDIA_FAST_FORWARD` (ya mapeado en `KeyEventAdapter`); además la opción siempre está disponible en el menú `☰`.
