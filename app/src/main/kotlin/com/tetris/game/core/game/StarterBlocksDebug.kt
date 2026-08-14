package com.tetris.game.core.game

import com.tetris.game.BuildConfig

/**
 * Instrumentación de diagnóstico del pipeline de Starter Blocks.
 *
 * SOLO diagnóstico: ninguna ruta de este objeto altera la lógica del juego.
 * - PIPELINE_TRACE: logs de generación -> placeStarterBlocks -> publish -> UI.
 * - COLLISION_TRACE: detalle de cada rechazo de canPlace por culpa de un starter.
 * - SNAPSHOT_VALIDATION: conteo Board vs snapshot vs UI en cada eslabón.
 *
 * En builds RELEASE (BuildConfig.DEBUG = false) las guardas inline se propagan
 * a `if (false)` y R8 elimina todo el código de diagnóstico: la Release queda
 * sin logs y sin cambios funcionales.
 *
 * El mirror [activeStarterCells] se mantiene desde [Board] (placeStarterBlocks,
 * clearLines, injectGarbage) y permite distinguir en cualquier snapshot una
 * celda STARTER de una celda FIXED de pila/basura, y detectar divergencias.
 */
object StarterBlocksDebug {

    const val PIPELINE_TRACE = true
    const val COLLISION_TRACE = true
    const val SNAPSHOT_VALIDATION = true

    const val TAG = "STARTER_DBG"

    /** Guarda global: false en Release (R8 elimina el código muerto). */
    inline val enabled: Boolean get() = BuildConfig.DEBUG

    // ------------------------------------------------------------------ state

    /** Mirror de celdas starter VIVAS (x to y) — mantenido por Board. */
    val activeStarterCells: MutableSet<Pair<Int, Int>> = mutableSetOf()

    /** Última colocación: celdas colocadas y nivel en que ocurrió. */
    val lastPlaced: MutableSet<Pair<Int, Int>> = mutableSetOf()
    var lastPlacedLevel: Int = -1

    /** Pendiente de validar en el próximo eslabón (publish/UI). */
    var pendingValidation: Boolean = false

    private var snapshotBeforePlacement: Set<Pair<Int, Int>>? = null

    // ------------------------------------------------------------------ util

    inline fun hasStarters(): Boolean = activeStarterCells.isNotEmpty()

    inline fun log(msg: String) {
        if (enabled) println("[$TAG] $msg")
    }

    inline fun error(msg: String) {
        if (enabled) println("[$TAG][ERROR] $msg")
    }

    // ----------------------------------------------------------- mirror Board

    inline fun registerStarterCell(x: Int, y: Int) {
        activeStarterCells.add(x to y)
    }

    inline fun moveStarterCell(fromX: Int, fromY: Int, toX: Int, toY: Int) {
        val k = fromX to fromY
        if (k in activeStarterCells) {
            activeStarterCells.remove(k)
            activeStarterCells.add(toX to toY)
        }
    }

    inline fun removeStarterCell(x: Int, y: Int) {
        activeStarterCells.remove(x to y)
    }

    fun reset() {
        activeStarterCells.clear()
        lastPlaced.clear()
        lastPlacedLevel = -1
        pendingValidation = false
        snapshotBeforePlacement = null
    }

    // ----------------------------------------------------------- colocación

    /** Toma el estado del mirror justo antes de una colocación. */
    fun beginPlacement() {
        if (enabled) snapshotBeforePlacement = activeStarterCells.toSet()
    }

    /** Registra las celdas realmente colocadas por la última llamada. */
    fun endPlacement(level: Int) {
        if (!enabled) return
        val before = snapshotBeforePlacement ?: emptySet()
        val placed = activeStarterCells - before
        lastPlaced.clear()
        lastPlaced.addAll(placed)
        lastPlacedLevel = level
        pendingValidation = true
        snapshotBeforePlacement = null
        log("placeStarterBlocks: ${placed.size} celdas nuevas en nivel $level -> $placed")
    }

    // ------------------------------------------------------------- snapshots

