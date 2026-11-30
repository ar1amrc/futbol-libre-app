# Spec 003: Bloqueo de Anuncios, Ventanas Emergentes y Redirecciones

1. **Estado**: `completado`

2. **Contexto y Objetivo**:
   Las páginas de retransmisiones deportivas presentan publicidad invasiva, rastreadores, ventanas emergentes (`pop-ups`) y redirecciones externas automáticas que interrumpen la experiencia y resultan imposibles de manejar cómodamente con un mando a distancia de TV. Esta especificación añade filtrado silencioso de anuncios y redirecciones externas, bloqueo permanente de ventanas emergentes y una opción en el menú rápido para pausar temporalmente el bloqueador en caso de falso positivo con algún reproductor.

3. **Usuarios e Historias de Usuario**:
   - **Usuario principal (propietario del Fire TV)**: *"Como usuario quiero navegar por la agenda y reproducir los partidos sin que salten anuncios, pestañas nuevas ni redirecciones a otras webs."*
   - **Usuario principal (resolución de falsos positivos)**: *"Como usuario quiero poder pausar temporalmente el bloqueador desde el menú rápido (`☰`) si algún servidor de vídeo dejara de cargar."*

4. **Requisitos Funcionales**:
   - **RF-01**: El sistema DEBERÁ incluir una lista predefinida y conservadora de dominios de publicidad y rastreo diseñada para bloquear anuncios sin interrumpir los reproductores de vídeo.
   - **RF-02**: MIENTRAS el bloqueador esté activo, CUANDO la página o un recurso solicite contenido a un dominio incluido en la lista de bloqueo o a cualquiera de sus subdominios, el sistema DEBERÁ bloquear la petición en silencio devolviendo una respuesta vacía.
   - **RF-03**: MIENTRAS el bloqueador esté activo, CUANDO el documento principal intente navegar o redirigir hacia un dominio que no pertenezca a las direcciones permitidas (`futbol-libre.app`, `futbolvivo.tv`, `futbol-libre.cam` ni sus subdominios), el sistema DEBERÁ impedir la redirección en silencio manteniendo al usuario en la página actual.
   - **RF-04**: MIENTRAS el bloqueador esté activo, CUANDO una página cargue un reproductor dentro de un marco incrustado (`iframe`), el sistema DEBERÁ permitir la carga de dominios externos HTTPS siempre que no figuren en la lista de bloqueo.
   - **RF-05**: El sistema DEBERÁ bloquear en silencio cualquier intento de abrir ventanas emergentes o pestañas nuevas (`pop-ups`), tanto si el bloqueador está activo como si está pausado.
   - **RF-06**: El sistema DEBERÁ mantener el bloqueo de esquemas distintos de HTTPS y de descargas automáticas de archivos incluso cuando el bloqueador de anuncios esté pausado.
   - **RF-07**: CUANDO el usuario abra la aplicación, el sistema DEBERÁ iniciar siempre con el bloqueador de anuncios activado.
   - **RF-08**: CUANDO el usuario abra el menú rápido (`☰`), el sistema DEBERÁ mostrar un interruptor claramente etiquetado con el estado actual (`"Bloqueo de anuncios: Activado"` / `"Bloqueo de anuncios: Pausado"`) manejable con el mando; CUANDO el usuario lo pulse, el sistema DEBERÁ cambiar el estado de inmediato, cerrar el menú y recargar la página actual.
   - **RF-09**: SI la lista de bloqueo contiene líneas vacías, comentarios, espacios o mayúsculas, ENTONCES el sistema DEBERÁ normalizarla de forma segura; SI no pudiera leerse la lista por un error interno, ENTONCES el sistema DEBERÁ continuar funcionando sin cerrarse, manteniendo el bloqueo de ventanas emergentes y de redirecciones externas.

5. **Requisitos No Funcionales**:
   - Bloqueo 100 % silencioso sin mostrar avisos o notificaciones emergentes en pantalla.
   - Coincidencia exacta por límite de dominio o subdominio (sin falsos positivos por coincidencia parcial de subcadenas).
   - Comprobación en memoria de muy baja latencia para no penalizar el rendimiento del Fire TV durante la carga de la página.
   - Toda la lógica de normalización de la lista y decisión de filtrado deberá contar con pruebas unitarias automatizadas en verde.

6. **Casos Límite y Fuera de Alcance**:
   - **Casos límite**:
     - Subdominio de un dominio incluido en la lista (por ejemplo `sub.doubleclick.net` cuando `doubleclick.net` está listado) → bloqueado.
     - Dominio con sufijo similar sin separador de punto (por ejemplo `myads.ejemplo.com` frente a `ads.ejemplo.com`) → permitido.
     - Host en mayúsculas o con punto final (`DOUBLECLICK.NET.`) → normalizado y bloqueado si corresponde.
     - Subdominio de un espejo permitido (por ejemplo `www.futbol-libre.app`) → permitido en el frame principal.
     - Si el usuario pausa el bloqueador y cierra y vuelve a abrir la aplicación, al arrancar vuelve a estar activado.
     - Un reproductor incrustado en un `iframe` externo HTTPS no incluido en la lista de bloqueo → permitido.
   - **Fuera de alcance**:
     - Actualización remota o edición manual de la lista de dominios bloqueados (Fase 2).
     - Filtros cosméticos CSS/JS para ocultar huecos visuales en la web.
     - Edición dinámica de dominios permitidos desde el menú de ajustes en TV (corresponde a la spec `006-direcciones-alternativas`, que ampliará dinámicamente esta lista).
     - Contador numérico de anuncios bloqueados en la interfaz.

7. **Dudas Abiertas**:
   - Ninguna. Decisiones cerradas con el usuario: bloqueo silencioso sin avisos en pantalla e interruptor temporal en el menú rápido (`☰`).
