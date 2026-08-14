# TETRIS ANDROID

**Versión:** RC7 (Release Candidate)

**Fecha:** 2026-08-08

**Estado de la versión:** Release Candidate — Sistema de fases completo, 25 niveles, Starter Blocks por fase, selección de nivel inicial, CONTINUAR, victoria en nivel 25 y vueltas.

---

## RC7 — Sistema de fases (25 niveles, 5 fases)

### Niveles y fases

- **25 niveles** (1–25), agrupados en **5 fases de 5 niveles** cada una (`LevelSystem`: `MAX_LEVEL=25`, `LEVELS_PER_PHASE=5`, `PHASE_COUNT=5`).
- **Fases:** F1 (niveles 1–5), F2 (6–10), F3 (11–15), F4 (16–20), F5 (21–25).
- **Cambio de tablero en niveles 5/10/15/20/25:** al superar el último nivel de una fase, el tablero se **limpia por completo** (`board.clear()`) y se colocan los **Starter Blocks de la nueva fase** (`placeStarterBlocksTyped` con el patrón de la fase recién alcanzada).
- La fase actual se expone en el estado del motor (`GameState.phase`) y la UI la lee para el fondo escénico y el color de acento.

### Starter Blocks reales

- Los Starter Blocks **son bloques reales del tablero**: se insertan en la matriz lógica `Board.cells` como `CellType.FIXED` con su `PieceType` en `pieceGrid` — exactamente igual que los bloques colocados por el jugador.
- **Colisionan**: `canPlace()` rechaza cualquier pieza que intente ocupar una celda starter; las piezas se apoyan sobre ellos.
- **Participan en líneas**: completan filas y se eliminan con `clearLines()`.
- **Se colocan en los inicios de fase**: niveles 5, 10, 15, 20, 25 (y al usar el selector de nivel inicial o CONTINUAR, según la fase correspondiente).

### Patrones diseñados manualmente

- Cada fase tiene un **patrón de Starter Blocks diseñado a mano** (`StarterBlocks.PHASE_PATTERNS`), anclado en la base del tablero (y = `BOARD_ROWS - 1`), con strings de exactamente 10 columnas:
  - **F1 — "Colinas suaves"**: dos montículos redondeados, mucho aire, canal amplio a la derecha (cols 7-8). 13 bloques.
  - **F2 — "Pozos gemelos"**: pilar con muesca + meseta central escalonada + bloques a la derecha; dos pozos (cols 1-2 y 5-6). 22 bloques.
  - **F3 — "Acantilados"**: dos acantilados laterales que se estrechan y ensanchan, canal centro-izquierda (cols 3-4-5), torre derecha con muescas. 26 bloques.
  - **F4 y F5**: patrones propios de sus fases con dificultad creciente.
- **Tipos visuales variados**: cada patrón se genera con `generateTyped(level)` asignando `PieceType` variados (no un solo color), manteniendo el contorno del patrón.
- **Generación jugable**: nunca bloquea la zona de spawn (filas 0-1 conservan 2+ columnas libres), cada fila tiene huecos garantizados y nunca se bloquea una columna completa.

### Dificultad progresiva

- La gravedad aumenta por nivel: `gravityForLevel(level)` con base `INITIAL_SPEED_MS=1000ms`, factor `GRAVITY_RATE=0.844` por nivel y suelo `MIN_SPEED_MS=40ms`.
- La dificultad configurada (Fácil/Normal/Difícil) escala la velocidad global (`difficultyFactor`), igual que la vuelta (`vueltaSpeedFactor`).

### Validaciones realizadas (nuevos tests de RC7)

