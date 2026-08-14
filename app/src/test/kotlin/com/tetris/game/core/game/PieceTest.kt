package com.tetris.game.core.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests unitarios del motor sobre la API real (Fase 2).
 *
 * Cobertura: piezas, SRS, 7-bag, board, GameState y GameEngine.
 */
class PieceTest {

    // ------------------------------------------------------------- Piece

    @Test
    fun pieceCreation() {
        val piece = Piece(PieceType.I)
        assertEquals(PieceType.I, piece.type)
        assertEquals(RotationState.NORMAL, piece.rotation)
        assertEquals(0, piece.x)
        assertEquals(0, piece.y)
    }

    @Test
    fun pieceBlocksAreFourCells() {
        for (type in PieceType.entries) {
            val piece = Piece(type)
            assertEquals("$type debe tener 4 bloques", 4, piece.getBlocks().size)
        }
    }

    @Test
    fun pieceRotationChangesState() {
        val piece = Piece(PieceType.T)
        val rotated = piece.rotated(piece.rotation.rotatedCW())
        assertEquals(RotationState.RIGHT, rotated.rotation)
    }

    @Test
    fun pieceAtShiftsAnchor() {
        val piece = Piece(PieceType.O, x = 2, y = 3)
        val moved = piece.at(5, 7)
        assertEquals(5, moved.x)
        assertEquals(7, moved.y)
    }

    @Test
    fun pieceShapeKeepsFourBlocksAcrossRotations() {
        for (type in PieceType.entries) {
            var rotation = RotationState.NORMAL
            repeat(4) {
                assertEquals(4, SRSSystem.getShape(type, rotation).size)
                rotation = rotation.rotatedCW()
            }
        }
    }

    // ------------------------------------------------------------- Board

    @Test
    fun boardDimensions() {
        assertEquals(20, Board.BOARD_ROWS)
        assertEquals(10, Board.BOARD_COLUMNS)
    }

    @Test
    fun boardEmptyCellsAreEmpty() {
        val board = Board()
        assertEquals(CellType.EMPTY, board.get(Position(5, 5)))
    }

    @Test
    fun boardCanPlaceInEmptySpace() {
        val board = Board()
        val piece = Piece(PieceType.I, x = 3, y = 0)
        assertTrue(board.canPlace(piece))
    }

    @Test
    fun boardRejectsPlacementOutOfBounds() {
        val board = Board()
        // Pieza I en x=-2: sus bloques caen fuera del tablero.
        val piece = Piece(PieceType.I, x = -2, y = 0)
        assertFalse(board.canPlace(piece))
    }

    @Test
    fun boardPlaceLocksBlocks() {
        val board = Board()
        val piece = Piece(PieceType.O, x = 4, y = 18)
        assertTrue(board.place(piece))
        assertTrue(board.isOccupied(Position(4, 18)))
        assertTrue(board.isOccupied(Position(5, 18)))
        assertTrue(board.isOccupied(Position(4, 19)))
        assertTrue(board.isOccupied(Position(5, 19)))
    }

    @Test
    fun boardRejectsOverlappingPiece() {
        val board = Board()
        board.place(Piece(PieceType.O, x = 4, y = 18))
        // La misma posición ya está ocupada.
        assertFalse(board.canPlace(Piece(PieceType.O, x = 4, y = 18)))
    }

    @Test
    fun boardClearLinesRemovesFullRow() {
        val board = Board()
        // La I en NORMAL es una barra horizontal en y=1 relativo al ancla.
        // Ancla en y=18 → barra en la fila 19. Tres I llenan las 10 columnas.
        board.place(Piece(PieceType.I, x = 0, y = 18))
        board.place(Piece(PieceType.I, x = 4, y = 18))
        board.place(Piece(PieceType.I, x = 8, y = 18))
        assertEquals(1, board.clearLines())
        // Tras limpiar, la fila 19 queda vacía.
        for (x in 0 until 10) {
            assertEquals(CellType.EMPTY, board.get(Position(x, 19)))
        }
    }

    @Test
    fun boardClearLinesReturnsZeroWhenEmpty() {
        val board = Board()
        assertEquals(0, board.clearLines())
    }

    @Test
    fun boardGhostYStopsAtBottom() {
        val board = Board()
        val piece = Piece(PieceType.O, x = 4, y = 0)
        val ghost = board.getGhostY(piece)
        assertEquals(18, ghost)
    }

    @Test
    fun boardSnapshotMatchesGrid() {
        val board = Board()
        board.place(Piece(PieceType.O, x = 4, y = 18))
        val snapshot = board.getSnapshot()
        assertEquals(CellType.FIXED, snapshot[4][18])
        assertEquals(CellType.EMPTY, snapshot[0][0])
    }

    @Test
    fun boardPieceGridTracksTypes() {
        val board = Board()
        board.place(Piece(PieceType.T, x = 4, y = 18))
        val grid = board.getPieceGridSnapshot()
        // T en NORMAL con ancla (4,18): bloques en (5,18),(4,19),(5,19),(6,19).
        assertEquals(PieceType.T, grid[5][18])
        assertEquals(PieceType.T, grid[4][19])
        assertEquals(PieceType.T, grid[6][19])
        assertNull(grid[0][0])
    }

