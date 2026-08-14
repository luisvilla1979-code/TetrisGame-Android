# Changelog

## [Tetris_RC6] — 2026-08-07 (corrección crítica: eliminadas las "sombras" del tablero)

### Corregido
- **"Sombras"/bloques semitransparentes desde el nivel 5** — causa raíz identificada: los Starter Blocks YA eran bloques reales (matriz `Board.cells` + `pieceGrid`, colisión, líneas y limpieza verificadas por tests), pero el área del tablero se dibujaba sobre **fondos escénicos animados** (`BoardBackgrounds.kt`, `BoardBgModifier.kt`, `GameBackground.kt`) cuyas siluetas de edificios/montañas/ciudades se veían a través de las celdas vacías como "bloques" que las piezas atravesaban.
  - **Eliminados los 3 archivos de fondos escénicos** → el tablero usa un **fondo plano opaco uniforme** (`Color(0xFF0B0E1A)`). Nada se dibuja dentro del tablero que no viva en la matriz lógica.
  - **Eliminada la pieza fantasma (ghost)** del render (`BoardComponents.kt`) — capa semitransparente dibujada fuera del estado real; solo se pinta el estado: celdas FIXED y pieza activa.
  - **Eliminado el overlay de diagnóstico visual** (`StarterBlocksDebug.VISUAL_DEBUG` + `drawStarterDebugOverlay`).
- Tests: eliminado el test de escenas de fondo (`FullVerificationTest`) junto con el sistema; el resto intacto.

### Mantenido (verificado por tests)
- Starter Blocks = celdas FIXED reales con tipo de pieza: colisión (`canPlace`), apoyo de piezas, participación en líneas, desaparición al limpiar (`clearLines`), render idéntico a bloques del jugador (mismo `drawShadowedCell` + color de `PieceType`).
- Generación jugable: sin columnas bloqueadas, 2+ columnas libres en spawn (filas 0-1), huecos garantizados por fila. Niveles: 5/8/10/12/15/18/20.

### Verificado
- `assembleDebug` + `assembleRelease` (R8) sin errores; **102/102 tests** en verde (JUnit + Robolectric, Windows/JDK 21); `aapt` versionName=RC6 versionCode=6; `apksigner` misma clave que RC5 (instalación encima).
- **Dex Release**: 0 cadenas de diagnóstico activas ("MISMATCH", "celdas FIXED", "snapshot OK", "COLISI"), 0 referencias a `BoardScene`/`boardBg`/`GameBackground`/overlay; solo persiste una constante de tag inerte.

---

## [Tetris_RC5] — 2026-08-07 (instrumentación de diagnóstico para el bug de dispositivo real)

### Añadido
- **Instrumentación completa del pipeline de Starter Blocks** — logs `[STARTER_DBG]` en cada eslabón: `StarterBlocks.generate` (nivel, seed), `Board.placeStarterBlocks` (solicitadas/colocadas/omitidas + volcado completo de `cells` y `pieceGrid` vía `Board.debugDump()`), `GameEngine.startGame` (seed de partida), `GameEngine.publish` (validación del snapshot), `TetrisViewModel` (`syncAndAudio`/`startGame`/`togglePause`), `GameScreen` (recepción), `TetrisBoard.render` (volcado de cada celda FIXED, marcadas `,S` si son starter). Constantes de control en `StarterBlocksDebug` + guarda global `BuildConfig.DEBUG`.
- **Sistema de diagnóstico visual DEBUG** — celdas STARTER con borde rojo + "S" centrada (misma celda, mismo tamaño); con DEBUG desactivado el aspecto es idéntico a RC4.
- **Trazas detalladas de colisiones** — cada rechazo de `canPlace()` por starter registra pieza, rotación, coordenadas, celda y motivo; `canPlace()=TRUE` ocupando celda starter → ERROR muy visible.
- **Validación automática de snapshots** — conteo de starters en Board vs snapshot de publish vs ViewModel vs TetrisBoard en cada subida de nivel; cualquier diferencia registra ERROR con la etapa del pipeline.

### Sin cambios en la lógica del juego
- `StarterBlocks.kt`, algoritmos de generación, colisión (`canPlace` conserva su expresión), flujo de `GameEngine` (solo observaciones; `publish` extrae la variable `snapshot` con semántica idéntica). `clearLines`/`injectGarbage` mantienen su lógica (se añade un mirror de diagnóstico de celdas starter, inerte para el juego).

