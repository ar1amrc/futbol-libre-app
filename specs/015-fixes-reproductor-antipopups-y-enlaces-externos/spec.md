# Spec 015: Fixes de vídeo en negro/modales, anti-popups, auto-unmute y modal en doble intento

## Estado
`completado`

## Contexto y Objetivo
Las pruebas en Fire TV sobre `v1.3.0` (logs `12-12 16:57–17:07`) identificaron cinco problemas reales en el visor:
1. **Vídeo en negro con audio en páginas con scroll y modales** (`futbollibre.ws`, `tarjetaroja.blog`): al pulsar pantalla completa tras hacer scroll en la agenda, Amazon WebView colocaba `NoPunchingSurfaceView` fuera de pantalla (`Y=1568`, `Y=2343` sobre un alto de `1080px`), y en modo modal sin pantalla completa el fondo opaco del modal tapaba el `SurfaceView` (`z = -2`).
2. **Capas invisibles de captura de clics y nuevos dominios pop-up** (`librefutbol.com.es`, `futbollibre.ws`, `pirlotv.la`): scripts publicitarios con parámetro `sub3=invoke_layer` y dominios rotativos (`nznoaaa1.com`, `knowacaliforniafarmer.com`, `kettledroopingcontinuation.com`, `budgetezy.org`, `greatdexchange.com`, `bc.game`) colocan capas transparentes sobre toda la página que roban el clic al partido.
3. **Rotación de dominios de reproductor (`vivogol.space`) y caída de `futbol-libre.cam`**: `futbol-libre.cam` devolvió `ERR_NAME_NOT_RESOLVED` incluso con WARP, y `futbolalvivo.com` rotó sus enlaces de `vivogoal.space` a `vivogol.space`.
4. **Enlaces externos legítimos no listados (Opción A — doble intento)**: cuando una web cambia a un dominio nuevo no incluido en el catálogo y el usuario insiste haciendo un segundo clic sobre ese mismo dominio, conviene ofrecer un modal D-pad rápido para **Abrir y permitir**, **Bloquear** o **Cerrar**, evitando falsos positivos ante pop-ups publicitarios.
5. **Silencio automático en reproductores**: algunas retransmisiones arrancan silenciadas y obligan a pulsar *"Activar sonido / Unmute"*.

## Usuarios e Historias de Usuario
- **Usuario de Fire TV / Android TV**: como espectador que navega con D-pad, quiero que el vídeo nunca quede negro ni desplazado aunque haya hecho scroll o esté en un modal, que las capas publicitarias invisibles no bloqueen el clic al partido, que el sonido se active automáticamente cuando el navegador lo permita, usar `https://tarjetaroja.pics/` como Principal, y disponer de confirmación en 2.º intento cuando una web cambie de dominio de reproductor.

## Requisitos Funcionales

- **RF-01 (Catálogo predefinido validado de 25 espejos)**: El sistema DEBERÁ establecer `https://tarjetaroja.pics/` como dirección **Principal** (`UrlValidator.DEFAULT_HOME_URL`), eliminar los dominios caídos (`futbol-libre.cam` y `futbol-libre.app/futbollibre`) e incluir los 10 destinos de redirección activos en el catálogo predefinido (25 direcciones protegidas) y en `RequestFilter.DEFAULT_ALLOWED_MIRROR_HOSTS`, en este orden exacto:
  1. `Principal`: `https://tarjetaroja.pics/`
  2. `Alternativa 1`: `https://tarjetaroja.loan/`
  3. `Alternativa 2`: `https://futbolvivo.tv/`
  4. `Alternativa 3`: `https://futbolalvivo.com/`
  5. `Alternativa 4`: `https://futbollibregd.net/`
  6. `Alternativa 5`: `https://futbollibre.ws/`
  7. `Alternativa 6`: `https://librefutbol.com.es/`
  8. `Alternativa 7`: `https://tarjetarojaonline.club/`
  9. `Alternativa 8`: `https://tarjetaroja.blog/`
  10. `Alternativa 9`: `https://pirlotv.la/home.php`
  11. `Alternativa 10`: `https://pirlotvonline.co/`
  12. `Alternativa 11`: `https://pirlotvonine.net/`
  13. `Alternativa 12`: `https://www.pirlotvlive.click/`
  14. `Alternativa 13`: `https://www.pirlotvweb.online/`
  15. `Alternativa 14`: `https://rojadirectaenvivotv.uno/`
  16. `Alternativa 15`: `https://rojadirectatv.direct/`
  17. `Alternativa 16`: `https://www.rojadirectatv.city/`
  18. `Alternativa 17`: `https://www.rojadirectatvlive.click/`
  19. `Alternativa 18`: `https://rojadirectaya.com/`
  20. `Alternativa 19`: `https://www.rojadirectv.co/`
  21. `Alternativa 20`: `https://www.rojadirectv.sbs/`
  22. `Alternativa 21`: `https://pelotas.pro/`
  23. `Alternativa 22`: `https://pelotalibretv.my/`
  24. `Alternativa 23`: `https://vivogoal.space/`
  25. `Alternativa 24`: `https://vivogol.space/`
