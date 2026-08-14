package com.tetris.game.core.game

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/**
 * Tetris core model — single source of truth for coordinates.
 *
 * Coordinate system:
 * - x: column on the board (0..BOARD_COLUMNS-1), grows right.
 * - y: row on the board (0..BOARD_ROWS-1), grows DOWN (top row = 0).
 * - A piece's (x, y) is the anchor: the top-left corner of its SRS bounding box.
 * - Blocks are computed as [SRSSystem] shape + anchor. There is exactly ONE
 *   collision model: [Board.canPlace] checks piece blocks against the grid.
 */

// ============================================================================
// PIECE TYPES
// ============================================================================

/** The seven Tetris pieces. */
@Serializable
@Immutable
enum class PieceType {
    I, J, L, O, S, T, Z;

    /** Primary fill color resource id. */
    fun getColor(): Int {
        return when (this) {
            PieceType.I -> com.tetris.game.R.color.piece_i
            PieceType.J -> com.tetris.game.R.color.piece_j
            PieceType.L -> com.tetris.game.R.color.piece_l
            PieceType.O -> com.tetris.game.R.color.piece_o
            PieceType.S -> com.tetris.game.R.color.piece_s
            PieceType.T -> com.tetris.game.R.color.piece_t
            PieceType.Z -> com.tetris.game.R.color.piece_z
        }
    }

    /** Secondary accent color resource id. */
    fun getAccentColor(): Int {
        return when (this) {
            PieceType.I -> com.tetris.game.R.color.cyan_500
            PieceType.J -> com.tetris.game.R.color.blue_500
            PieceType.L -> com.tetris.game.R.color.amber_500
            PieceType.O -> com.tetris.game.R.color.yellow_500
            PieceType.S -> com.tetris.game.R.color.green_500
            PieceType.T -> com.tetris.game.R.color.purple_400
            PieceType.Z -> com.tetris.game.R.color.pink_500
        }
    }
}

// ============================================================================
// GEOMETRY
// ============================================================================

/** A cell coordinate on the board or a relative position inside a shape. */
@Serializable
@Immutable
data class Position(val x: Int, val y: Int) {
    operator fun plus(other: Position): Position = Position(x + other.x, y + other.y)
    fun shifted(dx: Int, dy: Int): Position = Position(x + dx, y + dy)
}

/** Rotation states used by SRS. 0 = spawn, 1 = CW, 2 = 180, 3 = CCW. */
@Serializable
enum class RotationState {
    NORMAL, RIGHT, DOWN, LEFT;

    /** Next state after a clockwise rotation. */
    fun rotatedCW(): RotationState = entries[(ordinal + 1) % 4]

    /** Next state after a counter-clockwise rotation. */
    fun rotatedCCW(): RotationState = entries[(ordinal + 3) % 4]
}

/** A single filled cell belonging to a piece. */
@Serializable
@Immutable
data class Block(val x: Int, val y: Int, val type: PieceType) {
    operator fun plus(pos: Position): Block = Block(x + pos.x, y + pos.y, type)
}

/**
 * A piece in play: type + rotation + anchor position on the board.
 * Blocks are derived from [SRSSystem.getShape] shifted by (x, y).
 */
@Serializable
@Immutable
data class Piece(
    val type: PieceType,
    val rotation: RotationState = RotationState.NORMAL,
    val x: Int = 0,
    val y: Int = 0
) {
    /** Absolute board cells occupied by this piece. */
    fun getBlocks(): List<Block> {
        return SRSSystem.getShape(type, rotation).map { Block(it.x + x, it.y + y, type) }
    }

    /** Shape relative to the anchor for the current rotation. */
    fun getShape(): List<Position> = SRSSystem.getShape(type, rotation)

    /** Copy with a new anchor position. */
    fun at(newX: Int, newY: Int): Piece = copy(x = newX, y = newY)

    /** Copy with a new rotation state. */
    fun rotated(newRotation: RotationState): Piece = copy(rotation = newRotation)
}

// ============================================================================
// BOARD
// ============================================================================

/** State of a board cell. */
@kotlinx.serialization.Serializable
enum class CellType {
    EMPTY, FIXED, GHOST
}

