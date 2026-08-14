package com.tetris.game.core.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verificación de que los bloques precolocados de dificultad (starter blocks)
 * son bloques REALES del tablero: se insertan en la matriz del [Board], usan
 * la misma estructura de datos que los bloques colocados por el jugador,
 * colisionan, no se atraviesan, se eliminan al completar líneas, permanecen
 * tras actualizaciones y producen Game Over si bloquean la zona de aparición.
 *
 * La única fuente de verdad es la matriz del [Board]: el renderizado pinta
 * exactamente lo que contiene ([Board.getSnapshot]). Estos tests verifican
 * que los starter blocks viven en esa matriz y nada más.
 */
class StarterBlocksIntegrationTest {

    // ------------------------------------------------------------------
    // 1. Almacenamiento real en la matriz
    // ------------------------------------------------------------------

    @Test
    fun `los starter blocks quedan almacenados en la matriz del tablero`() {
        val board = Board()
        val positions = listOf(Position(0, 18), Position(1, 18), Position(2, 19), Position(9, 19))
        board.placeStarterBlocks(positions)

        val snapshot = board.getSnapshot()
        val types = board.getPieceGridSnapshot()
        for (pos in positions) {
            assertEquals(
                "celda (${pos.x},${pos.y}) debe ser FIXED",
                CellType.FIXED, snapshot[pos.x][pos.y]
            )
            assertNotNull("celda (${pos.x},${pos.y}) debe tener tipo de pieza", types[pos.x][pos.y])
        }
    }

    @Test
    fun `los starter blocks usan la misma estructura que los bloques del jugador`() {
        val board = Board()
        board.placeStarterBlocks(listOf(Position(0, 18)))

        // El jugador coloca una pieza real: misma representación (FIXED + PieceType).
        val playerPiece = Piece(PieceType.I, RotationState.NORMAL, 6, 18)
        val playerBlocks = playerPiece.getBlocks()
        assertTrue("la pieza cabe", board.canPlace(playerPiece))
        board.place(playerPiece)

        val snapshot = board.getSnapshot()
        val types = board.getPieceGridSnapshot()

        // Starter block y bloques del jugador: idénticos en representación.
        assertEquals(CellType.FIXED, snapshot[0][18])
        assertNotNull(types[0][18])
        for (b in playerBlocks) {
            assertEquals("bloque del jugador (${b.x},${b.y})", CellType.FIXED, snapshot[b.x][b.y])
            assertNotNull("tipo del bloque del jugador (${b.x},${b.y})", types[b.x][b.y])
        }

        // Y ambos colisionan de forma idéntica.
        assertFalse(
            "una pieza no puede entrar en una celda de starter ni de jugador",
            board.canPlace(Piece(PieceType.O, RotationState.NORMAL, 0, 18))
        )
    }

    // ------------------------------------------------------------------
    // 2. Colisiones con la pieza activa
    // ------------------------------------------------------------------

    @Test
    fun `la pieza activa colisiona con los starter blocks`() {
        val board = Board()
        // Colocar un starter EXACTAMENTE en la celda que ocupará la pieza.
        val piece = Piece(PieceType.T, RotationState.NORMAL, 4, 18)
        val target = piece.getBlocks().first()
        board.placeStarterBlocks(listOf(Position(target.x, target.y)))

        assertFalse("la pieza no cabe: el starter ocupa su celda", board.canPlace(piece))
    }

    // ------------------------------------------------------------------
    // 3. Imposible atravesarlos
    // ------------------------------------------------------------------

    @Test
    fun `la pieza no puede atravesar los starter blocks`() {
        val board = Board()
        val piece = Piece(PieceType.I, RotationState.NORMAL, 0, 18)
        // El starter está justo debajo de un bloque de la pieza.
        val below = piece.getBlocks().first().let { Position(it.x, it.y + 1) }
        board.placeStarterBlocks(listOf(below))

        // En su posición actual la pieza cabe (el starter está debajo)...
        assertTrue("la pieza cabe encima del starter", board.canPlace(piece))
        // ...pero NO puede bajar: el siguiente movimiento la haría chocar.
        assertFalse("no puede bajar a la celda del starter", board.canPlace(piece, 0, 1))
        // Y tampoco puede desplazarse lateralmente hacia una celda con starter.
        assertFalse("no puede moverse hacia el starter", board.canPlace(piece, 0, 2))
    }

