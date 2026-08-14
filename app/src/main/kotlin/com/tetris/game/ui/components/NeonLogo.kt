package com.tetris.game.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Logo del juego con efecto neón: tres capas de texto (glow cian, glow
 * violeta y núcleo con degradado) con pulso de intensidad suave.
 *
 * Responsive: el tamaño se calcula midiendo el texto con TextMeasurer
 * (vía [rememberFittedFontSize]) para que el título quepa SIEMPRE en una
 * única línea dentro de [fillFraction] del ancho disponible, sea cual sea la
 * resolución, densidad, escala de fuente del sistema o relación de aspecto.
 * Si el tamaño de diseño cabe, se usa tal cual (nunca se amplía); solo se
 * reduce cuando es necesario. Las tres capas comparten el mismo tamaño
 * calculado para que el efecto neón quede alineado.
 */
@Composable
fun NeonLogo(
    text: String = "TETRIS",
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 56.sp,
    fillFraction: Float = TITLE_FILL_FRACTION
) {
    val transition = rememberInfiniteTransition(label = "neonLogo")
    val pulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "neonPulse"
    )
    val glowAlpha = 0.55f + 0.45f * pulse

    val coreStyle = TextStyle(
        brush = Brush.linearGradient(
            listOf(Color(0xFF00E5FF), Color(0xFF7C4DFF), Color(0xFFFF6EC7))
        ),
        shadow = Shadow(Color.Black.copy(alpha = 0.75f), Offset(0f, 4f), 14f)
    )

    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val fitted = rememberFittedFontSize(
            text = text,
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            letterSpacing = 8.sp,
            style = TextStyle.Default,
            fillFraction = fillFraction
        )

        // Glow exterior cian (más amplio).
        Text(
            text = text,
            fontSize = fitted,
            fontWeight = FontWeight.Black,
            letterSpacing = 8.sp,
            style = TextStyle(
                shadow = Shadow(Color(0xFF00E5FF).copy(alpha = 0.85f * glowAlpha), Offset.Zero, 30f)
            ),
            color = Color(0xFF00E5FF).copy(alpha = 0.25f * glowAlpha),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
        // Glow violeta (segunda capa de profundidad).
        Text(
            text = text,
            fontSize = fitted,
            fontWeight = FontWeight.Black,
            letterSpacing = 8.sp,
            style = TextStyle(
                shadow = Shadow(Color(0xFF7C4DFF).copy(alpha = 0.9f * glowAlpha), Offset.Zero, 16f)
            ),
            color = Color(0xFF7C4DFF).copy(alpha = 0.30f * glowAlpha),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
        // Núcleo: degradado brillante con sombra dura para separarse del glow.
        Text(
            text = text,
            fontSize = fitted,
            fontWeight = FontWeight.Black,
            letterSpacing = 8.sp,
            style = coreStyle,
            modifier = Modifier.padding(vertical = 6.dp),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
    }
}
