package com.tetris.game.core.game

import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Sistema de niveles clásico de Tetris (RC7: 25 niveles / 5 fases).
 *
 * - Un nivel = 10 líneas (regla oficial del Tetris original).
 * - 25 niveles agrupados en 5 fases de 5 niveles:
 *     Fase 1 -> niveles  1- 5
 *     Fase 2 -> niveles  6-10
 *     Fase 3 -> niveles 11-15
 *     Fase 4 -> niveles 16-20
 *     Fase 5 -> niveles 21-25
 * - [phaseForLevel] es la ÚNICA fuente de verdad nivel -> fase. Tanto las
 *   transiciones normales (RC7) como el selector de nivel inicial (RC7.x)
 *   y el continue (RC7.continue) pasan por ella. PROHIBIDO duplicar esta
 *   relación con números mágicos en otros sitios.
 * - La gravedad sigue una curva exponencial suave inspirada en la familia
 *   NES / Guideline moderna, recalibrada para pantalla táctil (RC8.2):
 *
 *   `gravity(level) = INITIAL_SPEED_MS * GRAVITY_RATE^(level-1)` ms por fila,
 *   con suelo de jugabilidad [MIN_SPEED_MS] que se alcanza en nivel 25
 *   (Normal ~156 ms, Difícil ~130 ms, Fácil ~195 ms).
 *
 * - Vueltas (RC7): al completar el nivel 25 se muestra la pantalla de
 *   victoria y, al terminarla, se inicia la Vuelta 2 desde el nivel 1 con
 *   la única diferencia de una velocidad global ligeramente mayor
 *   ([vueltaSpeedFactor]).
 */
object LevelSystem {

    /** Líneas necesarias por nivel (regla clásica). */
    const val LINES_PER_LEVEL = 10

    /** Número total de niveles (RC7). */
    const val MAX_LEVEL = 25

    /** Niveles por fase (RC7). */
    const val LEVELS_PER_PHASE = 5

    /** Número total de fases (RC7). */
    const val PHASE_COUNT = 5

    /** Niveles que cierran cada fase: 5, 10, 15, 20, 25 (RC7). */
    val PHASE_END_LEVELS: List<Int> = List(PHASE_COUNT) { (it + 1) * LEVELS_PER_PHASE }

    /**
     * ÚNICA fuente de verdad nivel -> fase (RC7).
     * 1-5 -> 1, 6-10 -> 2, 11-15 -> 3, 16-20 -> 4, 21-25 -> 5.
     * Fuera de rango se satura (min 1, max [PHASE_COUNT]).
     */
    fun phaseForLevel(level: Int): Int =
        ((level - 1) / LEVELS_PER_PHASE).coerceIn(0, PHASE_COUNT - 1) + 1

    /** Primer nivel de una fase (1, 6, 11, 16, 21). */
    fun phaseStartLevel(phase: Int): Int = (phase - 1) * LEVELS_PER_PHASE + 1

    /** Último nivel de una fase (5, 10, 15, 20, 25). */
    fun phaseEndLevel(phase: Int): Int = phase * LEVELS_PER_PHASE

    /** True si el nivel cierra una fase (5, 10, 15, 20, 25). */
    fun isPhaseEnd(level: Int): Boolean = level in PHASE_END_LEVELS

    /**
     * Nivel inicial válido para el selector RC7.x: 1 o fin de fase
     * (1, 5, 10, 15, 20, 25). Cualquier otro valor se redondea al inicio
     * de su fase (p. ej. 3 -> 1, 13 -> 11) para mantener el invariante.
     */
    fun normalizeStartingLevel(level: Int): Int = when {
        level <= 1 -> 1
        level in PHASE_END_LEVELS -> level
        else -> phaseStartLevel(phaseForLevel(level))
    }

    /** Gravedad del nivel 1 (ms por fila) — 1 fila/segundo, cómoda. */
    const val INITIAL_SPEED_MS = 1000L

    /** Razón de progresión entre niveles consecutivos (exponencial suave RC8.2). */
    const val GRAVITY_RATE = 0.925f

    /** Suelo de jugabilidad: nunca más rápido que 80 ms/fila (nivel 25). */
    const val MIN_SPEED_MS = 80L

    /** Incremento relativo de velocidad global por vuelta adicional (RC7). */
    const val VUELTA_SPEED_STEP = 0.05f

    /**
     * Factor de velocidad global de una vuelta (RC7).
     * Vuelta 1 = 1.0; cada vuelta adicional es un 5 % más rápida en TODA la
     * partida (escala la velocidad base, no la curva entre niveles).
     */
    fun vueltaSpeedFactor(vuelta: Int): Float =
        1f + (vuelta - 1).coerceAtLeast(0) * VUELTA_SPEED_STEP

    /** Nivel para un total de líneas completadas (1-based, saturado a 25). */
    fun levelForLines(lines: Int): Int =
        (lines / LINES_PER_LEVEL + 1).coerceAtMost(MAX_LEVEL)

    /**
     * Líneas que faltan para alcanzar el siguiente nivel.
     * Basado en el módulo de líneas dentro del nivel actual, de modo que
     * funciona igual para partidas iniciadas en niveles altos (RC7.x):
     * empezar en el nivel 15 con 0 líneas muestra un objetivo de 10.
     */
    fun goalForLevel(level: Int, lines: Int): Int {
        val inLevel = lines % LINES_PER_LEVEL
        return LINES_PER_LEVEL - inLevel
    }

    /**
     * Factor de velocidad base según la dificultad seleccionada en ajustes.
     *
     * La dificultad escala ÚNICAMENTE la velocidad base con la que empieza la
     * partida; la progresión entre niveles se mantiene idéntica
     * (`Velocidad final = Velocidad base × Progresión del nivel`):
     *
     * - 0 = Fácil   (×0.80 → un 25 % más lenta)
     * - 1 = Normal  (×1.0  → velocidad actual exacta)
     * - 2 = Difícil (×1.20 → un 20 % más rápida)
     */
    fun difficultyFactor(difficulty: Int): Float = when (difficulty) {
        0 -> 0.80f
        2 -> 1.20f
        else -> 1f
    }

    /**
     * Gravedad en ms por fila para un nivel, siguiendo la curva exponencial
     * [GRAVITY_RATE]. Monótona decreciente: cada nivel cae más rápido que el
     * anterior (hasta llegar al suelo de jugabilidad [MIN_SPEED_MS]).
     *
     * [speedFactor] (de [difficultyFactor] × [vueltaSpeedFactor]) escala la
     * curva completa como una constante multiplicativa: la forma de la
     * progresión entre niveles es exactamente la misma para cualquier
     * dificultad y vuelta. Con 1f el resultado es la velocidad Normal.
     */
    fun gravityForLevel(level: Int, speedFactor: Float = 1f): Long {
        require(speedFactor > 0f) { "speedFactor debe ser positivo" }
        val base = (INITIAL_SPEED_MS * GRAVITY_RATE.toDouble().pow((level - 1).coerceAtLeast(0))).roundToLong()
        // El suelo también se escala para que la curva mantenga su forma exacta
        // en las tres dificultades y vueltas (Fácil nunca iguala a Normal).
        val floor = (MIN_SPEED_MS / speedFactor).roundToLong()
        return (base / speedFactor).roundToLong().coerceAtLeast(floor)
    }
}
