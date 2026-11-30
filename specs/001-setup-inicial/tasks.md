# Tareas — Spec 001: Configuración Inicial del Proyecto

- [x] **1. Preparación del repositorio y Gradle Wrapper**
  Eliminar la carpeta raíz `tests/`, crear `.gitignore`, `gradle.properties` y `settings.gradle.kts` mínimo (`rootProject.name`), y generar el wrapper ejecutando el `gradle.bat` de la distribución cacheada con `wrapper --gradle-version 8.13 --distribution-type bin`.
  *Hecho cuando*: `.\gradlew.bat --version` muestra Gradle `8.13` y no existe `tests/`.

- [x] **2. Configuración de build de Gradle**
  Completar `settings.gradle.kts` y crear `build.gradle.kts` raíz, `app/build.gradle.kts` y `app/proguard-rules.pro`.
  *Hecho cuando*: `.\gradlew.bat help` finaliza con `BUILD SUCCESSFUL`.

- [x] **3. TDD de la cadena de pruebas unitarias**
  Crear `app/src/test/java/com/futbolencasa/tv/SetupSanityTest.kt` con la prueba de ejemplo JUnit 4.
  *Hecho cuando*: `.\gradlew.bat testDebugUnitTest` finaliza con `BUILD SUCCESSFUL` y 1 test ejecutado en verde.

- [x] **4. Recursos base y seguridad de red**
  Crear `strings.xml`, `colors.xml`, `themes.xml` y `network_security_config.xml` en `app/src/main/res/`.
  *Hecho cuando*: los 4 archivos existen con los valores exactos definidos en el plan.

- [x] **5. Icono adaptativo y banner de TV**
  Crear `ic_launcher_foreground.xml`, `ic_launcher.xml` y `tools/generate-banner.ps1`, y ejecutar el script para generar `app/src/main/res/drawable-xhdpi/banner.png`.
  *Hecho cuando*: `banner.png` existe y tiene dimensiones `320x180`.

- [x] **6. Manifiesto, layout y `MainActivity`**
  Crear `AndroidManifest.xml`, `activity_main.xml` y `MainActivity.kt` con pantalla completa inmersiva y orientación horizontal.
  *Hecho cuando*: `.\gradlew.bat assembleDebug` genera `app/build/outputs/apk/debug/app-debug.apk`.

- [x] **7. Verificación automática de lint y manifiesto empaquetado**
  Ejecutar `.\gradlew.bat lintDebug` y validar el APK con `aapt2.exe dump badging` y `aapt2.exe dump xmltree --file AndroidManifest.xml`.
  *Hecho cuando*: `lintDebug` termina con 0 errores y `aapt2` confirma RF-01, RF-02, RF-05, RF-06, RF-07 y RF-09.

- [x] **8. Verificación manual en Fire TV o emulador Android TV**
  Guiar al usuario en la instalación (`adb install -r` o Downloader/USB) y prueba en TV 1080p con mando a distancia.
  *Hecho cuando*: el usuario confirma RF-01..RF-04 y los casos límite (reinstalación y arranque sin red).

- [x] **9. Documentación y cierre de la spec**
  Crear `CHANGELOG.md` (`## [0.1.0] - Setup inicial`), actualizar `docs/roadmap.md` (`001-setup-inicial` → `Completado`), `specs/001-setup-inicial/spec.md` (`completado`) y `MEMORY.md`.
  *Hecho cuando*: los 4 archivos reflejan el cierre de la spec `001`.
