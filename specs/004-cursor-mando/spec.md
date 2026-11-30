# Spec 004: Puntero Virtual Controlado con el Mando

1. **Estado**: `completado`

2. **Contexto y Objetivo**:
   Aunque la agenda principal puede recorrerse con la navegación estándar del mando, algunos botones pequeños dentro de reproductores incrustados, selectores de servidor o cierres de avisos no reciben foco D-pad. Esta especificación añade un puntero virtual opcional manejado con el mando a distancia, desactivado al arrancar la aplicación y activable desde el menú rápido (`☰`) o mediante el botón *Avance rápido* (`⏩`), con soporte para clic sintético, desplazamiento vertical (scroll) en bordes y auto-ocultación cuando no se usa.

3. **Usuarios e Historias de Usuario**:
   - **Usuario principal (propietario del Fire TV)**: *"Como usuario quiero navegar normalmente con el mando al abrir la app y activar un puntero virtual desde el menú (`☰`) o con `⏩` solo cuando necesite pulsar un botón del reproductor que el foco estándar no alcanza."*
   - **Usuario principal (comodidad de uso)**: *"Como usuario quiero mover el puntero con fluidez, hacer clic en controles y hacer scroll en los bordes, y que el puntero desaparezca automáticamente mientras veo el partido para no molestar en pantalla."*

4. **Requisitos Funcionales**:
   - **RF-01**: CUANDO el usuario abra la aplicación, el sistema DEBERÁ iniciar con el modo puntero desactivado para conservar la navegación estándar con el mando.
   - **RF-02**: CUANDO el usuario abra el menú rápido (`☰`), el sistema DEBERÁ mostrar una opción con el estado actual (`"Puntero: Desactivado"` / `"Puntero: Activado"`) manejable con el mando; CUANDO el usuario la pulse, el sistema DEBERÁ alternar el modo puntero y cerrar el menú rápido.
   - **RF-03**: CUANDO el usuario pulse el botón *Avance rápido* (`⏩`) del mando fuera del menú rápido y de la pantalla de error, el sistema DEBERÁ alternar directamente el modo puntero y mostrar un aviso discreto breve (`"Puntero activado"` / `"Puntero desactivado"`).
   - **RF-04**: MIENTRAS el modo puntero esté activado y el contenido web sea visible, CUANDO el usuario pulse las flechas del D-pad (`Arriba`, `Abajo`, `Izquierda`, `Derecha`), el sistema DEBERÁ mover el puntero dentro de los límites de pantalla, acelerando progresivamente al mantener la flecha pulsada.
   - **RF-05**: MIENTRAS el modo puntero esté activado, CUANDO el usuario pulse el botón central (`OK` / `Select`) del mando, el sistema DEBERÁ simular un clic en las coordenadas actuales del puntero sobre el visor web y mostrar una breve confirmación visual de pulsación.
   - **RF-06**: MIENTRAS el modo puntero esté activado, CUANDO el puntero alcance el borde superior o inferior de la pantalla y el usuario siga pulsando `Arriba` o `Abajo`, el sistema DEBERÁ desplazar verticalmente (hacer scroll) la página web.
   - **RF-07**: MIENTRAS el modo puntero esté activado, SI transcurren 5 segundos sin mover el puntero ni pulsar clic, ENTONCES el sistema DEBERÁ ocultar visualmente el puntero manteniendo el modo activo; CUANDO el usuario vuelva a pulsar una flecha o `OK`, el sistema DEBERÁ mostrarlo de nuevo de inmediato.
   - **RF-08**: CUANDO un vídeo entre en pantalla completa, el sistema DEBERÁ ocultar visualmente el puntero para no estorbar la imagen; SI el usuario pulsa una flecha o `OK` mientras el modo puntero está activado en pantalla completa, ENTONCES el sistema DEBERÁ mostrarlo temporalmente para operar los controles del reproductor y ocultarlo de nuevo tras 5 segundos de inactividad.
   - **RF-09**: MIENTRAS el menú rápido (`☰`) o la pantalla de error estén visibles, el sistema DEBERÁ ceder el control del D-pad a los botones nativos sin capturar las flechas con el puntero, conservando el estado previo del modo puntero al cerrarse.
   - **RF-10**: MIENTRAS el modo puntero esté activado, el sistema DEBERÁ mantener sin cambios el comportamiento de los botones *Atrás*, *Menú* (`☰`) y *Rebobinar* (`⏪`).

5. **Requisitos No Funcionales**:
   - Puntero de alto contraste claramente visible tanto sobre fondos claros como oscuros a resolución 1080p desde el sofá.
   - Desplazamiento fluido y sin bloqueos perceptibles en el Fire TV.
   - Toda la lógica pura de posición, límites de pantalla, aceleración progresiva, desplazamiento en bordes y mapeo de teclas del modo puntero deberá contar con pruebas unitarias automatizadas en verde.

6. **Casos Límite y Fuera de Alcance**:
   - **Casos límite**:
     - Al activar el puntero aparece centrado y visible en la pantalla.
     - En los bordes izquierdo y derecho el puntero se detiene sin salir del área visible.
     - Pulsar *Atrás* con el puntero activo sigue retrocediendo en el historial, saliendo de pantalla completa o pidiendo doble *Atrás* (no desactiva el puntero).
     - Un clic con el puntero durante un vídeo a pantalla completa actúa sobre los controles del reproductor a pantalla completa.
     - Un cambio de tamaño de ventana ajusta las coordenadas del puntero para mantenerlo dentro de los nuevos límites.
   - **Fuera de alcance**:
     - Personalización de velocidad, tamaño o color del puntero.
     - Arrastre mantenido (*drag & drop*).
     - Recordar el estado del puntero entre sesiones (siempre arranca desactivado).

7. **Dudas Abiertas**:
   - Ninguna. Decisiones cerradas con el usuario: modo puntero opcional desactivado al arrancar, alternable desde menú rápido (`☰`) y atajo `⏩`, con auto-ocultación tras 5 segundos de inactividad y al entrar en vídeo a pantalla completa.
