# Spec 002: Visor Web para TV

1. **Estado**: `completado`

2. **Contexto y Objetivo**:
   Una vez completada la base instalable de la aplicación en la spec `001-setup-inicial`, se necesita sustituir la pantalla provisional por un visor web a pantalla completa adaptado al Fire TV Stick 4K Plus. La aplicación debe abrir directamente la agenda de partidos de hoy en versión de escritorio, responder a las acciones esenciales del mando a distancia (Atrás, doble Atrás para salir, menú rápido con `☰` y recarga rápida con `⏪`), evitar que salte el salvapantallas durante un partido y mostrar una pantalla de error clara en español cuando falle la red o la carga del documento principal.

3. **Usuarios e Historias de Usuario**:
   - **Usuario principal (propietario del Fire TV)**: *"Como usuario quiero abrir la app y ver directamente la agenda de partidos de hoy a pantalla completa y en formato de escritorio, sin que se apague la pantalla durante el partido."*
   - **Usuario principal (navegación y fallos)**: *"Como usuario quiero volver atrás, recargar o volver al inicio cómodamente con el mando, y ver un mensaje claro en español con opción de reintentar si falla la conexión."*

4. **Requisitos Funcionales**:
   - **RF-01**: CUANDO el usuario abra la aplicación, el sistema DEBERÁ cargar automáticamente a pantalla completa, en horizontal y sin barras del sistema la dirección principal configurada (`https://futbol-libre.app/futbollibre`).
   - **RF-02**: El sistema DEBERÁ solicitar y mostrar el contenido web en versión de escritorio para aprovechar el formato panorámico de la televisión.
   - **RF-03**: MIENTRAS la página principal esté cargando, el sistema DEBERÁ mostrar un indicador visual discreto de carga y ocultarlo al finalizar.
   - **RF-04**: MIENTRAS la aplicación esté en primer plano, el sistema DEBERÁ mantener la pantalla encendida para evitar que se active el salvapantallas del televisor.
   - **RF-05**: CUANDO el usuario pulse el botón *Atrás* y exista historial previo en el visor, el sistema DEBERÁ retroceder a la página anterior.
   - **RF-06**: CUANDO el usuario pulse el botón *Atrás* sin historial previo por primera vez, el sistema DEBERÁ mostrar el aviso `"Pulsa Atrás otra vez para salir"` sin cerrar la aplicación; CUANDO vuelva a pulsar *Atrás* en un intervalo de 2 segundos, el sistema DEBERÁ cerrar la aplicación.
   - **RF-07**: CUANDO el usuario pulse el botón *Menú* (`☰`) del mando, el sistema DEBERÁ mostrar un menú rápido superpuesto manejable con D-pad con las opciones `"Recargar"`, `"Ir al inicio"` y `"Salir"`; CUANDO vuelva a pulsar *Menú* (`☰`) o *Atrás*, el sistema DEBERÁ cerrar el menú rápido sin salir del visor.
   - **RF-08**: CUANDO el usuario seleccione `"Recargar"` en el menú rápido o pulse el botón *Rebobinar* (`⏪`) del mando, el sistema DEBERÁ recargar la página actual.
   - **RF-09**: CUANDO el usuario seleccione `"Ir al inicio"` en el menú rápido, el sistema DEBERÁ cargar la dirección principal de la agenda; CUANDO seleccione `"Salir"`, el sistema DEBERÁ cerrar la aplicación.
   - **RF-10**: SI ocurre un error de red, de conexión, de certificado seguro o un error HTTP (4xx/5xx) al cargar el documento principal, ENTONCES el sistema DEBERÁ mostrar una pantalla de error en español legible desde el sofá explicando el problema y ofreciendo los botones `"Reintentar"` (enfocado por defecto) e `"Ir al inicio"`.
   - **RF-11**: SI la página intenta navegar mediante un esquema distinto de HTTPS (como `http://`, `intent://`, `market://`, `file://` o `javascript:`), ENTONCES el sistema DEBERÁ bloquear la navegación; SI intenta iniciar una descarga automática de archivos, ENTONCES el sistema DEBERÁ ignorarla.
   - **RF-12**: El sistema DEBERÁ permitir la reproducción multimedia y el almacenamiento local de la web sin exponer acceso nativo del dispositivo a las páginas cargadas.

5. **Requisitos No Funcionales**:
   - Textos e interfaces en español, legibles a resolución 1080p desde el sofá y con estado de foco muy visible al moverse con el D-pad.
   - El menú rápido y la pantalla de error deben ser 100 % manejables con el mando a distancia (D-pad y botón central/OK).
   - Liberación limpia de los recursos del visor web al cerrar o destruir la pantalla para evitar fugas de memoria en el Fire TV.
   - Toda la lógica pura de validación de URLs, políticas básicas de navegación y decisión de acciones del mando deberá contar con pruebas unitarias automatizadas en verde.
   - Nunca ignorar errores de certificado SSL ni permitir tráfico HTTP sin cifrar.

6. **Casos Límite y Fuera de Alcance**:
   - **Casos límite**:
     - Arranque sin conexión a Internet: se muestra la pantalla de error con el botón `"Reintentar"` enfocado; al recuperar conexión y pulsarlo, la agenda carga con normalidad.
     - Fallos de red o HTTP en subrecursos (imágenes, scripts o `iframe`s) NO deben disparar la pantalla de error del documento principal.
     - Si tras el primer *Atrás* en la raíz pasan más de 2 segundos antes del segundo *Atrás*, el contador se reinicia y vuelve a pedir confirmación sin cerrar.
     - Al cerrar el menú rápido se conserva el modo a pantalla completa sin reaparecer las barras del sistema.
     - Ante un error de certificado SSL, la carga se rechaza siempre y se muestra la pantalla de error.
     - Una dirección inicial inválida o mal formada se gestiona de forma segura mostrando error controlado sin cierre inesperado de la app.
   - **Fuera de alcance**:
     - Bloqueo de anuncios por lista de dominios, bloqueo de ventanas emergentes y lista blanca de dominios de navegación (`003-bloqueo-anuncios`).
     - Puntero virtual controlado con las flechas del mando (`004-cursor-mando`).
     - Puesta a pantalla completa automática del vídeo al reproducir (`005-pantalla-completa-video`).
     - Gestión, edición en ajustes y cambio rápido de direcciones alternativas (`006-direcciones-alternativas`).

7. **Dudas Abiertas**:
   - Ninguna. Decisiones cerradas con el usuario: doble *Atrás* (2 segundos) para salir, menú rápido en `☰` + recarga directa en `⏪`, versión de escritorio y pantalla siempre encendida.
