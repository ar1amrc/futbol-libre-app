# Spec 001: Configuración Inicial del Proyecto

1. **Estado**: `completado`

2. **Contexto y Objetivo**:
   El repositorio parte únicamente de documentación y reglas de trabajo. Se necesita una base instalable, compilable y verificable en el Fire TV sobre la que construir de forma incremental las funcionalidades de las specs `002` a `006` (visor web, bloqueo de anuncios, cursor virtual, pantalla completa y direcciones alternativas).

3. **Usuarios e Historias de Usuario**:
   - **Usuario principal (propietario del Fire TV)**: *"Como usuario quiero instalar la app en mi Fire TV y verla en mi menú de apps con su nombre e imagen, para confirmar que la base funciona antes de añadir el visor."*

4. **Requisitos Funcionales**:
   - **RF-01**: El sistema DEBERÁ poder instalarse en un Fire TV con Fire OS 7 u 8 (Android 9 o superior) mediante APK.
   - **RF-02**: El sistema DEBERÁ aparecer en la lista de apps del Fire TV con el nombre `"Fútbol en Casa"`, icono y banner de TV.
   - **RF-03**: CUANDO el usuario abra la app, el sistema DEBERÁ mostrar a pantalla completa, en horizontal y sin barras del sistema, una pantalla provisional con el nombre de la app y el texto `"Preparando el visor…"`.
   - **RF-04**: CUANDO el usuario pulse Atrás en la pantalla provisional, el sistema DEBERÁ cerrar la app.
   - **RF-05**: El sistema DEBERÁ solicitar únicamente el permiso de acceso a Internet.
   - **RF-06**: SI se intenta una conexión sin cifrar (HTTP), ENTONCES el sistema DEBERÁ rechazarla.
   - **RF-07**: El sistema DEBERÁ declarar que no necesita pantalla táctil para poder instalarse en dispositivos de TV.
   - **RF-08**: El proyecto DEBERÁ incluir al menos una prueba automática de ejemplo que se ejecute y pase con `.\gradlew.bat testDebugUnitTest`.
   - **RF-09**: El proyecto DEBERÁ generar el APK de depuración con `.\gradlew.bat assembleDebug` sin errores y `.\gradlew.bat lintDebug` sin errores.

5. **Requisitos No Funcionales**:
   - Arranque de la pantalla provisional inferior a 2 segundos en el Fire TV.
   - Todos los textos visibles para el usuario redactados en español.
   - Sin librerías ni dependencias más allá de AndroidX básico y JUnit.
   - Ningún secreto ni keystore guardado en el repositorio (con archivo de exclusión adecuado para artefactos de compilación y claves).
   - Pantalla provisional legible en televisor 1080p desde el sofá (tamaño de texto ≥ 32sp).

6. **Casos Límite y Fuera de Alcance**:
   - **Casos límite**:
     - Dispositivo con Vega OS: no compatible (queda fuera de alcance).
     - Instalación sobre una versión previa mediante `adb install -r` conserva el funcionamiento sin errores de firma o actualización.
     - Sin conexión a Internet en el dispositivo, la pantalla provisional se muestra igualmente sin bloquearse.
     - La carpeta plantilla `tests/` en la raíz del repositorio se elimina en esta spec porque las pruebas unitarias pasan a vivir en el módulo de la aplicación (`app/src/test/`).
   - **Fuera de alcance**:
     - Visor web, bloqueo de anuncios, cursor virtual, pantalla completa de vídeo, ajustes de direcciones, firma de versión de producción (release) y automatización CI.

7. **Dudas Abiertas**:
   - Ninguna. Decisión tomada: icono y banner provisionales sencillos (balón y texto `"Fútbol en Casa"`), sustituibles más adelante.
