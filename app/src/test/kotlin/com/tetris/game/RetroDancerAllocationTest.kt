package com.tetris.game

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.tetris.game.ui.components.RetroDancer
import com.tetris.game.ui.components.SignPaints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * PRUEBA DE LA CAUSA RAÍZ:
 *
 * Antes del fix, el draw lambda de RetroDancer creaba 2 `android.graphics.Paint`
 * + 2 `Typeface.create` por frame (~60fps × 5 s = ~600 asignaciones nativas por
 * celebración, únicas en toda la app). Esto saturaba el hilo UI (ANR) y
 * presionaba la memoria nativa (crash silencioso del proceso).
 *
 * Este test DEMUESTRA que, tras el fix, el contador de creaciones de Paint
 * permanece congelado mientras la animación avanza frames: los Paints se crean
 * UNA vez por composición (en `remember`), nunca por frame.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RetroDancerAllocationTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun paintsSeCreanUnaVezPorComposicionYNoPorFrame() {
        SignPaints.paintCreations.set(0)

        compose.setContent {
            RetroDancer(
                variant = 0,
                signText = "LEVEL\n2",
                modifier = Modifier.size(width = 220.dp, height = 250.dp)
            )
        }

        // Tras la primera composición: solo los 2 Paints del cartel (label+big).
        val afterFirstComposition = SignPaints.paintCreations.get()
        assertTrue(
            "Paints tras primera composición: $afterFirstComposition (esperado 2, no por-frame)",
            afterFirstComposition <= 2
        )

        // Avanzar 5 s de frames de animación (una celebración completa ~60fps).
        compose.mainClock.advanceTimeBy(5_000)

        val afterFrames = SignPaints.paintCreations.get()
        assertEquals(
            "El draw lambda NO debe asignar Paints por frame. " +
                "Creados tras 5s de animación: $afterFrames (antes del fix: ~600)",
            afterFirstComposition, afterFrames
        )
    }

    @Test
    fun recomposicionesYFramesNoCreanPaintsAdicionales() {
        SignPaints.paintCreations.set(0)

        compose.setContent {
            RetroDancer(
                variant = 1,
                signText = "LEVEL\n3",
                modifier = Modifier.size(width = 220.dp, height = 250.dp)
            )
        }
        compose.mainClock.advanceTimeBy(1_000)
        val trasComposicion1 = SignPaints.paintCreations.get()
        compose.mainClock.advanceTimeBy(4_000)
        assertEquals("Los frames tras la 1ª composición no deben crear Paints", trasComposicion1, SignPaints.paintCreations.get())
    }
}
