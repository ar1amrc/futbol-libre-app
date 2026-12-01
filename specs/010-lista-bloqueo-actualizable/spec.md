# Spec 010: Lista de Dominios de Bloqueo Actualizable

1. **Estado**: `completado`

2. **Contexto y Objetivo**:
   Las redes publicitarias y de ventanas emergentes cambian de dominio constantemente, por lo que una lista fija empaquetada en la aplicación pierde eficacia con el tiempo si exige compilar y reinstalar un nuevo APK cada vez que surge un dominio nuevo. Esta especificación permite actualizar la lista de dominios de bloqueo directamente desde el repositorio oficial en GitHub (automáticamente en segundo plano como máximo cada 24 horas y manualmente bajo demanda desde ajustes), además de añadir o eliminar dominios personalizados desde el mando del Fire TV y restaurar la lista incluida de serie si fuera necesario.

3. **Usuarios e Historias de Usuario**:
   - **Usuario principal (mantenimiento sin recompilar)**: *"Como propietario del proyecto quiero editar la lista de anuncios en GitHub y que mi Fire TV la reciba automáticamente sin tener que compilar ni instalar una nueva versión."*
   - **Usuario principal (bloqueo puntual desde el sofá)**: *"Como usuario quiero poder añadir o quitar rápidamente un dominio molesto desde ajustes con el mando, y restaurar la lista incluida de serie si una actualización remota provocara algún problema."*

4. **Requisitos Funcionales**:
   - **RF-01**: El sistema DEBERÁ cargar al arrancar la última lista remota válida guardada en el dispositivo o, si no existe, la lista incluida de serie en la aplicación, combinándola siempre con los dominios bloqueados manualmente por el usuario.
   - **RF-02**: CUANDO el usuario abra la aplicación y hayan transcurrido al menos 24 horas desde la última sincronización remota exitosa (o nunca se haya sincronizado), el sistema DEBERÁ descargar en segundo plano la lista actualizada desde el enlace HTTPS oficial del repositorio en GitHub sin bloquear el arranque del visor ni mostrar errores si falla la conexión.
   - **RF-03**: CUANDO se reciba una lista remota, el sistema DEBERÁ validar que su tamaño esté dentro de un límite seguro y que contenga un mínimo razonable de dominios válidos; SI es válida, ENTONCES el sistema DEBERÁ guardarla localmente, registrar la fecha de actualización y aplicarla en caliente al filtro activo sin reiniciar la app; SI es inválida, vacía o falla la descarga, ENTONCES el sistema DEBERÁ conservar intacta la lista anterior.
   - **RF-04**: CUANDO el usuario acceda a `"Direcciones y ajustes"`, el sistema DEBERÁ ofrecer un acceso `"Lista de bloqueo"` 100 % manejable con D-pad donde se muestre el total de dominios activos, el origen vigente (lista incluida de serie o lista remota con fecha de última actualización) y el listado de dominios añadidos manualmente.
   - **RF-05**: CUANDO el usuario pulse `"Actualizar lista ahora"` dentro de `"Lista de bloqueo"`, el sistema DEBERÁ consultar inmediatamente la lista remota (sin esperar el intervalo de 24 horas), mostrar un aviso claro del resultado (`"Lista actualizada"`, `"La lista ya estaba al día"` o mensaje claro de error de red/validación) y aplicar los nuevos dominios de inmediato.
   - **RF-06**: CUANDO el usuario introduzca un dominio personalizado en `"Lista de bloqueo"` y confirme guardarlo, el sistema DEBERÁ aceptar tanto un nombre de dominio como una URL completa (extrayendo y normalizando el dominio en minúsculas), validar que tenga formato válido, no esté duplicado y no coincida con ningún espejo configurado, y guardarlo localmente aplicándolo de inmediato al filtro.
   - **RF-07**: SI el usuario intenta añadir un dominio vacío, mal formado, duplicado o correspondiente a cualquiera de las direcciones de espejos configuradas (predefinidas o personalizadas), ENTONCES el sistema DEBERÁ rechazar el guardado mostrando un mensaje de error claro en español sin cerrar el formulario ni alterar la lista existente.
   - **RF-08**: CUANDO el usuario elija borrar un dominio añadido manualmente dentro de `"Lista de bloqueo"`, el sistema DEBERÁ eliminarlo de la lista personalizada y actualizar de inmediato el filtro activo.
   - **RF-09**: CUANDO el usuario pulse `"Restaurar lista de serie"` dentro de `"Lista de bloqueo"`, el sistema DEBERÁ descartar la lista remota guardada en caché para volver a utilizar la lista incluida en la aplicación (conservando intactos los dominios personalizados del usuario, que pueden eliminarse individualmente) y actualizar de inmediato el filtro activo.
   - **RF-10**: El sistema DEBERÁ restringir la descarga remota exclusivamente a enlaces HTTPS del origen oficial de GitHub con tamaño máximo y tiempo de espera acotados, excluyendo automáticamente de la lista remota cualquier dominio que coincida con un espejo configurado para evitar autobloqueos; SI los datos guardados localmente están corruptos o no se pueden leer, ENTONCES el sistema DEBERÁ ignorarlos sin cerrarse inesperadamente y operar con la lista incluida de serie.

