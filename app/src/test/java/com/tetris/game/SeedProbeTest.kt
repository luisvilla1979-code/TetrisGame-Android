package com.tetris.game

import com.tetris.game.core.game.CellType
import com.tetris.game.core.game.Direction
import com.tetris.game.core.game.GameEngine
import com.tetris.game.core.game.MoveResult
import com.tetris.game.core.game.PieceType
import com.tetris.game.core.game.Position
import com.tetris.game.core.game.RotationResult
import com.tetris.game.core.game.RotationState
import com.tetris.game.core.game.SRSSystem
import org.junit.Test

/** Busca una semilla determinista para el bot en el flujo continue→nivel-up. */
class SeedProbeTest {
    private var cursor = 0

    private fun probe(seed: Long): Pair<Int, Int> {
        val engine = GameEngine()
        engine.setFixedRandomizerSeed(seed)
        engine.startGame(startLevel = 1, vuelta = 1)
        forceGameOver(engine)
        if (!engine.continueGame()) return -1 to -1
        cursor = 0
        var guard = 0
        var lines = 0
        var over = false
        while (guard < 600) {
            val s = engine.getGameState()
            if (s.isGameOver || s.isFinished) { over = true; break }
            lines = s.lines
            dropBest(engine)
            guard++
            if (engine.getGameState().lines >= 10) break
        }
        return engine.getGameState().lines to guard
    }

    @Test
    fun `probe semillas`() {
        for (seed in listOf(1L, 2L, 7L, 42L, 123L, 2026L, 2026_08_08L, 999L, 31337L, 777L)) {
            val (lines, guard) = probe(seed)
            println("PROBE seed=$seed lines=$lines guard=$guard")
        }
    }

    private fun forceGameOver(engine: GameEngine) {
        val f = GameEngine::class.java.getDeclaredField("isGameOver").apply { isAccessible = true }
        f.setBoolean(engine, true)
        val p = GameEngine::class.java.getDeclaredMethod("publish").apply { isAccessible = true }
        p.invoke(engine)
    }

    private fun dropBest(engine: GameEngine) {
        val state = engine.getGameState()
        val piece = state.currentPiece ?: return
        if (state.isGameOver || state.isFinished) return
        val board = state.board
        val candidates = mutableListOf<Triple<RotationState, Int, Int>>()
        for (targetRot in RotationState.entries) {
            val rotated = simulateRotation(piece.type, targetRot, piece.x, piece.y, board) ?: continue
            val ry = rotated.second
            val shape = SRSSystem.getShape(piece.type, targetRot)
            for (offset in 0 until 10) {
                val x = (cursor + offset) % 10
                var y = ry - 1
                while (true) {
                    val next = shape.map { Position(it.x + x, it.y + y + 1) }
                    val collide = next.any { b ->
                        b.x !in 0 until 10 || b.y >= 20 || (b.y >= 0 && board[b.x][b.y] == CellType.FIXED)
                    }
                    if (collide) break
                    y++
                }
                if (y < 0) continue
                val placed = shape.map { Position(it.x + x, it.y + y) }
                if (placed.any { it.y < 0 }) continue
                candidates.add(Triple(targetRot, x, evaluatePlacement(board, placed)))
            }
            cursor = (cursor + 3) % 10
        }
        candidates.sortByDescending { it.third }
        for ((rot, x, _) in candidates) {
            if (executeMove(engine, rot, x)) return
        }
        engine.hardDrop()
    }

    private fun simulateRotation(type: PieceType, target: RotationState, startX: Int, startY: Int, board: List<List<CellType>>): Pair<Int, Int>? {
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
                    b.x in 0 until 10 && b.y in -2 until 20 && !(b.y >= 0 && board[b.x][b.y] == CellType.FIXED)
                }
                if (fits) { x = cx; y = cy; current = next; placed = true; break }
            }
            if (!placed) return null
        }
        return x to y
    }

    private fun executeMove(engine: GameEngine, targetRotation: RotationState, targetX: Int): Boolean {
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

    private fun evaluatePlacement(board: List<List<CellType>>, placed: List<Position>): Int {
        val sim = Array(10) { x -> board[x].toTypedArray() }
        for (b in placed) sim[b.x][b.y] = CellType.FIXED
        val fullRows = (0 until 20).count { y -> (0 until 10).all { x -> sim[x][y] == CellType.FIXED } }
        var height = 0
        var maxColumn = 0
        for (x in 0 until 10) {
            val h = (0 until 20).count { y -> sim[x][y] == CellType.FIXED }
            height += h
            if (h > maxColumn) maxColumn = h
        }
        var holes = 0
        for (x in 0 until 10) {
            var seenBlock = false
            for (y in 0 until 20) {
                if (sim[x][y] == CellType.FIXED) seenBlock = true else if (seenBlock) holes++
            }
        }
        var lowestOpen = -1
        for (y in 0 until 20) {
            val hasHole = (0 until 10).any { x -> sim[x][y] != CellType.FIXED }
            if (hasHole) lowestOpen = y
        }
        val filledInLowest = if (lowestOpen >= 0) (0 until 10).count { x -> sim[x][lowestOpen] == CellType.FIXED } else 10
        return fullRows * 1_000_000 + filledInLowest * 1000 - holes * 250 - maxColumn * 20 - height * 3
    }
}
