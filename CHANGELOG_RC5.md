# TETRIS ANDROID

**Versión:** RC5

**Fecha:** 2026-08-07

**Estado de la versión:** Release Candidate (instrumentación de diagnóstico para localizar el bug de dispositivo real)

---

## Instrumentación completa del pipeline de Starter Blocks (RC5)

Objetivo: obtener evidencia en dispositivos reales del camino `StarterBlocks.generate → Board.placeStarterBlocks → publish → ViewModel → GameScreen → TetrisBoard`, para localizar el punto exacto donde el pipeline deja de coincidir con lo que ve el jugador.

### Qué se añadió (solo diagnóstico — sin cambios en la lógica del juego)

1. **Instrumentación completa del pipeline** — logs `[STARTER_DBG]` en cada eslabón:
   - `StarterBlocks.generate` (vía el log de colocación): nivel, semilla de partida, celdas solicitadas.
   - `Board.placeStarterBlocks`: solicitadas vs colocadas vs omitidas (celdas ya ocupadas) + **volcado completo de `Board.cells` y `pieceGrid`** (nueva función de diagnóstico `Board.debugDump()`).
   - `GameEngine.startGame`: seed de la partida (reproducción exacta) y nivel de arranque.
   - `GameEngine.publish`: validación del snapshot emitido.
   - `TetrisViewModel` (`syncAndAudio`, `startGame`, `togglePause`): validación del estado recibido.
   - `GameScreen`: registro del GameState recibido (nivel, líneas, starters en el snapshot).
   - `TetrisBoard.render`: validación del snapshot renderizado + volcado de **cada celda FIXED** (marcadas con `,S` si son starter).

2. **Sistema de diagnóstico visual DEBUG** (constante `StarterBlocksDebug.VISUAL_DEBUG`):
   - Las celdas STARTER se dibujan con **borde rojo + "S" centrada**, ocupando exactamente la misma celda (mismas coordenadas y tamaño que la celda normal).
   - Permite distinguir al instante: Starter Blocks (rojo/S), basura y piezas normales (colores normales), pieza activa y fantasma (sin cambios).
   - Con DEBUG desactivado el aspecto es idéntico al de RC4 (el overlay solo existe dentro del guard de diagnóstico).

3. **Trazas detalladas de colisiones** (`StarterBlocksDebug.COLLISION_TRACE`):
   - Cada rechazo de `canPlace()` por culpa de un Starter Block registra: tipo de pieza, rotación, coordenadas del ancla, celda ocupada y motivo del rechazo.
   - Colisiones con celdas FIXED de pila/basura también se registran (etiquetadas como no-starter).
   - Si `canPlace()` devuelve TRUE ocupando una celda marcada como starter → **ERROR muy visible** (`[STARTER_DBG][ERROR]`): detecta divergencias Board/mirror.

4. **Validación automática de snapshots** (`StarterBlocksDebug.SNAPSHOT_VALIDATION`):
   - Tras cada subida de nivel: cuántos starters existen en Board (mirror mantenido por `Board.placeStarterBlocks`/`clearLines`/`injectGarbage`), cuántos aparecen en el snapshot de `publish`, cuántos recibe el ViewModel y cuántos recibe `TetrisBoard`.
   - Cualquier diferencia registra un **ERROR indicando la etapa del pipeline** donde se produjo.

### Mecánica de activación

- Todo el diagnóstico se controla por las constantes del objeto `StarterBlocksDebug` (`PIPELINE_TRACE`, `VISUAL_DEBUG`, `COLLISION_TRACE`, `SNAPSHOT_VALIDATION`) **y** por la guarda global `BuildConfig.DEBUG`.
- En el build **Debug** (RC5 Debug) la instrumentación está **activa**.
- En el build **Release** las guardas inline se propagan a `if (false)` y R8 elimina los logs: verificado en el dex del APK Release — 0 cadenas de mensajes de diagnóstico (presentes todas en el Debug). La Release queda **sin logs de depuración y sin cambios funcionales**.

### Sin cambios en la lógica del juego

- `StarterBlocks.kt`: sin tocar (algoritmo de generación intacto).
- `GameEngine.kt`: solo se añadieron observaciones (reset de diagnóstico en `startGame`, marca de colocación en `lockPiece`, extracción de la variable `snapshot` en `publish` — semántica idéntica).
- `Board.kt`: `canPlace` conserva exactamente la misma expresión de colisión; `clearLines`/`injectGarbage` mantienen la misma lógica (se añadió un mirror de diagnóstico de celdas starter, 1 línea por punto, sin afectar al flujo).
- `TetrisViewModel`/`GameScreen`/`TetrisBoard`: solo lectura/observación; el overlay visual no altera tamaño ni posición de las celdas.
- Compose 1.5.4, versión de compilación 17, sin dependencias nuevas.

### Validación

- `:app:testDebugUnitTest`: **103 tests, 0 fallos** (misma batería que RC4 — la instrumentación no rompe nada; sus logs aparecen en el system-out de los tests, evidencia de que opera).
- `:app:assembleDebug` + `:app:assembleRelease`: BUILD SUCCESSFUL.
- `:app:lintDebug`: 109 issues, **0 errores** (mismas advertencias preexistentes que RC3/RC4).
- `apksigner`: misma clave debug que RC1-RC4 (instalación encima sin desinstalar).
- `aapt`: versionName=RC5, versionCode=5.
- Dex Release verificado: mensajes de diagnóstico ausentes; Dex Debug: presentes.

### Entregables

- `Tetris_RC5_Debug.apk` (15 MB) — instrumentación activa para reproducir el bug en dispositivo real.
- `Tetris_RC5_Release.apk` (2,3 MB) — sin logs, sin cambios funcionales.
- Logs en dispositivo: filtrar logcat por el tag `STARTER_DBG` (los mensajes van a System.out).
- Reproducción: jugar hasta el nivel 5+ (primera subida de nivel con starters). Al subir a 5, 8, 10, 12, 15, 18, 20 se verá el volcado de colocación y la validación de cada eslabón.
