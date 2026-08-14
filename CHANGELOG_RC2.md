# TETRIS ANDROID

**Versión:** RC2

**Fecha:** 2026-08-07

**Estado de la versión:** Release Candidate (candidata definitiva antes de 1.0.0)

---

## Reequilibrio completo de la dificultad

- **Nueva curva de progresión exponencial** que sustituye a la del RC1 (curva NES ×0.9 con suelo plano de 60 ms desde el nivel 10). La nueva curva es `gravedad(nivel) = 1000 ms × 0.844^(nivel−1)` con suelo de 40 ms alcanzado **solo en el nivel 20**:
  - Nunca hay mesetas: cada nivel es estrictamente más rápido que el anterior hasta el 20.
  - Progresión perceptualmente constante (razón fija entre niveles consecutivos, sin saltos bruscos).
- **Cinco bandas de dificultad** verificadas por test:

| Niveles | Sensación | Gravedad (Normal) |
|---|---|---|
| 1–3 | Muy cómodos para aprender | 1000 / 844 / 712 ms |
| 4–6 | Empieza a sentirse la dificultad | 601 / 507 / 428 ms |
| 7–10 | Requiere concentración | 361 / 305 / 257 / 217 ms |
| 11–15 | Dificultad alta | 183 / 155 / 131 / 110 / 93 ms |
| 16–20 | Muy difícil pero siempre justa | 79 / 66 / 56 / 47 / 40 ms |

- Revisión de game designer incluida: el jugador ocasional alcanza los niveles 8–10 sin esfuerzo extremo, el experimentado puede completar los 20 (7-bag + HOLD + NEXT de 2 piezas + basura acotada con 1–2 huecos por fila), y la dificultad nunca da un salto injusto: la basura entra solo en los tramos 5/10/15/20 con un máximo de 4 filas.

## Ajuste de las tres dificultades

- **Factores recalibrados**: Fácil ×0.80 / Normal ×1.00 / Difícil ×1.20 (antes ×0.75 / ×1.00 / ×1.25). Diferencia simétrica ±20 % sobre la velocidad base.
- La **progresión entre niveles es idéntica** en las tres dificultades: el factor escala toda la curva (y su suelo) uniformemente, sin alterar su forma.
- Texto explicativo de Ajustes actualizado a los nuevos factores.

## Corrección visual del TOP 10

- **La fecha ya nunca se parte en dos líneas**: columna FECHA ampliada (peso 1.2 → 1.4), tipografía reducida (11 → 10 sp) y garantía dura de una sola línea (`maxLines = 1` + `softWrap = false`, con elipsis solo como último recurso en pantallas extremas). El formato corto `07/08/26` se mantiene.

## Revisión visual general de la interfaz

- **Panel lateral**: tarjetas HOLD/NEXT llenan ahora todo el recuadro disponible (`fillMaxSize` en vez de altura fija de 60 dp) — piezas más grandes y centradas en tablets y móviles grandes, idénticas en pequeños.
- **Estadísticas adaptativas**: SCORE/RÉCORD/LÍNEAS/NIVEL/OBJETIVO/COMBO ajustan su tipografía al ancho real del panel (13/15/17 sp) — los números de 5–6 cifras caben completos en móviles pequeños y nunca se cortan.
- **Panel izquierdo**: la etiqueta "SIGUIENTE" (que mostraba las líneas para subir de nivel) se renombra a **"OBJETIVO"** — elimina la confusión con el panel NEXT de piezas.
- **Pantalla de Victoria**: título "¡¡HAS GANADO!!" reducido a 28 sp con interletrado 3 sp y una sola línea garantizada — ya no se parte en pantallas estrechas.
- **Pantalla de iniciales**: resumen de la partida a 13 sp con tope de 2 líneas — no desborda en móviles pequeños.
- Paneles laterales mínimos ampliados (56 → 60 dp) para dar aire a los valores.

## Corrección de crash (auditoría de lint)

- **Crash en Android 11/12 al vibrar**: `AudioSynth.vibrate()` usaba la sobrecarga `vibrate(VibrationEffect, VibrationAttributes)` (API 33) con un guard de API 30 → `NoSuchMethodError` (un `Error`, no capturado por el `try/catch` de `Exception`) en API 30–32. El guard pasa a `TIRAMISU` (33): misma vibración en todas las versiones, sin atributo de uso en 26–32. La puerta de lint (`lintDebug`) vuelve a pasar con 0 errores.

## Protecciones intactas (auditoría de seguridad)

- CrashReporter (handler encadenado + watchdog ANR + snapshot de estado): sin cambios, activo.
- Bloqueo de entradas durante celebraciones (modal exclusivo + no-op en ViewModel + botones deshabilitados): sin cambios.
- Watchdog de celebración en `Dispatchers.Default`: sin cambios.
- Control de corrutinas (`celebrationJob`, `gravityJob` con salidas controladas): sin cambios.
- Protección ANR, control de multitouch y de pulsaciones repetidas: sin cambios.
- Ninguna de las modificaciones de RC2 toca entrada, corrutinas ni máquina de crash.

## Validación

- `:app:testDebugUnitTest` — **90 tests, 0 fallos** (88 del RC1 + 2 nuevos que codifican las bandas de la especificación y la progresión proporcional).
- `:app:assembleDebug` y `:app:assembleRelease` (R8, minificado) sin errores.
- `:app:lintDebug` — 0 errores; 109 advertencias, todas preexistentes (ninguna introducida por RC2).
- `aapt dump badging` — versionName = RC2, versionCode = 2; firma verificada con `apksigner`.

## Archivos generados

- `Tetris_RC2_Debug.apk` — depuración, sin minificación, firmado.
- `Tetris_RC2_Release.apk` — R8, minificado, firmado.
- `CHANGELOG_RC2.md` — este documento.
- Histórico de versiones actualizado en `CHANGELOG_HISTORICO.md`.

---

## Estado de la versión

**Estado: Release Candidate** — candidata definitiva antes de publicar la 1.0.0. **No marcada como estable**: queda pendiente la validación en dispositivo real antes de declarar la versión 1.0.0.