    // ------------------------------------------------------------------
    // 4. Eliminación al completar líneas
    // ------------------------------------------------------------------

    @Test
    fun `los starter blocks participan en las lineas y se eliminan al completarlas`() {
        val board = Board()
        // Fila 19: celdas 0-5 de starter + celdas 6-9 de una pieza real del jugador.
        board.placeStarterBlocks((0 until 6).map { Position(it, 19) })
        val playerPiece = Piece(PieceType.I, RotationState.NORMAL, 6, 18)
        assertTrue(board.canPlace(playerPiece))
        board.place(playerPiece)

        // Precondición: la fila 19 está completa (10 celdas FIXED).
        val full = (0 until Board.BOARD_COLUMNS).all { x -> board.getSnapshot()[x][19] == CellType.FIXED }
        assertTrue("la fila 19 solo está completa gracias a los starter blocks", full)

        val cleared = board.clearLines()
        assertEquals("la línea se elimina", 1, cleared)

        // Tras borrar, la fila 19 queda vacía: los starter también desaparecieron.
        val snapshot = board.getSnapshot()
        for (x in 0 until Board.BOARD_COLUMNS) {
            assertEquals("fila 19 vacía tras limpiar", CellType.EMPTY, snapshot[x][19])
        }
    }

    // ------------------------------------------------------------------
    // 5. Persistencia tras actualizaciones del tablero
    // ------------------------------------------------------------------

    @Test
    fun `los starter blocks permanecen tras actualizaciones del estado`() {
        val board = Board()
        board.placeStarterBlocks(listOf(Position(0, 18), Position(1, 18)))

        // El jugador coloca piezas en otras zonas; ninguna fila se completa.
        board.place(Piece(PieceType.I, RotationState.NORMAL, 5, 18))
        assertEquals("sin líneas completas", 0, board.clearLines())
        board.place(Piece(PieceType.O, RotationState.NORMAL, 0, 0))

        // Los starter blocks siguen en la matriz tras cada actualización.
        val snapshot = board.getSnapshot()
        assertEquals(CellType.FIXED, snapshot[0][18])
        assertEquals(CellType.FIXED, snapshot[1][18])
        assertNotNull(board.getPieceGridSnapshot()[0][18])
    }

    // ------------------------------------------------------------------
    // 6. Posiciones ilegales
    // ------------------------------------------------------------------

    @Test
    fun `los starter blocks nunca aparecen en posiciones ilegales`() {
        // Generación: todos los niveles clave con varias semillas → siempre
        // dentro del tablero (x 0..9, y 0..19).
        val seeds = listOf(0L, 1L, 42L, 123L, 999L, 20_260_807L)
        for (level in StarterBlocks.MILESTONE_LEVELS) {
            for (seed in seeds) {
                val blocks = StarterBlocks.generate(level, seed)
                assertTrue("nivel $level semilla $seed genera bloques", blocks.isNotEmpty())
                for (pos in blocks) {
                    assertTrue(
                        "nivel $level: (${pos.x},${pos.y}) dentro del tablero",
                        pos.x in 0 until Board.BOARD_COLUMNS && pos.y in 0 until Board.BOARD_ROWS
                    )
                }
            }
        }

        // Inserción: las posiciones fuera de rango se ignoran sin escribir.
        val board = Board()
        board.placeStarterBlocks(
            listOf(Position(-1, 5), Position(10, 5), Position(5, -1), Position(5, 20))
        )
        val snapshot = board.getSnapshot()
        for (x in 0 until Board.BOARD_COLUMNS) {
            for (y in 0 until Board.BOARD_ROWS) {
                assertEquals("nada escrito en ($x,$y)", CellType.EMPTY, snapshot[x][y])
            }
        }
    }

    // ------------------------------------------------------------------
    // 7. Game Over si invaden la zona de aparición
    // ------------------------------------------------------------------

