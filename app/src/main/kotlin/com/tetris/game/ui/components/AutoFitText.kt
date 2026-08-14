package com.tetris.game.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** Fracción del ancho disponible que ocupa el título por defecto (dentro del 80–90 %). */
const val TITLE_FILL_FRACTION = 0.85f

/** Fracción del ancho disponible que ocupa el subtítulo del menú. */
const val SUBTITLE_FILL_FRACTION = 0.9f

/**
 * Escala (≤ 1) necesaria para que un texto cuyo ancho natural medido es
 * [naturalWidthPx] quepa dentro de [availableWidthPx].
 *
 * Nunca amplía: si el texto ya cabe con su tamaño de diseño devuelve 1;
 * solo reduce cuando desborda el espacio disponible.
 */
internal fun autoFitScale(naturalWidthPx: Float, availableWidthPx: Float): Float =
    if (naturalWidthPx <= 0f) 1f else (availableWidthPx / naturalWidthPx).coerceAtMost(1f)

/**
 * Mide [text] al tamaño [fontSize] y devuelve el mayor tamaño (en sp) que lo
 * hace caber en [fillFraction] del ancho disponible de este scope.
 *
 * La medida se hace con la misma Density (y por tanto el mismo fontScale del
 * sistema) con la que se renderiza después, de modo que la cuenta es correcta
 * para CUALQUIER escala de fuente, densidad, resolución y ancho de pantalla:
 * si el texto cabe con el tamaño de diseño se usa ese (nunca se amplía);
 * si no, se reduce justo hasta encajar. Combinado con `maxLines = 1` y
 * `softWrap = false` en el render, el texto nunca se parte en dos líneas.
 */
@Composable
internal fun BoxWithConstraintsScope.rememberFittedFontSize(
    text: String,
    fontSize: TextUnit,
    fontWeight: FontWeight?,
    letterSpacing: TextUnit,
    style: TextStyle,
    fillFraction: Float
): TextUnit {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // El tamaño de diseño se expresa en sp (véase el contrato de la función).
    val baseSp = fontSize.value
    val fraction = fillFraction.coerceIn(0.01f, 1f)

    val measureStyle = style.copy(
        fontSize = fontSize,
        letterSpacing = letterSpacing,
        fontWeight = fontWeight ?: style.fontWeight
    )
    val layout = remember(
        text, fontSize, letterSpacing, fontWeight, measureStyle.fontFamily,
        maxWidth, density.fontScale, density.density
    ) {
        textMeasurer.measure(text = AnnotatedString(text), style = measureStyle)
    }

    val naturalWidthPx = layout.size.width.toFloat()
    val availablePx = with(density) { maxWidth.toPx() } * fraction
    return (baseSp * autoFitScale(naturalWidthPx, availablePx)).sp
}

/**
 * Texto con autoajuste responsive: ocupa [fillFraction] del ancho disponible
 * y reduce su tamaño solo cuando es necesario para caber (nunca lo amplía).
 * Garantiza una única línea: el texto nunca se parte ni se recorta.
 */
@Composable
fun AutoFitText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 58.sp,
    fillFraction: Float = TITLE_FILL_FRACTION,
    fontWeight: FontWeight? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    color: Color = Color.Unspecified,
    brush: Brush? = null,
    shadow: Shadow? = null,
    textAlign: TextAlign = TextAlign.Center
) {
    val baseStyle = TextStyle(brush = brush, shadow = shadow)
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val fitted = rememberFittedFontSize(
            text = text,
            fontSize = fontSize,
            fontWeight = fontWeight,
            letterSpacing = letterSpacing,
            style = baseStyle,
            fillFraction = fillFraction
        )
        Text(
            text = text,
            fontSize = fitted,
            fontWeight = fontWeight,
            letterSpacing = letterSpacing,
            color = color,
            style = baseStyle,
            textAlign = textAlign,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
    }
}
