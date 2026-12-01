# Spec 011: Compatibilidad con Android TV / Google TV y TV Boxes

1. **Estado**: `completado`

2. **Contexto y Objetivo**:
   **Fútbol en Casa** nació optimizada para Fire TV Stick 4K Plus (Fire OS 8 / `Amazon WebView`), cuyo mando incluye botones dedicados (`☰` Menú, `⏪` Rebobinar, `⏩` Avance rápido) y cuyo motor web renderiza el vídeo sobre un `NoPunchingSurfaceView` en `z = -2` que requiere fondo transparente. Sin embargo, en otros dispositivos **Android TV, Google TV y TV Boxes** (Chromecast con Google TV, Nvidia Shield, Xiaomi Mi Box/Stick, Smart TV Sony/TCL/Philips/Hisense y TV Boxes AOSP) cambian tres aspectos críticos:
   - Muchos mandos solo ofrecen **D-pad, OK y Atrás** (carecen de botón `☰`, `⏪` o `⏩`), o utilizan teclas estándar distintas (`Info`, `Ajustes`, `Guía`, `ESC`, `F5` o teclas de color).
   - `Android System WebView` (Chromium estándar) no usa `NoPunchingSurfaceView`: una ventana o contenedor transparente puede dejar ver el fondo o launcher del sistema detrás del vídeo/página o provocar parpadeos al entrar en pantalla completa.
   - Algunos TV Boxes y televisores aplican *overscan* (~5 %), muestran *User-Agent* con el token `; wv)`, tienen pantallas de ajustes distintas para orígenes desconocidos o muestran textos pensados solo para Fire TV.

   Esta especificación garantiza una experiencia completa y homogénea en todo **Android TV / Google TV / TV Box**, manteniendo **Fire TV Stick 4K Plus** como dispositivo principal sin ninguna regresión.

3. **Usuarios e Historias de Usuario**:
   - **Usuario en Google TV / Android TV con mando minimalista**: *"Como usuario de un mando sin botón de menú ni multimedia, quiero poder abrir el menú rápido manteniendo pulsado Atrás y manejar toda la app con D-pad, OK y Atrás."*
   - **Usuario en Smart TV o TV Box genérico**: *"Como usuario de Android TV o TV Box, quiero que el vídeo a pantalla completa, los atajos del mando (`Info`, `ESC`, `F5`, colores), el icono/banner en el launcher y las actualizaciones funcionen sin recortes ni fallos gráficos."*
   - **Propietario en Fire TV Stick 4K Plus**: *"Como usuario de Fire TV, quiero conservar exactamente la fluidez, transparencia de `NoPunchingSurfaceView` y atajos `☰` / `⏪` / `⏩` actuales sin regresiones."*