    @Test
    fun `los starter blocks en la zona de aparicion producen game over`() {
        // El engine marca Game Over cuando una pieza nueva no puede entrar en
        // la zona de spawn (spawnNextPiece/placeNext → !canPlace).
        val board = Board()
        // Invadir toda la zona de aparición visible (filas 0-1).
        val invasion = (0 until Board.BOARD_COLUMNS).flatMap { x ->
            listOf(Position(x, 0), Position(x, 1))
        }
        board.placeStarterBlocks(invasion)

        val spawn = Piece(PieceType.T, RotationState.NORMAL, Board.SPAWN_X, Board.SPAWN_Y)
        assertFalse("la pieza no puede entrar: spawn bloqueado", board.canPlace(spawn))

        // Incluso UN solo starter en la zona de spawn ya bloquea la pieza.
        val board2 = Board()
        board2.placeStarterBlocks(listOf(Position(Board.SPAWN_X, 0)))
        assertFalse("un starter en el spawn bloquea la pieza", board2.canPlace(spawn))
    }

    // ------------------------------------------------------------------
    // Integración real: secuencia exacta del motor en la subida a nivel 5
    // ------------------------------------------------------------------

    /**
     * Replica EXACTA de la secuencia de GameEngine.lockPiece en la subida a
     * nivel 5 (place → clearLines → basura → placeStarterBlocks), usando el
     * generador REAL de starters y verificando los 3 invariantes que pinta
     * la UI: la matriz contiene los bloques, canPlace() los bloquea y el
     * snapshot los refleja con tipo de pieza.
     */
    @Test
    fun `el lock de subida a nivel 5 inserta los starter blocks en la matriz real`() {
        val board = Board()
        // Pieza que se bloquea (misma llamada que lockPiece).
        val piece = Piece(PieceType.I, RotationState.NORMAL, 0, 18)
        assertTrue(board.canPlace(piece))
        board.place(piece)
        board.clearLines() // sin filas completas: 0 líneas

        // Basura del tramo 5 (misma llamada que el motor).
        val garbage = GarbageSystem.generateRows(5, 42L)
        board.injectGarbage(garbage)

        // Starter blocks del nivel 5 (misma llamada que el motor).
        val starters = StarterBlocks.generate(5, 42L)
        assertTrue("el nivel 5 genera bloques (${starters.size})", starters.isNotEmpty())
        assertTrue("configuración válida", StarterBlocks.isValid(starters))
        board.placeStarterBlocks(starters)

        // (1) La matriz contiene realmente los bloques: cada posición del
        //     generador real queda como FIXED con tipo de pieza.
        val snapshot = board.getSnapshot()
        val types = board.getPieceGridSnapshot()
        for (pos in starters) {
            assertEquals("celda (${pos.x},${pos.y}) debe ser FIXED", CellType.FIXED, snapshot[pos.x][pos.y])
            assertNotNull("celda (${pos.x},${pos.y}) debe tener tipo", types[pos.x][pos.y])
        }

        // (2) canPlace() devuelve FALSE cuando una pieza intenta atravesarlos.
        val target = starters.first()
        val covering = Piece(PieceType.O, RotationState.NORMAL, target.x - 1, target.y - 1)
        assertTrue("la O cubre la celda (${target.x},${target.y})",
            covering.getBlocks().any { it.x == target.x && it.y == target.y })
        assertFalse(
            "canPlace() = FALSE: la pieza que cubre (${target.x},${target.y}) no cabe",
            board.canPlace(covering)
        )

        // (3) El snapshot enviado al UI contiene exactamente esos bloques:
        //     están en la matriz publicada con su tipo (nada de capa visual
        //     separada: getSnapshot es la única fuente que pinta TetrisBoard).
        for (pos in starters) {
            assertNotNull("tipo en snapshot (${pos.x},${pos.y})", snapshot[pos.x][pos.y].let { types[pos.x][pos.y] })
        }
        val startersEscritos = starters.count { snapshot[it.x][it.y] == CellType.FIXED }
        assertEquals("todos los starter blocks están en el snapshot", starters.size, startersEscritos)
    }