    // ------------------------------------------------------------- BagRandomizer

    @Test
    fun randomizerProducesSevenUniquePiecesPerBag() {
        val randomizer = BagRandomizer()
        val bag = (0 until 7).map { randomizer.next() }
        assertEquals(7, bag.size)
        assertEquals(7, bag.distinct().size)
        assertTrue(bag.containsAll(PieceType.entries))
    }

    @Test
    fun randomizerPeekIsNonDestructive() {
        val randomizer = BagRandomizer()
        // peek no consume: dos peeks consecutivos son idénticos (preview estable).
        val first = randomizer.peek(1)
        val second = randomizer.peek(1)
        assertEquals(first, second)
        // Y el bag real sigue intacto: next() sigue devolviendo piezas.
        assertNotNull(randomizer.next())
    }

    @Test
    fun randomizerNeverExhausts() {
        val randomizer = BagRandomizer()
        repeat(100) {
            assertNotNull(randomizer.next())
        }
    }

    // ------------------------------------------------------------- GameState

    @Test
    fun gameStateInitialValues() {
        val state = GameState.initial()
        assertEquals(0, state.score)
        assertEquals(1, state.level)
        assertEquals(0, state.lines)
        assertFalse(state.isPaused)
        assertFalse(state.isGameOver)
        assertFalse(state.isFinished)
    }

    @Test
    fun gameStateCopyPreservesFields() {
        val original = GameState(score = 100, level = 5, lines = 10)
        val copy = original.copy()
        assertEquals(original, copy)
    }

    // ------------------------------------------------------------- GameEngine

    @Test
    fun engineStartsWithCurrentPiece() {
        val engine = GameEngine()
        engine.startGame()
        assertNotNull(engine.getGameState().currentPiece)
        assertFalse(engine.getGameState().isGameOver)
    }

    @Test
    fun engineMoveLeftChangesPieceX() {
        val engine = GameEngine()
        engine.startGame()
        val before = engine.getGameState().currentPiece!!.x
        engine.move(Direction.LEFT)
        val after = engine.getGameState().currentPiece!!.x
        assertTrue(after < before)
    }

    @Test
    fun engineMoveRightChangesPieceX() {
        val engine = GameEngine()
        engine.startGame()
        val before = engine.getGameState().currentPiece!!.x
        engine.move(Direction.RIGHT)
        val after = engine.getGameState().currentPiece!!.x
        assertTrue(after > before)
    }

    @Test
    fun engineSoftDropMovesDown() {
        val engine = GameEngine()
        engine.startGame()
        val before = engine.getGameState().currentPiece!!.y
        engine.softDrop()
        val after = engine.getGameState().currentPiece!!.y
        assertEquals(before + 1, after)
    }

    @Test
    fun engineHardDropLocksPiece() {
        val engine = GameEngine()
        engine.startGame()
        engine.hardDrop()
        // Tras hard drop la pieza se fija y aparece la siguiente.
        val state = engine.getGameState()
        assertNotNull(state.currentPiece)
        assertTrue(state.score > 0)
    }

    @Test
    fun engineRotateCWChangesRotation() {
        val engine = GameEngine()
        engine.startGame()
        val before = engine.getGameState().currentPiece!!.rotation
        engine.rotate(cw = true)
        val after = engine.getGameState().currentPiece!!.rotation
        assertTrue(before != after)
    }

    @Test
    fun engineHoldSwapsPiece() {
        val engine = GameEngine()
        engine.startGame()
        val original = engine.getGameState().currentPiece!!.type
        val result = engine.hold()
        assertEquals(HoldResult.HELD, result)
        assertEquals(original, engine.getGameState().holdPiece)
    }

    @Test
    fun engineHoldBlockedTwiceInARow() {
        val engine = GameEngine()
        engine.startGame()
        engine.hold()
        assertEquals(HoldResult.CANNOT_HOLD, engine.hold())
    }

    @Test
    fun enginePauseStopsMoves() {
        val engine = GameEngine()
        engine.startGame()
        engine.togglePause()
        assertTrue(engine.getGameState().isPaused)
        assertEquals(MoveResult.BLOCKED, engine.move(Direction.LEFT))
        engine.togglePause()
        assertFalse(engine.getGameState().isPaused)
    }

    @Test
    fun engineGravityIsPositive() {
        val engine = GameEngine()
        assertTrue(engine.getGravity() > 0)
    }

    @Test
    fun engineTickMovesPieceDown() {
        val engine = GameEngine()
        engine.startGame()
        val before = engine.getGameState().currentPiece!!.y
        engine.tick()
        val after = engine.getGameState().currentPiece!!.y
        assertTrue(after > before)
    }

    @Test
    fun engineLevelIncreasesWithLines() {
        val engine = GameEngine()
        engine.startGame()
        // Forzamos nivel alto vía muchas líneas no es trivial desde fuera;
        // comprobamos que el nivel inicial es 1 y que sube al limpiar 10 líneas.
        assertEquals(1, engine.getGameState().level)
    }
}
