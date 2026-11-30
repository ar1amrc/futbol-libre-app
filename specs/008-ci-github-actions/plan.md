# Plan Técnico — Spec 008: Compilación Automática (CI) y Publicación de Releases en GitHub

## 1. Resumen Técnico
Esta especificación implementa dos flujos de trabajo en GitHub Actions con separación estricta de privilegios y sin afectar la compilación ni la firma local del proyecto:

- **Integración Continua (`.github/workflows/ci.yml`)**: con permisos de solo lectura (`contents: read`), valida cada `push` a `main` y cada *pull request* ejecutando `testDebugUnitTest`, `lintDebug` y `assembleDebug`, y publica el APK de depuración como artefacto descargable temporal.
- **Publicación de Releases (`.github/workflows/release.yml`)**: se dispara con etiquetas `v*` o disparo manual (`workflow_dispatch` con etiqueta `vX.Y.Z`), valida el formato semántico de la etiqueta frente a `versionName` en `app/build.gradle.kts`, exige los 4 secretos cifrados de firma, ejecuta tests + `lint` + `assembleRelease`, verifica criptográficamente el APK con `apksigner`, publica `futbol-en-casa-vX.Y.Z.apk` junto con `SHA256SUMS.txt` y notas de versión en GitHub Releases, y limpia el keystore temporal en todo caso (`if: always()`).
- **Documentación operativa (`docs/deployment.md`)**: guía práctica en español con los pasos para exportar el keystore local a GitHub Secrets sin exponer contraseñas, lanzar publicaciones y comprobar la integridad `SHA-256`.

---

## 2. Arquitectura y Cambios por Archivo

1. **`gradlew` (permiso ejecutable en índice Git)**:
   - Actualmente figura como `100644` en Git desde Windows. Se ejecutará `git update-index --chmod=+x gradlew` (`100755`) para que funcione directamente en corredores Linux (`ubuntu-latest`), manteniendo además `chmod +x gradlew` dentro de los workflows como respaldo.

2. **`.github/workflows/ci.yml`** *(nuevo)*:
   - Disparadores: `push` en `branches: [main]`, `pull_request` hacia `branches: [main]` y `workflow_dispatch`.
   - Permisos mínimos: `permissions: contents: read`.
   - `concurrency` agrupada por flujo y referencia para cancelar ejecuciones obsoletas en la misma rama o PR.
   - Entorno: `ubuntu-latest`, `actions/checkout@v4`, `actions/setup-java@v4` (`distribution: temurin`, `java-version: 17`) y `gradle/actions/setup-gradle@v4` (caché oficial de Gradle).
   - Ejecución: `./gradlew testDebugUnitTest lintDebug assembleDebug --no-daemon`.
   - Artefactos (`actions/upload-artifact@v4`):
     - `futbol-en-casa-debug`: `app/build/outputs/apk/debug/app-debug.apk` (retención 14 días).
     - `lint-report-debug` (`if: failure()`): `app/build/reports/lint-results-debug.html` (retención 7 días) para diagnóstico rápido ante errores.
   - Sin dependencia alguna de secretos de firma (pasa siempre en PRs y bifurcaciones).

