# MEMORY.md — Fútbol en Casa
Memoria dinámica entre sesiones. Máximo ~50 líneas: resume o elimina lo que ya no aporte.

## Estado actual
- Fase: Fase 3 en curso — Spec `013-ventanas-mismo-dominio-y-espejos` (`v1.2.0`, `versionCode = 8`) completada y subida a `main` (`specs/001..013` completadas).
- Últimas releases publicadas en GitHub: `1.0.0` (`a5bf21f`, tag `v1.0.0`), `1.1.0` (`758f376`, tag `v1.1.0`).
- Incluye además mejoras locales de WARP (`WarpTunnelController`, `WireGuardConfigCodec` sin IPv6 muerta), `TvLayoutStyleScript`, ampliación de `ad_blocklist.txt` y logs `BuildConfig.DEBUG`.

## Decisiones (y por qué)
- **Enfoque WebView envoltorio**: abre la web a pantalla completa con mando y bloqueo; se descartó app con UI propia + scraping por fragilidad.
- **Stack Kotlin nativo sin Leanback ni Compose for TV**: Android SDK (`minSdk 28` / `targetSdk 35`), `core-ktx` y JUnit; descartado AppCompat/Leanback/Compose por dependencias.
- **Arquitectura en capas**: `ui`/`web`/`data`/`domain` con `domain` en Kotlin puro sin `android.*`; paquete `com.futbolencasa.tv`; ADRs `001`-`003` aceptados.
- **Dispositivo y distribución**: Fire TV Stick 4K Plus (Fire OS 8 / Android 11), instalación personal por APK sideload, sin tiendas.
- **Bloqueo (003)**: silencioso sin avisos + interruptor temporal en menú rápido `☰` (siempre activo al iniciar).
- **Cursor (004)**: opcional, arranca desactivado; alternable desde menú `☰` y atajo `⏩`; auto-ocultación tras 5 s y en vídeo a pantalla completa.
- **Pantalla completa auto (005)**: activada al arrancar + interruptor y `"Pantalla completa ahora"` en `☰`; Atrás sale a la página del partido con protección anti-bucle.
- **Direcciones (006)**: 3 predefinidas + personalizadas editables desde "Direcciones y ajustes" en `☰`; recuerda última activa entre sesiones (fallback a principal) y botón "Probar otra dirección" en pantalla de error.
- **UX del visor (002)**: doble Atrás (2 s) para salir, menú rápido en `☰` + recarga directa en `⏪`, versión de escritorio y pantalla siempre encendida.
- **Cierre de specs y GitHub**: al cerrar cada spec y marcarla `Completado` en `docs/roadmap.md`, verificar `git status` (sin secretos/keystores) y subir commit + `git push` a GitHub.

## Aprendizajes y errores a evitar
- En este PC no hay `java` ni `gradle` en `PATH`: usar `$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'; .\gradlew.bat ...`; versiones fijadas AGP `8.13.2` / Kotlin `2.0.21` / Gradle `8.13`.
- Gradle desde el agente necesita ejecutarse fuera del sandbox (lock de `~/.gradle` y descarga de dependencias).
- Amazon WebView en Fire TV (`NoPunchingSurfaceView` en `z=-2`): mantener ventana, contenedor y `WebView` transparentes, sin `LAYER_TYPE_HARDWARE`, y fijar `scrollTo(0,0)` + alineación de `SurfaceView` en pantalla completa.
- Verificar que el Fire TV ejecuta Fire OS (Android) y no Vega OS (Linux sin soporte APK).
- En Fire OS 8 el launcher ignora `android:banner` en apps instaladas por sideload y centra `android:icon` en la tarjeta; mantener igualmente `banner.png` (`320×180`) para Android TV / Google TV.
- El repositorio `ar1amrc/futbol-libre-app` es público para permitir consultas sin token a GitHub Releases desde el Fire TV (sin secretos ni keystores en historial).

## Próximos pasos
- Aplicar fixes pendientes sobre `v1.2.0` (optimización de conmutación/reconexión WARP en `WarpTunnelController` y ajustes solicitados por el usuario) antes de etiquetar y publicar nueva release en GitHub.
