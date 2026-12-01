# Plan Técnico — Spec 012: Túnel WireGuard (Cloudflare WARP) Integrado

## 1. Resumen Técnico
Esta especificación integra un túnel **WireGuard** oficial (`com.wireguard.android:tunnel:1.0.20260102` + `coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")`) directamente dentro de **Fútbol en Casa** (`versionCode = 7`, `versionName = "1.1.0"`):

- **Lógica pura en `domain/` (Kotlin puro, cero `android.*`, `org.json.*` ni `com.wireguard.*`, 100 % TDD JUnit 4)**:
  - `domain/model/WarpProfile.kt`: modelos puros para credenciales WARP (`WarpProfile`, `WarpProfileSource`, `WarpTunnelState`).
  - `domain/WireGuardConfigCodec.kt`: validación estricta de claves WireGuard Base64 (32 bytes), endpoints Anycast/personalizados (`host:puerto`), direcciones CIDR, parser `.conf`, generador de texto `.conf` con `IncludedApplications = <package>` para *split-tunneling* estricto y rotación de endpoint en caliente.
- **Red, criptografía y backend VPN en `data/`**:
  - `data/WarpRepository.kt`: persistencia defensiva (`try/catch`) en `SharedPreferences` (`futbol_en_casa_prefs`, `MODE_PRIVATE`, `allowBackup="false"`) de credenciales y último estado (`warp_enabled_pref`), sin loguear nunca claves privadas.
  - `data/WarpRegistrationClient.kt`: genera un `KeyPair` Curve25519 local, registra únicamente la clave pública por HTTPS `POST` en `https://api.cloudflareclient.com/v0a{XXX}/reg`, parsea la respuesta y devuelve un `WarpProfile` apuntando a `162.159.192.1:2408` (IP Anycast directa sin depender de DNS).
  - `data/WarpTunnelController.kt`: singleton compartido sobre `GoBackend` + `ExecutorService` de un hilo y notificaciones en `mainHandler`, encapsulando `connect`, `disconnect`, `disconnectOnAppExit` y sincronización de estado.
- **UI TV, manifiesto y documentación**:
  - `ui/WarpSettingsActivity.kt` + `res/layout/activity_warp_settings.xml`: pantalla dedicada `"Túnel WARP (VPN)"` 100 % navegable con D-pad (`paddingHorizontal="40dp"`), presets Anycast (`2408`, `500`, `1701`, `4500`, `162.159.193.1:2408`, `engage.cloudflareclient.com:2408`), endpoint personalizado, `"Generar credenciales WARP"`, `"Importar perfil (.conf)"` y `"Borrar credenciales"`.
  - Acceso desde `"Direcciones y ajustes"` (`SettingsActivity`), interruptor en el menú rápido `☰` + `"Activar túnel WARP"` en `errorOverlay` + auto-reconexión al abrir si se dejó activado + apagado limpio al salir en `MainActivity`.
  - Actualización de `docs/constitution.md` y creación de `docs/adr/004-tunel-wireguard-warp.md` autorizando esta única librería externa oficial.

---

## 2. Arquitectura y Cambios por Archivo

### Documentación de arquitectura y Build/Manifest

1. **`docs/adr/004-tunel-wireguard-warp.md`** *(nuevo)* y **`docs/constitution.md`**:
   - Autorizar la única dependencia externa `com.wireguard.android:tunnel:1.0.20260102` (junto con `desugar_jdk_libs`) para resolver los bloqueos por IP de operadoras con *split-tunneling* exclusivo de `com.futbolencasa.tv` y dejar constancia en la constitución.

2. **`app/build.gradle.kts`** y **`app/src/main/AndroidManifest.xml`**:
   - Subir a `versionCode = 7` y `versionName = "1.1.0"`.
   - Habilitar `isCoreLibraryDesugaringEnabled = true` y añadir:
     - `implementation("com.wireguard.android:tunnel:1.0.20260102")`
     - `coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")`
   - Añadir permisos `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE` y `FOREGROUND_SERVICE_SPECIAL_USE`.
   - Registrar `.ui.WarpSettingsActivity` (`exported="false"`, `sensorLandscape`, `adjustResize|stateHidden`) y declarar `<service android:name="com.wireguard.android.backend.GoBackend$VpnService" android:permission="android.permission.BIND_VPN_SERVICE" android:exported="false" android:foregroundServiceType="specialUse" ...>` con `xmlns:tools` para compatibilidad con Android 14/15 (`targetSdk 35`).