4. **Requisitos Funcionales**:
   - **RF-01**: CUANDO el usuario mantenga pulsado el botón `Atrás` (o equivalente) durante al menos `600 ms` mientras el menú rápido y los modales de actualización estén cerrados, el sistema DEBERÁ abrir el menú rápido de inmediato sin ejecutar navegación atrás, salida de pantalla completa ni aviso de salida de la aplicación.
   - **RF-02**: CUANDO el usuario suelte el botón `Atrás` antes de `600 ms` (pulsación corta) sin haberse disparado la pulsación larga, el sistema DEBERÁ ejecutar el comportamiento estándar vigente (cerrar el menú rápido, salir de pantalla completa de vídeo, retroceder en el historial web o aplicar doble pulsación en `2 s` para salir de la aplicación); SI ya se abrió el menú rápido mediante pulsación larga, ENTONCES soltar `Atrás` NO DEBERÁ cerrar el menú ni ejecutar ninguna acción adicional.
   - **RF-03**: El sistema DEBERÁ reconocer las teclas equivalentes habituales de mandos Android TV, Google TV, Smart TV y TV Boxes genéricos:
     - **Menú rápido**: `KEYCODE_MENU`, `KEYCODE_INFO`, `KEYCODE_SETTINGS`, `KEYCODE_GUIDE`, `KEYCODE_BOOKMARK`, `KEYCODE_BUTTON_START` y `KEYCODE_BUTTON_X`.
     - **Atrás**: `KEYCODE_BACK`, `KEYCODE_ESCAPE` y `KEYCODE_BUTTON_B`.
     - **Aceptar / Clic**: `KEYCODE_DPAD_CENTER`, `KEYCODE_ENTER`, `KEYCODE_NUMPAD_ENTER` y `KEYCODE_BUTTON_A`.
     - **Recarga rápida**: `KEYCODE_MEDIA_REWIND`, `KEYCODE_F5`, `KEYCODE_REFRESH` y `KEYCODE_PROG_RED`.
     - **Puntero virtual**: `KEYCODE_MEDIA_FAST_FORWARD`, `KEYCODE_PROG_BLUE` y `KEYCODE_PROG_YELLOW`.
   - **RF-04**: MIENTRAS el menú rápido esté abierto, el sistema DEBERÁ mostrar una línea breve y discreta con el recordatorio universal de controles (`"Menú: ☰ o mantener Atrás"`) sin provocar desbordamiento vertical en pantallas 1080p (`540dp`).
   - **RF-05**: El sistema DEBERÁ determinar mediante lógica pura en `domain/` un perfil de compatibilidad según fabricante y modelo del dispositivo: MIENTRAS se ejecute en Amazon Fire TV (`Fire OS`), el sistema DEBERÁ mantener el `WebView` y el contenedor de vídeo a pantalla completa transparentes con la alineación de `SurfaceView`; MIENTRAS se ejecute en Android TV / Google TV / TV Box estándar (`Chromium WebView`), el sistema DEBERÁ aplicar fondo negro opaco (`#000000`) al contenedor de vídeo a pantalla completa y fondo opaco `@color/background` al `WebView` para evitar transparencias o sangrado del launcher.
   - **RF-06**: El sistema DEBERÁ transformar el *User-Agent* de `Android System WebView` en Android TV, Google TV y TV Boxes (eliminando `Android`, tokens `; wv` / `wv`, `Version/x.y` y `Mobile`) en un *User-Agent* de escritorio Linux/Chrome válido.
   - **RF-07**: El sistema DEBERÁ mantener compatibilidad completa con launchers de Android TV y Google TV (`android:banner="@drawable/banner"` en `<application>` y en `MainActivity`, `LEANBACK_LAUNCHER` + `LAUNCHER`, `leanback` y `touchscreen` como `required="false"`) y respetar márgenes horizontales seguros frente a *overscan* (≥ `36dp`) en `SettingsActivity` y `BlocklistActivity`.
   - **RF-08**: El sistema DEBERÁ mostrar textos neutros de televisor (sustituyendo referencias exclusivas a `"del Fire TV"` por `"del televisor"`) en los mensajes de error de red y actualización, y CUANDO solicite abrir los ajustes de permiso para instalar actualizaciones, el sistema DEBERÁ intentar en cascada `ACTION_MANAGE_UNKNOWN_APP_SOURCES` → `ACTION_SECURITY_SETTINGS` → `ACTION_SETTINGS`.
   - **RF-09**: SI el dispositivo carece de un paquete `WebView` operativo o su inicialización falla por ausencia del motor web del sistema, ENTONCES el sistema DEBERÁ capturar el fallo de forma controlada y mostrar un aviso legible en español en lugar de cerrarse bruscamente sin explicación.
   - **RF-10**: Toda la lógica pura añadida (perfil de plataforma Fire TV vs Android TV, gestión de pulsación corta/larga de `Atrás`, mapeo extendido de teclas y *User-Agent* Android TV) DEBERÁ residir en `domain/` sin dependencias de `android.*` y quedar cubierta por pruebas unitarias JUnit 4 en verde.

5. **Requisitos No Funcionales**:
   - **Usabilidad TV**: 100 % navegable con un mando mínimo de 5 botones (D-pad + OK + Atrás) en pantallas 1080p (`960×540 dp`) respetando zona segura horizontal frente a *overscan*.
   - **Simplicidad y dependencias**: cero librerías externas nuevas (sin Leanback ni Compose for TV).
   - **Compatibilidad sin regresiones**: preservar al 100 % el comportamiento probado en Fire TV Stick 4K Plus (transparencia `NoPunchingSurfaceView` y atajos dedicados `☰`, `⏪`, `⏩`).
   - **Verificación**: pruebas unitarias automatizadas en verde + verificación manual en Fire TV real y comprobación en emulador Android TV 1080p si hay AVD disponible.

6. **Casos Límite y Fuera de Alcance**:
   - **Casos límite**:
     - Mantener pulsado `Atrás` durante la reproducción de un vídeo a pantalla completa abre el menú rápido sin salir accidentalmente del vídeo ni de la app.
     - Soltar `Atrás` justo después de abrir el menú rápido con pulsación larga no vuelve a cerrarlo.
     - Mandos o teclados Bluetooth / *air mouse* que envían `KEYCODE_ESCAPE` o `KEYCODE_F5` navegan atrás y recargan igual que `BACK` y `REWIND`.
     - Dispositivo Android TV / TV Box cuyo *firmware* no implementa `ACTION_MANAGE_UNKNOWN_APP_SOURCES`: cae limpiamente a `ACTION_SECURITY_SETTINGS` o `ACTION_SETTINGS`.
     - TV Box con `WebView` ausente o deshabilitado: muestra pantalla/mensaje de error claro en español en lugar de *crash* al abrir.
     - Televisor con *overscan* del 5 %: los botones de `Direcciones y ajustes` y `Lista de bloqueo` quedan dentro del área visible.
   - **Fuera de alcance**:
     - Interfaz táctil para teléfonos móviles o tablets.
     - Compatibilidad con **Vega OS** (sistema propietario incompatible con APKs Android).
     - Publicación en Google Play Store o Amazon Appstore.
     - Reasignación personalizable de teclas por el usuario desde ajustes (reservada a Fase 3).

7. **Dudas Abiertas**:
   - Ninguna. Decisiones acordadas con el usuario: pulsación larga de `Atrás` (`~600 ms`) + teclas `Info`/`Ajustes`/`Guía` para menú rápido; soporte de `ESC`, `F5` y teclas de color con pista breve en el menú; verificación en Fire TV real más pruebas automatizadas (y emulador Android TV 1080p si hay AVD disponible).
