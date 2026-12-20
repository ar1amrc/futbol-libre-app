# Roadmap del Proyecto — Fútbol en Casa

> Documento vivo de apoyo generado por `@analyst` y mantenido por `@planner` y `@documenter`. Define el orden lógico de construcción e indexa las futuras especificaciones que vivirán en `specs/`.

## Fase 0: Base y Configuración
| ID futura spec | Objetivo breve | Dependencias | Estado |
| :--- | :--- | :--- | :--- |
| `001-setup-inicial` | Estructura del proyecto Android Kotlin/Gradle, manifiesto Fire TV / Android TV con banner e icono, JUnit configurado y APK compilable | — | `Completado` |

## Fase 1: MVP Core (`Completada`)
| ID futura spec | Objetivo breve | Dependencias | Estado |
| :--- | :--- | :--- | :--- |
| `002-visor-web-tv` | Visor `WebView` a pantalla completa cargando la agenda de hoy, navegación Atrás/recarga con el mando y manejo de errores de red | `001-setup-inicial` | `Completado` |
| `003-bloqueo-anuncios` | Bloqueo de anuncios por lista de dominios incluida, bloqueo de ventanas emergentes y bloqueo de redirecciones a dominios no permitidos | `002-visor-web-tv` | `Completado` |
| `004-cursor-mando` | Puntero virtual en pantalla controlado con las flechas D-pad del mando, con soporte para clic y desplazamiento (scroll) | `002-visor-web-tv` | `Completado` |
| `005-pantalla-completa-video` | Activación automática de pantalla completa al iniciar la reproducción de un vídeo en el visor | `002-visor-web-tv` | `Completado` |
| `006-direcciones-alternativas` | Gestión de las 3 direcciones predefinidas, menú de ajustes en TV para añadir/editar URLs, y aviso con cambio rápido si la dirección cae | `002-visor-web-tv`, `003-bloqueo-anuncios` | `Completado` |

## Fase 2: Evolución y Distribución (`Completada`)
| ID futura spec | Objetivo breve | Dependencias | Estado |
| :--- | :--- | :--- | :--- |
| `007-nuevo-icono` | Actualizar el icono de la app (y adaptar banner TV si aplica) usando `docs/assets/nuevo-icono.webp` | `001-setup-inicial` | `Completado` |
| `008-ci-github-actions` | Pipeline de compilación automática (CI) de APK en GitHub Actions y publicación de Releases | Fase 1 | `Completado` |
| `009-auto-actualizacion-github` | Comprobación automática de nueva versión en GitHub Releases al iniciar la app, con aviso en TV y descarga/instalación del APK | `008-ci-github-actions` | `Completado` |
| `010-lista-bloqueo-actualizable` | Lista de dominios de bloqueo actualizable de forma remota o manual desde ajustes | Fase 1, `003-bloqueo-anuncios` | `Completado` |
| `011-compatibilidad-android-tv` | Compatibilidad total con otros Android TV / Google TV y TV Boxes (mandos genéricos sin botones dedicados, `WebView` estándar y launchers TV), manteniendo Fire TV como foco principal | Fase 1 | `Completado` |

## Fase 3: Mejora constante (`En curso`)
| ID futura spec | Objetivo breve | Dependencias | Estado |
| :--- | :--- | :--- | :--- |
| `012-tunel-warp-wireguard` | Túnel WireGuard (Cloudflare WARP) integrado en la app con *split-tunneling*, auto-registro en 1 clic, importación `.conf` y rotación de puertos | `002-visor-web-tv`, `006-direcciones-alternativas` | `Completado` |
| `013-ventanas-mismo-dominio-y-espejos` | Apertura segura en el visor de nuevas ventanas del mismo dominio o espejos permitidos y catálogo ampliado de 16 direcciones con `futbol-libre.cam` como Principal | `003-bloqueo-anuncios`, `006-direcciones-alternativas` | `Completado` |
| `014-redirecciones-espejos-dinamicos` | Seguimiento seguro de redirecciones iniciales de espejos dinámicos con autorización temporal de sesión y modal TV tras 3 s para agregar, bloquear o cerrar | `003-bloqueo-anuncios`, `006-direcciones-alternativas`, `010-lista-bloqueo-actualizable` | `Completado` |
| `015-fixes-reproductor-antipopups-y-enlaces-externos` | Fixes de vídeo en modales/fullscreen Fire TV, watchdog de arranque 10 s, unión embebida+remota de blocklist, anti-popups reforzado, modal en doble intento y 25 espejos verificados con `tarjetaroja.pics` como Principal | `003-bloqueo-anuncios`, `005-pantalla-completa-video`, `006-direcciones-alternativas`, `010-lista-bloqueo-actualizable`, `014-redirecciones-espejos-dinamicos` | `Completado` |
| `016-fix-auto-actualizacion-sin-rate-limit` | Auto-actualización resiliente sin rate-limit de API GitHub mediante redirección web `/releases/latest` y cola diferida en el visor | `009-auto-actualizacion-github` | `Completado` |
| `017-espejos-remotos-y-comprobacion-automatica` | Catálogo `assets/mirrors.txt` con `futbolvivo.tv` como Principal, sincronización remota desde GitHub (24 h / manual), comprobación automática en la app con protección WARP y workflow diario `update-mirrors.yml` | `003-bloqueo-anuncios`, `006-direcciones-alternativas`, `010-lista-bloqueo-actualizable`, `012-tunel-warp-wireguard`, `014-redirecciones-espejos-dinamicos`, `016-fix-auto-actualizacion-sin-rate-limit` | `Completado` |
| — | Marcadores o canales favoritos de acceso rápido desde el menú rápido `☰` | Fase 1 | `Propuesta` |
| — | Ajuste de velocidad, tamaño y color del puntero virtual en el menú de ajustes | `004-cursor-mando` | `Propuesta` |
| — | Visor de diagnóstico en TV (dominios bloqueados recientemente y estado de red/WebView sin conectar PC) | `003-bloqueo-anuncios` | `Propuesta` |
| — | Reasignación personalizable de atajos del mando a distancia (`⏩`, `⏪`, etc.) | `002-visor-web-tv` | `Propuesta` |

## Fuera de alcance (v1)
- Publicación en Google Play Store o Amazon Appstore.
- Grabación o descarga de retransmisiones.
- Extracción directa de streams o scraping de la agenda fuera del `WebView`.
- Cuentas de usuario, inicio de sesión o sincronización en la nube.
- Interfaz o versión para dispositivos móviles táctiles.
- Compatibilidad con dispositivos **Vega OS**.
