package com.tetris.game.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tetris.game.core.game.Board
import com.tetris.game.core.game.CellType
import com.tetris.game.core.game.GameState
import com.tetris.game.core.game.Piece
import com.tetris.game.core.game.PieceType
import com.tetris.game.core.game.RotationState
import com.tetris.game.core.game.SRSSystem
import com.tetris.game.core.game.StarterBlocksDebug
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renderiza el tablero 10x20 desde [GameState] con un tamaño de celda exacto.
 *
 * - [cellSize] se calcula en la pantalla para que el tablero COMPLETO (10x20)
 *   quepa siempre en cualquier dispositivo, con márgenes.
 * - Sin ghost piece ni overlays (RC6): solo se pinta el estado real del
 *   tablero y la pieza activa; nada dibujado fuera de la matriz lógica.
 * - Sombras ligeras bajo cada celda (efecto 3D de la propia celda).
 * - Animación al borrar líneas: flash blanco + partículas discretas.
 */
@Composable
fun TetrisBoard(
    state: GameState,
    modifier: Modifier = Modifier,
    cellSize: Dp,
    cellHeight: Dp = cellSize
) {
    val context = LocalContext.current
    val board = state.board
    val pieceTypes = state.boardPieceTypes

    val fixedColors = remember(state, context) {
        Array(Board.BOARD_COLUMNS) { x ->
            Array(Board.BOARD_ROWS) { y ->
                pieceTypes.getOrNull(x)?.getOrNull(y)
                    ?.let { type -> pieceColor(type, context) }
                    ?: Color(0xFF5A5A72)
            }
        }
    }
    val currentPieceColor = remember(state, context) {
        state.currentPiece?.let { pieceColor(it.type, context) }
    }

    // (diagnóstico RC5) validación del snapshot que la UI recibe: los starters
    // del mirror deben estar FIXED en este snapshot, o hay divergencia de etapa.
    if (StarterBlocksDebug.enabled) {
        StarterBlocksDebug.validateSnapshot(board, "TetrisBoard.render")
    }

    // Animación de líneas borradas: 0 -> 1 en cuanto hay filas nuevas.
    val clearedRows = state.clearedRows
    val clearProgress = remember { Animatable(0f) }
    LaunchedEffect(clearedRows) {
        if (clearedRows.isNotEmpty()) {
            clearProgress.snapTo(0f)
            clearProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing)
            )
        }
    }

    Canvas(
        modifier = modifier.size(
            width = cellSize * Board.BOARD_COLUMNS,
            height = cellHeight * Board.BOARD_ROWS
        )
    ) {
        val cellW = cellSize.toPx()
        val cellH = cellHeight.toPx()
        val gap = cellW * 0.06f
        val radius = CornerRadius(cellW * 0.14f, cellW * 0.14f)
        val shadowOffset = cellW * 0.07f
        val shadowColor = Color.Black.copy(alpha = 0.38f)

        // Borde sutil del tablero (fondo plano opaco detrás)
        drawRoundRect(
            color = Color(0xFF232A44),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(cellW * 0.18f, cellW * 0.18f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = cellW * 0.08f)
        )

        // Celdas fijadas (board es column-major: board[x][y])
        for (x in 0 until Board.BOARD_COLUMNS) {
            for (y in 0 until Board.BOARD_ROWS) {
                if (board[x][y] == CellType.FIXED) {
                    val color = fixedColors[x][y]
                    drawShadowedCell(
                        color = color,
                        x = x, y = y,
                        cellW = cellW, cellH = cellH, gap = gap,
                        radius = radius, shadowOffset = shadowOffset, shadowColor = shadowColor
                    )
                }
            }
        }

        // Ghost piece (RC7, recuperada de RC5): proyección semi-transparente de
        // la pieza activa en su posición de caída (state.ghostY). Es una capa
        // VISUAL derivada del estado real (nunca un bloque con colisión).
        val piece = state.currentPiece
        if (piece != null && currentPieceColor != null) {
            val dy = state.ghostY - piece.y
            for (block in piece.getBlocks()) {
                val gx = block.x
                val gy = block.y + dy
                if (gy in 0 until Board.BOARD_ROWS && gx in 0 until Board.BOARD_COLUMNS) {
                    val occupied = board[gx][gy] == CellType.FIXED
                    if (!occupied) {
                        drawRoundRect(
                            color = currentPieceColor.copy(alpha = 0.22f),
                            topLeft = Offset(gx * cellW + gap / 2, gy * cellH + gap / 2),
                            size = Size(cellW - gap, cellH - gap),
                            cornerRadius = radius
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.10f),
                            topLeft = Offset(gx * cellW + gap / 2, gy * cellH + gap / 2),
                            size = Size(cellW - gap, cellH - gap),
                            cornerRadius = radius,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = cellW * 0.05f)
                        )
                    }
                }
            }
        }

        // Pieza actual (sin ghost piece: corrección RC6 — nada dibujado fuera
        // de la matriz real; el fantasma era una capa visual independiente)
        if (piece != null && currentPieceColor != null) {
            for (block in piece.getBlocks()) {
                if (block.y in 0 until Board.BOARD_ROWS && block.x in 0 until Board.BOARD_COLUMNS) {
                    drawShadowedCell(
                        color = currentPieceColor,
                        x = block.x, y = block.y,
                        cellW = cellW, cellH = cellH, gap = gap,
                        radius = radius, shadowOffset = shadowOffset, shadowColor = shadowColor
                    )
                    // Brillo superior (efecto 3D clásico)
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.20f),
                        topLeft = Offset(block.x * cellW + gap / 2, block.y * cellH + gap / 2),
                        size = Size(cellW - gap, cellH * 0.32f - gap / 2),
                        cornerRadius = radius
                    )
                }
            }
        }

        // Animación de líneas borradas: flash + partículas + anillo expansivo
        if (clearedRows.isNotEmpty()) {
            val p = clearProgress.value
            if (p in 0f..1f) {
                val flashAlpha = (1f - p) * 0.85f
                for (y in clearedRows) {
                    for (x in 0 until Board.BOARD_COLUMNS) {
                        val cx = x * cellW + cellW / 2f
                        val cy = y * cellH + cellH / 2f
                        // Flash blanco inicial.
                        drawRoundRect(
                            color = Color.White.copy(alpha = flashAlpha),
                            topLeft = Offset(x * cellW + gap / 2, y * cellH + gap / 2),
                            size = Size(cellW - gap, cellH - gap),
                            cornerRadius = radius
                        )
                        // Flash de color (brillo del color de la pieza) al 2º tiempo.
                        val base = fixedColors[x][y]
                        drawRoundRect(
                            color = base.copy(alpha = (1f - p) * 0.55f * (1f - p)),
                            topLeft = Offset(x * cellW + gap / 2, y * cellH + gap / 2),
                            size = Size(cellW - gap, cellH - gap),
                            cornerRadius = radius
                        )
                        // Anillo expansivo (onda de choque) por celda.
                        val ringR = cellW * (0.35f + p * 1.5f)
                        drawCircle(
                            color = base.copy(alpha = (1f - p) * 0.5f),
                            radius = ringR,
                            center = Offset(cx, cy),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = cellW * 0.12f * (1f - p))
                        )
                        // Partículas discretas: 3 por celda, dirección determinista
                        for (i in 0 until 3) {
                            val angle = ((x * 47 + y * 31 + i * 89) % 360) * Math.PI / 180.0
                            val dist = p * cellW * (1.3f + (i % 3) * 0.9f)
                            val px = cx + (cos(angle) * dist).toFloat()
                            val py = cy + (sin(angle) * dist).toFloat()
                            val pr = (cellW * 0.20f * (1f - p)).coerceAtLeast(0.6f)
                            drawCircle(
                                color = base.copy(alpha = (1f - p) * 0.9f),
                                radius = pr,
                                center = Offset(px, py)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Dibuja una celda con sombra ligera y cuerpo principal. */
private fun DrawScope.drawShadowedCell(
    color: Color,
    x: Int,
    y: Int,
    cellW: Float,
    cellH: Float,
    gap: Float,
    radius: CornerRadius,
    shadowOffset: Float,
    shadowColor: Color
) {
    drawRoundRect(
        color = shadowColor,
        topLeft = Offset(x * cellW + gap / 2 + shadowOffset, y * cellH + gap / 2 + shadowOffset),
        size = Size(cellW - gap, cellH - gap),
        cornerRadius = radius
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(x * cellW + gap / 2, y * cellH + gap / 2),
        size = Size(cellW - gap, cellH - gap),
        cornerRadius = radius
    )
}

/** Resuelve el color Compose del recurso de color de la pieza. */
fun pieceColor(type: PieceType, context: android.content.Context): Color {
    val res = when (type) {
        PieceType.I -> com.tetris.game.R.color.piece_i
        PieceType.J -> com.tetris.game.R.color.piece_j
        PieceType.L -> com.tetris.game.R.color.piece_l
        PieceType.O -> com.tetris.game.R.color.piece_o
        PieceType.S -> com.tetris.game.R.color.piece_s
        PieceType.T -> com.tetris.game.R.color.piece_t
        PieceType.Z -> com.tetris.game.R.color.piece_z
    }
    return Color(context.getColor(res))
}

/** Miniatura de una pieza (next/hold): dibuja la forma SRS centrada. */
@Composable
fun PiecePreview(
    type: PieceType?,
    modifier: Modifier = Modifier,
    cellSize: Float? = null
) {
    val context = LocalContext.current
    val color = remember(type, context) {
        type?.let { pieceColor(it, context) } ?: Color.Transparent
    }
    val shape = remember(type) {
        type?.let { SRSSystem.getShape(it, RotationState.NORMAL) } ?: emptyList()
    }
    Canvas(modifier = modifier) {
        if (shape.isEmpty()) return@Canvas
        val minX = shape.minOfOrNull { it.x } ?: 0
        val minY = shape.minOfOrNull { it.y } ?: 0
        val cols = (shape.maxOfOrNull { it.x } ?: 0) - minX + 1
        val rows = (shape.maxOfOrNull { it.y } ?: 0) - minY + 1
        // Con cellSize null (NEXT/HOLD) la celda se recalcula con el espacio
        // real del contenedor: la pieza llena el recuadro (margen de 2 dp por
        // lado), queda perfectamente centrada y nunca se recorta en ninguna
        // orientación. Con cellSize fijo (menú principal) se conserva el
        // comportamiento original sin centrar.
        val marginPx = 2.dp.toPx()
        val cell: Float = cellSize ?: minOf(
            (size.width - marginPx * 2f) / cols.toFloat(),
            (size.height - marginPx * 2f) / rows.toFloat()
        )
        val offsetX = if (cellSize == null) (size.width - cols.toFloat() * cell) / 2f else 0f
        val offsetY = if (cellSize == null) (size.height - rows.toFloat() * cell) / 2f else 0f
        for (pos in shape) {
            val px = offsetX + (pos.x - minX).toFloat() * cell
            val py = offsetY + (pos.y - minY).toFloat() * cell
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.35f),
                topLeft = Offset(px + 1.5f, py + 1.5f),
                size = Size(cell * 0.9f, cell * 0.9f),
                cornerRadius = CornerRadius(2f, 2f)
            )
            drawRoundRect(
                color = color,
                topLeft = Offset(px, py),
                size = Size(cell * 0.9f, cell * 0.9f),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }
    }
}