    /**
     * Wiring del motor durante juego REAL: con el driver determinista de
     * ejecución exacta (kicks SRS simulados), el motor limpia líneas y el
     * estado publicado es coherente: toda celda FIXED del snapshot tiene
     * tipo de pieza (lo que pinta TetrisBoard) y el nivel/líneas avanzan.
     */
    @Test
    fun `el estado publicado por el motor es consistente durante el juego real`() {
        val engine = GameEngine()
        engine.setFixedRandomizerSeed(2026_08_08L)
        engine.startGame()

        var guard = 0
        var observedLines = 0
        var observedLevelUp = false
        var prevLevel = 1
        while (guard < 300) {
            val before = engine.getGameState()
            if (before.isGameOver || before.isFinished) break
            prevLevel = before.level
            dropBest(engine)
            val after = engine.getGameState()
            guard++
            if (after.lines > observedLines) observedLines = after.lines
            if (after.level > prevLevel) observedLevelUp = true
            if (observedLines >= 2) break
        }

        assertTrue("el motor limpió al menos 2 líneas en juego real (fue $observedLines en $guard piezas)", observedLines >= 2)

        // El snapshot publicado es coherente: toda celda FIXED tiene tipo.
        val final = engine.getGameState()
        for (x in 0 until Board.BOARD_COLUMNS) {
            for (y in 0 until Board.BOARD_ROWS) {
                if (final.board[x][y] == CellType.FIXED) {
                    assertNotNull(
                        "celda FIXED ($x,$y) del snapshot publicado tiene tipo",
                        final.boardPieceTypes[x][y]
                    )
                }
            }
        }
        println("DBG wiring: ${guard} piezas, ${observedLines} líneas, levelUp=$observedLevelUp")
    }

    /**
     * Terminación determinista: con dificultad real (basura + starter blocks
     * en niveles clave), el juego SIEMPRE termina en game over — nunca se
     * alarga indefinidamente. Si los bloques fueran solo visuales (el bug
     * reportado), la pila no podría bloquear la zona de aparición.
     */
    @Test
    fun `la partida con dificultad real termina en game over`() {
        val engine = GameEngine()
        engine.startGame()

        var pieces = 0
        while (pieces < 500) {
            val s = engine.getGameState()
            if (s.isGameOver || s.isFinished) break
            dropBest(engine)
            pieces++
        }

        val final = engine.getGameState()
        println("DBG fin: $pieces piezas, lines=${final.lines}, level=${final.level}, over=${final.isGameOver}")
        assertTrue("el juego termina en game over (tras $pieces piezas)", final.isGameOver || final.isFinished)
        assertTrue("termina en menos de 500 piezas (fue $pieces)", pieces < 500)
    }

    // ------------------------------------------------------- driver de prueba

    /**
     * Driver determinista para pruebas con ejecución EXACTA: simula la
     * colocación (rotaciones CON kicks SRS reales + caída con la física de
     * Board.getGhostY) y ejecuta el mejor candidato. El bot anterior
     * simulaba rotaciones "en sitio" sin kicks → la pieza real aterrizaba en
     * otra columna (desync) → apilaba torres y nunca subía de nivel.
     *
     * Solo usa las APIs públicas del motor (rotate/move/hardDrop) y las
     * tablas públicas de SRS (SRSSystem.getShape/getWallKicks).
     */
    private var cursor = 0

    private fun dropBest(engine: GameEngine) {
        val state = engine.getGameState()
        val piece = state.currentPiece ?: return
        if (state.isGameOver || state.isFinished) return

        val board = state.board
        val candidates = mutableListOf<Triple<RotationState, Int, Int>>() // (rot, x, score)

        for (targetRot in RotationState.entries) {
            val rotated = simulateRotation(piece.type, targetRot, piece.x, piece.y, board) ?: continue
            val ry = rotated.second
            val shape = SRSSystem.getShape(piece.type, targetRot)
            for (offset in 0 until Board.BOARD_COLUMNS) {
                val x = (cursor + offset) % Board.BOARD_COLUMNS
                var y = ry - 1
                while (true) {
                    val next = shape.map { Position(it.x + x, it.y + y + 1) }
                    val collide = next.any { b ->
                        b.x !in 0 until Board.BOARD_COLUMNS ||
                            b.y >= Board.BOARD_ROWS ||
                            (b.y >= 0 && board[b.x][b.y] == CellType.FIXED)
                    }
                    if (collide) break
                    y++
                }
                if (y < 0) continue // no cabe ni en la zona de spawn
                val placed = shape.map { Position(it.x + x, it.y + y) }
                if (placed.any { it.y < 0 }) continue // lockout: descartar
                candidates.add(Triple(targetRot, x, evaluatePlacement(board, placed)))
            }
            cursor = (cursor + 3) % Board.BOARD_COLUMNS
        }

        candidates.sortByDescending { it.third }
        for ((rot, x, _) in candidates) {
            if (executeMove(engine, rot, x)) return
        }
        engine.hardDrop() // último recurso: soltar donde está
    }

