# Fútbol en Casa

Aplicación Android personal para **Fire TV Stick 4K Plus** que envuelve la web de Fútbol Libre en un visor a pantalla completa manejable con el mando a distancia, con puntero virtual y bloqueo de anuncios y ventanas emergentes.

> **Aviso legal:** Esta aplicación no aloja, almacena ni redistribuye contenido audiovisual; actúa únicamente como navegador dedicado para uso personal y no se publica en tiendas de aplicaciones.

## Estado del proyecto
- **Versión `1.5.0` — Fase 3 en curso** (specs `001` a `017` completadas; incluye `https://futbolvivo.tv/` como Principal en `app/src/main/assets/mirrors.txt`, sincronización remota desde GitHub cada 24 h / manual, comprobación automática de espejos con protección WARP, workflow diario `update-mirrors.yml`, túnel WireGuard/WARP con *split-tunneling*, fixes de vídeo en modales/fullscreen Fire TV, watchdog de arranque, bloqueo anti-popups reforzado, auto-actualización resiliente sin límite de API GitHub y compatibilidad Fire TV / Android TV / Google TV).

## Requisitos
- **En PC**: Android Studio con Android SDK 35 y JDK 17+.
- **En TV**: Fire TV (**Fire OS 7 u 8**) y Android TV / Google TV / TV Boxes (**Android 9+**). *No compatible con dispositivos Vega OS.*

## Comandos principales (Windows)
- **Ejecutar pruebas unitarias**: `.\gradlew.bat testDebugUnitTest`
- **Comprobar lint**: `.\gradlew.bat lintDebug`
- **Generar APK de depuración**: `.\gradlew.bat assembleDebug` (salida en `app/build/outputs/apk/debug/app-debug.apk`)
- **Instalar por ADB en Fire TV**:
  ```powershell
  adb connect <IP_FIRE_TV>:5555
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  ```
  También puedes transferir el APK al Fire TV mediante USB o la app **Downloader**.

## Preparar el Fire TV para instalar el APK
1. Ve a **Ajustes → Mi Fire TV → Acerca de**.
2. Selecciona el nombre de tu Fire TV y pulsa el botón **Seleccionar (OK)** **7 veces** seguidas hasta activar las opciones de desarrollador.
3. Vuelve atrás, entra en **Opciones para desarrolladores** y activa **Depuración ADB** (si instalas por red) y/o **Instalar aplicaciones desconocidas** para **Downloader**.

## Documentación
- [Constitución técnica y alcance](docs/constitution.md)
- [Roadmap del proyecto](docs/roadmap.md)
- [Arquitectura y decisiones (ADRs)](docs/architecture.md)
- [Operación CI/CD y Releases](docs/deployment.md)
- [Changelog](CHANGELOG.md)
