# Tareas — Spec 017

- [x] Documentar `spec.md`, `plan.md` y `tasks.md` (`Estado: aprobado`).
- [x] Crear `app/src/main/assets/mirrors.txt` con las 25 URLs y `https://futbolvivo.tv/` como Principal.
- [x] Actualizar `UrlValidator.kt`, `MirrorSelector.kt`, `RequestFilter.kt` y tests existentes (`UrlValidatorTest.kt`, `MirrorSelectorTest.kt`).
- [x] Crear tests y luego implementar `MirrorCatalogManager.kt` y `MirrorHealthEvaluator.kt` (TDD estricto, 0 imports prohibidos).
- [x] Implementar `MirrorsLoader.kt`, `RemoteMirrorsClient.kt`, `MirrorHealthChecker.kt` y ampliar `MirrorRepository.kt`.
- [x] Actualizar `strings.xml`, `activity_settings.xml`, `SettingsActivity.kt` y `MainActivity.kt`.
- [x] Crear `scripts/check_mirrors.py` y `.github/workflows/update-mirrors.yml`.
- [x] Verificar imports prohibidos en `domain/`, sintaxis Python, `testDebugUnitTest`, `lintDebug` y `assembleDebug`.
- [x] Probar manualmente en Fire TV (`192.168.1.12:5555`) con mando D-pad (confirmado por el usuario: «todo correcto»).
