# TETRIS ANDROID

**Versión:** RC3

**Fecha:** 2026-08-07

**Estado de la versión:** Release Candidate (candidata definitiva antes de 1.0.0)

---

## Solución responsive del título (pantalla de inicio)

- **Problema**: en pantallas estrechas (Poco F3) el título "TETRIS" se partía en dos líneas; el OnePlus 11 5G lo mostraba bien. Causa: tamaño fijo en sp (58 sp) + interletrado de 8 sp con `softWrap` por defecto — el ancho natural del texto superaba el disponible en cuanto el fontScale o la densidad reducían el ancho en dp. **No se aplica ningún parche por dispositivo**.
- **Solución genérica** (`AutoFitText.kt`, nuevo): el texto se mide con `TextMeasurer` dentro de un `BoxWithConstraints` y se calcula automáticamente el **mayor tamaño en sp** que lo hace caber en el **85 % del ancho disponible** (rango solicitado 80–90 %):
  - **Solo reduce, nunca amplía**: si el texto cabe con su tamaño de diseño, se usa tal cual (el OnePlus 11 no cambia absolutamente nada); solo se encoge cuando es necesario.
  - La medida usa la misma Density (y por tanto el mismo **fontScale del sistema**) con la que se renderiza, de modo que la cuenta cancela el escalado: correcto para **cualquier resolución, densidad, tamaño de pantalla, relación de aspecto, notch y escala de fuente**.
  - Garantía dura de una sola línea: `maxLines = 1` + `softWrap = false` en el render — el título **nunca se parte, nunca se sale y nunca se recorta**.
- **`NeonLogo.kt`**: las tres capas del neón (glow cian, glow violeta y núcleo con degradado) comparten el tamaño calculado — el efecto neón queda idéntico alineado. El pulso, colores y sombras no cambian.
- **Subtítulo "★  ARCADE CLASSIC  ★"** (`MainMenuScreen.kt`): mismo mecanismo con `AutoFitText` (13 sp base, ocupa hasta el 90 % del ancho) — garantizada su única línea en cualquier perfil.
- Constantes de contrato compartidas (`TITLE_FILL_FRACTION` 0.85 / `SUBTITLE_FILL_FRACTION` 0.9) y padding del menú centralizado (`MenuHorizontalPadding`) para que los tests no puedan desincronizarse de producción.
- **Sin impacto en el resto del diseño**: en fontScale 1.0 y pantallas normales el título conserva exactamente su tamaño de diseño (58 sp); el resto de la interfaz no se toca.

## Validación (obligatoria, 15 perfiles)

`AutoFitTextTest` (2 tests nuevos) valida los perfiles 360/393/411/480 dp × fontScale 1.0/1.3/1.5:

1. **Propiedad matemática del autoajuste** — en cualquier fuente real el ancho de un texto es lineal con su tamaño (avances de glifo e interletrado escalan con el em), así que `ancho_renderizado = ancho_natural × escala`. Se comprueba para los 15 perfiles y un rango de anchos naturales que incluye desbordes severos (fontScale alto en pantallas estrechas): **el resultado nunca supera el ancho disponible y la escala nunca amplía** (el título nunca se parte ni se sale; el render con `maxLines = 1` + `softWrap = false` refuerza la garantía).
2. **Wiring / renderizado** — `AutoFitText` y `NeonLogo` (sus tres capas) se componen sin excepción en los 15 perfiles con densidad y fontScale forzados, y exponen sus nodos de texto.

**Limitación documentada del entorno** (demostrada con sondeo empírico): el TextMeasurer bajo Robolectric + modo LEGACY mide con una fuente stub de 1 px por carácter, independiente de fontSize/fontScale/densidad (58 sp y 116 sp, fs 1.0 y 1.5, densidad 1.0 y 2.75 → "TETRIS" mide siempre 6.0 px). Por eso la verificación de **métricas reales de píxel se hace en dispositivo** (el mecanismo de autoajuste mide la fuente real en tiempo de ejecución, sea cual sea).

- Contenido centrado: el tamaño calculado se aplica al texto centrado dentro del `BoxWithConstraints` centrado en la columna del menú — sin cambios de alineación.

## Protecciones intactas

CrashReporter, bloqueo de entradas en celebraciones, watchdog de celebración, control de corrutinas, protección ANR, multitouch y pulsaciones repetidas — sin cambios. La solución no toca entrada, corrutinas ni máquina de crash.

## Validación de build

- `:app:testDebugUnitTest` — **92 tests, 0 fallos** (90 del RC2 + 2 nuevos de `AutoFitTextTest`: propiedad matemática del autoajuste en los 15 perfiles + renderizado de las composables en los 15 perfiles). Limitación documentada: bajo Robolectric + LEGACY el TextMeasurer usa una fuente stub de 1 px/carácter (demostrada con sondeo), por lo que la métrica real de píxel se valida en dispositivo.
- `:app:assembleDebug` y `:app:assembleRelease` (R8, minificado) sin errores.
- `:app:lintDebug` — 0 errores; 109 advertencias, todas preexistentes (ninguna introducida por RC3; `AutoFitText.kt` no genera ninguna).
- `aapt dump badging` — versionName = RC3, versionCode = 3; firma verificada con `apksigner` (misma clave que RC2 → instalación directa encima sin desinstalar).

## Archivos generados

- `Tetris_RC3_Debug.apk` — depuración, sin minificación, firmado.
- `Tetris_RC3_Release.apk` — R8, minificado, firmado.
- `CHANGELOG_RC3.md` — este documento.
- Histórico de versiones actualizado en `CHANGELOG_HISTORICO.md`.

---

## Estado de la versión

**Estado: Release Candidate** — candidata definitiva antes de publicar la 1.0.0. **No marcada como estable**: queda pendiente la validación en dispositivo real (especialmente la pantalla de inicio en el Poco F3) antes de declarar la versión 1.0.0.
