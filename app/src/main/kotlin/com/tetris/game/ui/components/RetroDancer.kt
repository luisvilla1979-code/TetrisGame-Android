package com.tetris.game.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 2π en Float (las funciones trigonométricas de kotlin.math sobrecargan). */
private val TWO_PI = (2.0 * PI).toFloat()

/**
 * Typeface del cartel, cacheado a nivel de clase: `Typeface.create` resuelve
 * la fuente en el runtime nativo y, si se llama dentro del draw lambda (que
 * corre cada frame ~60fps durante los 5 s de celebración), asigna cientos de
 * objetos nativos por celebración -> saturación del hilo UI (ANR) y presión
 * de memoria nativa (crash silencioso del proceso). Se crea UNA vez y se
 * reutiliza para siempre.
 */
private val SIGN_TYPEFACE: android.graphics.Typeface? by lazy {
    runCatching {
        android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
    }.getOrNull()
}

/**
 * Paints del cartel: también creados UNA vez por composición (no por frame).
 * El textSize se ajusta por frame (mutación barata de propiedad, sin
 * asignación nativa). Contador de diagnóstico para el test de asignación.
 */
internal class SignPaints(
    val label: android.graphics.Paint,
    val big: android.graphics.Paint
) {
    companion object {
        @JvmStatic
        internal val paintCreations = java.util.concurrent.atomic.AtomicInteger(0)
    }
}

internal fun createSignPaints(): SignPaints {
    SignPaints.paintCreations.incrementAndGet()
    val label = android.graphics.Paint().apply {
        isAntiAlias = true
        color = android.graphics.Color.WHITE
        typeface = SIGN_TYPEFACE
        textAlign = android.graphics.Paint.Align.CENTER
    }
    SignPaints.paintCreations.incrementAndGet()
    val big = android.graphics.Paint().apply {
        isAntiAlias = true
        color = 0xFFFFD54F.toInt()
        typeface = SIGN_TYPEFACE
        textAlign = android.graphics.Paint.Align.CENTER
    }
    return SignPaints(label, big)
}

/**
 * Bailarina pin-up retro en silueta estilizada, dibujada con primitivas.
 * Elegante y simpática (nada explícito): vestido de bikini con falda de
 * volantes, pose de baile can-can, brazos al aire y balanceo suave.
 *
 * [variant] cambia la paleta cada 5 niveles para dar sensación de progreso.
 * Con [signText] (p. ej. "LEVEL\n5") la bailarina sostiene un cartel grande
 * con el texto en dos líneas, animado junto a su balanceo.
 */
