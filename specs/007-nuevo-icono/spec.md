# Spec 007: Nuevo Icono y Banner TV

1. **Estado**: `completado`

2. **Contexto y Objetivo**:
   Durante la Fase 0 se creó un icono provisional simple y un banner verde básico para arrancar el proyecto. Al iniciar la Fase 2, se dispone de una identidad visual definitiva en `docs/assets/nuevo-icono.webp` (balón clásico sobre fondo azul petróleo). Esta especificación actualiza tanto el icono de la aplicación como el banner horizontal de televisión (`320×180`) para que la aplicación luzca profesional y reconocible en la pantalla principal del Fire TV y en el listado de aplicaciones de Android.

3. **Usuarios e Historias de Usuario**:
   - **Usuario principal (identidad visual en el salón)**: *"Como usuario quiero ver el nuevo icono del balón y un banner TV a juego con el texto 'Fútbol en Casa' en la pantalla de inicio de mi Fire TV para identificar la aplicación de un vistazo."*

4. **Requisitos Funcionales**:
   - **RF-01**: El sistema DEBERÁ utilizar la imagen del balón sobre fondo azul petróleo (`docs/assets/nuevo-icono.webp`) como icono principal de la aplicación en el lanzador, la lista de aplicaciones y los ajustes del sistema.
   - **RF-02**: El sistema DEBERÁ proporcionar un icono adaptativo con márgenes de seguridad adecuados para que el balón permanezca centrado y sin recortes bajo máscaras cuadradas, redondeadas o circulares en cualquier densidad de pantalla soportada.
   - **RF-03**: El sistema DEBERÁ actualizar el banner horizontal de televisión (`320×180` píxeles) combinando el nuevo balón, el fondo azul petróleo coherente con el icono y el texto legible `"Fútbol en Casa"`, sin deformaciones ni recortes en los bordes.
   - **RF-04**: CUANDO la aplicación se instale o actualice en el Fire TV, el sistema DEBERÁ mostrar los nuevos activos visuales de forma completamente local (empaquetados en la aplicación, sin descargas ni dependencias externas).
   - **RF-05**: El sistema DEBERÁ conservar intacta toda la funcionalidad de la Fase 1 y superar las pruebas unitarias, el análisis estático y la compilación sin errores ni nuevas advertencias.

5. **Requisitos No Funcionales**:
   - Nitidez y legibilidad del banner desde el sofá a resolución 1080p, cumpliendo la relación de aspecto oficial de TV (`320×180`).
   - Peso contenido de los recursos gráficos para no inflar el tamaño del APK.
   - Compatibilidad con el rango completo de versiones soportadas (Android 9 a Android 15 / Fire OS 8).
   - Verificación visual en el Fire TV real antes del cierre de la spec.

6. **Casos Límite y Fuera de Alcance**:
   - **Casos límite**:
     - Recortes de iconos adaptativos en lanzadores con máscara circular o bordes muy redondeados (el balón debe quedar dentro de la zona segura).
     - Caché de iconos/banners del lanzador de Fire OS tras actualizar la app (comprobar visualización correcta tras reinstalar o reiniciar la vista de aplicaciones).
   - **Fuera de alcance**:
     - Cambiar la paleta de colores interna de los menús, botones o pantalla de ajustes de la aplicación.
     - Añadir una pantalla de carga animada (*splash screen*).
     - Cambiar el nombre público de la aplicación (`Fútbol en Casa`).

7. **Dudas Abiertas**:
   - Ninguna. Decisión cerrada con el usuario: actualizar tanto el icono de la aplicación como el banner TV (`320×180`) integrando el nuevo balón, el fondo azul petróleo y el texto `"Fútbol en Casa"`.
