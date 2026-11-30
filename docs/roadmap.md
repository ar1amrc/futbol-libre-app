# Roadmap del Proyecto — Fútbol en Casa

> Documento vivo de apoyo generado por `@analyst` y mantenido por `@planner` y `@documenter`. Define el orden lógico de construcción e indexa las futuras especificaciones que vivirán en `specs/`.

## Fase 0: Base y Configuración
| ID futura spec | Objetivo breve | Dependencias | Estado |
| :--- | :--- | :--- | :--- |
| `001-setup-inicial` | Estructura del proyecto Android Kotlin/Gradle, manifiesto Fire TV / Android TV con banner e icono, JUnit configurado y APK compilable | — | `Completado` |

## Fase 1: MVP Core
| ID futura spec | Objetivo breve | Dependencias | Estado |
| :--- | :--- | :--- | :--- |
| `002-visor-web-tv` | Visor `WebView` a pantalla completa cargando la agenda de hoy, navegación Atrás/recarga con el mando y manejo de errores de red | `001-setup-inicial` | `Completado` |
| `003-bloqueo-anuncios` | Bloqueo de anuncios por lista de dominios incluida, bloqueo de ventanas emergentes y bloqueo de redirecciones a dominios no permitidos | `002-visor-web-tv` | `Completado` |
| `004-cursor-mando` | Puntero virtual en pantalla controlado con las flechas D-pad del mando, con soporte para clic y desplazamiento (scroll) | `002-visor-web-tv` | `Completado` |
| `005-pantalla-completa-video` | Activación automática de pantalla completa al iniciar la reproducción de un vídeo en el visor | `002-visor-web-tv` | `Completado` |
| `006-direcciones-alternativas` | Gestión de las 3 direcciones predefinidas, menú de ajustes en TV para añadir/editar URLs, y aviso con cambio rápido si la dirección cae | `002-visor-web-tv`, `003-bloqueo-anuncios` | `Completado` |

## Fase 2: Evolución / Post-MVP
| ID futura spec | Objetivo breve | Dependencias | Estado |
| :--- | :--- | :--- | :--- |
| — | Lista de dominios de bloqueo actualizable de forma remota o manual | Fase 1 | `Aplazada` |
| — | Marcadores o canales favoritos de acceso rápido | Fase 1 | `Aplazada` |
| — | Pipeline de compilación automática (CI) de APK en GitHub Actions | Fase 1 | `Aplazada` |

## Fuera de alcance (v1)
- Publicación en Google Play Store o Amazon Appstore.
- Grabación o descarga de retransmisiones.
- Extracción directa de streams o scraping de la agenda fuera del `WebView`.
- Cuentas de usuario, inicio de sesión o sincronización en la nube.
- Interfaz o versión para dispositivos móviles táctiles.
- Compatibilidad con dispositivos **Vega OS**.