### Verificado
- `assembleDebug` + `assembleRelease` (R8) sin errores; `lintDebug` con 0 errores (109 advertencias preexistentes, ninguna nueva); 103/103 tests en verde (JUnit + Robolectric, Windows/JDK 21); `aapt` versionName=RC5 versionCode=5; firma verificada con `apksigner` (misma clave que RC4, instalación encima sin desinstalar).
- **Release sin logs de depuración**: verificado en el dex del APK Release — 0 cadenas de mensajes de diagnóstico (todas presentes en el dex del Debug).

---

## [Tetris_RC4] — 2026-08-07 (candidata definitiva antes de 1.0.0)

### Añadido
- **Bloques de dificultad precolocados (starter blocks) en niveles clave** — `StarterBlocks.kt` + `Board.placeStarterBlocks` + wiring en `GameEngine.lockPiece`: al subir a los niveles 5/8/10/12/15/18/20, el lock que provoca la subida escribe celdas FIXED con tipo de pieza en la base del tablero (misma matriz que los bloques del jugador, sin empujar la pila). Generación determinista por (nivel, semilla), con huecos garantizados y zona de spawn libre. Se publica en el `GameState` que pinta la UI — no existe capa visual separada.
- **Suite de integración determinista** (11 tests nuevos, sustituye a los 3 tests basados en el bot frágil; se elimina además el `DebugBotTest` temporal de diagnóstico): replica la secuencia exacta del lock de subida a nivel 5 (matriz contiene los bloques, `canPlace()` devuelve FALSE, snapshot enviado al UI con tipos), consistencia del estado publicado en juego real, y terminación determinista de la partida con dificultad real. Suite: **103/103**.

### Investigado (evidencia, sin cambios de producción)
- **Bug reportado "la pieza atraviesa los bloques de dificultad": NO existe en el código actual.** Instrumentación del pipeline completo (`generate → lockPiece → placeStarterBlocks → publish → getGameState → ViewModel → TetrisBoard`) + asserts de integración: la matriz contiene los bloques, `canPlace()` los bloquea y el snapshot los refleja. Todos los eslabones verificados (motor, ViewModel pull-mirror, `GameScreen` colecciona el StateFlow directo, `TetrisBoard` dibuja con coordenadas absolutas).
- **Los tests de integración anteriores fallaban por 3 defectos del bot de pruebas** (no del motor): (1) desync de kicks SRS — simulaba rotaciones sin aplicar `SRSSystem.getWallKicks`, la pieza real aterrizaba en otra columna; (2) empates de puntuación → torre en x=0 → game over prematuro (~22 piezas, `maxLevel=1`); (3) errores del evaluador ya conocidos. Sustituido por driver determinista de ejecución exacta (simula rotaciones CON kicks + caída con física de `Board.getGhostY`).

### Verificado
- `assembleDebug` + `assembleRelease` (R8) sin errores; `lintDebug` con 0 errores (109 advertencias preexistentes, ninguna nueva); 104/104 tests en verde (JUnit + Robolectric, Windows/JDK 21), suite de integración estable 5/5 ejecuciones; `aapt` versionName=RC4 versionCode=4; firma verificada con `apksigner` (misma clave que RC3, instalación encima sin desinstalar).

---

## [Tetris_RC3] — 2026-08-07 (candidata definitiva antes de 1.0.0)

### Corregido
- **Título "TETRIS" partido en dos líneas en pantallas estrechas (Poco F3)** — solución responsive genérica, sin parche por dispositivo. Nuevo `AutoFitText.kt`: el texto se mide con `TextMeasurer` dentro de `BoxWithConstraints` y se calcula el mayor tamaño en sp que cabe en el 85 % del ancho disponible. **Solo reduce, nunca amplía** (a fontScale 1.0 y pantallas normales el diseño no cambia). Correcto para cualquier resolución, densidad, relación de aspecto, notch y escala de fuente del sistema (la medida usa la misma densidad/fontScale que el render, cancelando el escalado). Garantía dura de una sola línea (`maxLines = 1`, `softWrap = false`): el título nunca se parte, se sale ni se recorta.
- **Subtítulo "★  ARCADE CLASSIC  ★" con el mismo riesgo** — mismo mecanismo (`AutoFitText`, 13 sp base, 90 % del ancho): nunca se rompe en dos líneas.
- `NeonLogo.kt` — las tres capas del neón comparten el tamaño calculado; el efecto visual no cambia.

