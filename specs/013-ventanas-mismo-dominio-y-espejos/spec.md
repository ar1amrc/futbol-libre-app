# Spec 013: Ventanas del mismo dominio y nuevo catálogo de direcciones

## Estado
`completado`

## Contexto y Objetivo
1. **Apertura de partidos en nueva ventana**: varias webs de retransmisiones abren el reproductor del partido mediante `<a target="_blank">` o `window.open(...)`. Actualmente `TvWebChromeClient.onCreateWindow` devuelve siempre `false`, por lo que al pulsar sobre el partido en esas páginas no ocurre nada. Se necesita interceptar la URL solicitada cuando proceda de un gesto del usuario y cargarla en el `WebView` principal si pertenece al mismo sitio/dominio raíz o a un dominio de espejo permitido del catálogo (por ejemplo `futbolvivo.tv` → `vivogoal.space`) y es segura (`https://`), descartando en silencio cualquier ventana emergente publicitaria o de dominio externo ajeno.
2. **Actualización del catálogo de direcciones por defecto**: la dirección principal anterior (`https://futbol-libre.app/futbollibre`) está caída y fallaba al arrancar, mientras que `https://futbol-libre.cam/` funciona de forma estable. Se promueve `https://futbol-libre.cam/` a **Principal**, se conservan las 3 direcciones originales (pasando `https://futbol-libre.app/futbollibre` hacia el final de la lista) y se añaden 13 webs alternativas nuevas (`vivogoal.space` incluida al final del todo, 16 direcciones predefinidas en total).

## Usuarios e Historias de Usuario
- **Usuario de Fire TV / Android TV**: como espectador que navega con el mando a distancia D-pad, quiero que al pulsar un enlace de partido que intenta abrir otra pestaña del mismo sitio se cargue en el visor actual y pueda volver atrás con el mando, sin abrir ventanas emergentes de publicidad.
- **Usuario ante cambios de disponibilidad**: como espectador, quiero que la app arranque directamente sobre la dirección principal funcional (`https://futbol-libre.cam/`) y tener a mano el listado ampliado de 15 espejos predefinidos en "Direcciones y ajustes" y en "Probar otra dirección".

## Requisitos Funcionales

- **RF-01 (Inspección controlada de nuevas ventanas)**: CUANDO una página solicite abrir una nueva ventana (`onCreateWindow`) por un gesto explícito del usuario (`isUserGesture == true`), el sistema DEBERÁ inspeccionar la URL destino mediante un `WebView` temporal de transporte no adjuntado a la interfaz visual.
- **RF-02 (Carga en el mismo visor para mismo dominio raíz o espejo permitido)**: CUANDO la URL destino de una nueva ventana sea `https://`, no esté en la lista de bloqueo activa y pertenezca al mismo sitio/dominio raíz que la página principal actual (admitiendo variantes con/sin `www.` y subdominios del mismo dominio raíz, incluyendo sufijos compuestos como `.com.es`) o a un host de espejo permitido en el catálogo (`normalizedAllowedMirrors`, p. ej. `vivogoal.space` desde `futbolvivo.tv`), el sistema DEBERÁ cargarla dentro del `WebView` principal conservando el historial de navegación para el botón *Atrás*.
- **RF-03 (Descarte silencioso de pop-ups inválidos o externos)**: SI una solicitud de nueva ventana no proviene de un gesto de usuario (`isUserGesture == false`), usa un esquema distinto de `https://`, coincide con un dominio bloqueado o apunta a un dominio externo distinto del sitio principal actual y ajeno a los espejos permitidos, ENTONCES el sistema DEBERÁ descartarla silenciosamente y destruir el `WebView` temporal de transporte de inmediato.
- **RF-04 (Limpieza garantizada del WebView de transporte)**: SI un `WebView` temporal de transporte no recibe una URL navegable en un máximo de `2000 ms` (o si la actividad se destruye antes), ENTONCES el sistema DEBERÁ detenerlo y destruirlo automáticamente para evitar fugas de memoria.
- **RF-05 (Política con bloqueador en pausa)**: MIENTRAS el bloqueador de anuncios esté pausado temporalmente, el sistema DEBERÁ seguir exigiendo gesto de usuario, esquema `https://` y pertenencia al mismo sitio/dominio raíz o a un host de espejo permitido para autorizar la carga de nuevas ventanas en el `WebView` principal.
- **RF-06 (Catálogo de 16 direcciones predefinidas)**: El sistema DEBERÁ establecer `https://futbol-libre.cam/` como dirección Principal (`UrlValidator.DEFAULT_HOME_URL`) y definir las 16 direcciones predefinidas protegidas en este orden exacto:
  1. `Principal`: `https://futbol-libre.cam/`
  2. `Alternativa 1`: `https://futbolvivo.tv/`
  3. `Alternativa 2`: `https://futbollibregd.net/`
  4. `Alternativa 3`: `https://librefutbol.com.es/`
  5. `Alternativa 4`: `https://tarjetaroja.pics/`
  6. `Alternativa 5`: `https://tarjetarojaonline.club/`
  7. `Alternativa 6`: `https://pirlotv.la/home.php`
  8. `Alternativa 7`: `https://pirlotvonline.co/`
  9. `Alternativa 8`: `https://www.pirlotvlive.click/`
  10. `Alternativa 9`: `https://rojadirectaenvivotv.uno/`
  11. `Alternativa 10`: `https://www.rojadirectatv.city/`
  12. `Alternativa 11`: `https://rojadirectaya.com/`
  13. `Alternativa 12`: `https://www.rojadirectv.co/`
  14. `Alternativa 13`: `https://pelotas.pro/`
  15. `Alternativa 14`: `https://futbol-libre.app/futbollibre`
  16. `Alternativa 15`: `https://vivogoal.space/`
