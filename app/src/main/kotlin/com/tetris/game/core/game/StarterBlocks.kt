package com.tetris.game.core.game

/**
 * Bloques precolocados por fase (RC7) — formaciones DELIBERADAS estilo
 * Tetris NES, NUNCA aleatorias.
 *
 * Cada fase tiene una configuración única diseñada a mano y validada
 * automáticamente (tools/validate_phases.py): sin muros verticales, sin
 * filas casi llenas, zona de spawn libre, canales de respiración, sin
 * Game Over inmediato y con jugabilidad real (varias piezas válidas por
 * hueco; nunca una única pieza correcta).
 *
 * Reglas RC7:
 * - Los bloques aparecen al ENTRAR en los niveles fin de fase (5, 10, 15,
 *   20, 25) — el mismo mecanismo que ya usaba el motor, ahora con patrones
 *   fijos por fase en vez de aleatorios.
 * - [patternForPhase] es la ÚNICA fuente de verdad de las 5 configuraciones.
 *   RC7 (transiciones normales), RC7.x (selector de nivel inicial) y
 *   RC7.continue (CONTINUAR) la reutilizan. PROHIBIDO crear sistemas
 *   paralelos tipo `StarterBlocksForStartingLevel`.
 * - Tipos visuales variados (ajuste 2): cada bloque lleva un [PieceType]
 *   que parece un resto de una pieza distinta (mezcla de O/T/L/J/I/S/Z),
 *   solo visual — todos son FIXED y colisionan igual.
 */
object StarterBlocks {

    /** Niveles que reciben bloques de inicio (fines de fase RC7). */
    val MILESTONE_LEVELS: Set<Int> = LevelSystem.PHASE_END_LEVELS.toSet()

    // ------------------------------------------------------------------
    // Patrones diseñados (fila inferior anclada en y = BOARD_ROWS - 1).
    // 'X' = bloque. Cada string tiene EXACTAMENTE 10 columnas.
    // ------------------------------------------------------------------

    /** Patrones por fase, anclados en la base del tablero. */
    private val PHASE_PATTERNS: Map<Int, List<String>> = mapOf(
        // FASE 1 — "Colinas suaves": dos montículos redondeados, mucho aire,
        // canal amplio a la DERECHA (cols 7-8). 13 bloques.
        1 to listOf(
            "......X...",   // y=15
            ".....XX...",   // y=16
            "....XX....",   // y=17
            "...XXX....",   // y=18
            "..XXXXX...",   // y=19 (suelo)
        ),
        // FASE 2 — "Pozos gemelos": pilar con muesca + meseta central
        // escalonada + bloques a la derecha; DOS pozos (cols 1-2 y 5-6).
        // 22 bloques.
        2 to listOf(
            "X..XX.....",   // y=14
            "X..XX..X..",   // y=15
            "X..X......",   // y=16 (muesca)
            "...XX..XX.",   // y=17 (muesca pilar)
            "X......XX.",   // y=18 (muesca meseta)
            "X..XXX..XX",   // y=19
        ),
        // FASE 3 — "Acantilados": dos acantilados laterales que se estrechan
        // y ensanchan, canal CENTRO-IZQUIERDA (cols 3-4-5), torre derecha
        // con muescas. 26 bloques.
        3 to listOf(
            "XXX...XX..",   // y=13
            "XXX...XX..",   // y=14
            "X......XX.",   // y=15 (muesca izq)
            "XX......X.",   // y=16 (rompe muro col7)
            ".......X..",   // y=17 (hueco central)
            "XX.....XX.",   // y=18 (muesca der)
            "XXX...XX..",   // y=19
        ),
        // FASE 4 — "Ruinas": tres torres de alturas distintas con
        // ventanas/muescas, canal a la DERECHA (cols 8-9). 35 bloques.
        4 to listOf(
            "XX..XX....",   // y=11
            "XX..XXX...",   // y=12
            "....XXX...",   // y=13 (muesca izq)
            "XX..XXX...",   // y=14
            "XX.....X..",   // y=15 (muesca central)
            ".....XX...",   // y=16 (muesca izq)
            "XX........",   // y=17 (muesca central)
            "XX...XXX..",   // y=18
            "XXX..XXX..",   // y=19
        ),
        // FASE 5 — "Fortaleza": la gran final, la más densa; dos masas
        // laterales con patios intermedios, canal CENTRAL (cols 4-5) +
        // entrada semi a la derecha (8-9). 40 bloques.
        5 to listOf(
            "XXX..XX...",   // y=10
            "XXX..XX...",   // y=11
            "......XX..",   // y=12 (rompe muro col0)
            "XXX..XX...",   // y=13
            "XXX.......",   // y=14 (muesca der)
            ".......X..",   // y=15 (centinela)
            "XXX..XX...",   // y=16
            "X.....XX..",   // y=17 (muesca izq)
            "XXX..XX...",   // y=18
            "XXX..XXX..",   // y=19
        ),
    )