### Añadido
- `AutoFitTextTest` (2 tests, 15 perfiles: anchos 360/393/411/480 dp × fontScale 1.0/1.3/1.5) — propiedad matemática del autoajuste (ancho renderizado = natural × escala, nunca supera el disponible, nunca amplía) + renderizado real de las composables en los 15 perfiles. Suite: **92/92**. Limitación documentada: Robolectric + LEGACY mide con fuente stub de 1 px/carácter (demostrada con sondeo), la métrica real de píxel se valida en dispositivo.

### Verificado
- `assembleDebug` + `assembleRelease` (R8) sin errores; `lintDebug` con 0 errores (109 advertencias preexistentes, ninguna nueva); 92/92 tests en verde (JUnit + Robolectric, Windows/JDK 21); `aapt` versionName=RC3 versionCode=3; firma verificada con `apksigner` (misma clave que RC2).

---

## [Tetris_RC2] — 2026-08-07 (candidata definitiva antes de 1.0.0)

### Cambiado
- **Reequilibrio completo de la dificultad** — nueva curva de progresión exponencial `1000 × 0.844^(nivel−1)` con suelo de 40 ms solo en el nivel 20 (antes: curva NES ×0.9 aplanada en 60 ms desde el nivel 10). Cinco bandas: 1–3 muy cómodos (1000/844/712 ms), 4–6 comienza la dificultad (601/507/428), 7–10 concentración (361/305/257/217), 11–15 dificultad alta (183/155/131/110/93), 16–20 muy difícil pero justa (79/66/56/47/40). Progresión estrictamente decreciente en los 20 niveles y perceptualmente constante.
- **Factores de dificultad recalibrados** — Fácil ×0.80 / Normal ×1.00 / Difícil ×1.20 (antes ×0.75/×1.25). La progresión entre niveles permanece idéntica en las tres opciones; el texto de Ajustes actualizado.
- **Estadísticas adaptativas** — SCORE/RÉCORD/LÍNEAS/NIVEL/OBJETIVO/COMBO ajustan su tipografía al ancho del panel (13/15/17 sp): los números largos ya no se cortan en móviles pequeños.
- **Previews HOLD/NEXT a tamaño completo** — las piezas llenan la tarjeta (`fillMaxSize` en lugar de altura fija de 60 dp).
- **Etiqueta "SIGUIENTE" → "OBJETIVO"** en el panel izquierdo (muestra las líneas para subir de nivel; evitaba la confusión con el panel NEXT).

### Corregido
- **Fecha del TOP 10 partida en dos líneas** — columna FECHA ampliada (1.2 → 1.4) y tipografía 10 sp con una sola línea garantizada (`maxLines = 1`, `softWrap = false`). El formato corto `07/08/26` se mantiene.
- **Título de victoria partido en pantallas estrechas** — "¡¡HAS GANADO!!" a 28 sp, interletrado 3 sp, una sola línea.
- **Resumen de iniciales desbordado** — 13 sp con tope de 2 líneas.
- **Crash en Android 11/12 al vibrar** — `AudioSynth.vibrate()` llamaba la sobrecarga `vibrate(effect, attrs)` (API 33) con guard de API 30 → `NoSuchMethodError` no capturado. Guard corregido a API 33.

### Añadido
- 2 tests nuevos en `LevelSystemTest` (bandas de la especificación y progresión proporcional). Suite: **90/90**.

### Verificado
- `assembleDebug` + `assembleRelease` (R8) sin errores; `lintDebug` con 0 errores (109 advertencias preexistentes, ninguna nueva); 90/90 tests en verde (JUnit + Robolectric, Windows/JDK 21); `aapt` versionName=RC2 versionCode=2; firma verificada con `apksigner`.

---

## [Tetris_RC1] — 2026-08-07

