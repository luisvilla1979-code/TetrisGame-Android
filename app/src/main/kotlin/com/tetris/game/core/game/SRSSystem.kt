package com.tetris.game.core.game

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/**
 * SRS (Super Rotation System) — official Tetris guideline data.
 *
 * Provides:
 * - Piece shapes for each of the 4 rotation states, relative to the anchor
 *   (top-left corner of the piece's bounding box).
 * - Official wall kick tables for JLSTZ pieces and the I piece, indexed by
 *   rotation transition. The O piece never kicks.
 *
 * Shape tables follow the guideline layout: spawn state (NORMAL) has the
 * flat side of S/Z at the bottom and L/J's long side at the top. Each
 * subsequent state is the previous one rotated 90° CW on the 3x3/4x4 grid.
 */
@Serializable
@Immutable
object SRSSystem {

    /** Shape of a piece in a given rotation, relative to the anchor. */
    fun getShape(pieceType: PieceType, rotation: RotationState): List<Position> {
        return when (pieceType) {
            PieceType.I -> I_SHAPES[rotation.ordinal]
            PieceType.J -> J_SHAPES[rotation.ordinal]
            PieceType.L -> L_SHAPES[rotation.ordinal]
            PieceType.O -> O_SHAPES[rotation.ordinal]
            PieceType.S -> S_SHAPES[rotation.ordinal]
            PieceType.T -> T_SHAPES[rotation.ordinal]
            PieceType.Z -> Z_SHAPES[rotation.ordinal]
        }
    }

    /**
     * Official wall kick candidates for a from->to transition, tried in order.
     * The O piece only ever kicks (0,0).
     */
    fun getWallKicks(
        pieceType: PieceType,
        from: RotationState,
        to: RotationState
    ): List<Position> {
        if (pieceType == PieceType.O) return listOf(Position(0, 0))
        return if (pieceType == PieceType.I) I_KICKS[from.ordinal * 4 + to.ordinal]
        else JLSTZ_KICKS[from.ordinal * 4 + to.ordinal]
    }

    /**
     * T-spin corner count: how many of the 4 cells diagonally adjacent to the
     * T's pivot are occupied (fixed or out of bounds). 3+ is a T-spin.
     */
    fun countTSpinCorners(piece: Piece, board: Board): Int {
        if (piece.type != PieceType.T) return 0
        val pivotX = piece.x + 1
        val pivotY = piece.y + 1
        val corners = listOf(
            Position(pivotX - 1, pivotY - 1),
            Position(pivotX + 1, pivotY - 1),
            Position(pivotX - 1, pivotY + 1),
            Position(pivotX + 1, pivotY + 1)
        )
        return corners.count { corner ->
            !board.isInside(corner) || board.isOccupied(corner)
        }
    }

    // ============================================================================
    // SHAPE TABLES (order: NORMAL, RIGHT, DOWN, LEFT)
    // ============================================================================

    // I piece lives in a 4x4 box. Spawn: horizontal bar on the second row.
    private val I_SHAPES: List<List<Position>> = listOf(
        listOf(Position(0, 1), Position(1, 1), Position(2, 1), Position(3, 1)),
        listOf(Position(2, 0), Position(2, 1), Position(2, 2), Position(2, 3)),
        listOf(Position(0, 2), Position(1, 2), Position(2, 2), Position(3, 2)),
        listOf(Position(1, 0), Position(1, 1), Position(1, 2), Position(1, 3))
    )

    // J piece: 3x3 box. R0: bump bottom-left; R1: bump top-right;
    // R2: bump top-left; R3: bump bottom-right.
    private val J_SHAPES: List<List<Position>> = listOf(
        listOf(Position(0, 0), Position(0, 1), Position(1, 1), Position(2, 1)),
        listOf(Position(1, 0), Position(2, 0), Position(1, 1), Position(1, 2)),
        listOf(Position(0, 1), Position(1, 1), Position(2, 1), Position(2, 2)),
        listOf(Position(1, 0), Position(1, 1), Position(1, 2), Position(0, 2))
    )

    // L piece: 3x3 box. R0: bump bottom-right; R1: bump top-left;
    // R2: bump top-right; R3: bump bottom-left.
    private val L_SHAPES: List<List<Position>> = listOf(
        listOf(Position(2, 0), Position(0, 1), Position(1, 1), Position(2, 1)),
        listOf(Position(1, 0), Position(1, 1), Position(1, 2), Position(2, 2)),
        listOf(Position(0, 1), Position(1, 1), Position(2, 1), Position(0, 2)),
        listOf(Position(0, 0), Position(1, 0), Position(1, 1), Position(1, 2))
    )

    // O piece: 2x2 box, identical in every rotation.
    private val O_SHAPES: List<List<Position>> = listOf(
        listOf(Position(0, 0), Position(1, 0), Position(0, 1), Position(1, 1)),
        listOf(Position(0, 0), Position(1, 0), Position(0, 1), Position(1, 1)),
        listOf(Position(0, 0), Position(1, 0), Position(0, 1), Position(1, 1)),
        listOf(Position(0, 0), Position(1, 0), Position(0, 1), Position(1, 1))
    )

    // S piece: 3x3 box.
    private val S_SHAPES: List<List<Position>> = listOf(
        listOf(Position(1, 0), Position(2, 0), Position(0, 1), Position(1, 1)),
        listOf(Position(1, 0), Position(1, 1), Position(2, 1), Position(2, 2)),
        listOf(Position(0, 2), Position(1, 1), Position(1, 2), Position(2, 1)),
        listOf(Position(0, 0), Position(0, 1), Position(1, 1), Position(1, 2))
    )

