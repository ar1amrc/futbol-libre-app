# AGENTS.md — Fútbol en Casa
Aplicación Android personal para Fire TV Stick 4K Plus (Fire OS 8 / Android 11) que envuelve la web de Fútbol Libre en un visor `WebView` a pantalla completa manejable con el mando a distancia y con bloqueo de anuncios.

## Stack y Estructura
- **Tecnologías**: Kotlin, Android SDK nativo (`minSdk 28` / `targetSdk 35`), `WebView` del sistema, AndroidX básico, JUnit, Gradle (Kotlin DSL).
- **Estructura**:
  - `app/` — módulo principal Android (`app/src/main/java/...` código fuente, `app/src/test/` pruebas unitarias JUnit).
  - `specs/` — especificaciones SDD (`specs/NNN-nombre/spec.md`, `plan.md`, `tasks.md`).
  - `docs/constitution.md` — principios técnicos y reglas no negociables (fuente de verdad).
  - `docs/roadmap.md` — fases del proyecto e índice ordenado de futuras specs.
  - `docs/architecture.md` y `docs/adr/` — arquitectura, modelo de datos y decisiones técnicas.
  - `docs/deployment.md` y `docs/security.md` — operación CI/CD, despliegues y controles AppSec.

## Comandos
- **Instalación**: `.\gradlew.bat --version` (Android Studio aporta el Android SDK y JDK).
- **Tests**: `.\gradlew.bat testDebugUnitTest`
- **Linter / Build**: `.\gradlew.bat lintDebug` / `.\gradlew.bat assembleDebug` (APK generado en `app/build/outputs/apk/debug/`).
- **Deploy / Sideload**: `adb connect <IP_FIRE_TV>:5555` y `adb install -r app/build/outputs/apk/debug/app-debug.apk` (o transferir el APK mediante Downloader / USB).

## Arquitectura Multiagente (2 Niveles)

### Nivel 1 — Orquestador Global (por defecto)
- **`@master`** (`.agents/agents/master.md`, `primary`): Punto de entrada principal para todo el ciclo de vida del proyecto (inicio, arquitectura, features SDD, bugs, refactors, seguridad, documentación y CI/CD/deploy). Delega directamente en los subagentes especializados.

### Nivel 2 — Coordinador SDD Rápido (solo invocación explícita)
- **`@coordinator`** (`.agents/agents/coordinator.md`, `primary`): Coordinador ligero acotado únicamente al ciclo interno SDD de una funcionalidad (`@planner` → `@implementer` → `@reviewer`).
- **Regla estricta**: `@coordinator` **NUNCA** se invoca de forma automática ni desde `@master`. Solo actúa cuando el usuario lo invoca explícitamente (`@coordinator`).

### Subagentes Especializados (`mode: subagent`)
| Subagente | Archivo | Responsabilidad |
| :--- | :--- | :--- |
| `@analyst` | `.agents/agents/analyst.md` | Entrevista inicial, definición/delegación de stack, `constitution.md`, `roadmap.md`, `AGENTS.md` y `MEMORY.md`. |
| `@architect` | `.agents/agents/architect.md` | Arquitectura, modelo de datos, contratos de API, migraciones y ADRs (`docs/architecture.md`). |
| `@planner` | `.agents/agents/planner.md` | Especificaciones SDD en EARS (`spec.md`), planes técnicos (`plan.md`) y tareas (`tasks.md`). |
| `@implementer` | `.agents/agents/implementer.md` | Implementación de código tarea a tarea aplicando TDD estricto. |
| `@qa` | `.agents/agents/qa.md` | Matriz de pruebas, tests automatizados en `tests/`, regresión y reproducción de bugs. |
| `@reviewer` | `.agents/agents/reviewer.md` | Auditoría de specs, calidad de código, adherencia a `constitution.md` y verificación UI vía MCP. |
| `@security` | `.agents/agents/security.md` | Auditoría AppSec (OWASP, auth, secretos, dependencias, CI/CD) con poder de veto en críticos/altos. |
| `@documenter` | `.agents/agents/documenter.md` | Mantenimiento de `README.md`, `CHANGELOG.md`, guías en `docs/` y sincronización de `docs/roadmap.md`. |
| `@devops` | `.agents/agents/devops.md` | Pipelines CI/CD, Docker, `.env.example`, `docs/deployment.md` y despliegues con gate humano. |

## Workflows disponibles (`.agents/workflows/`)
- `/init-project` — Arranca el proyecto con `@analyst`.
- `/sdd-clarify` — Crea una spec SDD en `specs/NNN-nombre/` eliminando ambigüedades con `@planner`.
- `/feature` — Planifica una funcionalidad rápida antes de tocar código.
- `/sdd-validate` — Valida una spec implementada con `@reviewer`.
- `/security-audit` — Lanza una auditoría AppSec con `@security`.
- `/docs-sync` — Sincroniza documentación y estado del roadmap con `@documenter`.
- `/setup-cicd` — Configura CI/CD, Docker y `docs/deployment.md` con `@devops`.
- `/deploy` — Prepara y ejecuta un despliegue seguro con gate humano mediante `@devops`.

## Convenciones y Flujo SDD
- Código e identificadores en inglés; textos de interfaz, specs y documentación en español.
- Todo desarrollo de funcionalidad sigue SDD guiado por `docs/constitution.md` y `docs/roadmap.md`.
- Verificar siempre los cambios visuales en emulador Android TV (1080p) o en el Fire TV real, navegando solo con D-pad.
- Al cerrar una spec y marcarla como `Completado` en `docs/roadmap.md`, comprobar `git status` (sin secretos ni keystores), crear commit descriptivo y subir los cambios al repositorio de GitHub (`git push`).

## Memoria y Límites
- Al empezar, lee `MEMORY.md` para conocer el estado actual y las decisiones tomadas.
- ✅ Siempre: actualizar `MEMORY.md` (máximo ~50 líneas) al terminar cada tarea o fase relevante, y hacer commit + `git push` a GitHub al cerrar cada spec completada en `docs/roadmap.md` (verificando antes que no haya secretos ni keystores).
- ❌ Nunca: escribir código de producción sin una spec aprobada, guardar secretos en el repositorio ni desplegar a producción sin aprobación explícita.
