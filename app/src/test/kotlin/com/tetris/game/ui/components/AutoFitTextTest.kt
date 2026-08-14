package com.tetris.game.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tetris.game.ui.screens.MenuHorizontalPadding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * VALIDACIÓN DE LA SOLUCIÓN RESPONSIVE DEL TÍTULO (TETRIS / ARCADE CLASSIC).
 *
 * Perfiles obligatorios: anchos 360 / 393 / 411 / 480 dp × fontScale 1.0 / 1.3 / 1.5.
 *
 * LIMITACIÓN DEL ENTORNO (demostrada empíricamente con un sondeo): el
 * TextMeasurer bajo Robolectric + modo LEGACY mide con una fuente stub de
 * 1 px por carácter, independiente del fontSize, del fontScale y de la
 * densidad (58 sp y 116 sp, fs 1.0 y 1.5, densidad 1.0 y 2.75 → "TETRIS"
 * mide siempre 6.0 px). Por tanto NO es posible validar aquí métricas reales
 * de píxel: esa verificación se hace en dispositivo real.
 *
 * Lo que SÍ se valida aquí, sin vacuidad:
 *  1) PROPIEDAD MATEMÁTICA DEL AUTOAJUSTE — en cualquier fuente real el ancho
 *     de un texto es lineal con su tamaño (avances de glifo e interletrado
 *     escalan con el em), de modo que ancho_renderizado = ancho_natural ×
 *     escala. Se comprueba para los 15 perfiles y un rango de anchos naturales
 *     que incluye desbordes severos (fontScale alto en pantallas estrechas):
 *     el resultado nunca supera el ancho disponible y la escala nunca amplía.
 *  2) WIRING / RENDERIZADO — AutoFitText y NeonLogo (las tres capas) se
 *     componen sin excepción en cada uno de los 15 perfiles con densidad y
 *     fontScale forzados, y exponen sus nodos de texto.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AutoFitTextTest {

    @get:Rule
    val compose = createComposeRule()

    private val widthsDp = listOf(360f, 393f, 411f, 480f)
    private val fontScales = listOf(1.0f, 1.3f, 1.5f)

    /** Ancho real disponible en MainMenuScreen: pantalla − 2 × padding del menú. */
    private fun availablePx(widthDp: Float, fraction: Float): Float =
        (widthDp - MenuHorizontalPadding.value * 2f) * fraction

    @Test
    fun autoFit_garantizaElAjuste_enLos15Perfiles() {
        for (width in widthsDp) {
            for (fontScale in fontScales) {
                val available = availablePx(width, TITLE_FILL_FRACTION)
                // Anchos naturales a fs=1.0 (px) que cubren desde títulos
                // pequeños hasta desbordes severos en pantallas estrechas.
                for (naturalAt1_0 in listOf(120f, 200f, 264f, 320f, 400f, 550f)) {
                    // El fontScale escala el sp linealmente (contrato de Android).
                    val natural = naturalAt1_0 * fontScale
                    val scale = autoFitScale(natural, available)
                    val fittedWidth = natural * scale
                    assertTrue(
                        "w=${width.toInt()}dp fs=$fontScale nat=$natural: desborda $fittedWidth > $available",
                        fittedWidth <= available + 0.001f
                    )
                    assertTrue(
                        "w=${width.toInt()}dp fs=$fontScale: el texto nunca amplía (scale=$scale)",
                        scale <= 1f
                    )
                }
                // Casos borde de la función pura.
                assertEquals("natural 0 → sin reducción", 1f, autoFitScale(0f, available), 0f)
                assertEquals("natural == disponible → escala 1", 1f, autoFitScale(available, available), 0f)
                assertTrue("natural > disponible → escala < 1", autoFitScale(available * 2f, available) < 1f)
            }
        }
    }

    @Test
    fun autoFit_renderizaSinExcepcion_enLos15Perfiles() {
        var failure: String? = null
        try {
            compose.setContent {
                for (width in widthsDp) {
                    for (fontScale in fontScales) {
                        CompositionLocalProvider(
                            LocalDensity provides Density(density = 2.75f, fontScale = fontScale)
                        ) {
                            Box(Modifier.requiredWidth(width.dp)) {
                                NeonLogo(text = "TETRIS", fontSize = 58.sp)
                                AutoFitText(
                                    text = "★  ARCADE CLASSIC  ★",
                                    fontSize = 13.sp,
                                    fillFraction = SUBTITLE_FILL_FRACTION,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 3.sp
                                )
                            }
                        }
                    }
                }
            }
            val total = widthsDp.size * fontScales.size
            // NeonLogo renderiza 3 capas de texto con el mismo contenido (glow ×2 + núcleo).
            compose.onAllNodesWithText("TETRIS").assertCountEquals(total * 3)
            compose.onAllNodesWithText("★  ARCADE CLASSIC  ★").assertCountEquals(total)
        } catch (e: Throwable) {
            failure = e.toString()
        }
        assertNull("Composición fallida en algún perfil: $failure", failure)
    }
}