    // T piece: 3x3 box.
    private val T_SHAPES: List<List<Position>> = listOf(
        listOf(Position(1, 0), Position(0, 1), Position(1, 1), Position(2, 1)),
        listOf(Position(1, 0), Position(1, 1), Position(1, 2), Position(2, 1)),
        listOf(Position(0, 1), Position(1, 1), Position(2, 1), Position(1, 2)),
        listOf(Position(1, 0), Position(0, 1), Position(1, 1), Position(1, 2))
    )

    // Z piece: 3x3 box.
    private val Z_SHAPES: List<List<Position>> = listOf(
        listOf(Position(0, 0), Position(1, 0), Position(1, 1), Position(2, 1)),
        listOf(Position(1, 1), Position(1, 2), Position(2, 0), Position(2, 1)),
        listOf(Position(0, 1), Position(1, 1), Position(1, 2), Position(2, 2)),
        listOf(Position(1, 0), Position(0, 1), Position(1, 1), Position(0, 2))
    )

    // ============================================================================
    // WALL KICK TABLES (official SRS guideline values)
    // ============================================================================

    /** 16-entry table: index = from.ordinal * 4 + to.ordinal. */
    private val JLSTZ_KICKS: List<List<Position>> = buildList {
        repeat(16) { add(emptyList()) }
        // Canonical CW transitions.
        set(0, 1, listOf(Position(0, 0), Position(-1, 0), Position(-1, 1), Position(0, -2), Position(-1, -2)))
        set(1, 2, listOf(Position(0, 0), Position(1, 0), Position(1, -1), Position(0, 2), Position(1, 2)))
        set(2, 3, listOf(Position(0, 0), Position(1, 0), Position(1, 1), Position(0, -2), Position(1, -2)))
        set(3, 0, listOf(Position(0, 0), Position(-1, 0), Position(-1, -1), Position(0, 2), Position(-1, 2)))
        // Canonical CCW transitions.
        set(0, 3, listOf(Position(0, 0), Position(1, 0), Position(1, 1), Position(0, -2), Position(1, -2)))
        set(3, 2, listOf(Position(0, 0), Position(-1, 0), Position(-1, -1), Position(0, 2), Position(-1, 2)))
        set(2, 1, listOf(Position(0, 0), Position(-1, 0), Position(-1, 1), Position(0, -2), Position(-1, -2)))
        set(1, 0, listOf(Position(0, 0), Position(1, 0), Position(1, -1), Position(0, 2), Position(1, 2)))
        // Identity transitions (never kicked).
        set(0, 0, listOf(Position(0, 0)))
        set(1, 1, listOf(Position(0, 0)))
        set(2, 2, listOf(Position(0, 0)))
        set(3, 3, listOf(Position(0, 0)))
        // 180-degree transitions: composed of two 90-degree kicks.
        set(0, 2, listOf(Position(0, 0), Position(-1, 0), Position(-1, 1), Position(0, -2), Position(-1, -2)))
        set(2, 0, listOf(Position(0, 0), Position(1, 0), Position(1, -1), Position(0, 2), Position(1, 2)))
        set(1, 3, listOf(Position(0, 0), Position(-1, 0), Position(-1, -1), Position(0, 2), Position(-1, 2)))
        set(3, 1, listOf(Position(0, 0), Position(1, 0), Position(1, 1), Position(0, -2), Position(1, -2)))
    }

    /** 16-entry I-piece kick table: index = from.ordinal * 4 + to.ordinal. */
    private val I_KICKS: List<List<Position>> = buildList {
        repeat(16) { add(emptyList()) }
        // Canonical CW transitions.
        set(0, 1, listOf(Position(0, 0), Position(-2, 0), Position(1, 0), Position(-2, -1), Position(1, 2)))
        set(1, 2, listOf(Position(0, 0), Position(-1, 0), Position(2, 0), Position(-1, 2), Position(2, -1)))
        set(2, 3, listOf(Position(0, 0), Position(2, 0), Position(-1, 0), Position(2, 1), Position(-1, -2)))
        set(3, 0, listOf(Position(0, 0), Position(1, 0), Position(-2, 0), Position(1, -2), Position(-2, 1)))
        // Canonical CCW transitions.
        set(0, 3, listOf(Position(0, 0), Position(-1, 0), Position(2, 0), Position(-1, 2), Position(2, -1)))
        set(3, 2, listOf(Position(0, 0), Position(-2, 0), Position(1, 0), Position(-2, -1), Position(1, 2)))
        set(2, 1, listOf(Position(0, 0), Position(1, 0), Position(-2, 0), Position(1, -2), Position(-2, 1)))
        set(1, 0, listOf(Position(0, 0), Position(2, 0), Position(-1, 0), Position(2, 1), Position(-1, -2)))
        // Identity transitions.
        set(0, 0, listOf(Position(0, 0)))
        set(1, 1, listOf(Position(0, 0)))
        set(2, 2, listOf(Position(0, 0)))
        set(3, 3, listOf(Position(0, 0)))
        // 180-degree transitions.
        set(0, 2, listOf(Position(0, 0), Position(-1, 0), Position(2, 0), Position(-1, 2), Position(2, -1)))
        set(2, 0, listOf(Position(0, 0), Position(1, 0), Position(-2, 0), Position(1, -2), Position(-2, 1)))
        set(1, 3, listOf(Position(0, 0), Position(2, 0), Position(-1, 0), Position(2, 1), Position(-1, -2)))
        set(3, 1, listOf(Position(0, 0), Position(-2, 0), Position(1, 0), Position(-2, -1), Position(1, 2)))
    }

    /** Local mutable-list helper: set(list, from, to, kicks). */
    private fun MutableList<List<Position>>.set(from: Int, to: Int, kicks: List<Position>) {
        this[from * 4 + to] = kicks
    }
}
