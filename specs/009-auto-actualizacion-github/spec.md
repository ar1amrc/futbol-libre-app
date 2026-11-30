# Spec 009: Auto-actualización desde GitHub Releases

1. **Estado**: `completado`

2. **Contexto y Objetivo**:
   Al ser una aplicación personal distribuida fuera de tiendas de aplicaciones, cada nueva mejora requería hasta ahora conectar el PC por ADB o descargar el APK manualmente en el Fire TV. Aprovechando las GitHub Releases firmadas y verificables generadas por la spec `008-ci-github-actions`, esta especificación permite que **Fútbol en Casa** compruebe automáticamente al arrancar si existe una versión más reciente, avise al usuario de forma cómoda con el mando del Fire TV, descargue el APK verificando su integridad criptográfica `SHA-256` y lance el instalador del sistema sin necesidad de ordenador.

3. **Usuarios e Historias de Usuario**:
   - **Usuario principal (actualización desde el sofá)**: *"Como usuario quiero que la app me avise al abrirla cuando haya una versión nueva y poder actualizarla directamente con el mando del Fire TV sin encender el ordenador ni conectar ADB."*
   - **Usuario principal (control sin interrupciones)**: *"Como usuario quiero poder posponer u omitir un aviso de actualización cuando solo quiero ver un partido rápido, y disponer de un botón 'Buscar actualizaciones' en 'Direcciones y ajustes' para comprobarlo cuando yo quiera."*

4. **Requisitos Funcionales**:
   - **RF-01**: CUANDO el usuario abra la aplicación, el sistema DEBERÁ comprobar en segundo plano si existe una versión estable más reciente publicada en el repositorio oficial de GitHub (`ar1amrc/futbol-libre-app`) sin bloquear ni retrasar la carga del visor web.
   - **RF-02**: CUANDO el sistema reciba la información de la última publicación de GitHub, DEBERÁ comparar la versión semántica (`X.Y.Z`) con la versión instalada actualmente y considerar disponible una actualización únicamente cuando la versión publicada sea estrictamente superior e incluya un APK descargable, descartando borradores (*drafts*) y prelanzamientos (*prereleases*).
   - **RF-03**: CUANDO se detecte una actualización disponible que no haya sido omitida previamente y el usuario no esté reproduciendo vídeo a pantalla completa ni tenga abierto el menú rápido o la pantalla de error, el sistema DEBERÁ mostrar un panel superpuesto legible a 1080p y 100 % manejable con D-pad indicando la versión actual, la nueva versión, un resumen breve de novedades y tres botones: `"Actualizar ahora"`, `"Más tarde"` y `"Omitir esta versión"`.
   - **RF-04**: CUANDO el usuario pulse `"Más tarde"` o *Atrás* sobre el panel de actualización, el sistema DEBERÁ cerrar el panel sin volver a mostrar el aviso durante la sesión actual; CUANDO el usuario pulse `"Omitir esta versión"`, el sistema DEBERÁ guardar esa versión localmente para no mostrar más avisos automáticos hasta que se publique una versión superior.
   - **RF-05**: CUANDO el usuario pulse `"Actualizar ahora"`, el sistema DEBERÁ descargar el APK desde el enlace HTTPS oficial de la *Release* mostrando el progreso de descarga y un botón `"Cancelar"`; SI la *Release* incluye un archivo `SHA256SUMS.txt`, ENTONCES el sistema DEBERÁ verificar que la huella `SHA-256` del archivo descargado coincide exactamente antes de intentar instalarlo, descartando el archivo y mostrando un error claro en español si falla la descarga o la verificación de integridad.
   - **RF-06**: CUANDO el APK descargado supere la verificación de integridad, el sistema DEBERÁ comprobar si la aplicación cuenta con permiso en el dispositivo para instalar paquetes; SI aún no tiene ese permiso, ENTONCES el sistema DEBERÁ mostrar una explicación clara en español con un botón para abrir los ajustes de permiso de instalación del sistema; CUANDO el permiso esté concedido, el sistema DEBERÁ abrir el instalador del sistema para completar la actualización.
   - **RF-07**: CUANDO el usuario entre en `"Direcciones y ajustes"`, el sistema DEBERÁ mostrar la versión actual instalada y un botón `"Buscar actualizaciones"` manejable con D-pad que realice una comprobación bajo demanda (ignorando si una versión fue omitida automáticamente) e informe claramente del resultado: ya está actualizada, nueva versión disponible con opción de instalar o error de conexión.
   - **RF-08**: SI durante la comprobación automática al inicio falla la conexión, vence el tiempo de espera, se alcanza un límite de peticiones de GitHub o la respuesta es inválida, ENTONCES el sistema DEBERÁ ignorar el fallo silenciosamente sin mostrar errores ni interrumpir la navegación.
   - **RF-09**: El sistema DEBERÁ restringir las consultas y descargas de actualización exclusivamente a enlaces HTTPS de dominios oficiales de GitHub, guardar el archivo descargado en almacenamiento privado de la aplicación (sin pedir permisos de almacenamiento externo) y limpiar archivos temporales antiguos al iniciar una nueva descarga o al cancelar.
   - **RF-10**: MIENTRAS el usuario esté reproduciendo un vídeo a pantalla completa, el sistema DEBERÁ evitar interrumpir el partido con avisos automáticos de actualización.

