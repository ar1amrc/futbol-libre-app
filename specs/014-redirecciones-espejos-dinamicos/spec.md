# Spec 014: Redirecciones de espejos dinámicos y confirmación en el visor

## Estado
`completado`

## Contexto y Objetivo
Algunas direcciones del catálogo funcionan como dominios de entrada dinámicos (por ejemplo `https://futbollibregd.net/`) que redirigen automáticamente al dominio activo actual (por ejemplo `https://futbollibrelat.net/`). Actualmente, como el dominio destino no figura en la lista de espejos permitidos, `RequestFilter.decideNavigation` bloquea la redirección en `shouldOverrideUrlLoading`, dejando la app en la página anterior aunque la dirección nueva quede marcada en ajustes.

Esta spec permite seguir de forma segura las redirecciones iniciales de un espejo hasta el destino final, autorizar temporalmente ese dominio en la sesión para poder navegar y abrir partidos en él, y mostrar tras **3 segundos** en pantalla un modal manejable con D-pad (`"¿Esta es la página que querías cargar?"`) con tres opciones: **Agregar a direcciones**, **Bloquear** o **Cerrar**.

## Usuarios e Historias de Usuario
- **Usuario de Fire TV / Android TV**: como espectador que selecciona una dirección dinámica con el mando a distancia, quiero que el visor siga automáticamente su redirección legítima al nuevo dominio, me deje ver qué web ha cargado durante 3 segundos y me pregunte si quiero guardarla en mis direcciones, bloquearla o simplemente cerrar el aviso para seguir viendo el partido.

## Requisitos Funcionales

- **RF-01 (Seguimiento acotado de redirecciones de entrada)**: CUANDO el visor cargue explícitamente una dirección del catálogo (`prepareLoad(..., allowEntryRedirect = true)`), el sistema DEBERÁ permitir en el `mainFrame` hasta un máximo de `3` saltos de redirección inicial (`request.isRedirect == true` o redirección automática de entrada sin gesto de usuario previo) hacia destinos `https://` válidos.
- **RF-02 (Seguridad defensiva en redirecciones)**: SI una redirección de entrada apunta a una URL no `https://`, supera los `3` saltos o coincide con algún dominio de la lista de bloqueo activa (`AdBlocklist`), ENTONCES el sistema DEBERÁ bloquear la redirección silenciosamente.
- **RF-03 (Autorización temporal en memoria durante la sesión)**: CUANDO se acepte una redirección inicial de entrada hacia un host destino válido, el sistema DEBERÁ registrar su dominio raíz/host en `sessionAllowedHosts` de `RequestFilter` (limpiándolo al cambiar explícitamente a otro espejo) para permitir la navegación interna y nuevas ventanas del mismo dominio dentro de esa página durante la sesión.
- **RF-04 (Modal de confirmación tras 3 segundos de carga)**: CUANDO la página redirigida termine de cargar (`onPageFinished` con `mainFrameFailed == false`) y su dominio destino no coincida con el espejo de origen ni pertenezca ya al catálogo de direcciones ni a los hosts descartados en la sesión, el sistema DEBERÁ esperar `3000 ms` y mostrar un modal superpuesto navegable con D-pad con el texto `"¿Esta es la página que querías cargar?"`, la URL raíz detectada (p. ej. `https://futbollibrelat.net/`) y los botones **Agregar a direcciones**, **Bloquear** y **Cerrar**.
- **RF-05 (No interrupción de otros estados del visor)**: SI durante la espera de `3000 ms` el usuario abre el menú rápido `☰`, entra en ajustes, está viendo un diálogo de actualización, aparece un error de carga, se activa el vídeo a pantalla completa o cambia de dirección, ENTONCES el sistema DEBERÁ cancelar el temporizador pendiente del modal de confirmación.
- **RF-06 (Acción «Agregar a direcciones»)**: CUANDO el usuario pulse **Agregar a direcciones** en el modal, el sistema DEBERÁ guardar la URL raíz `https://<resolvedHost>/` mediante `MirrorRepository.addCustomMirror`, actualizar `RequestFilter` con los hosts del catálogo y la lista de bloqueo efectiva, cerrar el modal, devolver el foco al `WebView`, mostrar un breve aviso de confirmación y permanecer en la página cargada.
- **RF-07 (Acción «Bloquear»)**: CUANDO el usuario pulse **Bloquear** en el modal, el sistema DEBERÁ añadir el host resuelto mediante `BlocklistRepository.addCustomDomain`, revocarlo de `sessionAllowedHosts`, refrescar `RequestFilter.updateBlocklist`, cerrar el modal, mostrar un breve aviso y salir inmediatamente de la página bloqueada (volviendo atrás si es seguro o cargando la dirección Principal).
- **RF-08 (Acción «Cerrar» o botón Atrás)**: CUANDO el usuario pulse **Cerrar** (o el botón *Atrás* del mando) en el modal, el sistema DEBERÁ cerrar el modal sin modificar las direcciones ni la lista de bloqueo, registrar el host como descartado en la sesión actual para no volver a preguntar en esa página, mantener la autorización temporal de sesión y devolver el foco al `WebView`.

## Requisitos No Funcionales
- **Capa pura (`domain/`)**: Toda la lógica de normalización de URL raíz, elegibilidad del modal, políticas de visibilidad, lista temporal de sesión y validación de saltos de redirección DEBERÁ residir en `domain/` sin dependencias de `android.*`.
- **TDD estricto**: Todas las reglas nuevas en `MirrorRedirectPolicy` y `RequestFilter` DEBERÁN tener pruebas unitarias JUnit 4 en verde antes de dar la spec por cerrada.
- **Accesibilidad TV (D-pad)**: El modal DEBERÁ atrapar correctamente el foco D-pad (`FOCUS_BLOCK_DESCENDANTS` en el `WebView`, foco inicial en **Agregar a direcciones**, navegación izquierda/derecha entre los 3 botones y cierre seguro con *Atrás* sin activar doble-Atrás para salir de la app).
- **Verificación en Fire TV**: Probar en `192.168.1.11:5555` el flujo real `https://futbollibregd.net/` → `https://futbollibrelat.net/` con D-pad.

## Casos Límite y Fuera de Alcance

### Casos límite contemplados
- Redirección dentro del mismo sitio (p. ej. `https://pirlotv.la/` → `https://www.pirlotv.la/home.php`) o hacia un espejo que ya existe en el catálogo: se sigue normalmente y NO muestra el modal de confirmación.
- Redirección a dominio bloqueado (`ad_blocklist.txt`): se detiene antes de cargarlo y NO muestra modal.
- Cadena de más de `3` redirecciones seguidas: se corta en el salto `> 3` para evitar bucles infinitos.
- Al pulsar **Bloquear**, se revoca la autorización temporal antes de salir de la vista para impedir que el usuario vuelva a quedar atrapado en el dominio recién bloqueado.
- Redirección con ruta o parámetros (p. ej. `https://futbollibrelat.net/es/agenda?ref=1`): tanto al agregar a direcciones como al mostrar al usuario se normaliza a su URL raíz `https://futbollibrelat.net/` (y al bloquear se bloquea el host `futbollibrelat.net`).

### Fuera de alcance
- Sustituir o borrar automáticamente la dirección dinámica original (`futbollibregd.net`) de la lista predefinida o de personalizadas (se mantiene para futuras redirecciones).
- Comprobación en segundo plano de todas las direcciones sin haberlas seleccionado el usuario.

## Dudas Abiertas
Ninguna.