/**
 * The 10x20 game board.
 *
 * Rows are indexed from 0 (top, where pieces spawn) to 19 (bottom).
 * A few rows above the visible area (negative y) are tolerated during
 * collision checks so pieces can enter from the top; those cells are
 * treated as empty and lock-out (game over) is detected at lock time.
 */
class Board {
    companion object {
        const val BOARD_COLUMNS = 10
        const val BOARD_ROWS = 20

        /** Spawn anchor X so pieces are centered: (10 - width) / 2. */
        const val SPAWN_X = 3

        /** Spawn anchor Y: pieces enter from just above the visible area. */
        const val SPAWN_Y = -1

        /** Rows hidden above the visible area tolerated by collision checks. */
        const val HIDDEN_ROWS = 2

        /** Gravity at level 1, in milliseconds per row. */
        const val INITIAL_SPEED = 1000L

        /** Gravity reduction per level, in milliseconds. */
        const val SPEED_DECREMENT = 75L

        /** Fastest allowed gravity, in milliseconds per row. */
        const val MIN_SPEED = LevelSystem.MIN_SPEED_MS
    }

    private val cells = Array(BOARD_COLUMNS) { Array(BOARD_ROWS) { CellType.EMPTY } }

    /** Tipo de pieza que fijó cada celda (paralelo a [cells]); null si vacía. */
    private val pieceGrid = Array(BOARD_COLUMNS) { arrayOfNulls<PieceType>(BOARD_ROWS) }

    /** True if the x coordinate is inside the board. */
    fun isColumnValid(x: Int): Boolean = x in 0 until BOARD_COLUMNS

    /**
     * True if the position is inside the board, allowing the hidden rows
     * above the visible area (negative y down to -HIDDEN_ROWS).
     */
    fun isInside(pos: Position): Boolean {
        return pos.x in 0 until BOARD_COLUMNS && pos.y in -HIDDEN_ROWS until BOARD_ROWS
    }

    /** Cell at a position. Cells in the hidden area are always empty. */
    fun get(pos: Position): CellType {
        if (!isInside(pos)) return CellType.EMPTY
        if (pos.y < 0) return CellType.EMPTY
        return cells[pos.x][pos.y]
    }

    /** Set a cell. Positions outside the visible area are ignored. */
    fun set(pos: Position, cellType: CellType, pieceType: PieceType? = null) {
        if (pos.x in 0 until BOARD_COLUMNS && pos.y in 0 until BOARD_ROWS) {
            cells[pos.x][pos.y] = cellType
            pieceGrid[pos.x][pos.y] = if (cellType == CellType.FIXED) pieceType else null
        }
    }

    /** True if the cell holds a locked piece. */
    fun isOccupied(pos: Position): Boolean = get(pos) == CellType.FIXED

    /** True if every block of the piece fits inside the board and is free. */
    fun canPlace(piece: Piece): Boolean {
        val result = piece.getBlocks().all { block ->
            isInside(Position(block.x, block.y)) && !isOccupied(Position(block.x, block.y))
        }
        if (StarterBlocksDebug.enabled) {
            if (result) StarterBlocksDebug.checkNoStarterOverlap(piece, 0, 0)
            else StarterBlocksDebug.traceCollision(piece, 0, 0, this)
        }
        return result
    }

    /** True if the piece blocks fit when shifted by (dx, dy). */
    fun canPlace(piece: Piece, dx: Int, dy: Int): Boolean {
        val result = piece.getBlocks().all { block ->
            val pos = Position(block.x + dx, block.y + dy)
            isInside(pos) && !isOccupied(pos)
        }
        if (StarterBlocksDebug.enabled) {
            if (result) StarterBlocksDebug.checkNoStarterOverlap(piece, dx, dy)
            else StarterBlocksDebug.traceCollision(piece, dx, dy, this)
        }
        return result
    }

    /** Lock the piece blocks onto the board. Returns false if any block is above the visible area (lock out). */
    fun place(piece: Piece): Boolean {
        val blocks = piece.getBlocks()
        val lockOut = blocks.any { it.y < 0 }
        for (block in blocks) {
            set(Position(block.x, block.y), CellType.FIXED, piece.type)
        }
        return !lockOut
    }

