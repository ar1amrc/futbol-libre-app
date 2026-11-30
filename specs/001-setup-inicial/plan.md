# Plan Técnico — Spec 001: Configuración Inicial del Proyecto

## 1. Resumen
Crear la estructura base instalable y compilable de la aplicación Android **Fútbol en Casa** (`com.futbolencasa.tv`) orientada a Fire TV Stick 4K Plus (Fire OS 8 / Android 11, compatible desde Android 9), con pantalla provisional en español a pantalla completa, icono adaptativo y banner de TV, seguridad de red HTTPS y cadena de pruebas unitarias JUnit 4 operativa.

## 2. Entorno Detectado en el PC
Verificado sobre la máquina de desarrollo Windows:
- **Android SDK**: `C:\Users\Usuario\AppData\Local\Android\Sdk` (`ANDROID_HOME` definido).
- **Plataformas instaladas**: `android-34`, `android-35`.
- **Build-Tools instalados**: `34.0.0`, `35.0.0`.
- **Android Studio**: `C:\Program Files\Android\Android Studio` con JBR OpenJDK `21.0.10` (`C:\Program Files\Android\Android Studio\jbr\bin\java.exe`).
- **Variables y PATH**: ni `java` ni `gradle` están en el `PATH`, y `JAVA_HOME` no está definido globalmente.
- **Caché local de Gradle**: distribución `gradle-8.13-bin` en `~/.gradle/wrapper/dists/` y plugin AGP `8.13.2` y Kotlin `2.0.21` (`kotlin-stdlib`) ya presentes parcialmente en caché.
- **Herramientas adicionales**: `adb.exe` en `platform-tools` y Android CLI (`android.exe`) disponibles.
- **Control de versiones**: la carpeta del proyecto aún no es un repositorio Git.

## 3. Decisiones Técnicas

| Decisión | Elección | Alternativa descartada y motivo |
| :--- | :--- | :--- |
| Gradle Wrapper | Gradle `8.13` generado desde la distribución ya cacheada en el PC | Instalar Gradle globalmente en el sistema (añade dependencia de entorno manual) |
| AGP y Kotlin | AGP `8.13.2` + `org.jetbrains.kotlin.android` `2.0.21` | AGP 9 / Kotlin 2.2 (no cacheados localmente y mayor riesgo de incompatibilidad) |
| JDK y bytecode objetivo | Ejecutar Gradle con `JAVA_HOME` apuntando al JBR de Android Studio (JDK 21), compilando con Java/Kotlin `JVM_17` | `jvmToolchain(17)` (obligaría a descargar un JDK 17 adicional) |
| Gestión de versiones | Versiones declaradas directamente en los `build.gradle.kts` | Catálogo `libs.versions.toml` (sobrecarga innecesaria para 2 dependencias) |
| UI y dependencias | `MainActivity` extiende `android.app.Activity` con `androidx.core:core-ktx:1.13.1` (para `WindowInsetsControllerCompat`) + `junit:junit:4.13.2` | `AppCompatActivity` / Material / Leanback / Compose for TV (dependencias innecesarias según constitución) |
| Tema visual | `@android:style/Theme.DeviceDefault.NoActionBar` con fondo `#0B3D20` y `android:windowFullscreen="true"` | Tema AppCompat (requeriría añadir `androidx.appcompat`) |
| Icono y banner TV | Icono adaptativo vectorial en `mipmap-anydpi/ic_launcher.xml` (`minSdk 28 >= 26`); banner PNG `320x180` en `drawable-xhdpi/banner.png` generado con `tools/generate-banner.ps1` (`System.Drawing`) | Banner vectorial XML (no permite renderizar el texto `"Fútbol en Casa"`) ni PNGs por densidad de icono |
| Botón Atrás (RF-04) | Comportamiento por defecto de `Activity` (finaliza la actividad) | Sobrescribir `onBackPressed` / dispatcher innecesariamente |
| Ruta del SDK | Usar `ANDROID_HOME`; si Gradle no lo detecta, crear `local.properties` (ignorado en `.gitignore`) con `sdk.dir=C\:\\Users\\Usuario\\AppData\\Local\\Android\\Sdk` | Versionar `local.properties` (contiene rutas locales de máquina) |

