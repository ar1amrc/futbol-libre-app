# Operación CI/CD y Releases — Fútbol en Casa

Esta guía explica cómo funcionan la integración continua (`CI`), las publicaciones en GitHub Releases (`Release APK`) y la configuración segura de la firma digital.

## 1. Flujos Automáticos (GitHub Actions)

| Flujo | Archivo | Cuándo se ejecuta | Qué produce | Permisos |
| :--- | :--- | :--- | :--- | :--- |
| **CI** | [.github/workflows/ci.yml](../.github/workflows/ci.yml) | Cada `push` o `pull_request` hacia `main` (y manual) | Tests JUnit, `lintDebug` y artefacto `futbol-en-casa-debug` (14 días) | `contents: read` |
| **Release APK** | [.github/workflows/release.yml](../.github/workflows/release.yml) | Etiquetas `vX.Y.Z` o disparo manual indicando la etiqueta | Tests, `lintDebug`, APK `release` firmado y verificado + GitHub Release | `contents: write` |

El flujo de **CI** no requiere ningún secreto de firma. El flujo de **Release APK** sí exige los 4 secretos del repositorio y falla inmediatamente antes de publicar si falta alguno o si la etiqueta no coincide con `versionName` en `app/build.gradle.kts`.

## 2. Configurar los GitHub Secrets de Firma

Ve en GitHub a tu repositorio → **Settings → Secrets and variables → Actions → New repository secret** y crea estos 4 secretos con los mismos datos de tu `keystore.properties` local:

| Secreto | Valor a introducir |
| :--- | :--- |
| `KEYSTORE_BASE64` | Contenido del keystore `.jks` codificado en Base64 (ver comando abajo) |
| `KEYSTORE_PASSWORD` | Valor de `storePassword` en tu `keystore.properties` |
| `KEY_ALIAS` | Valor de `keyAlias` (`futbolencasa`) |
| `KEY_PASSWORD` | Valor de `keyPassword` en tu `keystore.properties` |

Para copiar `KEYSTORE_BASE64` al portapapeles de Windows sin imprimir ningún dato sensible en la consola:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes('C:\Users\Usuario\.android\futbol-en-casa-release.jks')) | Set-Clipboard
```

Luego pega (`Ctrl+V`) directamente en el campo **Secret** de `KEYSTORE_BASE64` en GitHub.

## 3. Cómo Publicar una Nueva Versión

1. Actualiza `versionCode` (entero incremental) y `versionName` (`"X.Y.Z"`) en `app/build.gradle.kts`.
2. Añade la sección `## [X.Y.Z] - YYYY-MM-DD — Título` en `CHANGELOG.md`.
3. Haz commit y sube los cambios a `main`.
4. Crea y sube la etiqueta coincidente con `versionName`:
   ```powershell
   git tag vX.Y.Z
   git push origin vX.Y.Z
   ```
   También puedes lanzar el workflow **Release APK** manualmente desde la pestaña **Actions** en GitHub indicando la etiqueta `vX.Y.Z` (sobre el commit que ya contenga esa `versionName`).

## 4. Contrato de Activos e Integridad (base para Spec `009`)

Cada Release publicada en GitHub adjunta siempre dos archivos con nombre predecible:
- `futbol-en-casa-vX.Y.Z.apk` — APK `release` firmado con tu clave y verificado con `apksigner`.
- `SHA256SUMS.txt` — suma criptográfica `SHA-256` del APK publicado.

Para verificar localmente un APK descargado desde GitHub Releases:

```powershell
Get-FileHash .\futbol-en-casa-vX.Y.Z.apk -Algorithm SHA256
```

## 5. Compilación Local (sin depender de GitHub Actions)

La compilación y firma en tu PC sigue funcionando exactamente igual mediante `keystore.properties` en la raíz (ignorado por Git):

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleRelease
```