    /** Cuántas celdas starter del mirror siguen FIXED en un snapshot. */
    fun countStartersIn(snapshot: List<List<CellType>>): Int {
        if (activeStarterCells.isEmpty()) return 0
        var n = 0
        for ((x, y) in activeStarterCells) {
            if (x in snapshot.indices && y in snapshot[x].indices && snapshot[x][y] == CellType.FIXED) n++
        }
        return n
    }

    /** Total de celdas FIXED en un snapshot. */
    fun countFixedIn(snapshot: List<List<CellType>>): Int {
        var n = 0
        for (col in snapshot) for (cell in col) if (cell == CellType.FIXED) n++
        return n
    }

    /**
     * Valida que el snapshot contenga EXACTAMENTE los starters del mirror.
     * - Mismatch -> ERROR con la etapa del pipeline.
     * - OK con [pendingValidation] -> log + volcado completo de celdas FIXED.
     */
    fun validateSnapshot(snapshot: List<List<CellType>>, stage: String) {
        if (!enabled || !SNAPSHOT_VALIDATION) return
        if (activeStarterCells.isEmpty()) return
        val tracked = activeStarterCells.size
        val found = countStartersIn(snapshot)
        if (found != tracked) {
            error("MISMATCH DE SNAPSHOT en '$stage': starters en Board=$tracked, starters visibles en snapshot=$found")
            dumpFixed(snapshot, stage)
        } else if (pendingValidation) {
            log("snapshot OK en '$stage': starters=$found/$tracked | FIXED totales=${countFixedIn(snapshot)}")
            dumpFixed(snapshot, stage)
            pendingValidation = false
        }
    }

    /** Volcado compacto de todas las celdas FIXED (marcadas con ,S si son starter). */
    fun dumpFixed(snapshot: List<List<CellType>>, stage: String) {
        if (!enabled || !PIPELINE_TRACE) return
        val sb = StringBuilder("celdas FIXED en '$stage': ")
        var count = 0
        for (x in snapshot.indices) {
            for (y in snapshot[x].indices) {
                if (snapshot[x][y] == CellType.FIXED) {
                    if (count > 0) sb.append(' ')
                    sb.append('(').append(x).append(',').append(y)
                    if ((x to y) in activeStarterCells) sb.append(",S")
                    sb.append(')')
                    count++
                }
            }
        }
        log("$sb total=$count")
    }

    // ------------------------------------------------------------ colisiones

    /**
     * Traza de rechazo de canPlace. Solo reporta cuando la celda bloqueante
     * es un STARTER (foco del diagnóstico) o FIXED de pila/basura; las salidas
     * del tablero se omiten para no ensuciar el log.
     */
    fun traceCollision(piece: Piece, dx: Int, dy: Int, board: Board) {
        if (!enabled || !COLLISION_TRACE) return
        for (b in piece.getBlocks()) {
            val pos = Position(b.x + dx, b.y + dy)
            if ((pos.x to pos.y) in activeStarterCells) {
                log(
                    "COLISIÓN por STARTER: pieza=${piece.type} rot=${piece.rotation} " +
                        "en (${piece.x},${piece.y}) dx=$dx dy=$dy | block=(${pos.x},${pos.y}) | " +
                        "motivo=celda FIXED starter"
                )
            } else if (board.isInside(pos) && board.get(pos) == CellType.FIXED) {
                log(
                    "COLISIÓN (pila/basura): pieza=${piece.type} rot=${piece.rotation} " +
                        "en (${piece.x},${piece.y}) dx=$dx dy=$dy | block=(${pos.x},${pos.y}) | " +
                        "motivo=celda FIXED no starter"
                )
            }
        }
    }

    /**
     * Detecta el caso imposible: canPlace devuelve TRUE ocupando una celda que
     * el mirror marca como starter (signo de divergencia Board/mirror).
     */
    fun checkNoStarterOverlap(piece: Piece, dx: Int, dy: Int) {
        if (!enabled || !COLLISION_TRACE) return
        for (b in piece.getBlocks()) {
            val pos = Position(b.x + dx, b.y + dy)
            if ((pos.x to pos.y) in activeStarterCells) {
                error(
                    "¡canPlace()=TRUE ocupa celda STARTER (${pos.x},${pos.y})! " +
                        "pieza=${piece.type} rot=${piece.rotation} en (${piece.x},${piece.y}) dx=$dx dy=$dy"
                )
            }
        }
    }
}