- **RF-02 (Alineación de vídeo y scroll en Fire TV)**: CUANDO el visor active pantalla completa en Fire TV (automática o manual), el sistema DEBERÁ guardar y resetear el scroll del documento (`window.scrollTo(0, 0)`) antes de `requestFullscreen()`, restaurarlo al salir de pantalla completa y realinear recursivamente todo `SurfaceView` en `webView` y `fullscreenContainer` a `(0, 0)` incluyendo rechequeos tras el relayout.
- **RF-03 (Transparencia de modales con vídeo en Fire TV)**: MIENTRAS exista un reproductor de vídeo o iframe de vídeo dentro de un modal o contenedor `position: fixed` en Fire TV, el sistema DEBERÁ volver transparentes los fondos opacos/backdrop que tapen el hueco transparente del `NoPunchingSurfaceView` (`z = -2`).
- **RF-04 (Ampliación de blocklist, unión embebida+remota y patrones de URL publicitarios)**: El sistema DEBERÁ combinar siempre en `BlocklistManager.buildEffectiveBlocklist` (y `BlocklistRepository`) la lista embebida + remota válida + personalizada (protegiendo siempre los espejos), añadir `nznoaaa1.com`, `knowacaliforniafarmer.com`, `kettledroopingcontinuation.com`, `budgetezy.org`, `greatdexchange.com`, `bc.game`, `realizationnewestfangs.com`, `zoologyfibre.com` y los 19 cargadores detectados (`avegogglerequest.com`, `workdeadlinededicate.com`, `spendsdetachment.com`, `tatem.org`, `mamshirt.com`, `therocketlanguages.com`, `musikazblai.org`, `portalfluently.com`, `rapidadexchange.com`, `yamaexchange.com`, `usrpubtrck.com`, `chyazickukang.com`, `deltalcherup.com`, `llvpn.com`, `llvpn.one`, `luugy.com`, `waust.at`, `staty.online`, `visariomedia.com`) a `assets/ad_blocklist.txt`, y bloquear en `RequestFilter` URLs externas con firmas de popunder/cargador publicitario (`sub3=invoke_layer`, `invoke_layer`, `/jump/next.php`, `click?trvid=`, `/q3yj0q0s`, `&scrwidth=`, `/aclib.js`, `/script/suurl`, `js_build=iclick`, `/pixel/ase`, `/ut/hb.php`, `?uido=`, `&uido=`, `/invoke.js`, `/sfp.js`), sin afectar a dominios de espejos permitidos ni reproductores legítimos.
- **RF-05 (Neutralización de capas invisibles, pop-ups flotantes y `window.open` publicitario)**: MIENTRAS el bloqueador de anuncios esté activo, el sistema DEBERÁ inyectar un script ligero con `MutationObserver` que neutralice capas `position: fixed/absolute` vacías/transparentes de alto `z-index`, avisos/tarjetas flotantes publicitarias (`position: fixed`, `z >= 9999`, enlaces `_blank` o banners tipo `"1 new message"` / `"skip ad"`) y llamadas `window.open` hacia firmas publicitarias, sin alterar reproductores (`<video>`, `<iframe>`), modales legítimos con vídeo ni controles reales del sitio.
- **RF-06 (Watchdog de arranque de carga y retirada de auto-unmute)**: El sistema DEBERÁ mostrar `loadingBar` inmediatamente en `loadSecureUrl` / `reloadCurrentPage`, aplicar un watchdog de `10 s` si la navegación principal se queda colgada antes de `onPageStarted` (típico bloqueo TCP del operador sin WARP) para detener la carga y abrir la pantalla de error con acceso a WARP y espejos, y retirar la automatización JS de desmuteo para no revertir nunca el desmuteo manual del usuario.
- **RF-07 (Detección de doble intento — Opción A para enlaces externos desconocidos)**: CUANDO un clic explícito del usuario (`isUserGesture` en `onCreateWindow` o `hasGesture()` en navegación principal) sea bloqueado únicamente por pertenecer a un dominio externo no incluido en los espejos permitidos (y NO por ser no-HTTPS, NO estar en `ad_blocklist` y NO coincidir con patrones de URL publicitaria), el sistema DEBERÁ descartar silenciosamente el 1.er intento y, SI el usuario repite el intento hacia el mismo dominio raíz en un plazo máximo de `12000 ms` (`12 s`) sin haberlo descartado antes en la sesión, mostrar un modal D-pad de confirmación.
- **RF-08 (Acción «Abrir y permitir» del modal de enlace externo)**: CUANDO el usuario pulse **Abrir y permitir** en el modal de enlace externo, el sistema DEBERÁ guardar la URL raíz (`https://<host>/`) mediante `MirrorRepository.addCustomMirror`, actualizar `RequestFilter`, cerrar el modal, mostrar aviso de confirmación y cargar inmediatamente la URL completa del partido solicitado en el `WebView`.
- **RF-09 (Acción «Bloquear» del modal de enlace externo)**: CUANDO el usuario pulse **Bloquear** en el modal de enlace externo, el sistema DEBERÁ añadir el host a `BlocklistRepository.addCustomDomain`, refrescar `RequestFilter.updateBlocklist`, marcarlo como descartado en la sesión, cerrar el modal y permanecer en la página actual sin abrir el enlace.
- **RF-10 (Acción «Cerrar» o tecla Atrás del modal de enlace externo)**: CUANDO el usuario pulse **Cerrar** (o *Atrás*) en el modal de enlace externo, el sistema DEBERÁ cerrar el modal sin modificar listas, marcar ese host como descartado durante la sesión actual para no volver a preguntar y devolver el foco al `WebView`.

