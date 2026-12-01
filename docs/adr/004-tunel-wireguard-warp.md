# ADR 004: Túnel WireGuard (Cloudflare WARP) integrado

- **Estado**: Aceptado

## Contexto
En España, diversas operadoras de telecomunicaciones aplican bloqueos dinámicos por dirección IP durante retransmisiones deportivas. Un cambio de DNS no sortea bloqueos por IP, obligando hasta ahora al usuario a instalar y activar manualmente la aplicación externa de WireGuard en todo el televisor.

## Decisión
Integrar la librería oficial `com.wireguard.android:tunnel` (`1.0.20260102`, junto con `coreLibraryDesugaring`) utilizando `GoBackend` y `VpnService` con *split-tunneling* estricto (`IncludedApplications = com.futbolencasa.tv`), almacenamiento local seguro de credenciales (auto-registro gratuito en Cloudflare WARP o importación manual `.conf`) y rotación de puertos/endpoints Anycast.

## Alternativas descartadas
- **DoH / DNS privado en el visor**: insuficiente ante bloqueos por dirección IP o SNI.
- **Controlar la app externa de WireGuard**: obliga a instalar y configurar otra aplicación en cada televisor y suele capturar el tráfico de todo el sistema.
- **Proxy HTTP/SOCKS integrado**: mayor complejidad y peor compatibilidad con reproductores multimedia UDP/HLS que WireGuard nativo.

## Consecuencias
- Autoriza una única dependencia externa oficial (`com.wireguard.android:tunnel` + `desugar_jdk_libs`) documentada en [constitution.md](../constitution.md).
- El tráfico de Netflix, Prime Video y el resto del televisor queda intacto gracias a `IncludedApplications`.
- El tamaño del APK aumenta (~12–18 MB) al incluir las librerías nativas de `wireguard-go`.