---

### Capa `domain/` (Kotlin puro, cero `android.*`, `org.json.*` ni `com.wireguard.*`)

3. **`app/src/main/java/com/futbolencasa/tv/domain/model/WarpProfile.kt`** *(nuevo)*:
   - `enum class WarpProfileSource { AUTO_REGISTERED, IMPORTED }`
   - `enum class WarpTunnelState { DISCONNECTED, CONNECTING, CONNECTED, ERROR }`
   - `data class WarpProfile(val privateKey: String, val addressV4: String, val addressV6: String? = null, val dnsServers: List<String> = listOf("1.1.1.1", "1.0.0.1"), val mtu: Int = 1280, val peerPublicKey: String, val allowedIps: List<String> = listOf("0.0.0.0/0"), val endpoint: String, val source: WarpProfileSource)`

4. **`app/src/main/java/com/futbolencasa/tv/domain/WireGuardConfigCodec.kt`** *(nuevo)*:
   - Constantes: `DEFAULT_ENDPOINT = "162.159.192.1:2408"`, `PRESET_ENDPOINTS`, `CLOUDFLARE_WARP_PUBLIC_KEY = "bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo="`, `DEFAULT_MTU = 1280`, `DEFAULT_DNS`, `DEFAULT_ALLOWED_IPS`.
   - `enum class WarpConfigError { EMPTY, INVALID_PRIVATE_KEY, MISSING_ADDRESS, INVALID_ADDRESS, INVALID_PUBLIC_KEY, INVALID_ENDPOINT, INVALID_MTU }`
   - `sealed class WarpConfigParseResult` (`Success(val profile: WarpProfile)` / `Failure(val error: WarpConfigError)`)
   - Funciones puras:
     - `isValidWireGuardKey(raw: String?): Boolean` (Base64 estándar de 44 caracteres decodificando exactamente 32 bytes).
     - `normalizeEndpoint(raw: String?): String?` (valida `host:puerto` IPv4 o hostname válido con puerto `1..65535`).
     - `parseConf(rawConf: String?, source: WarpProfileSource = WarpProfileSource.IMPORTED): WarpConfigParseResult` (parseo de `[Interface]` / `[Peer]`, ignorando comentarios `#`/`;`, validando claves/CIDR/endpoint y rellenando defaults seguros en opcionales).
     - `renderWireGuardConfig(profile: WarpProfile, includedPackageName: String): String` (construye `.conf` completo incluyendo `IncludedApplications = $includedPackageName` para *split-tunneling*).
     - `withUpdatedEndpoint(profile: WarpProfile, rawEndpoint: String?): WarpConfigParseResult`.

---

### Capa `data/`

5. **`app/src/main/java/com/futbolencasa/tv/data/WarpRepository.kt`** *(nuevo)*:
   - Envuelve lecturas/escrituras en `SharedPreferences` (`futbol_en_casa_prefs`) con `try/catch`:
     - `getProfile(): WarpProfile?`, `saveProfile(profile)`, `updateEndpoint(rawEndpoint)`, `clearProfile()`, `isAutoConnectEnabled()`, `setAutoConnectEnabled(enabled)`.

6. **`app/src/main/java/com/futbolencasa/tv/data/WarpRegistrationClient.kt`** *(nuevo)*:
   - Genera `KeyPair()` local, envía `POST` HTTPS a `https://api.cloudflareclient.com/v0a{XXX}/reg` con timeouts acotados (`10 s` / `12 s`), parsea `config.interface.addresses.v4` / `v6` y `config.peers[0].public_key`, valida mediante `WireGuardConfigCodec` y devuelve `WarpRegistrationResult` (`Success(profile)` / `Failure`).

7. **`app/src/main/java/com/futbolencasa/tv/data/WarpTunnelController.kt`** *(nuevo)*:
   - Singleton compartido sobre `GoBackend` + `Tunnel("futbolencasa_warp")` + `ExecutorService` de un hilo:
     - `getState()`, `getActiveEndpoint()`, `addListener(...)`, `removeListener(...)`, `syncStateFromBackend(context)`.
     - `connect(context, profile, onComplete)`: verifica `VpnService.prepare(context) == null`, renderiza `.conf` con `includedPackageName = context.packageName` vía `WireGuardConfigCodec.renderWireGuardConfig(...)`, parsea con `Config.parse(...)` y ejecuta `backend.setState(tunnel, Tunnel.State.UP, config)`.
     - `disconnect(context, onComplete)` y `disconnectOnAppExit(context)`.

