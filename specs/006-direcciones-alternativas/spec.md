# Spec 006: Direcciones Alternativas y Ajustes en TV

1. **Estado**: `completado`

2. **Contexto y Objetivo**:
   Las webs de retransmisiones cambian de dominio o dejan de responder con frecuencia, lo que inutilizaría una aplicación con una sola dirección fija. Esta especificación dota a **Fútbol en Casa** de soporte completo para las tres direcciones predefinidas, memoria de la última dirección activa entre sesiones, una pantalla de `"Direcciones y ajustes"` 100 % manejable con el mando del Fire TV para cambiar de dirección o gestionar URLs personalizadas, integración automática con el filtro de redirecciones y un botón de cambio rápido en la pantalla de error cuando la dirección actual falla.

3. **Usuarios e Historias de Usuario**:
   - **Usuario principal (cambio rápido ante caídas)**: *"Como usuario quiero que, si la web principal no carga, pueda probar otra dirección con un solo toque desde la pantalla de error sin tener que teclear nada."*
   - **Usuario principal (persistencia y mantenimiento desde el sofá)**: *"Como usuario quiero que la app recuerde la última dirección que me funcionaba y me permita añadir, editar o borrar nuevas direcciones desde el menú rápido (`☰`) usando solo el mando del Fire TV."*

4. **Requisitos Funcionales**:
   - **RF-01**: El sistema DEBERÁ incluir de serie tres direcciones predefinidas: Principal (`https://futbol-libre.app/futbollibre`), Alternativa 1 (`https://futbolvivo.tv/`) y Alternativa 2 (`https://futbol-libre.cam/`), protegidas frente a eliminación o modificación.
   - **RF-02**: CUANDO el usuario abra la aplicación, el sistema DEBERÁ cargar la última dirección activa guardada; SI no existe ninguna guardada, fue eliminada o resulta inválida, ENTONCES el sistema DEBERÁ cargar la dirección principal predefinida (`https://futbol-libre.app/futbollibre`).
   - **RF-03**: CUANDO el usuario abra el menú rápido (`☰`), el sistema DEBERÁ mostrar una opción `"Direcciones y ajustes"` manejable con el D-pad para abrir la pantalla de gestión de direcciones.
   - **RF-04**: CUANDO el usuario acceda a la pantalla `"Direcciones y ajustes"`, el sistema DEBERÁ mostrar la lista completa de direcciones disponibles (predefinidas y personalizadas) indicando claramente cuál es la dirección activa, y CUANDO el usuario seleccione una dirección de la lista, el sistema DEBERÁ guardarla como activa, cerrar ajustes y cargarla de inmediato en el visor.
   - **RF-05**: CUANDO el usuario introduzca una nueva dirección personalizada en `"Direcciones y ajustes"` y confirme guardarla, el sistema DEBERÁ aceptar tanto URLs completas `https://...` como dominios sin prefijo (anteponiendo `https://` automáticamente), validar que resulte una dirección HTTPS válida y no duplicada, y persistirla localmente en la lista de direcciones.
   - **RF-06**: SI el usuario intenta guardar una dirección vacía, con formato inválido, con un esquema distinto de HTTPS (como `http://`, `javascript:`, `file://` o `intent://`) o duplicada respecto a otra ya existente en la lista, ENTONCES el sistema DEBERÁ rechazar el guardado y mostrar un mensaje de error claro en español sin perder el texto introducido ni alterar la lista guardada.
   - **RF-07**: CUANDO el usuario elija editar o eliminar una dirección personalizada en `"Direcciones y ajustes"`, el sistema DEBERÁ permitir modificar su URL (aplicando las mismas reglas de normalización, validación HTTPS y no duplicación) o eliminarla de la lista persistida; SI se edita la dirección activa actual, el sistema DEBERÁ mantenerla como activa con la nueva URL y cargarla al volver al visor; SI se elimina la dirección activa actual, el sistema DEBERÁ restablecer la dirección principal predefinida como activa y cargarla al volver al visor.
   - **RF-08**: El sistema DEBERÁ impedir que el usuario elimine o modifique las tres direcciones predefinidas, mostrando únicamente acciones de edición y borrado en las direcciones personalizadas.
   - **RF-09**: MIENTRAS haya direcciones configuradas (predefinidas y personalizadas), el sistema DEBERÁ permitir automáticamente la navegación principal en los dominios y subdominios de todas ellas y bloquear las redirecciones hacia cualquier dominio ajeno, actualizando esa lista permitida en cuanto el usuario añada, edite o elimine una dirección personalizada.
   - **RF-10**: CUANDO el usuario pulse `"Ir al inicio"` desde el menú rápido (`☰`) o desde la pantalla de error, el sistema DEBERÁ cargar la dirección activa actual.
   - **RF-11**: CUANDO la página principal falle al cargar y se muestre la pantalla de error, el sistema DEBERÁ ofrecer el botón `"Probar otra dirección"` junto a `"Reintentar"` e `"Ir al inicio"`; CUANDO el usuario pulse `"Probar otra dirección"`, el sistema DEBERÁ avanzar cíclicamente a la siguiente dirección de la lista, guardarla como dirección activa, mostrar un aviso breve discreto con la dirección seleccionada y cargarla automáticamente en el visor.
   - **RF-12**: SI los datos locales guardados en el dispositivo no se pueden leer o contienen entradas corruptas, ENTONCES el sistema DEBERÁ ignorar las entradas inválidas sin cerrarse inesperadamente y operar de forma segura con las tres direcciones predefinidas y la dirección principal como activa.