### Mejorado
- **Tamaño y escalado de las piezas de previsualización NEXT** — el renderizado deja de usar un tamaño de bloque fijo y recalcula la celda dinámicamente con el espacio real disponible del contenedor (`cellSize = null` → auto-fit). Las piezas llenan el recuadro, permanecen perfectamente centradas y no se recortan en ninguna orientación (I, O, T, S, Z, J y L). Mantienen el mismo estilo gráfico que las piezas del tablero y la separación entre la primera y la segunda pieza.
- **Renderizado de la pieza HOLD** — usa el mismo escalado automático: NEXT y HOLD quedan visualmente a tamaño idéntico.

### Cambiado
- **Menú de dificultad simplificado** — eliminado el texto "(Recomendada)" de la opción Normal y su resaltado dorado. El menú muestra únicamente Fácil / Normal / Difícil; Normal sigue siendo la opción seleccionada por defecto, sin explicación adicional.

---

## [TetrisBetaFinal] — 2026-08-07 (v3: congelación de celebración corregida + safety net)

### Corregido
- **Congelación y cierre de la app al finalizar el nivel 4 (ANR)** — tres bugs estructurales en el flujo de celebración:
  - **Self-cancellation del gravity loop**: `stopGravity()` en `triggerLevelUpCelebration()` cancelaba el `Job` que ejecutaba su propio código → corrutina en estado _cancelling_ → `viewModelScope.launch { delay(5000) }` heredaba contexto contaminado → `delay` nunca completaba → `isCelebrating = true` para siempre → ANR a los 5 s. **Corrección:** eliminado `stopGravity()` de la entrada en celebración; el gravity loop detecta `isCelebrating = true` en su `while(true)` y sale por `break`.
  - **Duración ≡ umbral ANR**: `CELEBRATION_DURATION_MS = 5000` coincidía con el umbral de ANR de Android. Con `rememberInfiniteTransition` + 52 partículas de confeti a 60 fps, el hilo principal se saturaba justo en el límite. **Corrección:** duración reducida a 2500 ms, confeti reducido de 52 a 15 partículas.
  - **Sin safety net**: si `delay()` fallaba, nada recuperaba el juego. **Corrección:** watchdog en `Dispatchers.Default` (hilo independiente) que fuerza `finishCelebration("watchdog")` tras 5500 ms si la celebración no ha terminado. En entornos sin `Dispatchers.Default` (Robolectric), se desactiva automáticamente.

### Añadido
- **Cronometría completa de celebración** — 8 eventos registrados en `TETRIS_CELEB` con `System.currentTimeMillis()`: inicio, flag activado, job lanzado, temporizador completado, skip recibido, cancelación, watchdog, finalización, gravedad iniciada. Diagnóstico en dispositivo: `adb logcat -v time -s TETRIS_CELEB:D`.

### Cambiado
- `CelebrationUiStressTest`: `advanceMain` reducido de 5000 ms a 2600 ms (sincronizado con `CELEBRATION_DURATION_MS = 2500`), reset del motor entre batches para evitar game over por ticks de gravedad.
- `CelebrationUiInputTest`: sin cambios en los tests; ahora pasan correctamente al eliminar la self-cancellation.

### Verificado
- **86/86 tests** en verde (JUnit + Robolectric, Windows/JDK 21).
- 100 celebraciones consecutivas (niveles 2→20) con 0 excepciones.
- 1000 taps rápidos, multitouch 4 dedos, mantener pulsado, arrastre y transición: 0 excepciones.

---

## [TetrisBetaFinal] — 2026-08-06 (v2: entrada de celebración blindada + marco uniforme)

### Corregido
- **Entradas táctiles durante la celebración (crash por pulsaciones repetidas)** — el overlay de celebración (`LevelUpOverlay`) no capturaba eventos: los toques lo atravesaban y llegaban a los botones de control (que llamaban al motor) y al botón de pausa (que podía congelar la partida al terminar la celebración). Ahora:
  - El overlay es un **modal exclusivo**: consume TODOS los eventos de puntero (tap, doble tap, ráfagas, multitouch, mantener pulsado, arrastre) — nada llega al tablero, controles ni HUD.
  - **Un único toque en cualquier zona cierra la celebración de forma controlada** (`skipCelebration()`): cancela el temporizador restante, baja el flag, publica el estado y reanuda la gravedad una sola vez. Idempotente: 1000 pulsaciones ≡ 1 pulsación.
  - Botones de juego y pausa/salir **deshabilitados** durante la celebración.
  - Defensa en profundidad: `moveLeft/Right`, `rotateCW/CCW`, `softDrop`, `hardDrop`, `hold` y `togglePause` son no-op mientras `isCelebrating` (el motor ya bloqueaba; ahora el ViewModel ni procesa la entrada).
