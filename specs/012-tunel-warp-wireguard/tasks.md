# Tareas — Spec 012: Túnel WireGuard (Cloudflare WARP) Integrado

- [x] **1. ADR-004, actualización constitucional y configuración Gradle/Manifiesto**
  Crear `docs/adr/004-tunel-wireguard-warp.md`, actualizar `docs/constitution.md`, añadir `com.wireguard.android:tunnel:1.0.20260102` + `coreLibraryDesugaring` en `app/build.gradle.kts` (`versionCode = 7`, `versionName = "1.1.0"`) y declarar permisos + `GoBackend$VpnService` (`specialUse`) + `.ui.WarpSettingsActivity` en `AndroidManifest.xml`.
  *Hecho cuando*: `.\gradlew.bat compileDebugKotlin` resuelve la dependencia y procesa el manifiesto sin errores.

- [x] **2. TDD — `WarpProfile` y `WireGuardConfigCodec` (`domain`, Kotlin puro)**
  Crear `WireGuardConfigCodecTest.kt` e implementar `domain/model/WarpProfile.kt` y `domain/WireGuardConfigCodec.kt` (parseo/validación `.conf`, validación de claves 32 B y endpoints, presets Anycast y generación de configuración con `IncludedApplications`) sin `import android.*`, `org.json.*` ni `com.wireguard.*`.
  *Hecho cuando*: `.\gradlew.bat testDebugUnitTest` pasa todas las pruebas nuevas y existentes en verde.

- [x] **3. Capa `data/` — `WarpRepository`, `WarpRegistrationClient` y `WarpTunnelController`**
  Implementar almacenamiento defensivo en `SharedPreferences` (`WarpRepository.kt`), auto-registro HTTPS en Cloudflare (`WarpRegistrationClient.kt`) y control de `GoBackend` con *split-tunneling* y gestión de hilos/permisos (`WarpTunnelController.kt`).
  *Hecho cuando*: `.\gradlew.bat compileDebugKotlin` compila sin errores y ninguna clave privada aparece en logs.

- [x] **4. Recursos TV y pantalla `"Túnel WARP (VPN)"` (`strings.xml`, `activity_warp_settings.xml`, `WarpSettingsActivity.kt`)**
  Añadir cadenas en español, crear `activity_warp_settings.xml` (`paddingHorizontal="40dp"`) e implementar `WarpSettingsActivity.kt` 100 % navegable con D-pad (conectar/desconectar, presets Anycast, endpoint personalizado, generar credenciales, importar `.conf` y borrar credenciales).
  *Hecho cuando*: `.\gradlew.bat compileDebugKotlin` compila sin errores y todo el flujo es navegable solo con D-pad en `960×540 dp`.

- [x] **5. Acceso desde `"Direcciones y ajustes"` (`activity_settings.xml`, `SettingsActivity.kt`)**
  Añadir el botón `"Túnel WARP"` (`warpSettingsButton`) en la fila 2 de acciones de `"Direcciones y ajustes"` abriendo `WarpSettingsActivity`, conservando enlace completo de foco D-pad.
  *Hecho cuando*: el menú de ajustes mantiene navegación fluida sin recortes visuales.

- [x] **6. Integración en `MainActivity` (`activity_main.xml`, `MainActivity.kt`)**
  Añadir interruptor `"Túnel WARP"` en `quickMenuOverlay`, botón `"Activar túnel WARP"` en `errorOverlay`, gestión de `VpnService.prepare`, auto-registro WARP en 1 clic, recarga de página al conectar/desconectar, reconexión al iniciar y desconexión limpia al salir de la app.
  *Hecho cuando*: `.\gradlew.bat assembleDebug` y `assembleRelease` compilan sin errores.

- [x] **7. Verificación automática (tests, pureza de `domain`, `lintDebug`, APKs y firma)**
  Ejecutar `testDebugUnitTest`, `lintDebug`, `assembleDebug`, `assembleRelease`, verificar firma con `apksigner` y confirmar 0 `import android.` / `org.json.` / `com.wireguard.` en `domain/`.
  *Hecho cuando*: todos los tests pasan, `lintDebug` reporta 0 errores y los dos APKs quedan verificados.

- [x] **8. Verificación manual en Fire TV real**
  Instalar el APK `release` (`1.1.0`) en el Fire TV real y comprobar con el usuario el permiso VPN, auto-registro WARP en 1 clic, interruptor en `☰` y en error, rotación de puertos, importación manual `.conf`, *split-tunneling*, reconexión automática al abrir y desconexión al salir.
  *Hecho cuando*: el usuario confirma el funcionamiento correcto en su Fire TV.

- [x] **9. Documentación, cierre de la spec y subida a GitHub (`git push`)**
  Actualizar `CHANGELOG.md` (`1.1.0`), `specs/012-tunel-warp-wireguard/spec.md` (`completado`), `docs/roadmap.md` (`012` → `Completado`), `docs/architecture.md`, `README.md` y `MEMORY.md`, comprobar `git status` (sin secretos ni keystores) y hacer commit + `git push`.
  *Hecho cuando*: toda la documentación refleja el cierre de `012` y está subida en `origin/main`.