5. **Requisitos No Funcionales**:
   - 100 % navegable con el mando del Fire TV (D-pad, `OK` y `Atrás`), con foco muy visible, legibilidad desde el sofá a 1080p (`540dp` de altura útil) y desplazamiento fluido si hay muchas direcciones.
   - Seguridad estricta: solo URLs HTTPS válidas, bloqueo de tráfico en texto claro y esquemas inseguros, almacenamiento local defensivo sin envío de datos a terceros.
   - Toda la lógica pura de normalización, validación, gestión de lista, extracción de dominios permitidos y rotación cíclica de direcciones deberá contar con pruebas unitarias automatizadas en verde.

6. **Casos Límite y Fuera de Alcance**:
   - **Casos límite**:
     - Espacios iniciales/finales y diferencias de mayúsculas/minúsculas en el dominio se normalizan al validar y detectar duplicados (`https://FutbolVivo.TV/` cuenta como duplicada de `https://futbolvivo.tv/`).
     - Al guardar una dirección personalizada con ruta concreta (p. ej. `ejemplo.com/agenda`), se conserva la ruta exacta.
     - Pulsar `"Probar otra dirección"` repetidamente recorre toda la lista (predefinidas + personalizadas) y vuelve cíclicamente a la primera.
     - Abrir `"Direcciones y ajustes"` y pulsar *Atrás* sin cambiar la dirección activa (ni editarla ni borrarla) regresa al visor sin recargar innecesariamente la página actual.
     - Al eliminar una dirección personalizada, su dominio deja inmediatamente de estar autorizado en la navegación principal.
   - **Fuera de alcance**:
     - Reordenación manual de la lista o etiquetas de texto personalizadas independientes de la URL.
     - Comprobación automática en segundo plano (ping/healthcheck) del estado en línea de cada espejo.
     - Cambio automático silencioso de dirección al fallar una carga sin intervención del usuario.
     - Sincronización en la nube o exportación/importación de direcciones entre dispositivos.

7. **Dudas Abiertas**:
   - Ninguna. Decisiones cerradas con el usuario: recordar la última dirección activa entre sesiones (con respaldo automático a la principal si falla o ya no existe) y acceder desde una única opción `"Direcciones y ajustes"` en el menú rápido (`☰`).
