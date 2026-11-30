# Plan Técnico — Spec 007: Nuevo Icono y Banner TV

## 1. Resumen Técnico
Esta especificación actualiza los activos gráficos de marca de **Fútbol en Casa** a partir del archivo maestro `docs/assets/nuevo-icono.webp` (`1024×1024` px, balón clásico sobre fondo azul petróleo `#215B70` → `#174658`), generando de forma reproducible tanto los recursos del icono adaptativo en todas las densidades como el banner horizontal de Android TV / Fire TV (`320×180` px), sin añadir librerías externas ni alterar la lógica de negocio.

---

## 2. Activos y Archivos Afectados

1. **`tools/generate-assets.py`** *(nuevo; sustituye a `tools/generate-banner.ps1`)*:
   - Script en Python 3 + Pillow que toma `docs/assets/nuevo-icono.webp`:
     - Detecta el círculo exacto del balón y lo recorta con una máscara circular supermuestreada (anti-aliased) sobre fondo transparente para evitar halos o bordes dentados.
     - Genera los foregrounds del icono adaptativo en formato WebP sin pérdida en las cinco densidades estándar (`mipmap-mdpi` `108×108`, `mipmap-hdpi` `162×162`, `mipmap-xhdpi` `216×216`, `mipmap-xxhdpi` `324×324`, `mipmap-xxxhdpi` `432×432`), escalando el balón a `~59 %` del lienzo para que quede holgadamente dentro de la zona segura (`66/108 dp`) bajo máscaras cuadradas, redondeadas, *squircle* o circulares.
     - Genera `app/src/main/res/drawable-xhdpi/banner.png` (`320×180` px) renderizando a `4×` (`1280×720` px) y reescalando con `LANCZOS`: degradado radial azul petróleo coherente con el icono (`#215B70` → `#174658`), el balón centrado verticalmente a la izquierda y el texto `"Fútbol\nen Casa"` en blanco negrita (`Segoe UI Bold`) con sombra sutil a la derecha.

2. **`app/src/main/res/drawable/ic_launcher_background.xml`** *(nuevo)* y **`app/src/main/res/values/colors.xml`**:
   - Actualizar `@color/ic_launcher_background` a `#174658` y añadir `ic_launcher_background.xml` con un degradado radial vectorizado (`#215B70` en el centro → `#174658` en el exterior) fiel a la imagen original.

3. **`app/src/main/res/mipmap-anydpi/ic_launcher.xml`**:
   - Actualizar `<background android:drawable="@drawable/ic_launcher_background" />` y `<foreground android:drawable="@mipmap/ic_launcher_foreground" />`.
   - Añadir además los iconos heredados `ic_launcher.webp` en las densidades estándar (`48`, `72`, `96`, `144`, `192` px) si fuera necesario o mantener `mipmap-anydpi` (compatible con `minSdk = 28`, donde todos los dispositivos ya soportan iconos adaptativos; los heredados pueden omitirse salvo que `lint` los pida).

4. **Limpieza de activos provisionales**:
   - Eliminar `app/src/main/res/drawable/ic_launcher_foreground.xml` (antiguo icono provisional verde/negro).
   - Eliminar `tools/generate-banner.ps1` (reemplazado por `tools/generate-assets.py`).

5. **`app/build.gradle.kts`**:
   - Actualizar `versionCode = 2` y `versionName = "0.7.0"` para que al reinstalar el APK sobre la `0.6.0` el Fire TV invalide la caché del lanzador y muestre inmediatamente los nuevos icono y banner.

---

## 3. Estrategia de Verificación
1. **Inspección visual de activos**: comprobar mediante lectura visual `banner.png`, `ic_launcher_foreground.webp` (`xxxhdpi`) y vistas previas compuestas (cuadrada y circular) que no hay halos, cortes ni texto ilegible.
2. **Validación de dimensiones y peso**: verificar que cada archivo cumple exactamente sus dimensiones (`320×180` px para el banner y `108/162/216/324/432` px para los `mipmap-*`).
3. **Compilación y tests**: ejecutar `$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'; .\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleRelease` (0 fallos en tests, 0 errores en lint, firma release válida).
4. **Verificación visual en Fire TV**: instalar el APK por ADB y confirmar en la pantalla principal y en la lista de aplicaciones que el nuevo icono y el banner lucen nítidos y bien encuadrados.
5. **Cierre y subida a GitHub**: actualizar documentación (`0.7.0`), marcar `007-nuevo-icono` como `Completado` en `docs/roadmap.md`, comprobar `git status` (sin secretos ni keystores) y hacer commit + `git push`.

---

## 4. Riesgos y Mitigaciones
- **Caché de lanzador en Fire OS 8**: si se instala con el mismo `versionCode = 1`, Fire OS puede conservar el icono/banner anterior. Mitigación: subir a `versionCode = 2` (`0.7.0`).
- **Halos al recortar el balón del fondo**: Mitigación: detección radial del borde exterior del balón combinada con el mismo degradado `#215B70` → `#174658` de fondo en icono y banner.
- **Errores o advertencias de `lintDebug`**: Mitigación: generar las 5 densidades (`mdpi`..`xxxhdpi`) para que Android Resource Manager disponga de todos los tamaños sin reescalados innecesarios.