## 4. Archivos Afectados

- **Eliminar**: carpeta raíz plantilla `tests/` (los tests pasan a `app/src/test/`).
- **Crear en raíz**:
  - `.gitignore`
  - `gradle.properties`
  - `settings.gradle.kts`
  - `build.gradle.kts`
  - `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties` (generados por Gradle Wrapper)
  - `tools/generate-banner.ps1`
  - `CHANGELOG.md` (al cierre de la spec)
- **Crear en `app/`**:
  - `app/build.gradle.kts`
  - `app/proguard-rules.pro`
  - `app/src/main/AndroidManifest.xml`
  - `app/src/main/java/com/futbolencasa/tv/ui/MainActivity.kt`
  - `app/src/main/res/layout/activity_main.xml`
  - `app/src/main/res/values/strings.xml`
  - `app/src/main/res/values/colors.xml`
  - `app/src/main/res/values/themes.xml`
  - `app/src/main/res/xml/network_security_config.xml`
  - `app/src/main/res/mipmap-anydpi/ic_launcher.xml`
  - `app/src/main/res/drawable/ic_launcher_foreground.xml`
  - `app/src/main/res/drawable-xhdpi/banner.png`
  - `app/src/test/java/com/futbolencasa/tv/SetupSanityTest.kt`

## 5. Contenido Clave de Referencia

### `settings.gradle.kts`
```kotlin
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "FutbolEnCasa"
include(":app")
```

### `build.gradle.kts` (raíz)
```kotlin
plugins {
    id("com.android.application") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
}
```

### `app/build.gradle.kts`
```kotlin
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.futbolencasa.tv"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.futbolencasa.tv"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    testImplementation("junit:junit:4.13.2")
}
```

### `gradle.properties` y `.gitignore`
- `gradle.properties`: `org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8`, `android.useAndroidX=true`, `android.nonTransitiveRClass=true`, `kotlin.code.style=official`.
- `.gitignore`: `.gradle/`, `build/`, `local.properties`, `.idea/`, `*.iml`, `.kotlin/`, `captures/`, `.cxx/`, `*.jks`, `*.keystore`, `keystore.properties`.

### `AndroidManifest.xml` y `network_security_config.xml`
- Permiso único: `<uses-permission android:name="android.permission.INTERNET" />`.
- Features TV: `android.software.leanback` (`required="false"`), `android.hardware.touchscreen` (`required="false"`).
- `<application>`: `allowBackup="false"`, `banner="@drawable/banner"`, `icon="@mipmap/ic_launcher"`, `label="@string/app_name"`, `networkSecurityConfig="@xml/network_security_config"`, `usesCleartextTraffic="false"`, `theme="@style/Theme.FutbolEnCasa"`.
- `<activity android:name=".ui.MainActivity">`: `exported="true"`, `screenOrientation="sensorLandscape"`, `configChanges="keyboard|keyboardHidden|navigation|orientation|screenLayout|screenSize|smallestScreenSize|uiMode"`, intent-filter con `MAIN`, `LAUNCHER` y `LEANBACK_LAUNCHER`.
- `network_security_config.xml`: `<base-config cleartextTrafficPermitted="false"><trust-anchors><certificates src="system"/></trust-anchors></base-config>`.

### Recursos, Layout y `MainActivity`
- `strings.xml`: `app_name` = `"Fútbol en Casa"`, `preparing_viewer` = `"Preparando el visor…"`.
- `colors.xml`: `background` `#0B3D20`, `text_primary` `#FFFFFF`, `ic_launcher_background` `#0B7A3B`.
- `activity_main.xml`: `LinearLayout` vertical centrado con fondo `@color/background`, `TextView` `@string/app_name` (`48sp` negrita) y `TextView` `@string/preparing_viewer` (`32sp`), ambos en `@color/text_primary`.
- `MainActivity.kt`: `setContentView(R.layout.activity_main)` y función privada `hideSystemBars()` usando `WindowCompat.setDecorFitsSystemWindows(window, false)` y `WindowInsetsControllerCompat(window, window.decorView)` (`hide(WindowInsetsCompat.Type.systemBars())`, `systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`), invocada en `onCreate` y `onWindowFocusChanged(hasFocus = true)`.