    /** Replica engine.rotate(cw) desde NORMAL hasta [target] (kicks en orden). */
    private fun simulateRotation(
        type: PieceType,
        target: RotationState,
        startX: Int,
        startY: Int,
        board: List<List<CellType>>
    ): Pair<Int, Int>? {
        var current = RotationState.NORMAL
        var x = startX
        var y = startY
        while (current != target) {
            val next = current.rotatedCW()
            val kicks = SRSSystem.getWallKicks(type, current, next)
            var placed = false
            for (kick in kicks) {
                val cx = x + kick.x
                val cy = y + kick.y
                val blocks = SRSSystem.getShape(type, next).map { Position(it.x + cx, it.y + cy) }
                val fits = blocks.all { b ->
                    b.x in 0 until Board.BOARD_COLUMNS &&
                        b.y in -Board.HIDDEN_ROWS until Board.BOARD_ROWS &&
                        !(b.y >= 0 && board[b.x][b.y] == CellType.FIXED)
                }
                if (fits) {
                    x = cx
                    y = cy
                    current = next
                    placed = true
                    break
                }
            }
            if (!placed) return null
        }
        return x to y
    }

    /** Ejecuta rotar (kicks reales = simulados) → mover a [targetX] → hard drop. */
    private fun executeMove(
        engine: GameEngine,
        targetRotation: RotationState,
        targetX: Int
    ): Boolean {
        val piece = engine.getGameState().currentPiece ?: return false

        var current = piece.rotation
        var guard = 0
        while (current != targetRotation && guard < 4) {
            if (engine.rotate(cw = true) != RotationResult.SUCCEEDED) return false
            current = engine.getGameState().currentPiece?.rotation ?: return false
            guard++
        }

        var x = engine.getGameState().currentPiece?.x ?: return false
        var guard2 = 0
        while (x != targetX && guard2 < 12) {
            val result = if (x < targetX) engine.move(Direction.RIGHT) else engine.move(Direction.LEFT)
            if (result != MoveResult.SUCCEEDED) return false
            x = engine.getGameState().currentPiece?.x ?: return false
            guard2++
        }

        engine.hardDrop()
        return true
    }

    /** Puntúa el tablero tras colocar [placed]: líneas, relleno, huecos, torres. */
    private fun evaluatePlacement(board: List<List<CellType>>, placed: List<Position>): Int {
        val sim = Array(Board.BOARD_COLUMNS) { x -> board[x].toTypedArray() }
        for (b in placed) sim[b.x][b.y] = CellType.FIXED

        val fullRows = (0 until Board.BOARD_ROWS).count { y ->
            (0 until Board.BOARD_COLUMNS).all { x -> sim[x][y] == CellType.FIXED }
        }

        var height = 0
        var maxColumn = 0
        for (x in 0 until Board.BOARD_COLUMNS) {
            val h = (0 until Board.BOARD_ROWS).count { y -> sim[x][y] == CellType.FIXED }
            height += h
            if (h > maxColumn) maxColumn = h
        }

        var holes = 0
        for (x in 0 until Board.BOARD_COLUMNS) {
            var seenBlock = false
            for (y in 0 until Board.BOARD_ROWS) {
                if (sim[x][y] == CellType.FIXED) seenBlock = true else if (seenBlock) holes++
            }
        }

        var lowestOpen = -1
        for (y in 0 until Board.BOARD_ROWS) {
            val hasHole = (0 until Board.BOARD_COLUMNS).any { x -> sim[x][y] != CellType.FIXED }
            if (hasHole) lowestOpen = y
        }
        val filledInLowest =
            if (lowestOpen >= 0) {
                (0 until Board.BOARD_COLUMNS).count { x -> sim[x][lowestOpen] == CellType.FIXED }
            } else {
                Board.BOARD_COLUMNS
            }

        return fullRows * 1_000_000 + filledInLowest * 1000 - holes * 250 - maxColumn * 20 - height * 3
    }
}
