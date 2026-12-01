# Spec 012: Túnel WireGuard (Cloudflare WARP) Integrado

1. **Estado**: `completado`

2. **Contexto y Objetivo**:
   En España, distintas operadoras de telecomunicaciones aplican bloqueos dinámicos por dirección IP durante las retransmisiones en directo que un simple cambio de DNS no puede esquivar, impidiendo cargar la agenda o el reproductor de vídeo salvo que el tráfico pase por un túnel cifrado como **Cloudflare WARP / WireGuard**. Hasta ahora, el usuario necesitaba abrir e instalar aparte la app externa de WireGuard y activar el túnel para todo el dispositivo.

   Esta especificación integra un túnel **WireGuard** oficial (`com.wireguard.android:tunnel` sobre `VpnService`) compatible con **Cloudflare WARP** directamente dentro de **Fútbol en Casa**, con *split-tunneling* exclusivo para la aplicación, memoria del último estado entre sesiones, auto-registro gratuito WARP en 1 clic, importación manual de perfiles `.conf` y rotación de endpoints/puertos Anycast — sin almacenar jamás claves privadas en el repositorio. *(Nota arquitectónica: esta especificación autorizará la única dependencia externa oficial `com.wireguard.android:tunnel` + `coreLibraryDesugaring`, documentada mediante ADR-004 y actualización explícita de `docs/constitution.md` al aprobar el plan técnico.)*

3. **Usuarios e Historias de Usuario**:
   - **Usuario principal en Fire TV / Android TV**: *"Como usuario en España quiero activar un túnel WARP integrado desde el menú rápido `☰` (o la pantalla de error) sin instalar otra app ni desviar el tráfico de Netflix o Prime Video."*
   - **Usuario con perfil propio o puerto bloqueado**: *"Como usuario quiero poder cambiar rápidamente el puerto o endpoint de Cloudflare WARP si mi operadora bloquea el `2408`, o pegar mi propio perfil `.conf` de WireGuard almacenado solo localmente en el televisor."*

4. **Requisitos Funcionales**:
   - **RF-01**: El sistema DEBERÁ incluir un interruptor en el menú rápido `☰` (`"Túnel WARP: Desactivado"`, `"Túnel WARP: Conectando…"`, `"Túnel WARP: Conectado"`) que permita activar o desactivar el túnel VPN integrado y recargue la página activa al completarse el cambio de estado.
   - **RF-02**: MIENTRAS el túnel esté activo, el sistema DEBERÁ enrutar exclusivamente el tráfico de **Fútbol en Casa** (`com.futbolencasa.tv`) mediante *split-tunneling* nativo de `VpnService` (`includeApplication`) con `MTU = 1280`, DNS `1.1.1.1, 1.0.0.1` y `AllowedIPs = 0.0.0.0/0`, sin capturar el tráfico del resto de aplicaciones del televisor.
   - **RF-03**: El sistema DEBERÁ recordar el último estado del túnel (`activado` o `desactivado`) en almacenamiento local: CUANDO se inicie la aplicación habiéndose dejado activado y exista permiso VPN concedido, DEBERÁ reconectar automáticamente en segundo plano; CUANDO el usuario salga de la aplicación, DEBERÁ desconectar limpiamente el túnel activo.
   - **RF-04**: CUANDO el usuario solicite activar el túnel sin tener concedido el permiso VPN del sistema (`VpnService.prepare`), el sistema DEBERÁ lanzar el diálogo oficial de autorización de Android / Fire OS; SI el usuario lo acepta, ENTONCES DEBERÁ iniciar la conexión automáticamente; SI el usuario lo rechaza, ENTONCES DEBERÁ mantener el túnel desactivado y mostrar un aviso claro en español.
   - **RF-05**: CUANDO el usuario active el túnel sin tener credenciales guardadas o pulse `"Generar credenciales WARP"`, el sistema DEBERÁ generar localmente un par de claves Curve25519 único en el dispositivo, enviar exclusivamente la clave pública por HTTPS a `https://api.cloudflareclient.com/v0aXXX/reg`, validar la respuesta y guardar localmente las credenciales WARP resultantes.
   - **RF-06**: CUANDO el usuario acceda a `"Direcciones y ajustes"`, el sistema DEBERÁ ofrecer acceso a la pantalla `"Túnel WARP (VPN)"` 100 % navegable con D-pad donde se muestre estado actual, origen de credenciales y endpoint activo, junto a controles para: Conectar/Desconectar, elegir endpoint/puerto entre presets Anycast (`162.159.192.1:2408`, `:500`, `:1701`, `:4500`, `162.159.193.1:2408`, `engage.cloudflareclient.com:2408`) o introducir un endpoint personalizado `host:puerto`, `"Generar credenciales WARP"`, `"Importar perfil (.conf)"` y `"Borrar credenciales"` (con confirmación).
   - **RF-07**: CUANDO el usuario pegue o importe un perfil WireGuard `.conf`, el sistema DEBERÁ validar estrictamente en `domain/` la `PrivateKey` (Base64 de 32 bytes), `Address` CIDR válida, `PublicKey` del `[Peer]` (Base64 de 32 bytes) y `Endpoint` `host:puerto` válido, aplicando valores seguros por defecto (`MTU = 1280`, `DNS = 1.1.1.1, 1.0.0.1`, `AllowedIPs = 0.0.0.0/0`) si faltan campos opcionales; SI el formato es inválido, ENTONCES DEBERÁ rechazar el guardado con un mensaje de error claro en español sin alterar las credenciales vigentes.
   - **RF-08**: CUANDO el usuario cambie el endpoint/puerto o importe un perfil nuevo mientras el túnel está conectado, el sistema DEBERÁ guardar la nueva configuración y reconectar automáticamente el túnel con el nuevo destino sin requerir reiniciar la aplicación.
   - **RF-09**: SI falla el auto-registro en Cloudflare, falla el arranque del túnel o cae la conexión VPN, ENTONCES el sistema DEBERÁ limpiar el estado transitorio conservando intactas las credenciales válidas existentes y mostrar un aviso claro en español; además, MIENTRAS la pantalla de error de carga esté visible y el túnel esté desactivado, DEBERÁ ofrecer el botón `"Activar túnel WARP"`.
   - **RF-10**: El sistema DEBERÁ almacenar las credenciales privadas exclusivamente en local (`SharedPreferences` en `MODE_PRIVATE` con `allowBackup="false"`), sin incluir jamás claves privadas en código fuente, repositorio Git ni registros (*logs*), ni transmitir nunca la clave privada fuera del dispositivo.
   - **RF-11**: Toda la lógica pura (parseo y validación de perfiles `.conf`, validación de claves Base64, catálogo y validación de endpoints, generación de configuración WireGuard y máquina de estados del túnel) DEBERÁ residir en `domain/` sin dependencias de `android.*` ni `org.json.*` y quedar cubierta por pruebas unitarias JUnit 4 en verde.