### Icono, Banner y Prueba de Ejemplo
- `ic_launcher_foreground.xml` (vector `108dp x 108dp`): círculo blanco `M54,26a28,28 0,1 1,0 56a28,28 0,1 1,0 -56z` y pentágono `#1A1A1A` `M54,44L63.5,50.9L59.9,62.1L48.1,62.1L44.5,50.9Z`.
- `ic_launcher.xml`: `<adaptive-icon>` con fondo `@color/ic_launcher_background` y primer plano `@drawable/ic_launcher_foreground`.
- `tools/generate-banner.ps1`: usa `System.Drawing` para crear un PNG `320x180` con fondo RGB `(11, 122, 59)`, antialias, balón blanco `(20, 50, 80, 80)` + pentágono oscuro centrado en `(60, 90)` radio `16`, y texto blanco negrita `"Segoe UI"` `28px`: `"F$([char]0x00FA)tbol"` en `(112, 52)` y `"en Casa"` en `(112, 92)`, guardado en `app/src/main/res/drawable-xhdpi/banner.png`.
- `SetupSanityTest.kt`: en paquete `com.futbolencasa.tv`, `@Test fun projectToolchainRunsUnitTests()` con `assertEquals(4, 2 + 2)` (RF-08; la lógica de dominio real se añadirá a partir de la spec `002`).

## 6. Estrategia de Pruebas y Verificación
Todos los comandos Gradle se ejecutan precedidos de `$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr';`:
1. `.\gradlew.bat --version` → confirma Gradle `8.13`.
2. `.\gradlew.bat testDebugUnitTest` → `BUILD SUCCESSFUL` con el test de ejemplo en verde (RF-08).
3. `.\gradlew.bat lintDebug` → `0` errores (RF-09; warnings aceptables).
4. `.\gradlew.bat assembleDebug` → genera `app/build/outputs/apk/debug/app-debug.apk` (RF-09).
5. `& "$env:ANDROID_HOME\build-tools\35.0.0\aapt2.exe" dump badging app/build/outputs/apk/debug/app-debug.apk` → verifica `package: name='com.futbolencasa.tv'`, `application-label:'Fútbol en Casa'`, `sdkVersion:'28'`, `targetSdkVersion:'35'`, único `uses-permission: name='android.permission.INTERNET'`, `leanback-launchable-activity` y pantalla táctil no requerida (RF-01, RF-02, RF-05, RF-07).
6. `aapt2.exe dump xmltree --file AndroidManifest.xml app/build/outputs/apk/debug/app-debug.apk` → confirma `networkSecurityConfig` y `usesCleartextTraffic=false` (RF-06).
7. **Verificación manual en Fire TV / emulador Android TV 1080p**: `adb connect <IP>:5555` + `adb install -r app/build/outputs/apk/debug/app-debug.apk`; comprobar icono/banner y nombre `"Fútbol en Casa"`, arranque en horizontal sin barras del sistema con `"Preparando el visor…"`, cierre con botón Atrás, reinstalación con `-r` y arranque sin conexión a Internet (RF-01..04 y casos límite).

## 7. Riesgos y Mitigaciones
- **Sandbox sin red y sin escritura en `~/.gradle`**: la primera compilación descargará artefactos faltantes (`core-ktx:1.13.1`, `junit:4.13.2`, plugin Kotlin `2.0.21`, dependencias de `lint`). Mitigación: ejecutar esa primera resolución/compilación fuera del sandbox con autorización del usuario.
- **Generación del wrapper desde caché**: si `gradle wrapper` fallara desde la distribución cacheada, alternativa inmediata: descomprimir el zip de `~/.gradle/wrapper/dists/gradle-8.13-bin/*/` o copiar el wrapper generado desde un proyecto plantilla de Android Studio.
