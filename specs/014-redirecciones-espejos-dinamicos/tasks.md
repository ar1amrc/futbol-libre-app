# Tareas — Spec 014: Redirecciones de espejos dinámicos y confirmación en el visor

- [x] **T1 (TDD) — Pruebas unitarias en `domain/`**
  - Crear `MirrorRedirectPolicyTest.kt` verificando `toRootMirrorUrl`, `shouldOfferConfirmation` (mismo sitio, espejo ya existente en catálogo, host descartado en sesión, redirección externa válida) y `shouldShowModalNow`.
  - Ampliar `RequestFilterTest.kt` verificando `decideMirrorEntryRedirect` (límite de `3` saltos, esquema HTTPS, bloqueo por `AdBlocklist`) y la gestión temporal de `sessionAllowedHosts` (`allowSessionHost`, `revokeSessionHost`, `clearSessionAllowedHosts`) en navegación principal y nuevas ventanas.

- [x] **T2 — Implementar `MirrorRedirectPolicy.kt` y ampliar `RequestFilter.kt`**
  - Crear `MirrorRedirectPolicy.kt` en Kotlin puro dentro de `domain/`.
  - Añadir `sessionAllowedHosts` y `decideMirrorEntryRedirect` en `RequestFilter.kt`.

- [x] **T3 — Seguimiento acotado de redirecciones en `TvWebViewClient.kt`**
  - Ampliar `prepareLoad(url, allowEntryRedirect)` y `shouldOverrideUrlLoading` para aceptar hasta 3 saltos iniciales seguros y registrar el host destino en `sessionAllowedHosts`.
  - Notificar `onMirrorRedirectLoaded(originUrl, finalUrl)` en `onPageFinished` cuando la redirección concluya sin error.

- [x] **T4 — Modal TV tras 3 segundos en `activity_main.xml`, `strings.xml` y `MainActivity.kt`**
  - Añadir el layout del modal (`redirectConfirmOverlay`) con las 3 opciones (**Agregar a direcciones**, **Bloquear**, **Cerrar**) y su cableado completo con D-pad en `MainActivity.kt`.
  - Conectar las acciones de guardar dirección personalizada, añadir a lista de bloqueo (y salir de la página) o cerrar manteniendo la sesión actual.

- [x] **T5 — Verificación automatizada**
  - Comprobar 0 imports prohibidos en `domain/`.
  - Ejecutar `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug` y confirmar todo en verde.

- [x] **T6 — Verificación en Fire TV (`192.168.1.11:5555`, solo D-pad)**
  - Instalar APK debug en Fire TV y probar `https://futbollibregd.net/` → `https://futbollibrelat.net/`, verificando la espera de 3 segundos, las 3 acciones del modal y la navegación dentro de la web redirigida.

- [x] **T7 — Cierre documental y subida**
  - Marcar `specs/014-redirecciones-espejos-dinamicos/spec.md` como `completado`, actualizar `docs/roadmap.md`, `CHANGELOG.md`, `README.md` y `MEMORY.md`, y hacer commit + `git push`.