    /** Clear all full rows, collapse the stack, and return the number of lines cleared. */
    fun clearLines(): Int {
        var cleared = 0
        var writeRow = BOARD_ROWS - 1

        for (row in BOARD_ROWS - 1 downTo 0) {
            val full = (0 until BOARD_COLUMNS).all { col ->
                cells[col][row] == CellType.FIXED
            }
            if (full) {
                cleared++
                // (diagnóstico RC5) las marcas de starter de una fila eliminada mueren.
                if (StarterBlocksDebug.enabled) {
                    for (col in 0 until BOARD_COLUMNS) StarterBlocksDebug.removeStarterCell(col, row)
                }
            } else {
                if (writeRow != row) {
                    for (col in 0 until BOARD_COLUMNS) {
                        cells[col][writeRow] = cells[col][row]
                        pieceGrid[col][writeRow] = pieceGrid[col][row]
                        // (diagnóstico RC5) la marca del destino se descarta y se
                        // hereda la de la fuente (si la tenía).
                        if (StarterBlocksDebug.enabled) {
                            StarterBlocksDebug.removeStarterCell(col, writeRow)
                            StarterBlocksDebug.moveStarterCell(col, row, col, writeRow)
                        }
                    }
                }
                writeRow--
            }
        }

        // Rows above the new stack are empty.
        for (row in 0..writeRow) {
            for (col in 0 until BOARD_COLUMNS) {
                cells[col][row] = CellType.EMPTY
                pieceGrid[col][row] = null
                // (diagnóstico RC5) las marcas de las filas vaciadas se descartan.
                if (StarterBlocksDebug.enabled) StarterBlocksDebug.removeStarterCell(col, row)
            }
        }

        return cleared
    }

    /** Lowest Y at which the piece can rest (ghost position). */
    fun getGhostY(piece: Piece): Int {
        var y = piece.y
        while (canPlace(piece, 0, y + 1 - piece.y)) {
            y++
        }
        return y
    }

    /** Deep copy of the board for UI rendering. */
    fun getSnapshot(): List<List<CellType>> {
        return List(BOARD_COLUMNS) { col ->
            List(BOARD_ROWS) { row -> cells[col][row] }
        }
    }

    /** Deep copy of the piece-type grid (parallel to [getSnapshot]). */
    fun getPieceGridSnapshot(): List<List<PieceType?>> {
        return List(BOARD_COLUMNS) { col ->
            List(BOARD_ROWS) { row -> pieceGrid[col][row] }
        }
    }

    /** Reset to an empty board. */
    fun clear() {
        for (col in 0 until BOARD_COLUMNS) {
            for (row in 0 until BOARD_ROWS) {
                cells[col][row] = CellType.EMPTY
                pieceGrid[col][row] = null
            }
        }
    }

    /**
     * Fila más alta ocupada por una pieza fijada (índice menor); devuelve
     * [BOARD_ROWS] si el tablero está vacío. Cuanto más pequeño, más llena
     * está la parte superior.
     */
    fun stackTop(): Int {
        for (y in 0 until BOARD_ROWS) {
            for (x in 0 until BOARD_COLUMNS) {
                if (cells[x][y] == CellType.FIXED) return y
            }
        }
        return BOARD_ROWS
    }

    /**
     * Inyecta filas de basura desde abajo (empuja la pila hacia arriba),
     * estilo Tetris clásico/PvP. Cada fila es `List<PieceType?>` con 10
     * columnas; `null` = hueco (celda vacía).
     *
     * Seguridad: solo inyecta si quedan libres al menos [rows.size] + 2 filas
     * superiores, de modo que la pieza pueda seguir entrando y la partida
     * nunca quede bloqueada. Devuelve false sin tocar el tablero si no hay
     * espacio (o si [rows] está vacía).
     */
    fun injectGarbage(rows: List<List<PieceType?>>): Boolean {
        if (rows.isEmpty()) return false
        val n = rows.size
        if (stackTop() < n + 2) return false // sin espacio seguro: se omite

        // (diagnóstico RC5) mirror de starters bajo inyección de basura: las
        // filas 0..n-1 originales se descartan; el resto sube n filas.
        if (StarterBlocksDebug.enabled) {
            for (y in 0 until n) {
                for (x in 0 until BOARD_COLUMNS) StarterBlocksDebug.removeStarterCell(x, y)
            }
            for (y in n until BOARD_ROWS) {
                for (x in 0 until BOARD_COLUMNS) StarterBlocksDebug.moveStarterCell(x, y, x, y - n)
            }
        }

        // Empujar la pila hacia arriba n filas (las que salen por arriba se
        // descartan; la guarda anterior garantiza que eran filas vacías).
        for (y in n until BOARD_ROWS) {
            for (x in 0 until BOARD_COLUMNS) {
                cells[x][y - n] = cells[x][y]
                pieceGrid[x][y - n] = pieceGrid[x][y]
            }
        }
        // Filas inferiores: basura con huecos garantizados.
        for (i in 0 until n) {
            val rowY = BOARD_ROWS - n + i
            for (x in 0 until BOARD_COLUMNS) {
                val type = rows[i][x]
                if (type != null) {
                    cells[x][rowY] = CellType.FIXED
                    pieceGrid[x][rowY] = type
                } else {
                    cells[x][rowY] = CellType.EMPTY
                    pieceGrid[x][rowY] = null
                }
            }
        }
        return true
    }