5. **Requisitos No Funcionales**:
   - **Usabilidad TV**: pantallas y diálogos 100 % navegables con D-pad en 1080p (`960×540 dp`) respetando márgenes seguros frente a *overscan* (`≥ 40dp` horizontales).
   - **Compatibilidad de sistema**: compatibilidad con **Fire OS 8 (Android 11)** y **Android TV / Google TV 9–15** (`minSdk 28`, `targetSdk 35`), declarando `GoBackend$VpnService` con `BIND_VPN_SERVICE`, `FOREGROUND_SERVICE` y `foregroundServiceType="specialUse"`.
   - **Impacto de empaquetado**: tamaño de APK ampliado (~12–18 MB) debido a las librerías nativas oficiales de `wireguard-go`; documentado en `docs/constitution.md` y `docs/adr/004-tunel-wireguard-warp.md`.
   - **Seguridad defensiva**: conexiones a Cloudflare estrictamente HTTPS con timeouts acotados, validación de respuestas antes de persistir, y sin exposición de secretos en el repositorio.

6. **Casos Límite y Fuera de Alcance**:
   - **Casos límite**:
     - Otra app VPN activa en el televisor: al activar el túnel integrado, Android revoca la anterior y muestra el diálogo de permiso si procede.
     - Permiso VPN revocado manualmente desde ajustes de Android: al abrir la app, falla silenciosamente el arranque automático, limpia el estado y permite reactivarlo pidiendo el permiso de nuevo.
     - Operadora española bloqueando el puerto UDP `2408`: el usuario cambia en dos toques al puerto `:500`, `:1701` o `:4500` desde `"Túnel WARP (VPN)"`.
     - La API gratuita de registro de Cloudflare devuelve error o límite temporal: el usuario puede pegar manualmente su archivo `.conf` existente desde `"Importar perfil (.conf)"`.
     - El usuario sale de la app mediante Doble Atrás o menú `Salir`: el túnel se detiene al instante para no dejar un servicio VPN huérfano en segundo plano.
   - **Fuera de alcance**:
     - Modo VPN global para todo el televisor (se limita estrictamente a *split-tunneling* para Fútbol en Casa).
     - Soporte de protocolos distintos a WireGuard (OpenVPN, Shadowsocks, proxies SOCKS5/HTTP externos).
     - Cuentas de pago **WARP+** o túneles corporativos **Cloudflare Zero Trust**.
     - Servidor web local en el televisor para subir archivos `.conf` desde el móvil.

7. **Dudas Abiertas**:
   - Ninguna. Decisiones acordadas con el usuario: recordar último estado y desconectar al salir, auto-registro gratuito WARP en 1 clic + selector de endpoint/puerto + importación manual `.conf`, *split-tunneling* exclusivo para Fútbol en Casa y prohibición estricta de subir claves personales a GitHub.
