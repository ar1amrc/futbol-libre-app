# Constitución Técnica del Proyecto — Fútbol en Casa

## 1. Visión y Aviso Legal
**Fútbol en Casa** es una aplicación Android personal (uso propio, instalada mediante sideload de APK) diseñada para **Fire TV Stick 4K Plus (Fire OS 8 / Android 11)**. Envuelve la web de Fútbol Libre en un visor a pantalla completa manejable cómodamente con el mando a distancia, eliminando anuncios, ventanas emergentes y redirecciones no deseadas.

> **Aviso legal:** La aplicación no aloja, almacena, indexa ni redistribuye contenido audiovisual; actúa únicamente como un navegador dedicado que carga la web configurada. Es una herramienta de uso exclusivamente personal y no se publicará en tiendas de aplicaciones.

## 2. Alcance del MVP
1. **Visor web a pantalla completa (`WebView`)**: abre directamente la agenda de partidos de hoy al iniciar la app.
2. **Control con el mando a distancia**: botón *Atrás* navega por el historial (con salida controlada) y botón dedicado de recarga de página.
3. **Puntero virtual con D-pad**: cursor en pantalla desplazable con las flechas del mando, capaz de hacer clic y scroll sobre reproductores web.
4. **Pantalla completa automática**: detección y activación automática de pantalla completa al iniciarse la reproducción de vídeo.
5. **Bloqueo de anuncios y redirecciones**: lista de dominios publicitarios incluida en la app, bloqueo de ventanas emergentes (`pop-ups`) y bloqueo de navegación a dominios fuera de los permitidos.
6. **Direcciones alternativas**: lista predefinida de espejos y menú de ajustes en la TV para añadir, editar o seleccionar direcciones, con aviso y cambio rápido si la dirección activa falla.

### Direcciones predefinidas
- **Principal:** `https://tarjetaroja.pics/`
- **Alternativa 1:** `https://tarjetaroja.loan/`
- **Alternativa 2:** `https://futbolvivo.tv/`
- **Alternativa 3:** `https://futbolalvivo.com/`
- **Alternativa 4:** `https://futbollibregd.net/`
- **Alternativa 5:** `https://futbollibre.ws/`
- **Alternativa 6:** `https://librefutbol.com.es/`
- **Alternativa 7:** `https://tarjetarojaonline.club/`
- **Alternativa 8:** `https://tarjetaroja.blog/`
- **Alternativa 9:** `https://pirlotv.la/home.php`
- **Alternativa 10:** `https://pirlotvonline.co/`
- **Alternativa 11:** `https://pirlotvonine.net/`
- **Alternativa 12:** `https://www.pirlotvlive.click/`
- **Alternativa 13:** `https://www.pirlotvweb.online/`
- **Alternativa 14:** `https://rojadirectaenvivotv.uno/`
- **Alternativa 15:** `https://rojadirectatv.direct/`
- **Alternativa 16:** `https://www.rojadirectatv.city/`
- **Alternativa 17:** `https://www.rojadirectatvlive.click/`
- **Alternativa 18:** `https://rojadirectaya.com/`
- **Alternativa 19:** `https://www.rojadirectv.co/`
- **Alternativa 20:** `https://www.rojadirectv.sbs/`
- **Alternativa 21:** `https://pelotas.pro/`
- **Alternativa 22:** `https://pelotalibretv.my/`
- **Alternativa 23:** `https://vivogoal.space/`
- **Alternativa 24:** `https://vivogol.space/`

## 3. Fuera de Alcance (v1)
- Publicación en Google Play Store o Amazon Appstore.
- Grabación o descarga de partidos o vídeos.
- Extracción directa de streams o scraping de la agenda fuera del `WebView`.
- Cuentas de usuario, autenticación o sincronización en la nube.
- Versión adaptada a teléfonos móviles o tablets táctiles.
- Soporte para dispositivos con **Vega OS** (sistema Linux propietario de Amazon incompatible con APKs Android).

## 4. Stack Tecnológico Confirmado
- **Lenguaje**: Kotlin.
- **Plataforma y Build**: Android SDK nativo con Gradle (Kotlin DSL), `minSdk = 28` (Android 9), `compileSdk = 35` y `targetSdk = 35` (Android 15).
- **Motor web**: `android.webkit.WebView` del sistema (en Fire OS utiliza Amazon WebView basado en Chromium).
- **UI y dependencias**: AndroidX básico únicamente (`core-ktx`) y la librería oficial de túnel WireGuard (`com.wireguard.android:tunnel` + `coreLibraryDesugaring`, autorizada mediante [ADR-004](adr/004-tunel-wireguard-warp.md) para sortear bloqueos por IP con *split-tunneling*). Se descartan Leanback, Compose for TV y librerías de terceros no esenciales.
- **Persistencia local**: `SharedPreferences` para las direcciones y ajustes del visor.
- **Testing**: JUnit para pruebas unitarias de toda la lógica pura.
- **Compilación y firma**: compilación local con Android Studio / CLI de Android (`.\gradlew.bat assembleDebug` y `assembleRelease`). El keystore de firma reside fuera del repositorio.

## 5. Principios Técnicos y Arquitectura
1. **Simplicidad ante todo**: No añadir dependencias ni librerías externas si la plataforma nativa de Android resuelve el problema de forma limpia.
2. **Nada se implementa sin spec**: Ningún archivo de código fuente se modifica sin una especificación en `specs/` revisada y aprobada.
3. **Separación estricta de responsabilidades**: La lógica pura (filtro de anuncios/dominios, validación y normalización de URLs, selección de dirección alternativa, cálculo/mapeo de teclas y cursor) debe residir en clases Kotlin puras sin dependencias del framework Android (`android.*`), recibiendo dependencias o estado como parámetros para ser testeable con JUnit. Las `Activity` y el `WebView` actúan únicamente como capa fina de presentación.
4. **Tests obligatorios (TDD)**: Toda función de lógica pura debe tener pruebas unitarias automatizadas con JUnit antes de dar la tarea por terminada.
5. **Preparación para TV en el manifiesto**: Configurar `android.software.leanback` (`required="false"`), `android.hardware.touchscreen` (`required="false"`), categoría `LEANBACK_LAUNCHER` y banner de TV (`320x180`).

## 6. Seguridad Defensiva (OWASP)
- **Solo HTTPS**: Forzar navegación segura por HTTPS y rechazar tráfico en texto claro salvo validación explícita en desarrollo.
- **Sin puente JS expuesto**: Prohibido exponer `@JavascriptInterface` a webs de terceros cargadas en el `WebView`.
- **Bloqueo de esquemas y descargas peligrosas**: Interceptar y bloquear esquemas ajenos a HTTP/HTTPS (`intent://`, `market://`, `javascript:`, `file://`) así como descargas automáticas de archivos o APKs.
- **Validación y persistencia segura**: Validar y sanear cualquier URL introducida desde el menú de ajustes; envolver toda lectura y escritura en `SharedPreferences` con bloques `try/catch`; evitar inyección de HTML/JS sin sanitizar.
- **Sin secretos en el repositorio**: No almacenar keystores, contraseñas ni tokens en el control de versiones.

## 7. Reglas No Negociables
- Ningún código de producción se escribe sin una spec aprobada en `specs/`.
- Toda lógica pura debe contar con tests unitarios en verde antes de cerrar la tarea.
- Toda funcionalidad visual debe verificarse navegando exclusivamente con D-pad en emulador de Android TV (1080p) o en el Fire TV real antes de dar la spec por completada.
