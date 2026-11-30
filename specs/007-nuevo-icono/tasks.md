# Tareas — Spec 007: Nuevo Icono y Banner TV

- [x] **1. Script reproducible de generación de activos (`tools/generate-assets.py`)**
  Crear `tools/generate-assets.py` con Python + Pillow para extraer el balón de `docs/assets/nuevo-icono.webp` con anti-aliasing limpio, generar las 5 densidades adaptativas (`mipmap-mdpi` a `xxxhdpi`) y generar `app/src/main/res/drawable-xhdpi/banner.png` (`320×180`).
  *Hecho cuando*: el script se ejecuta sin errores y produce todos los recursos con las dimensiones exactas.

- [x] **2. Recursos del icono adaptativo y limpieza (`res/`, `tools/`)**
  Actualizar `colors.xml`, crear `drawable/ic_launcher_background.xml` con el degradado azul petróleo, actualizar `mipmap-anydpi/ic_launcher.xml` y eliminar `drawable/ic_launcher_foreground.xml` y `tools/generate-banner.ps1`.
  *Hecho cuando*: todos los recursos de icono están conectados y validados por AAPT2 sin advertencias ni activos huérfanos.

- [x] **3. Verificación visual de icono y banner (`320×180`)**
  Inspeccionar visualmente `banner.png` y una composición previa cuadrada/circular del icono adaptativo para confirmar nitidez, ausencia de halos, centrado en zona segura y legibilidad del texto `"Fútbol en Casa"`.
  *Hecho cuando*: tanto el icono como el banner superan la inspección visual sin defectos ni recortes.

- [x] **4. Versión `0.7.0` y verificación automática completa**
  Subir `versionCode = 2` y `versionName = "0.7.0"` en `app/build.gradle.kts`, y ejecutar `testDebugUnitTest`, `lintDebug`, `assembleDebug` y `assembleRelease`.
  *Hecho cuando*: todas las pruebas unitarias pasan, `lintDebug` reporta 0 errores y se generan `app-debug.apk` y `app-release.apk` firmado.

- [x] **5. Verificación visual en Fire TV**
  Instalar el nuevo APK en el Fire TV y comprobar con el usuario el icono en la lista de aplicaciones y el banner horizontal en la pantalla de inicio.
  *Hecho cuando*: el usuario confirma que el nuevo icono y banner se ven correctamente en su Fire TV.

- [x] **6. Documentación, cierre y subida a GitHub (`git push`)**
  Actualizar `CHANGELOG.md` (`0.7.0`), `specs/007-nuevo-icono/spec.md` (`completado`), `docs/roadmap.md` (`007-nuevo-icono` → `Completado`), `README.md` y `MEMORY.md`, comprobar `git status` (sin secretos ni keystores) y subir al repositorio (`git push`).
  *Hecho cuando*: toda la documentación está al día y los cambios están publicados en `origin/main` en GitHub.
