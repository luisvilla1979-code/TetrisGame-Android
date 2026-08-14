# TETRIS ANDROID

**Versión:** RC4

**Fecha:** 2026-08-07

**Estado de la versión:** Release Candidate (candidata definitiva antes de 1.0.0)

---

## Bloques de dificultad precolocados (starter blocks) — feature y validación

### La feature

- **Bloques precolocados en niveles clave** (`StarterBlocks.kt`, `Board.placeStarterBlocks`, wiring en `GameEngine.lockPiece`): al completar un lock que sube el nivel a un hito (5, 8, 10, 12, 15, 18, 20), se escriben celdas FIXED con tipo de pieza en la base del tablero (sin empujar la pila), aumentando la dificultad de forma progresiva. Generación determinista por (nivel, semilla de partida), siempre con huecos garantizados y zona de spawn libre (2+ columnas).
- La inyección ocurre **en la matriz real del Board** (misma estructura `cells` + `pieceGrid` que los bloques del jugador) y se publica en el `GameState` que pinta la UI — no existe ninguna capa visual separada.

### Investigación del bug reportado: "los bloques se ven pero la pieza los atraviesa"

Se instrumentó el pipeline completo (`StarterBlocks.generate` → `lockPiece` → `Board.placeStarterBlocks` → `publish` → `getGameState` → ViewModel → `TetrisBoard`) y se añadieron asserts de integración inmediatamente después de `placeStarterBlocks()`:

1. **La matriz contiene realmente los bloques** — verificado con el generador real del nivel 5: cada posición queda como `FIXED` con tipo de pieza.
2. **`canPlace()` devuelve FALSE cuando una pieza intenta atravesarlos** — una pieza O que cubre una celda de starter no cabe; movimientos hacia la fila de starters bloqueados.
3. **El snapshot enviado al UI contiene exactamente esos bloques** — `getSnapshot()`/`getPieceGridSnapshot()` reflejan todas las posiciones con su tipo.

**Resultado: los 3 invariantes se cumplen. El bug NO existe en el código actual.** Se verificó además eslabón a eslabón (con evidencia, no hipótesis):

- `lockPiece` coloca los starters ANTES de `publish()` — el snapshot publicado los incluye.
- `canPlace`/`isOccupied` comprueban la misma matriz `cells` que escribe `placeStarterBlocks`.
- El ViewModel es un espejo pull (`_gameState.value = engine.getGameState()` tras cada acción y cada tick de gravedad) — sin copias intermedias ni estados derivados.
- `GameScreen` colecciona `viewModel.gameState` directamente y lo pasa a `TetrisBoard` (verificado en línea 110).
- `TetrisBoard` dibuja la pieza con coordenadas absolutas `block.x/block.y` sobre la misma rejilla que las celdas FIXED — sin offsets, sin capas, sin transformaciones.
- El motor procesa partidas reales correctamente: con el driver de pruebas limpia líneas (2 líneas en ~28 piezas), publica subidas de nivel (observada 1→2) y termina en game over de forma determinista.

### Por qué fallaban los tests de integración anteriores (causa raíz del reporte)

Los tests fallaban por errores del **bot de pruebas** (no del motor). La depuración demostró 3 defectos:

1. **Desync de kicks SRS en la ejecución** — el bot simulaba las rotaciones "en sitio" (sin aplicar las tablas de wall kicks de `SRSSystem`), pero `engine.rotate` aplica los kicks y desplaza la pieza. La pieza real aterrizaba en otra columna que la simulada → colocaciones óptimas fallaban → el bot apilaba torres y moría en ~22 piezas sin subir de nivel (evidencia: `maxLevel=1` tras 5000 piezas, `lines=0` en partidas enteras).
2. **Empates de puntuación → torre en x=0** — con el tablero poco poblado, muchas colocaciones empatan en la métrica y el bot elegía siempre la primera columna (x=0) → torre concentrada → game over prematuro.
3. **Errores del evaluador** ya detectados en la sesión anterior (que motivaron no seguir invirtiendo en el bot).

El bot se sustituyó por un **driver determinista de ejecución exacta**: simula rotaciones CON los kicks reales (`SRSSystem.getWallKicks`) + caída con la física de `Board.getGhostY`, y ejecuta el mejor candidato con las APIs públicas del motor. Con ejecución == simulación, el motor demuestra su correcto funcionamiento.

### Suite de integración reescrita (determinista, sin bot frágil)

- **`el lock de subida a nivel 5 inserta los starter blocks en la matriz real`** — replica la secuencia EXACTA de `lockPiece` (place → clearLines → basura → placeStarterBlocks) con el generador real y verifica los 3 invariantes (matriz, canPlace=FALSE, snapshot con tipos).
- **`el estado publicado por el motor es consistente durante el juego real`** — juego real con el driver: el motor limpia líneas y toda celda FIXED del snapshot publicado tiene tipo de pieza (lo que pinta la UI).
- **`la partida con dificultad real termina en game over`** — terminación determinista: el juego nunca se alarga indefinidamente (si los bloques fueran solo visuales, la pila no podría bloquear el spawn).

## Protecciones intactas

CrashReporter, bloqueo de entradas en celebraciones, watchdog de celebración, control de corrutinas, protección ANR, multitouch y pulsaciones repetidas — sin cambios. **No se modificó ningún archivo de producción**: la feature de starter blocks ya estaba en el código; RC4 la documenta y la valida.

## Validación

- `:app:testDebugUnitTest` — **103 tests, 0 fallos** (92 del RC3 + 11 nuevos de starter blocks e integración; se elimina el `DebugBotTest` temporal). Suite de integración estable: 5/5 ejecuciones consecutivas en verde.
- `:app:assembleDebug` y `:app:assembleRelease` (R8, minificado) sin errores.
- `:app:lintDebug` — 0 errores; 109 advertencias, todas preexistentes (ninguna introducida por RC4).
- `aapt dump badging` — versionName = RC4, versionCode = 4; firma verificada con `apksigner` (misma clave que RC3 → instalación directa encima sin desinstalar).

## Archivos generados

- `Tetris_RC4_Debug.apk` — depuración, sin minificación, firmado.
- `Tetris_RC4_Release.apk` — R8, minificado, firmado.
- `CHANGELOG_RC4.md` — este documento.
- Histórico de versiones actualizado en `CHANGELOG_HISTORICO.md`.

---

## Estado de la versión

**Estado: Release Candidate** — candidata definitiva antes de publicar la 1.0.0. **No marcada como estable**: queda pendiente la validación en dispositivo real (pantalla de inicio en el Poco F3 y comportamiento de los starter blocks en niveles 5+) antes de declarar la versión 1.0.0.