- `Rc7PhaseContinueTest` (**31 tests**, 0 fallos): mapeo de las 5 fases, niveles fin de fase 5/10/15/20/25, conteos y tipos de Starter Blocks por fase, anclaje en base y dentro del tablero, inicio en cada nivel 1/5/10/15/20/25, velocidad por nivel, vueltas, CONTINUAR (caso normal, segundo game over, restablecimiento al superar nivel, conservación de puntuación/líneas/nivel, bloques de fase recolocados, nivel 25 una sola vez, nivel inicial 15, vuelta 2, tras victoria bloqueado, decline), solidez/colisión de los starters y participación en líneas, snapshot del motor con fase/vuelta/continue.
- `LevelSystemTest` (**9 tests**): fases, inicios, velocidad y vueltas del sistema de niveles.
- `StarterBlocksIntegrationTest` (**11 tests**): integración de bloques reales en el tablero (almacenamiento, colisión, líneas, persistencia, posiciones ilegales, game over por bloqueo de spawn).
- Suite completa: **134 tests, 0 fallos** (ver sección Validación final).

---

## Fondos

### Recuperación/reconstrucción de los fondos escénicos por fase

- Tras la decisión de RC6 (eliminar los fondos escénicos que dibujaban siluetas confundibles con bloques), en RC7 se **reconstruye un fondo escénico seguro por fase** (`PhaseBackdropBrush(phase)` en `GameScreen.kt`).
- **Relación fondos ↔ fases/niveles:** el fondo depende de la **fase actual** (`gameState.phase`), no del nivel concreto — cambia al cruzar los niveles 5, 10, 15, 20 y 25:
  - F1 (niveles 1–5): gradiente verde profundo ("Colinas suaves").
  - F2 (6–10): azul océano.
  - F3 (11–15): púrpura.
  - F4 (16–20): rojo ocaso.
  - F5 (21–25): dorado ("Fortaleza").
- **Seguridad visual garantizada**: es un gradiente vertical **puramente decorativo** dibujado debajo de la matriz lógica del tablero; **nunca contiene celdas que parezcan bloques** (a diferencia de las siluetas de RC5). El tablero en sí mantiene el fondo plano opaco de RC6.

---

## Ghost

### Estado final de la pieza fantasma: RECUPERADA (RC7)

- La **pieza fantasma se recupera en RC7** como proyección semitransparente de la pieza activa en su posición de caída (`state.ghostY`, calculado por el motor con `board.getGhostY(piece)`).
- Se dibuja en `BoardComponents.kt` como capa visual semitransparente en la posición donde aterrizaría la pieza actual — guía de caída, sin interferir con el estado lógico del tablero (nada se escribe en la matriz).
- La pieza real se pinta encima (solo el estado real: celdas FIXED y pieza activa), igual que en RC6.

---

## Nivel inicial

### Selector de nivel (opciones 1 / 5 / 10 / 15 / 20 / 25)

- En el menú principal (`MainMenuScreen.kt`), selector `StartingLevelOptions = listOf(1, 5, 10, 15, 20, 25)` con flechas ◀ ▶.
- El valor se normaliza (`LevelSystem.normalizeStartingLevel`) para redondear siempre a un **inicio de fase**.
- **Comportamiento de cada inicio:**
  - **Nivel 1**: tablero vacío, sin bloques de inicio (primera fase limpia).
  - **Nivel 5**: se colocan los Starter Blocks de la **fase 1** (patrón "Colinas suaves") — el jugador comienza en el último nivel de la fase 1.
  - **Nivel 10**: Starter Blocks de la **fase 2**.
  - **Nivel 15**: Starter Blocks de la **fase 3**.
  - **Nivel 20**: Starter Blocks de la **fase 4**.
  - **Nivel 25**: Starter Blocks de la **fase 5**, **sin victoria inmediata** (la partida empieza jugable; la victoria requiere completar las líneas del nivel 25).
- **Sin celebraciones de niveles anteriores**: al iniciar en un nivel alto **no se reproducen** las celebraciones de subida de nivel de fases previas; la partida arranca directamente en el nivel seleccionado.
- La velocidad inicial corresponde a la gravedad del nivel elegido (`gravityForLevel`).