    /** Tipos visuales repartidos deliberadamente (restos de piezas variadas). */
    private val PHASE_TYPES: Map<Int, List<PieceType>> = mapOf(
        1 to listOf(PieceType.O, PieceType.T, PieceType.S, PieceType.J, PieceType.L, PieceType.I),
        2 to listOf(PieceType.J, PieceType.L, PieceType.T, PieceType.O, PieceType.Z, PieceType.S),
        3 to listOf(PieceType.T, PieceType.Z, PieceType.O, PieceType.I, PieceType.S, PieceType.L),
        4 to listOf(PieceType.L, PieceType.S, PieceType.T, PieceType.Z, PieceType.I, PieceType.J),
        5 to listOf(PieceType.Z, PieceType.O, PieceType.J, PieceType.T, PieceType.L, PieceType.S),
    )

    /**
     * ÚNICA fuente de verdad de las configuraciones de fase (RC7).
     * Devuelve las posiciones de los bloques de la fase, ancladas en la
     * base del tablero (la última fila del patrón toca el suelo).
     */
    fun patternForPhase(phase: Int): List<Position> {
        val rows = PHASE_PATTERNS[phase] ?: return emptyList()
        val topY = Board.BOARD_ROWS - rows.size
        val result = mutableListOf<Position>()
        rows.forEachIndexed { i, row ->
            require(row.length == Board.BOARD_COLUMNS) { "fila $i de fase $phase con ${row.length} columnas" }
            row.forEachIndexed { x, ch ->
                if (ch == 'X') result.add(Position(x, topY + i))
            }
        }
        return result
    }

    /**
     * Posiciones + tipo visual de cada bloque de la fase (ajuste 2).
     * El tipo se reparte cíclicamente con un desplazamiento por fila para
     * que parezcan restos de piezas distintas, NO un patrón de un solo color.
     */
    fun typedPatternForPhase(phase: Int): List<Pair<Position, PieceType>> {
        val positions = patternForPhase(phase)
        val types = PHASE_TYPES[phase] ?: PieceType.entries
        return positions.mapIndexed { index, pos ->
            pos to types[index % types.size]
        }
    }

    /**
     * Genera los bloques precolocados para un nivel dado (API RC6
     * compatible: se mantiene la firma con seed para no romper tests).
     * Retorna el patrón diseñado de la fase del nivel si el nivel es fin
     * de fase (5, 10, 15, 20, 25), o lista vacía en caso contrario.
     */
    fun generate(level: Int, seed: Long): List<Position> {
        if (level !in MILESTONE_LEVELS) return emptyList()
        return patternForPhase(LevelSystem.phaseForLevel(level))
    }

    /** Versión con tipos visuales variados (usa el motor en RC7). */
    fun generateTyped(level: Int): List<Pair<Position, PieceType>> {
        if (level !in MILESTONE_LEVELS) return emptyList()
        return typedPatternForPhase(LevelSystem.phaseForLevel(level))
    }

    /**
     * Verifica que la configuración es válida: la zona de spawn (filas 0-1)
     * tiene al menos 2 columnas completamente libres.
     */
    fun isValid(positions: List<Position>): Boolean {
        val occupiedInSpawn = positions.filter { it.y in 0..1 }.map { it.x }.toSet()
        val freeCols = (0 until Board.BOARD_COLUMNS).count { it !in occupiedInSpawn }
        return freeCols >= 2
    }
}