5. **Requisitos No Funcionales**:
   - 100 % navegable con el mando del Fire TV (D-pad, `OK`, `Atrás`), con foco muy visible y texto legible a 1080p (`540dp` de altura útil).
   - Seguridad estricta (OWASP): solo HTTPS hacia dominios oficiales de GitHub, validación obligatoria de integridad `SHA-256` cuando esté publicada en `SHA256SUMS.txt`, tiempos de espera acotados para red, sin dependencias de librerías de terceros innecesarias y persistencia local defensiva con `try/catch`.
   - Toda la lógica pura de comparación semántica de versiones, parseo de metadatos de GitHub Releases, selección de activos APK/`SHA256SUMS.txt`, validación de URLs HTTPS permitidas y comprobación de huella `SHA-256` deberá estar cubierta por pruebas unitarias automatizadas en verde.

6. **Casos Límite y Fuera de Alcance**:
   - **Casos límite**:
     - Dispositivo sin conexión al arrancar: la comprobación automática falla silenciosamente sin afectar al visor.
     - La *Release* más reciente coincide con la versión instalada (o es inferior): no se muestra aviso automático; la búsqueda manual indica `"Ya tienes la última versión"`.
     - El usuario omitió la versión `0.9.0`, pero después se publica la `0.10.0`: el aviso automático vuelve a mostrarse para `0.10.0`.
     - El usuario cancela la descarga a mitad: se detiene la transferencia, se borra el archivo parcial y se vuelve al visor/ajustes sin bloqueos.
     - Notas de versión muy largas en GitHub: el panel de actualización recorta o desplaza el texto para que los botones queden siempre accesibles dentro de los `540dp` del Fire TV.
     - Primera instalación desde un APK `debug` vs `release`: si la firma instalada no coincide con la de GitHub Releases, el instalador de Android rechazará la actualización (documentado; la app debe estar instalada en versión `release` como ya ocurre).
   - **Fuera de alcance**:
     - Instalación silenciosa sin intervención del usuario (Android / Fire OS exige confirmación del instalador del sistema).
     - Degradación a versiones anteriores (*downgrade*) o selector de versiones históricas.
     - Descarga automática en segundo plano antes de que el usuario pulse `"Actualizar ahora"`.
     - Notificaciones del sistema Android fuera de la aplicación.

7. **Dudas Abiertas**:
   - Ninguna. Decisiones cerradas con el usuario: aviso modal D-pad al arrancar con `"Actualizar ahora"`, `"Más tarde"` y `"Omitir esta versión"`, y botón manual `"Buscar actualizaciones"` integrado dentro de `"Direcciones y ajustes"`.