---

## Continue (CONTINUAR)

### Una oportunidad de continuar por nivel

- Al llegar a Game Over, el jugador tiene **una única oportunidad de CONTINUAR por nivel** (`GameEngine.continueAvailable`, consumida al usarla: `continueAvailable = false`).
- **Al superar un nivel, la oportunidad se restablece** para el nivel siguiente (`continueAvailable = true` al subir de nivel).
- `declineContinue()` marca la partida como cerrada (sin segunda oportunidad posterior).

### Qué conserva y qué reinicia

- **Conserva**: puntuación, líneas, nivel, vuelta, factor de velocidad y pieza en hold.
- **Reinicia**: el tablero (vacío + Starter Blocks de la **fase actual**, `typedPatternForPhase(phase)`), la cola de piezas (misma semilla si la partida es con semilla fija) y la pieza activa.
- **Reutilización de Starter Blocks**: el tablero tras CONTINUAR usa los bloques de la fase correspondiente al nivel en curso (fase 3 en nivel 15, fase 4 en nivel 20, etc.).
- **Sin celebración**: no es una subida de nivel, así que no se reproduce ninguna celebración.

### Qué ocurre si vuelve a perder tras CONTINUAR

- El segundo Game Over **no ofrece otra oportunidad**: la partida termina definitivamente (continue ya consumido y `isFinished=true`), guardando récord si procede.

---

## Nivel 25 — Victoria

### Pantalla final de victoria

- Completar las líneas necesarias del nivel 25 dispara `isFinished=true` con `isGameOver=false` → **victoria** (`VictoryOverlay` en `GameScreen.kt`).
- **La victoria se dispara por líneas**: superar `(MAX_LEVEL - startingLevel + 1) * LINES_PER_LEVEL` líneas (se adapta al nivel inicial elegido).
- **No reinicia inmediatamente**: la pantalla de victoria se muestra **primero** y se mantiene hasta que el jugador elige **"Siguiente vuelta"** o **"Menú principal"** — nunca se salta ni se reinicia solo.

### Fuegos artificiales / animación

- **Fuegos artificiales**: Canvas animado con 8 explosiones radiales (dorado `0xFFFFD54F` + rosa `0xFFFF6EC7`), ciclo infinito de 3,2 s.
- **Confeti**: lluvia de 15 piezas (`ConfettiRain`).
- **Resplandor**: pulsación suave de escala del panel central (glow 2,5 s).

---

## Vuelta

### Reinicio desde nivel 1 tras completar el nivel 25

- Al pulsar "Siguiente vuelta" en la pantalla de victoria, la partida **reinicia en el nivel 1** (`startGame(startLevel=1, vuelta=nextVuelta)`), con tablero limpio y Starter Blocks de la fase 1.
- **Vuelta actual** en el estado del juego (`GameState.vuelta`): 1 = primera; aumenta en 1 con cada vuelta.

### Velocidad global ligeramente superior

- La siguiente vuelta aplica `vueltaSpeedFactor(vuelta)` sobre la gravedad: factor `1 + (vuelta-1) * VUELTA_SPEED_STEP` (`VUELTA_SPEED_STEP=0.05`), es decir **+5% de velocidad global por vuelta** (combinado con la dificultad elegida).
- Verificado por tests: vuelta 2 es más rápida que vuelta 1 al mismo nivel; `vueltaSpeedFactor` solo acelera a partir de la vuelta 2.

---

## Dificultades (Fácil / Normal / Difícil)

- Selector en `SettingsScreen.kt` (⚡ "Velocidad"): **🟢 Fácil**, **🟡 Normal**, **🔴 Difícil**.
- Efectos:
  - **Fácil (0)**: repetición de tecla 480/170 ms; `difficultyFactor=0.84` (velocidad global ~84%).
  - **Normal (1)**: 320/90 ms; factor 1.0.
  - **Difícil (2)**: 220/55 ms; factor ~1.19.