@Composable
fun RetroDancer(
    variant: Int,
    modifier: Modifier = Modifier,
    signText: String? = null
) {
    val palette = remember(variant) { DANCER_PALETTES[variant.mod(DANCER_PALETTES.size)] }
    val signLines = remember(signText) { signText?.split('\n')?.filter { it.isNotBlank() } ?: emptyList() }
    // Paints creados UNA vez por composición (fuera del draw lambda): el draw
    // lambda corre cada frame y asignar Paint/Typeface ahí era la causa del
    // crash nativo/ANR de la celebración.
    val signPaints = remember { createSignPaints() }
    val transition = rememberInfiniteTransition(label = "dancer")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_200),
            repeatMode = RepeatMode.Restart
        ),
        label = "dancerPhase"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val scale = (w / 240f).coerceAtMost(h / 300f)
        val pivot = Offset(w / 2f, h * 0.52f)
        val sway = sin(phase * TWO_PI) * 4.5f
        val bounce = sin(phase * TWO_PI) * 3f * scale
        val armWave = sin(phase * TWO_PI * 2f) * 0.14f

        // Estrellitas decorativas que giran alrededor.
        repeat(5) { i ->
            val a = phase * TWO_PI + i * 1.2566f
            val r = w * (0.42f + 0.05f * (i % 2))
            val sx = w / 2f + cos(a) * r
            val sy = h * 0.5f + sin(a) * r * 0.8f
            drawCircle(
                color = Color(0xFFFFD54F).copy(alpha = 0.55f),
                radius = 2.6f * scale,
                center = Offset(sx, sy)
            )
        }

        // Cartel sostenido: se dibuja DETRÁS del brazo que lo sujeta para que
        // la mano quede por delante (efecto "lo está sujetando").
        if (signLines.isNotEmpty()) {
            val signW = 148f * scale
            val signH = 92f * scale
            val signCenter = Offset(w / 2f - 64f * scale, h * 0.44f + sin(phase * TWO_PI) * 3f * scale)
            rotate(degrees = sway * 0.7f - 9f, pivot = signCenter) {
                val left = signCenter.x - signW / 2f
                val top = signCenter.y - signH / 2f
                // Sombra del cartel.
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.45f),
                    topLeft = Offset(left + 4f * scale, top + 6f * scale),
                    size = Size(signW, signH),
                    cornerRadius = CornerRadius(10f * scale, 10f * scale)
                )
                // Cuerpo del cartel (oscuro con leve degradado de borde).
                drawRoundRect(
                    color = Color(0xFF1A1030),
                    topLeft = Offset(left, top),
                    size = Size(signW, signH),
                    cornerRadius = CornerRadius(10f * scale, 10f * scale)
                )
                drawRoundRect(
                    color = Color(0xFFFF6EC7),
                    topLeft = Offset(left, top),
                    size = Size(signW, signH),
                    cornerRadius = CornerRadius(10f * scale, 10f * scale),
                    style = Stroke(width = 3f * scale)
                )
                // Texto del cartel (dos líneas: etiqueta + número grande).
                // textSize se ajusta por frame: es mutación de propiedad barata,
                // NO asignación nativa (el Paint ya está creado).
                val native = drawContext.canvas.nativeCanvas
                val labelPaint = signPaints.label.apply { textSize = 20f * scale }
                val bigPaint = signPaints.big.apply { textSize = 42f * scale }
                if (signLines.size == 2) {
                    native.drawText(signLines[0], signCenter.x, signCenter.y - 6f * scale, labelPaint)
                    native.drawText(signLines[1], signCenter.x, signCenter.y + 30f * scale, bigPaint)
                } else {
                    // size >= 1 garantizado por el guard `signLines.isNotEmpty()`.
                    native.drawText(signLines[0], signCenter.x, signCenter.y + 10f * scale, labelPaint)
                }
            }
        }

        rotate(degrees = sway, pivot = pivot) {
            val cx = w / 2f
            val groundY = h * 0.86f + bounce
            val skin = Color(0xFFFFD9B8)
            val hair = Color(0xFF2A1A12)

            // --- Pierna de apoyo (izquierda) ---
            drawLine(
                color = skin,
                start = Offset(cx - 8f * scale, groundY - 86f * scale),
                end = Offset(cx - 9f * scale, groundY),
                strokeWidth = 11f * scale,
                cap = StrokeCap.Round
            )
            // Tacón izquierdo.
            drawCircle(color = palette.heel, radius = 5f * scale, center = Offset(cx - 9f * scale, groundY - 2f * scale))

            // --- Pierna levantada (can-can) ---
            drawLine(
                color = skin,
                start = Offset(cx + 8f * scale, groundY - 84f * scale),
                end = Offset(cx + 34f * scale, groundY - 46f * scale),
                strokeWidth = 11f * scale,
                cap = StrokeCap.Round
            )
            drawCircle(color = palette.heel, radius = 5f * scale, center = Offset(cx + 36f * scale, groundY - 44f * scale))

            // --- Falda de volantes (sobre la cadera) ---
            val skirt = Path()
            skirt.moveTo(cx - 26f * scale, groundY - 100f * scale)
            skirt.lineTo(cx + 26f * scale, groundY - 100f * scale)
            skirt.lineTo(cx + 38f * scale, groundY - 72f * scale)
            skirt.lineTo(cx - 38f * scale, groundY - 72f * scale)
            skirt.close()
            drawPath(path = skirt, color = palette.skirt)

            // --- Torso (cintura -> hombros) ---
            val torso = Path()
            torso.moveTo(cx - 13f * scale, groundY - 118f * scale)
            torso.lineTo(cx + 13f * scale, groundY - 118f * scale)
            torso.lineTo(cx + 11f * scale, groundY - 148f * scale)
            torso.lineTo(cx - 11f * scale, groundY - 148f * scale)
            torso.close()
            drawPath(path = torso, color = skin)

            // --- Bikini top ---
            drawCircle(color = palette.bra, radius = 9.5f * scale, center = Offset(cx - 8f * scale, groundY - 132f * scale))
            drawCircle(color = palette.bra, radius = 9.5f * scale, center = Offset(cx + 8f * scale, groundY - 132f * scale))
            drawLine(
                color = palette.bra,
                start = Offset(cx - 9f * scale, groundY - 140f * scale),
                end = Offset(cx + 9f * scale, groundY - 140f * scale),
                strokeWidth = 3.5f * scale,
                cap = StrokeCap.Round
            )

            // --- Brazo que sostiene el cartel (izquierdo, extendido) ---
            if (signLines.isNotEmpty()) {
                val signW = 148f * scale
                val signCenter = Offset(cx - 64f * scale, h * 0.44f + sin(phase * TWO_PI) * 3f * scale)
                drawLine(
                    color = skin,
                    start = Offset(cx - 13f * scale, groundY - 144f * scale),
                    end = Offset(signCenter.x + signW / 2f - 6f * scale, signCenter.y + 14f * scale),
                    strokeWidth = 9f * scale,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = skin,
                    radius = 5.5f * scale,
                    center = Offset(signCenter.x + signW / 2f - 8f * scale, signCenter.y + 14f * scale)
                )
            }

            // --- Brazos en V (arriba; el derecho siempre, el izquierdo si no hay cartel) ---
            val lift = 0.86f + 0.14f * (1f + armWave) / 2f
            if (signLines.isEmpty()) {
                drawLine(
                    color = skin,
                    start = Offset(cx - 13f * scale, groundY - 144f * scale),
                    end = Offset(cx - 40f * scale, groundY - (156f + 26f * (1f - lift)) * scale),
                    strokeWidth = 9f * scale,
                    cap = StrokeCap.Round
                )
                drawCircle(color = skin, radius = 5.5f * scale, center = Offset(cx - 40f * scale, groundY - (158f + 24f * (1f - lift)) * scale))
            }
            drawLine(
                color = skin,
                start = Offset(cx + 13f * scale, groundY - 144f * scale),
                end = Offset(cx + 40f * scale, groundY - (156f + 26f * (1f - lift)) * scale),
                strokeWidth = 9f * scale,
                cap = StrokeCap.Round
            )
            drawCircle(color = skin, radius = 5.5f * scale, center = Offset(cx + 40f * scale, groundY - (158f + 24f * (1f - lift)) * scale))

            // --- Cuello y cabeza ---
            drawLine(
                color = skin,
                start = Offset(cx, groundY - 148f * scale),
                end = Offset(cx, groundY - 158f * scale),
                strokeWidth = 7f * scale,
                cap = StrokeCap.Round
            )
            drawCircle(color = skin, radius = 15f * scale, center = Offset(cx, groundY - 172f * scale))

            // --- Pelo (recogido con ondas) ---
            val hairPath = Path()
            hairPath.moveTo(cx - 15f * scale, groundY - 172f * scale)
            hairPath.lineTo(cx - 17f * scale, groundY - 190f * scale)
            hairPath.quadraticBezierTo(cx - 22f * scale, groundY - 195f * scale, cx - 18f * scale, groundY - 200f * scale)
            hairPath.quadraticBezierTo(cx, groundY - 208f * scale, cx + 18f * scale, groundY - 200f * scale)
            hairPath.quadraticBezierTo(cx + 22f * scale, groundY - 195f * scale, cx + 17f * scale, groundY - 190f * scale)
            hairPath.lineTo(cx + 15f * scale, groundY - 172f * scale)
            hairPath.close()
            drawPath(path = hairPath, color = hair)
            // Moño.
            drawCircle(color = hair, radius = 7f * scale, center = Offset(cx, groundY - 192f * scale))

            // --- Cinta del pelo (toque de color) ---
            drawLine(
                color = palette.ribbon,
                start = Offset(cx - 17f * scale, groundY - 184f * scale),
                end = Offset(cx + 17f * scale, groundY - 184f * scale),
                strokeWidth = 3f * scale,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Lluvia de confeti elegante para la celebración: piezas diminutas de colores
 * retro que caen con balanceo y rotación, en bucle continuo y determinista.
 */
@Composable
fun ConfettiRain(
    modifier: Modifier = Modifier,
    count: Int = 52,
    seed: Long = 2026L
) {
    val pieces = remember(count, seed) { confettiSpecs(count, seed) }
    val transition = rememberInfiniteTransition(label = "confetti")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "confettiT"
    )
    Canvas(modifier = modifier) {
        val h = size.height
        val w = size.width
        for (p in pieces) {
            val prog = (t + p.phaseOffset) % 1f
            val y = prog * (h + 30f) - 15f
            val x = p.fx * w + sin(t * TWO_PI * 2f + p.wobblePhase) * p.wobble * w
            val rot = (p.rotSpeed * t * TWO_PI * 4f) % TWO_PI
            rotate(degrees = rot * 57.29578f, pivot = Offset(x, y)) {
                drawRect(
                    color = p.color.copy(alpha = 0.8f),
                    topLeft = Offset(x - p.size / 2f, y - p.size / 2f),
                    size = Size(p.size, p.size * p.aspect)
                )
            }
        }
    }
}

/** Especificación determinista de una pieza de confeti. */
private data class ConfettiSpec(
    val fx: Float,
    val phaseOffset: Float,
    val wobblePhase: Float,
    val wobble: Float,
    val size: Float,
    val aspect: Float,
    val rotSpeed: Float,
    val color: Color
)

private fun confettiSpecs(count: Int, seed: Long): List<ConfettiSpec> {
    val rnd = java.util.Random(seed)
    val colors = listOf(
        Color(0xFFFF6EC7), Color(0xFF00E5FF), Color(0xFFFFD54F),
        Color(0xFF69F0AE), Color(0xFFFFFFFF), Color(0xFFFFAB40)
    )
    return List(count) {
        ConfettiSpec(
            fx = 0.04f + rnd.nextFloat() * 0.92f,
            phaseOffset = rnd.nextFloat(),
            wobblePhase = rnd.nextFloat() * TWO_PI,
            wobble = 0.008f + rnd.nextFloat() * 0.02f,
            size = 4f + rnd.nextFloat() * 4.5f,
            aspect = 0.45f + rnd.nextFloat() * 0.55f,
            rotSpeed = 0.5f + rnd.nextFloat() * 1.2f,
            color = colors[rnd.nextInt(colors.size)]
        )
    }
}

/** Paleta de una variante de bailarina (se repite cada 5 variantes). */
private data class DancerPalette(
    val bra: Color,
    val skirt: Color,
    val ribbon: Color,
    val heel: Color
)

private val DANCER_PALETTES = listOf(
    DancerPalette(Color(0xFFFF6EC7), Color(0xFF00E5FF), Color(0xFFFF6EC7), Color(0xFFFF6EC7)), // rosa/cian
    DancerPalette(Color(0xFFFF5252), Color(0xFFFFD54F), Color(0xFFFFD54F), Color(0xFFFF5252)), // rojo/amarillo
    DancerPalette(Color(0xFF69F0AE), Color(0xFFB388FF), Color(0xFFB388FF), Color(0xFF69F0AE)), // verde/violeta
    DancerPalette(Color(0xFFFFAB40), Color(0xFF40C4FF), Color(0xFF40C4FF), Color(0xFFFFAB40)), // naranja/cian
    DancerPalette(Color(0xFFFFD740), Color(0xFFFF4081), Color(0xFFFFD740), Color(0xFFFFD740))  // dorado/magenta
)
