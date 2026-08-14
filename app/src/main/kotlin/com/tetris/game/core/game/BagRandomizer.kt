package com.tetris.game.core.game

import androidx.compose.runtime.Immutable
import kotlin.random.Random

/**
 * 7-Bag randomizer: each of the 7 pieces appears exactly once per bag,
 * in random order. Guarantees fair distribution and prevents long droughts.
 * Not serializable by design: the engine holds it as transient state.
 */
@Immutable
class BagRandomizer(private val seed: Long? = null) {

    private val random: Random = if (seed != null) Random(seed) else Random.Default
    private var bag: MutableList<PieceType> = emptyBag()

    /** The 7 tetrominoes in a bag. */
    companion object {
        val ALL_PIECES: List<PieceType> = listOf(
            PieceType.I, PieceType.J, PieceType.L,
            PieceType.O, PieceType.S, PieceType.T, PieceType.Z
        )
    }

    /** Draw the next piece, refilling the bag when empty. */
    fun next(): PieceType {
        if (bag.isEmpty()) bag = emptyBag()
        return bag.removeAt(random.nextInt(bag.size))
    }

    /**
     * Preview the next [count] pieces WITHOUT consuming them and WITHOUT
     * advancing the real random sequence (so `next()` results are unaffected).
     * The simulation uses a fixed-seed Random, so repeated peeks over the
     * same bag are stable (deterministic preview).
     */
    fun peek(count: Int): List<PieceType> {
        val previewBag = bag.toMutableList()
        val simRandom = Random(0)
        val result = mutableListOf<PieceType>()
        repeat(count) {
            if (previewBag.isEmpty()) {
                previewBag.addAll(ALL_PIECES.shuffled(simRandom))
            }
            result.add(previewBag.removeAt(simRandom.nextInt(previewBag.size)))
        }
        return result
    }

    /** Reset to a fresh, full bag. */
    fun reset() {
        bag = emptyBag()
    }

    private fun emptyBag(): MutableList<PieceType> = ALL_PIECES.shuffled(random).toMutableList()
}