3. **`.github/workflows/release.yml`** *(nuevo)*:
   - Disparadores: `push` de etiquetas `v*` y `workflow_dispatch` con entrada obligatoria `tag` (descripción y ejemplo `v0.8.0`).
   - Permisos: `permissions: contents: read` a nivel global y `contents: write` acotado al job de compilación/publicación.
   - Flujo paso a paso en Bash estricto (`set -euo pipefail`) pasando entradas y secretos únicamente mediante variables `env:` entrecomilladas:
     1. Resolver `RELEASE_TAG` (`github.ref_name` o `inputs.tag`), validar el formato `^v[0-9]+\.[0-9]+\.[0-9]+$`, extraer `versionName` de `app/build.gradle.kts` y abortar si `"v${APP_VERSION}" != "${RELEASE_TAG}"`.
     2. Verificar que ninguno de los 4 secretos (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) esté vacío, listando los nombres faltantes sin imprimir jamás sus valores ni crear ninguna Release si falta alguno.
     3. Decodificar `KEYSTORE_BASE64` en `${RUNNER_TEMP}/futbol-en-casa-release.jks` con `chmod 600`.
     4. Ejecutar `./gradlew testDebugUnitTest lintDebug assembleRelease --no-daemon` con `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` y `KEY_PASSWORD` en el entorno (ya soportado por `app/build.gradle.kts`).
     5. Verificar existencia de `app/build/outputs/apk/release/app-release.apk` y validar firma criptográfica con `$ANDROID_HOME/build-tools/35.0.0/apksigner verify --print-certs`.
     6. Preparar `dist/futbol-en-casa-${RELEASE_TAG}.apk`, calcular `dist/SHA256SUMS.txt` con `sha256sum` y extraer la sección correspondiente de `CHANGELOG.md` (con fallback a generación automática si no existiera sección).
     7. Publicar/actualizar la GitHub Release con `gh release` (`GH_TOKEN: ${{ secrets.GITHUB_TOKEN }}`): si ya existe la etiqueta (`gh release view`), sube activos con `--clobber` y actualiza notas; si no, crea la Release (`--title "Fútbol en Casa ${RELEASE_TAG}" --target "${GITHUB_SHA}"`).
     8. Paso de limpieza con `if: always()` que elimina `${RUNNER_TEMP}/futbol-en-casa-release.jks`.

4. **`docs/deployment.md`** *(nuevo, en español)*:
   - Explica la diferencia y uso de `ci.yml` y `release.yml`.
   - Incluye el comando PowerShell para convertir `C:\Users\Usuario\.android\futbol-en-casa-release.jks` a Base64 directamente al portapapeles (`Set-Clipboard`, sin mostrarlo en pantalla) y la tabla de los 4 GitHub Secrets requeridos.
   - Detalla el procedimiento de nueva versión (`versionCode` + `versionName` + `CHANGELOG.md` + `git tag vX.Y.Z` + `git push`), la comprobación de `SHA-256` y el contrato de nombres de activos usado por la futura spec `009-auto-actualizacion-github`.

5. **`app/build.gradle.kts`**:
   - Actualizar `versionCode = 3` y `versionName = "0.8.0"`, conservando íntegra la prioridad local (`keystore.properties` → respaldo a variables `KEYSTORE_*`).

---

## 3. Estrategia de Verificación
1. **Validación estructural local**: verificar con PowerShell/Python la sintaxis YAML (`yaml.safe_load` si está disponible o validación estructural), modo `100755` de `gradlew`, coincidencia exacta de los nombres de secretos y variables esperados por `app/build.gradle.kts`, y ausencia total de credenciales en el árbol de trabajo (`git status --short`).
2. **Compilación local intacta (RF-10)**: ejecutar `$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'; .\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleRelease` y verificar firma de `app-release.apk` (`v0.8.0`).
3. **Verificación real en GitHub Actions (tarea 5)**: tras configurar los 4 secretos en el repositorio de GitHub y publicar la etiqueta `v0.8.0`, comprobar que `CI` completa en verde y `Release` publica `v0.8.0` con `futbol-en-casa-v0.8.0.apk` firmado y `SHA256SUMS.txt`.

---

## 4. Riesgos y Mitigaciones
- **`gradlew` sin permiso ejecutable en corredores Linux**: mitigado fijando el bit `+x` en Git (`100755`) y ejecutando `chmod +x gradlew` en cada workflow.
- **Compilación `release` sin firmar por error silencioso de entorno**: mitigado comprobando explícitamente los 4 secretos antes de compilar y validando el APK final con `apksigner verify`.
- **Desincronización entre etiqueta Git y versión del APK**: mitigado bloqueando cualquier publicación cuya etiqueta `vX.Y.Z` no coincida exactamente con `versionName`.
- **Re-intento de una etiqueta ya creada**: mitigado usando lógica idempotente (`gh release view` + `upload --clobber` / `create`).
