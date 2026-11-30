# Spec 005: Pantalla Completa Automática de Vídeo

1. **Estado**: `completado`

2. **Contexto y Objetivo**:
   En el Fire TV, los reproductores incrustados en las webs de partidos se muestran inicialmente en un recuadro dentro de la página —y en Amazon WebView pueden verse en negro hasta pasar a pantalla completa—, obligando al usuario a buscar y pulsar en cada partido el botón pequeño de pantalla completa. Esta especificación automatiza el paso a pantalla completa en cuanto comienza la reproducción de un vídeo, incorpora protección anti-bucle al salir con *Atrás* y ofrece controles claros en el menú rápido (`☰`) para desactivar la automatización o forzar pantalla completa manualmente.

3. **Usuarios e Historias de Usuario**:
   - **Usuario principal (propietario del Fire TV)**: *"Como usuario quiero que el partido pase automáticamente a pantalla completa en cuanto empiece a reproducirse, sin tener que buscar el icono pequeño del reproductor con el mando."*
   - **Usuario principal (control de salida y respaldo manual)**: *"Como usuario quiero poder salir de pantalla completa con Atrás para cambiar de servidor o canal sin que vuelva a entrar en bucle, y contar en el menú rápido (`☰`) con opciones para desactivar la automatización o forzar pantalla completa manualmente."*

4. **Requisitos Funcionales**:
   - **RF-01**: CUANDO el usuario abra la aplicación, el sistema DEBERÁ iniciar con la pantalla completa automática de vídeo activada por defecto.
   - **RF-02**: MIENTRAS la pantalla completa automática esté activada, CUANDO comience la reproducción de un vídeo en la página actual (ya sea directamente en la página o en un reproductor incrustado) y el usuario no haya salido manualmente de pantalla completa en esa misma reproducción, el sistema DEBERÁ intentar activar automáticamente el modo pantalla completa sin barras del sistema y con el vídeo alineado a pantalla completa.
   - **RF-03**: CUANDO el vídeo esté en pantalla completa y el usuario pulse el botón *Atrás*, el sistema DEBERÁ salir de pantalla completa y permanecer en la página del partido actual restaurando la posición previa de lectura.
   - **RF-04**: CUANDO el usuario salga manualmente de pantalla completa pulsando *Atrás*, el sistema DEBERÁ impedir que la pantalla completa automática vuelva a activarse en bucle para esa misma página o reproducción, hasta que el usuario navegue a otra página, recargue o active pantalla completa manualmente.
   - **RF-05**: CUANDO el usuario abra el menú rápido (`☰`), el sistema DEBERÁ mostrar un interruptor con el estado actual (`"Pantalla completa auto: Activada"` / `"Pantalla completa auto: Desactivada"`) y una acción `"Pantalla completa ahora"` manejables con el D-pad.
   - **RF-06**: CUANDO el usuario pulse el interruptor `"Pantalla completa auto: ..."` en el menú rápido, el sistema DEBERÁ alternar el ajuste de inmediato y cerrar el menú rápido.
   - **RF-07**: CUANDO el usuario pulse `"Pantalla completa ahora"` en el menú rápido, el sistema DEBERÁ cerrar el menú rápido e intentar poner a pantalla completa el reproductor de vídeo presente en la página actual; SI no se detecta ningún reproductor disponible en la página, ENTONCES el sistema DEBERÁ mostrar un aviso breve discreto (`"No se encontró vídeo en esta página"`).
   - **RF-08**: MIENTRAS el vídeo esté en pantalla completa, el sistema DEBERÁ mantener la pantalla encendida, ocultar las barras del sistema, ocultar visualmente el puntero virtual hasta que el usuario pulse una flecha u `OK`, y conservar operativo el menú rápido (`☰`).
   - **RF-09**: SI un reproductor incrustado de origen cruzado impide la activación automática por restricciones del navegador, ENTONCES el sistema DEBERÁ degradar sin errores ni bloqueos, manteniendo operativos el botón de pantalla completa del propio reproductor y la opción `"Pantalla completa ahora"` del menú rápido.

5. **Requisitos No Funcionales**:
   - Cero bucles de entrada y salida automática al salir de pantalla completa.
   - Imagen de vídeo alineada a resolución 1080p sin recortes ni desplazamiento vertical.
   - Sin exponer acceso nativo del dispositivo a páginas web de terceros.
   - Toda la lógica pura de decisiones de automatización y protección anti-bucle deberá contar con pruebas unitarias automatizadas en verde.

6. **Casos Límite y Fuera de Alcance**:
   - **Casos límite**:
     - Si el vídeo ya se encuentra en pantalla completa, la automatización no vuelve a dispararse.
     - Tras salir con *Atrás*, navegar a otro partido o recargar la página restablece la elegibilidad automática.
     - Si el menú rápido (`☰`) o la pantalla de error están visibles cuando arranca el vídeo, el sistema NO debe robar el foco ni forzar pantalla completa encima.
     - Pulsar `"Pantalla completa ahora"` desde la agenda (sin reproductor presente) muestra el aviso discreto sin fallar.
     - Con la pantalla completa automática desactivada desde `☰`, los vídeos solo pasan a pantalla completa por acción manual.
   - **Fuera de alcance**:
     - Recordar el ajuste de pantalla completa automática entre sesiones (arranca siempre activada).
     - Controles nativos propios de reproducción (volumen, pausa o barra de progreso).
     - Extracción directa de streams de vídeo fuera del visor web.

7. **Dudas Abiertas**:
   - Ninguna. Decisiones cerradas con el usuario: pantalla completa automática activada por defecto con interruptor y acción manual en `☰`, y al pulsar *Atrás* salir a la página del partido sin volver a la agenda.