## Requisitos No Funcionales
- **Capa pura (`domain/`)**: `ExternalWindowPromptPolicy`, `RequestFilter`, `MirrorSelector` y `UrlValidator` DEBERÁN permanecer 100 % en Kotlin puro sin importaciones `android.*`.
- **TDD obligatorio**: Toda lógica nueva o modificada en `domain/` DEBERÁ contar con pruebas unitarias JUnit 4 en verde antes de dar la tarea por terminada.
- **Seguridad defensiva**: Los scripts inyectados en páginas de terceros DEBERÁN ir envueltos en `try/catch`, no exponer `@JavascriptInterface` y no pulsar enlaces `<a>` externos al intentar desmutear.
- **Verificación en Fire TV**: Comprobar en `192.168.1.12:5555` (1080p, solo D-pad) los casos reales en `futbollibre.ws`, `tarjetaroja.blog`, `librefutbol.com.es`, `futbolalvivo.com`, nueva Principal `tarjetaroja.pics` y modal de doble intento.

## Casos Límite y Fuera de Alcance

### Casos límite contemplados
- Un enlace bloqueado por `ad_blocklist.txt` o por firma de URL publicitaria (`sub3=invoke_layer`, `/jump/next.php?r=`, `/click?trvid=`) **nunca** cuenta para el doble intento de Opción A.
- Dos clics seguidos a **distintos** dominios externos reinician la ventana al último dominio visto (count = 1), sin lanzar el modal.
- Dos clics al mismo dominio separados por más de `12000 ms` reinician la cuenta a 1.
- En iframes de reproducción de **otro dominio**, la política *Same-Origin* del navegador impide acceder a botones internos desde JS del padre; el auto-unmute actúa sobre el documento principal, `<video>` directos e iframes del mismo origen sin generar errores ni interferencias.
- Si el usuario activa el vídeo en un modal con scroll previo y vuelve atrás tras pantalla completa, la app restaura la posición de scroll guardada.

### Fuera de alcance
- Saltar restricciones *Same-Origin* dentro de `<iframe>` de terceros para manipular DOM interno.
- Permitir enlaces no-HTTPS en el modal de doble intento.

## Dudas Abiertas
Ninguna.