- El factor multiplica la gravedad base por nivel y por vuelta (`gravityForLevel(level) * difficultyFactor * vueltaSpeedFactor`).

---

## Otras modificaciones incluidas en RC7

- **Ghost recuperada** (detalle en sección Ghost).
- **Fondo escénico por fase seguro** (detalle en sección Fondos).
- **Estado ampliado del motor**: `GameState` expone `phase`, `vuelta` y `continueAvailable` (consumidos por la UI y verificados por tests).
- **Snapshot publicado por el motor** refleja fase, vuelta y disponibilidad de CONTINUAR.
- **Celebraciones de subida de nivel** (RC previas) se mantienen, incluyendo el flujo de fin de fase; la victoria del 25 usa su overlay propio.
- **CONTINUAR integrado en la UI**: overlay de Game Over con botón CONTINUAR (disponible solo si `continueAvailable` y no `isFinished`) y botón para cerrar la partida.

---

## Validación final (RC7)

### Tests

- `:app:testDebugUnitTest`: **134 tests, 0 fallos, 0 errores, 0 omitidos** (ejecutado con `--rerun-tasks`).
  - `Rc7PhaseContinueTest` — 31 tests (fases, niveles, Starter Blocks, nivel inicial, Continue, Game Over, nivel 25, victoria, vueltas).
  - `LevelSystemTest` — 9 tests.
  - `StarterBlocksIntegrationTest` — 11 tests (integración de bloques reales).
  - `FullVerificationTest` — 5 tests.
  - `PieceTest` — 33 tests.
  - Resto: `AudioSynthToggleTest` (4), `CelebrationInputStressTest` (6), `CelebrationUiInputTest` (4), `CelebrationUiStressTest` (1), `CelebrationViewModelStressTest` (9), `FrameUniformityTest` (3), `GarbageSystemTest` (8), `RetroDancerAllocationTest` (2), `SeedProbeTest` (1), `Top10Test` (5), `AutoFitTextTest` (2).

### Builds

- `:app:assembleDebug` — BUILD SUCCESSFUL (1m 12s total con release).
- `:app:assembleRelease` — BUILD SUCCESSFUL (R8 minify activo, firma debug).

### Verificación de APK

- **Debug**: `dist/Tetris_RC7_Debug.apk` — 15.101.425 bytes (~15,1 MB), versionName=RC7, versionCode=7, firma válida (certificado debug SHA-256 `4a9e18d3…b223f2`).
- **Release**: `dist/Tetris_RC7_Release.apk` — 2.296.355 bytes (~2,3 MB), versionName=RC7, versionCode=7, firma válida (misma clave debug que RC1–RC6 → instalación encima sin desinstalar).
- **R8 (Release sin logs de diagnóstico)**: verificado por inspección binaria del dex — la cadena `STARTER_DBG` y los literales de log (`placeStarterBlocks: solicitadas=`, `MISMATCH`, etc.) **no existen en Release** (0 ocurrencias) mientras que **sí existen en Debug** (4+ ocurrencias). R8 eliminó la instrumentación de diagnóstico. Solo permanecen símbolos de método (p.ej. `placeStarterBlocks`), sin mensajes.

### Limitación externa

- El test instrumentado `GameScreenTest` (`app/src/androidTest`) requiere dispositivo/emulador Android; **no hay ningún dispositivo conectado ni AVD disponible** en esta máquina, por lo que no se ha podido ejecutar. Es un test de UI instrumentado que no forma parte de la suite unitaria (que sí está 100% en verde).

---

## Entregables

- `dist/Tetris_RC7_Debug.apk` — lógica idéntica a Release, con trazas de log `[STARTER_DBG]` (purgadas por R8 en Release).
- `dist/Tetris_RC7_Release.apk` — versión final, sin logs, con R8.
- `CHANGELOG_RC7.md` — este documento.