    /**
     * Coloca bloques fijos predefinidos sin empujar la pila existente.
     * Útil para starter blocks en niveles clave: se colocan directamente
     * en posiciones concretas, típicamente en la base del tablero.
     * Las celdas que ya están ocupadas no se sobrescriben.
     */
    fun placeStarterBlocks(positions: List<Position>) {
        val types = PieceType.entries
        var typeIdx = 0
        var placed = 0
        for (pos in positions) {
            if (pos.x in 0 until BOARD_COLUMNS && pos.y in 0 until BOARD_ROWS) {
                if (cells[pos.x][pos.y] == CellType.EMPTY) {
                    cells[pos.x][pos.y] = CellType.FIXED
                    pieceGrid[pos.x][pos.y] = types[typeIdx % types.size]
                    typeIdx++
                    placed++
                    // (diagnóstico RC5) mirror de celdas starter.
                    if (StarterBlocksDebug.enabled) StarterBlocksDebug.registerStarterCell(pos.x, pos.y)
                }
            }
        }
        if (StarterBlocksDebug.enabled) {
            StarterBlocksDebug.log(
                "placeStarterBlocks: solicitadas=${positions.size} colocadas=$placed " +
                    "omitidas=${positions.size - placed} | ${debugDump()}"
            )
        }
    }

    /**
     * Versión RC7 con tipo visual explícito por bloque (ajuste 2): los
     * starter blocks de fase llevan un [PieceType] deliberado (restos de
     * piezas variadas) en vez de una rotación genérica. Solo visual: todos
     * son FIXED y colisionan igual.
     */
    fun placeStarterBlocksTyped(typed: List<Pair<Position, PieceType>>) {
        var placed = 0
        for ((pos, type) in typed) {
            if (pos.x in 0 until BOARD_COLUMNS && pos.y in 0 until BOARD_ROWS) {
                if (cells[pos.x][pos.y] == CellType.EMPTY) {
                    cells[pos.x][pos.y] = CellType.FIXED
                    pieceGrid[pos.x][pos.y] = type
                    placed++
                    // (diagnóstico RC5) mirror de celdas starter.
                    if (StarterBlocksDebug.enabled) StarterBlocksDebug.registerStarterCell(pos.x, pos.y)
                }
            }
        }
        if (StarterBlocksDebug.enabled) {
            StarterBlocksDebug.log(
                "placeStarterBlocksTyped: solicitadas=${typed.size} colocadas=$placed | ${debugDump()}"
            )
        }
    }

    /** Instrumentación RC5: volcado compacto de cells + pieceGrid (diagnóstico). */
    fun debugDump(): String {
        val sb = StringBuilder("cells=")
        for (y in 0 until BOARD_ROWS) {
            for (x in 0 until BOARD_COLUMNS) {
                sb.append(if (cells[x][y] == CellType.FIXED) '#' else '.')
            }
            if (y < BOARD_ROWS - 1) sb.append('/')
        }
        sb.append(" pieceGrid=")
        for (y in 0 until BOARD_ROWS) {
            for (x in 0 until BOARD_COLUMNS) {
                sb.append(pieceGrid[x][y]?.name?.first() ?: '.')
            }
            if (y < BOARD_ROWS - 1) sb.append('/')
        }
        return sb.toString()
    }
}