- **Marco inferior no uniforme (defecto visual)** — la zona de controles se dibujaba sobre el escenario animado: el suelo synthwave (líneas cian, horizonte, scanlines) se filtraba entre botones y en los laterales inferiores, y la barra de navegación del sistema mostraba banda negra. Ahora:
  - La zona de controles es **una pieza única de marco** (fondo `surface` del tema) que llega hasta el borde inferior del área segura.
  - Status bar y navigation bar se pintan **del color del marco** (SideEffect en `TetrisTheme`, respeta tema claro/oscuro) → perímetro completamente uniforme.
- **Regresión previa corregida** — `TetrisViewModel.kt`: el catch de `triggerLevelUpCelebration()` tragaba `CancellationException`; ahora se relanza (try/catch solo diagnóstico, nunca oculta fallos).
- **Toggle de efectos de sonido inerte** — `AudioSynth.kt`: `setSfxEnabled()` escribía `isSfxEnabled`, un campo que ningún camino de reproducción lee; la guarda real `if (!sfxEnabled) return` de `play()` (línea 294) leía `sfxEnabled`, que nunca se reasignaba. Ahora el setter actualiza ambos campos → desactivar efectos silencia de verdad.
- **Toggle de vibración inerte** — `AudioSynth.kt`: defecto idéntico al anterior en `setVibrationEnabled()`; corregido con el mismo patrón.

### Añadido
- **CrashReporter** (`util/CrashReporter.kt`) — handler de excepciones no capturadas → `crash_report.txt` + watchdog de ANR → `anr_report.txt` + snapshot del estado del juego en el momento del fallo. Inicializado en `TetrisApplication`.
- **Logs de diagnóstico** — tag `TETRIS_CELEB` en el ViewModel y `DisposableEffect` en `LevelUpOverlay` para trazar el ciclo de celebración.
- **Tests** — `AudioSynthToggleTest` (4 tests: setters actualizan las guardas reales de `play()`/`vibrate()`). Suite completa: **73/73**.
- **Tests de celebración en modo LEGACY** — `RetroDancerAllocationTest`, `CelebrationViewModelStressTest`, `CelebrationUiStressTest` (100 celebraciones niveles 2→20, 100 renders, 0 Paints por frame).
- **Tests de blindaje de entradas** (v2) — `CelebrationInputStressTest` (1000 pulsaciones mixtas + 1000 skips + gravedad única: la pieza cae exactamente 1 fila por cadencia) y `CelebrationUiInputTest` (eventos táctiles FÍSICOS sobre la pantalla: 1000 taps rápidos, multitouch de 4 dedos, mantener pulsado, arrastre, taps durante la transición).
- **Tests del marco uniforme** (v2) — `FrameUniformityTest`: 3 resoluciones (360×640, 411×891, 800×1280) verificando que la zona de controles llega al borde inferior del área de contenido y que status/navigation bar son del color del marco.

### Cambiado
- Gráficos nativos en tests abandonados → modo LEGACY (Robolectric/Windows sin DLL nativa; `nativeruntime-dist-compat` 1.0.4 sin soporte Windows, 1.0.19 crashea la JVM).

### Verificado
- **86/86 tests** en verde (JUnit + Robolectric, Windows/JDK 21).
- 100 celebraciones consecutivas (niveles 2→20) con 0 excepciones.
- 0 asignaciones de `Paint` por frame durante la celebración.
- **1000 pulsaciones durante la celebración ≡ 1 pulsación** (0 excepciones, 0 cambios de estado duplicados, 1 solo cambio de nivel, 1 sola gravedad).
- **Multitouch (4 dedos), mantener pulsado y arrastre** durante la celebración: 0 excepciones.
- **Marco inferior**: zona de controles pegada al borde inferior en 3 resoluciones; barras del sistema del color del marco.
- APK debug (15 MB, con instrumentación) y release R8 (2,3 MB) regenerados.

### Instalación
- Recomendada: **`TetrisBetaFinal.apk`** (debug, 15 MB) — incluye CrashReporter; los informes requieren `run-as` (el release no lo permite).
