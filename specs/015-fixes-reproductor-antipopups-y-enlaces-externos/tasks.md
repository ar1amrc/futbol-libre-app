# Tareas — Spec 015: Fixes de vídeo en negro/modales, anti-popups, auto-unmute y modal en doble intento

- [x] **T1 (TDD) — Pruebas unitarias en `domain/`**
  - Crear `ExternalWindowPromptPolicyTest.kt` cubriendo 1.er intento silencioso, 2.º intento en `<= 12 s` lanzando modal, reinicio por timeout `> 12 s`, reinicio por cambio de dominio y respeto a `dismissedHosts`.
  - Actualizar `UrlValidatorTest.kt` (`DEFAULT_HOME_URL = "https://tarjetaroja.pics/"`) y `MirrorSelectorTest.kt` (17 espejos predefinidos con `tarjetaroja.pics` Principal, `futbol-libre.cam` Alternativa 1 y `vivogol.space` Alternativa 16).
  - Ampliar `RequestFilterTest.kt` con patrones de URL publicitaria (`sub3=invoke_layer`, `/jump/next.php?r=`, `/click?trvid=`), `vivogol.space` permitido y `isEligibleExternalLinkCandidate`.

- [x] **T2 — Implementar cambios en `domain/`**
  - Actualizar `UrlValidator.kt`, `MirrorSelector.kt` (17 espejos) y `RequestFilter.kt` (`vivogol.space`, `isKnownAdUrlPattern`, `isEligibleExternalLinkCandidate`).
  - Crear `ExternalWindowPromptPolicy.kt` en Kotlin puro.

- [x] **T3 — Ampliar `ad_blocklist.txt` y crear scripts web (`FullscreenScript`, `TvLayoutStyleScript`, `AdOverlayNeutralizerScript`, `AutoUnmuteScript`)**
  - Añadir los 6 dominios pop-up reales a `assets/ad_blocklist.txt`.
  - Añadir limpieza/guardado de scroll en `FullscreenScript.kt` y transparencia de modales con vídeo en `TvLayoutStyleScript.kt`.
  - Crear `AdOverlayNeutralizerScript.kt` (capas invisibles de captura de clic) y `AutoUnmuteScript.kt` (desmuteo automático).

- [x] **T4 — Integrar en `TvWebViewClient.kt`, `MainActivity.kt` y `strings.xml`**
  - Conectar alineación recursiva de `SurfaceView` + reset/restauración de scroll en Fire TV, ejecución de `AdOverlayNeutralizerScript` y `AutoUnmuteScript`, y modal Opción A reutilizando `redirectConfirmOverlay`.

- [x] **T5 — Verificación automatizada**
  - Comprobar 0 imports prohibidos en `domain/`.
  - Ejecutar `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug` y confirmar resultado en verde.

- [x] **T6 — Verificación en Fire TV (`192.168.1.12:5555`, solo D-pad)**
  - Instalar APK debug y validar: `tarjetaroja.pics` como Principal, watchdog de `10 s` al abrir sin WARP, vídeo visible tras scroll/modal en `futbollibre.ws`/`tarjetaroja.blog`/`vivogol.space`, desmuteo manual estable y bloqueo de pop-ups rotativos, y modal Opción A en doble intento.

- [x] **T7 — Segunda ronda de fixes (watchdog de arranque, unión de blocklist, anti-popups y retirada de auto-unmute)**
  - Unir `builtIn + remote + custom` en `BlocklistManager` y `BlocklistRepository` con test JUnit; añadir `realizationnewestfangs.com` y `zoologyfibre.com` y firmas `/q3yj0q0s`, `&scrwidth=` en `RequestFilter`.
  - Retirar `AutoUnmuteScript`; reforzar `AdOverlayNeutralizerScript`, `FullscreenScript`, logs 3P `DEBUG` en `TvWebViewClient` y watchdog `10 s` + realineación fullscreen en `MainActivity`.
  - **T7b (Escaneo de espejos y bloqueo de cargadores 3P)**: limpiar los 2 espejos caídos (`futbol-libre.cam`, `futbol-libre.app/futbollibre`), añadir los 10 destinos activos (catálogo de 25 espejos), añadir los 19 cargadores detectados a `ad_blocklist.txt` y las 9 firmas genéricas en `RequestFilter.kt`.
  - **T7c (Transparencia y scroll instantáneo en modales y `/reproducir/` de `futbollibre.ws`)**: limpiar fondo en `iframe`/`body`/`html`, ajustar scroll instantáneo al abrir modal y omitir `requestFullscreen` cuando el `iframe` ya ocupa todo el viewport en Fire TV.
  - **T7d (Capas de composición y visibilidad en fullscreen Fire TV)**: eliminar `border-radius`/`box-shadow`/`clip-path`/`transform`/`overflow:hidden` en modales de vídeo, bloquear scroll del fondo mientras el modal está abierto y mantener `webView.visibility = View.VISIBLE` al entrar en fullscreen en Fire TV para no ocultar `NoPunchingSurfaceView`.

- [x] **T8 — Cierre documental y subida**
  - Actualizar `spec.md` (`completado`), `docs/constitution.md`, `docs/roadmap.md`, `CHANGELOG.md`, `README.md`, `MEMORY.md` y publicar release tras confirmación del usuario.
