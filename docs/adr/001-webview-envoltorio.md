# ADR 001: Uso del WebView del sistema como envoltorio

- **Estado**: Aceptado

## Contexto
Se necesita mostrar la web de Fútbol Libre en un Fire TV Stick 4K Plus (Fire OS 8 / Android 11) con mantenimiento mínimo y sin dependencias pesadas.

## Decisión
Utilizar `android.webkit.WebView` nativo del sistema (Amazon WebView basado en Chromium en Fire OS) como visor único dentro de una aplicación Kotlin sencilla con AndroidX básico.

## Alternativas descartadas
- **App con interfaz nativa propia y scraping de la agenda**: ofrece mejor estética TV, pero se rompe cada vez que las webs cambian su HTML o sus reproductores.
- **GeckoView**: añade ~50 MB al APK y una dependencia externa pesada innecesaria cuando el motor del sistema ya reproduce los flujos web.
- **Leanback o Compose for TV**: añaden dependencias y complejidad de UI innecesarias para una aplicación centrada en un visor web a pantalla completa.

## Consecuencias
- APK ligero y mínimo mantenimiento ante cambios visuales en las webs espejo.
- Dependencia de la versión de WebView instalada en Fire OS y necesidad de un cursor virtual propio para manejar reproductores no diseñados para D-pad.