- **RF-07 (Normalización de hosts permitidos y protección frente a blocklist)**: El sistema DEBERÁ normalizar en `MirrorSelector.allowedHosts` y `RequestFilter.DEFAULT_ALLOWED_MIRROR_HOSTS` el dominio raíz (sin prefijo `www.`) de cada espejo para que dominios con `www.` (como `www.pirlotvlive.click`, `www.rojadirectatv.city`, `www.rojadirectv.co`) permitan navegar a su dominio apex y subdominios propios sin bloqueos espurios y queden protegidos frente a la lista de bloqueo.
- **RF-08 (Navegación y rotación completa de espejos)**: El sistema DEBERÁ mantener el catálogo completo de 16 espejos predefinidos + personalizados desplazable con D-pad en "Direcciones y ajustes" y ciclar por todos ellos con "Probar otra dirección".

## Requisitos No Funcionales
- **Arquitectura pura (`domain/`)**: Toda la lógica de extracción de dominio raíz, comparación de mismo sitio, catálogo de espejos y decisión de nueva ventana (`UrlValidator`, `MirrorSelector`, `RequestFilter`) DEBERÁ permanecer en Kotlin puro sin importaciones de `android.*`.
- **TDD obligatorio**: Toda función nueva o modificada en `domain/` DEBERÁ contar con pruebas unitarias JUnit en verde antes de dar la tarea por cerrada.
- **Seguridad defensiva del WebView temporal**: El `WebView` de transporte usado para capturar la URL destino en `onCreateWindow` DEBERÁ configurarse de forma restrictiva (`javaScriptEnabled = false`, `allowFileAccess = false`, `allowContentAccess = false`, sin `@JavascriptInterface`) y destruirse siempre al recibir la primera URL o expirar el timeout.
- **Verificación en TV**: Comprobar navegación con D-pad a 1080p en el Fire TV Stick 4K Plus real (catálogo de 15 espejos en ajustes y apertura de enlaces en nueva ventana del mismo dominio).

## Casos Límite y Fuera de Alcance

### Casos límite contemplados
- Sufijos públicos compuestos de dos etiquetas (p. ej. `librefutbol.com.es` frente a `otro-sitio.com.es`): el comparador de mismo sitio NO debe considerar que comparten dominio raíz por terminar ambos en `.com.es`.
- Solicitudes originadas desde un `<iframe>` incrustado en el reproductor: la comparación de mismo sitio se evalúa siempre respecto a `currentMainUrl` del visor principal (no el host del iframe).
- Ventana abierta como `about:blank` seguida de redirección o `location.href` (p. ej. `window.open('', '_blank')`): el `WebView` temporal ignora `about:blank` y espera hasta `2000 ms` la URL navegable real antes de autodestruirse.
- Direcciones personalizadas ya guardadas por el usuario que coincidan con alguno de los 12 nuevos espejos predefinidos: `MirrorSelector.buildCatalog` y `parseStoredCustomUrls` los deduplican automáticamente dando prioridad al catálogo predefinido.

### Fuera de alcance
- Interfaz multi-pestaña o visor con múltiples `WebView` visibles simultáneos.
- Permitir apertura de nuevas ventanas hacia dominios externos distintos del sitio activo.
- Comprobación automática de disponibilidad de espejos al arrancar la app.
- Optimización adicional del tiempo de reconexión/conmutación de WARP (se tratará en seguimiento separado).

## Dudas Abiertas
Ninguna.
