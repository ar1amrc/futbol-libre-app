# Spec 008: Compilación Automática (CI) y Publicación de Releases en GitHub

1. **Estado**: `completado`

2. **Contexto y Objetivo**:
   Hasta ahora cada ejecución de pruebas, análisis estático y compilación del APK `release` firmado depende manualmente del PC local. Esta especificación automatiza la validación continua de cada cambio subido al repositorio (pruebas unitarias, análisis estático y compilación) y la publicación reproducible de APKs `release` firmados en GitHub Releases al crear una etiqueta de versión (`v*`) o lanzar un disparo manual. Además, deja una estructura de *Releases* estable con nombres predecibles y huella `SHA-256` que servirá de base directa para la auto-actualización desde la TV (`009-auto-actualizacion-github`).

3. **Usuarios e Historias de Usuario**:
   - **Usuario principal (calidad continua)**: *"Como propietario del proyecto quiero que cada subida a la rama principal valide automáticamente tests, lint y compilación para detectar cualquier regresión al instante sin depender de mi PC."*
   - **Usuario principal (publicación sin fricción para Fire TV)**: *"Como propietario del proyecto quiero publicar una etiqueta de versión (`vX.Y.Z`) y obtener automáticamente una GitHub Release con el APK `release` firmado con mi clave y listo para instalar en el Fire TV o ser detectado por la futura auto-actualización."*

4. **Requisitos Funcionales**:
   - **RF-01**: CUANDO se suba un cambio a la rama principal o se abra o actualice una solicitud de integración (*pull request*), el sistema DEBERÁ ejecutar automáticamente las pruebas unitarias, el análisis estático (`lint`) y la compilación de depuración.
   - **RF-02**: SI las pruebas unitarias, el análisis estático o la compilación fallan durante la integración continua, ENTONCES el sistema DEBERÁ marcar la ejecución como fallida con diagnóstico visible; CUANDO finalice con éxito, el sistema DEBERÁ publicar el APK de depuración como artefacto descargable temporal.
   - **RF-03**: CUANDO se publique una etiqueta de versión semántica con prefijo `v` (p. ej. `v0.8.0`) o el propietario ejecute manualmente el flujo de publicación indicando una etiqueta de versión, el sistema DEBERÁ ejecutar las pruebas unitarias, el análisis estático, compilar y firmar el APK `release` y publicar la correspondiente *Release* en GitHub.
   - **RF-04**: CUANDO se inicie la publicación de una versión `vX.Y.Z`, el sistema DEBERÁ verificar que el formato de versión es válido y coherente con la versión declarada en la aplicación; SI no coincide, ENTONCES el sistema DEBERÁ abortar la publicación con un mensaje claro para evitar publicar un APK desincronizado.
   - **RF-05**: CUANDO se compile una versión `release` en el entorno automático, el sistema DEBERÁ obtener el almacén de claves y sus credenciales exclusivamente desde los secretos cifrados del repositorio (sin almacenar nunca secretos en el código ni imprimirlos en los registros), verificar criptográficamente la firma del APK resultante y eliminar el almacén temporal al finalizar la ejecución.
   - **RF-06**: SI el flujo de publicación `release` se ejecuta sin alguno de los secretos de firma necesarios configurados, ENTONCES el sistema DEBERÁ detenerse con un mensaje claro indicando qué secreto falta y no crear ninguna *Release* sin firmar.
   - **RF-07**: CUANDO se publique una *Release* en GitHub, el sistema DEBERÁ adjuntar el APK `release` firmado con un nombre predecible que incluya la versión (`futbol-en-casa-vX.Y.Z.apk`), un archivo de verificación con su suma criptográfica `SHA-256` y notas de cambios de la versión, dejando el formato listo para la futura auto-actualización.
   - **RF-08**: El sistema DEBERÁ ejecutar todos los flujos automáticos aplicando el principio de mínimo privilegio (solo lectura para integración continua y permisos estrictamente necesarios para publicar *Releases*).
   - **RF-09**: El sistema DEBERÁ incluir documentación clara en español sobre cómo configurar los secretos de firma en GitHub a partir del keystore local, cómo disparar una publicación y cómo verificar la integridad de los APKs publicados.
   - **RF-10**: MIENTRAS el propietario compile en su PC local, el sistema DEBERÁ conservar intacta la compilación y firma local sin requerir conexión ni dependencias de los flujos en la nube.

5. **Requisitos No Funcionales**:
   - Seguridad estricta: cero secretos en el repositorio, cero impresión de contraseñas o contenido del keystore en registros, permisos mínimos en el token automático y verificación obligatoria de firma antes de publicar.
   - Eficiencia: aprovechamiento de caché de dependencias para mantener tiempos de ejecución reducidos dentro de la cuota gratuita de GitHub Actions.
   - Reproducibilidad: entorno determinista con la versión de JDK compatible con el proyecto (JDK 17) y validación de toda lógica pura mediante pruebas unitarias si se introduce algún validador o auxiliar.

6. **Casos Límite y Fuera de Alcance**:
   - **Casos límite**:
     - Subidas a ramas secundarias o cambios solo en documentación que no rompen el flujo de CI.
     - Re-ejecución o reintento de una etiqueta ya existente sin duplicar activos corruptos ni dejar *Releases* vacías si falla un paso previo.
     - Etiquetas con formato no válido (p. ej. sin patrón `vX.Y.Z`) rechazadas antes de compilar la publicación.
     - Ejecución del flujo de CI en un *fork* o sin secretos de firma configurados (CI debe pasar sin requerir secretos de firma).
   - **Fuera de alcance**:
     - Publicación automática en Google Play Store o Amazon Appstore.
     - Comprobación e instalación automática desde dentro de la app en el Fire TV (corresponde a `009-auto-actualizacion-github`).
     - Pruebas instrumentadas en emulador Android TV dentro de CI (alto coste/lentitud; se mantienen las pruebas unitarias JUnit + `lint` + verificación manual en Fire TV).

7. **Dudas Abiertas**:
   - Ninguna. Decisiones cerradas con el usuario: CI en cada `push`/`pull_request` a `main` (tests, lint y APK debug), publicación en GitHub Releases al crear etiqueta `v*` o por disparo manual, y firma `release` mediante secretos cifrados de GitHub compatible con la auto-actualización de la spec `009`.