---

### Capa `ui/` y `res/`

8. **`app/src/main/res/values/strings.xml`**, **`activity_warp_settings.xml`** *(nuevo)* y **`ui/WarpSettingsActivity.kt`** *(nuevo)*:
   - Pantalla `"Túnel WARP (VPN)"` 100 % navegable con D-pad (`paddingHorizontal="40dp"`), botones Conectar/Desconectar, presets Anycast, modal endpoint personalizado, `"Generar credenciales WARP"`, modal `"Importar perfil (.conf)"` y confirmación `"Borrar credenciales"`.
   - Gestiona `VpnService.prepare` mediante `startActivityForResult(...)` y reconecta automáticamente si el usuario cambia el endpoint mientras el túnel está activo.

9. **`app/src/main/res/layout/activity_settings.xml`** y **`ui/SettingsActivity.kt`**:
   - Añadir botón `"Túnel WARP"` (`warpSettingsButton`) en la fila 2 de acciones de `"Direcciones y ajustes"`, enlazando foco D-pad completo con la fila superior y el listado de espejos.

10. **`app/src/main/res/layout/activity_main.xml`** y **`ui/MainActivity.kt`**:
    - Añadir `menuWarpButton` en `quickMenuOverlay` (compactando altura `42dp` / margen `6dp` para caber cómodamente en `540dp`) y `errorWarpButton` en `errorOverlay`.
    - Integrar `WarpRepository`, `WarpRegistrationClient`, `WarpTunnelController` y gestión de `VpnService.prepare` con `REQ_VPN_PERMISSION`: auto-registro en 1 clic si faltan credenciales, recarga automática de la web al cambiar estado del túnel, reconexión al iniciar si `isAutoConnectEnabled()` y permiso concedido, y apagado limpio del túnel al salir (`isFinishing` en `onDestroy`).

---

## 3. Estrategia TDD y Verificación
1. **Pruebas JUnit 4 (`app/src/test/java/com/futbolencasa/tv/domain/WireGuardConfigCodecTest.kt`)**:
   - Validación de claves Base64 de 32 bytes (válidas vs longitudes incorrectas o caracteres inválidos).
   - Normalización de endpoints (IPv4+puerto, hostname+puerto, puertos `0`/`65536`/vacíos).
   - Parseo de `.conf` completo (estilo WARP con IPv4+IPv6, comentarios `#`/`;`, defaults de DNS/MTU/AllowedIPs y rechazo exacto por campo inválido).
   - Generación `renderWireGuardConfig` verificando `IncludedApplications = com.futbolencasa.tv` y actualización de endpoint.
2. **Pureza y compilación**:
   - Confirmar 0 `import android.`, `org.json.` ni `com.wireguard.` en `domain/`.
   - Ejecutar `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleRelease` y verificar firma `apksigner`.
3. **Verificación manual en Fire TV Stick 4K Plus real**:
   - Probar diálogo de permiso VPN del sistema, activación WARP en 1 clic desde `☰`, rotación de endpoint/puerto en `"Túnel WARP (VPN)"`, importación de `.conf`, verificación de IP Cloudflare en el visor (`WebView`) sin afectar a otras apps (*split-tunneling*), reconexión al abrir la app y desconexión al salir.

---

## 4. Riesgos y Mitigaciones
- **Conflicto de fusión de manifiesto con el AAR de WireGuard (`GoBackend$VpnService`)**: mitigado añadiendo `xmlns:tools` y `tools:replace` si AGP detecta conflicto de atributos (`exported` / `foregroundServiceType`).
- **Cambios o límite temporal en `api.cloudflareclient.com` durante el auto-registro**: mitigado ofreciendo el importador manual de `.conf` y rotación independiente de endpoint/puerto en `"Túnel WARP (VPN)"`.
- **Exposición accidental de claves privadas**: mitigado manteniendo las claves fuera de Git/logs y guardándolas únicamente en `SharedPreferences` `MODE_PRIVATE` con `allowBackup="false"`.