5. **Requisitos No Funcionales**:
   - 100 % navegable con el mando del Fire TV (D-pad, `OK`, `Atrás`), legible a 1080p (`540dp` de altura útil) con desplazamiento fluido cuando haya varios dominios personalizados.
   - Seguridad (OWASP): solo HTTPS hacia el origen oficial de GitHub, límite estricto de tamaño de descarga para evitar agotamiento de memoria, sin dependencias externas, concurrencia segura entre hilos del visor web y persistencia local defensiva con `try/catch`.
   - Toda la lógica pura de normalización/extracción de dominios, validación y fusión de lista remota + lista de serie + dominios personalizados, política de intervalo de 24 horas y protección anti-autobloqueo de espejos deberá estar cubierta por pruebas unitarias automatizadas en verde.

6. **Casos Límite y Fuera de Alcance**:
   - **Casos límite**:
     - Sin conexión al abrir la app: la comprobación automática de 24 h falla silenciosamente y se mantiene operativa la lista en caché o la incluida de serie.
     - Archivo remoto vacío, HTML de error (p. ej. página 404/500) o con demasiados bytes: rechazado de forma segura sin sobrescribir la lista válida anterior.
     - La lista remota contiene accidentalmente `futbol-libre.app` o un espejo personalizado del usuario: ese dominio se filtra automáticamente para no bloquear nunca la web principal.
     - Dominio escrito por el usuario con prefijo `https://`, ruta o mayúsculas (`https://Ads.Ejemplo.COM/pop.js`): se extrae y normaliza a `ads.ejemplo.com`.
     - El usuario añade/elimina dominios o actualiza la lista y vuelve al visor: el filtro activo refleja los cambios al instante sin necesidad de reiniciar la aplicación.
   - **Fuera de alcance**:
     - Suscripción a múltiples listas externas de terceros (como EasyList completa de cientos de miles de reglas CSS/regex).
     - Reglas de ocultación cosmética CSS o sintaxis compleja de Adblock Plus (se mantiene el filtrado rápido por dominio/subdominio).
     - Edición individual de dominios pertenecientes a la lista remota o a la lista incluida de serie.
     - Editor de URL remota arbitraria desde la TV (la fuente remota oficial está fija en el repositorio del proyecto).

7. **Dudas Abiertas**:
   - Ninguna. Decisiones cerradas con el usuario: actualización remota desde `ad_blocklist.txt` del repositorio oficial de GitHub (automática silenciosa máximo cada 24 h + botón manual), gestión manual de dominios propios en ajustes y opción de restaurar la lista incluida de serie.
