# ADR 003: Cursor virtual propio controlado con el mando

- **Estado**: Aceptado

## Contexto
Los botones de reproducción, cierre de avisos y cambio de servidor dentro de los reproductores web y sus `iframe` no están diseñados para navegación espacial por foco (`focus`) con las flechas del mando a distancia de Android TV.

## Decisión
Implementar un cursor virtual propio (`CursorOverlayView` + `CursorController` en dominio puro) dibujado sobre el `WebView`, que se desplaza con las flechas del D-pad y emite eventos táctiles sintéticos (`MotionEvent` `ACTION_DOWN` / `ACTION_UP`) sobre el `WebView` al pulsar el botón central.

## Alternativas descartadas
- **Navegación espacial nativa por foco del `WebView`**: insuficiente en webs no accesibles para TV y habitualmente incapaz de navegar dentro de `iframe`s de reproductores externos.
- **Apps externas de ratón virtual (p. ej. Mouse Toggle)**: obligan al usuario a instalar y configurar utilidades de terceros mediante ADB, rompiendo la experiencia lista para usar.

## Consecuencias
- Experiencia autónoma manejable al 100 % con el mando estándar del Fire TV.
- Requiere calibrar en dispositivo real la velocidad, aceleración y desplazamiento (scroll) en bordes del cursor.
