# Tareas — Spec 008: Compilación Automática (CI) y Publicación de Releases en GitHub

- [x] **1. Permiso ejecutable de `gradlew` y versión `0.8.0`**
  Actualizar el modo de `gradlew` en Git a ejecutable (`100755`) y actualizar `versionCode = 3` y `versionName = "0.8.0"` en `app/build.gradle.kts` manteniendo intacta la firma local.
  *Hecho cuando*: `git ls-files --stage gradlew` muestra `100755` y `app/build.gradle.kts` declara `0.8.0`.

- [x] **2. Workflow de Integración Continua (`.github/workflows/ci.yml`)**
  Crear `.github/workflows/ci.yml` con permisos mínimos (`contents: read`), JDK 17, caché Gradle, ejecución de `testDebugUnitTest lintDebug assembleDebug` y subida de artefactos `app-debug.apk` y reporte de lint ante fallo.
  *Hecho cuando*: `.github/workflows/ci.yml` es YAML válido y cubre RF-01, RF-02 y RF-08 sin requerir secretos.

- [x] **3. Workflow de Publicación de Releases (`.github/workflows/release.yml`)**
  Crear `.github/workflows/release.yml` con validación de etiqueta `vX.Y.Z` frente a `versionName`, validación previa de los 4 secretos de firma, decodificación segura de `KEYSTORE_BASE64`, ejecución de `testDebugUnitTest lintDebug assembleRelease`, comprobación con `apksigner verify`, generación de `futbol-en-casa-vX.Y.Z.apk` + `SHA256SUMS.txt`, publicación idempotente en GitHub Releases y borrado garantizado (`if: always()`) del keystore temporal.
  *Hecho cuando*: `.github/workflows/release.yml` es YAML válido y cubre RF-03 a RF-08.

- [x] **4. Guía `docs/deployment.md` y verificación local completa**
  Crear `docs/deployment.md` en español con la guía de configuración de secretos en GitHub, proceso de release y verificación `SHA-256`; ejecutar `testDebugUnitTest`, `lintDebug`, `assembleDebug`, `assembleRelease` y `apksigner verify` en local.
  *Hecho cuando*: todos los checks locales pasan en verde (`RF-10`) y `git status` no expone ningún secreto ni keystore.

- [x] **5. Configuración de secretos y verificación real en GitHub Actions**
  Configurar los 4 secretos de firma en GitHub (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) siguiendo `docs/deployment.md`, subir cambios y etiqueta `v0.8.0` y confirmar con el usuario que `CI` y `Release` completan en verde publicando el APK firmado.
  *Hecho cuando*: el usuario confirma la ejecución exitosa de los workflows y la Release `v0.8.0` en GitHub.

- [x] **6. Documentación, cierre de la spec y subida final a GitHub (`git push`)**
  Actualizar `CHANGELOG.md` (`0.8.0`), `specs/008-ci-github-actions/spec.md` (`completado`), `docs/roadmap.md` (`008-ci-github-actions` → `Completado`), `README.md` y `MEMORY.md`, comprobar `git status` sin secretos y subir a `origin/main`.
  *Hecho cuando*: toda la documentación refleja el cierre de `008` y está sincronizada en GitHub.
