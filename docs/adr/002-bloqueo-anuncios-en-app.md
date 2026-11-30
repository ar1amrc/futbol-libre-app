# ADR 002: Bloqueo de anuncios integrado en la aplicación

- **Estado**: Aceptado

## Contexto
Las webs de retransmisiones deportivas presentan publicidad invasiva, ventanas emergentes y redirecciones automáticas hacia dominios externos o esquemas como `intent://` y `market://`, imposibles de cerrar cómodamente con un mando de TV.

## Decisión
Implementar el filtrado directamente dentro de la app combinando:
1. Lista de dominios publicitarios empaquetada en `assets/ad_blocklist.txt` con coincidencia por sufijo de dominio en `shouldInterceptRequest`.
2. Lista blanca (allowlist) de navegación para el frame principal (`shouldOverrideUrlLoading`) limitada a los dominios de los espejos configurados y sus subdominios.
3. Bloqueo de ventanas emergentes (`onCreateWindow = false`), esquemas no HTTP/HTTPS y descargas automáticas.

## Alternativas descartadas
- **Bloqueo DNS / VPN local en Android**: requiere permisos especiales de VPN, añade complejidad de red y afecta al resto del dispositivo o entra en conflicto con otras VPN.
- **Inyección de filtros cosméticos CSS/JS al estilo uBlock**: complejo de mantener y propenso a romper reproductores incrustados; se deja como posible mejora post-MVP.

## Consecuencias
- Toda la lógica de decisión vive en funciones puras (`AdBlocklist`, `RequestFilter`) fácilmente verificables con JUnit.
- Requiere mantener una lista conservadora para no bloquear por error los servidores de vídeo de los reproductores.
