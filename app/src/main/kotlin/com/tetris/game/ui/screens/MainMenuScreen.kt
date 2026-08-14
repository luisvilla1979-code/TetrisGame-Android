package com.tetris.game.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tetris.game.core.game.LevelSystem
import com.tetris.game.core.game.PieceType
import com.tetris.game.ui.components.ArcadeButton
import com.tetris.game.ui.components.ArcadeOutlinedButton
import com.tetris.game.ui.components.AutoFitText
import com.tetris.game.ui.components.NeonLogo
import com.tetris.game.ui.components.PiecePreview
import com.tetris.game.ui.components.SUBTITLE_FILL_FRACTION
import com.tetris.game.ui.theme.ArcadeBackground
import com.tetris.game.ui.viewmodel.TetrisViewModel
import kotlin.math.sin

/** Padding horizontal del menú principal (se usa también en los tests de ajuste del título). */
internal val MenuHorizontalPadding = 28.dp

/** Niveles seleccionables en el selector RC7.x (inicios de cada fase + nivel 1). */
internal val StartingLevelOptions: List<Int> = listOf(1, 5, 10, 15, 20, 25)

/**
 * Menú principal: logo neón, piezas flotando, fondo con estrellas lentas,
 * selector de NIVEL INICIAL (RC7.x) y botones grandes y limpios. Entra con
 * fade + escala y arranca la música de menú (distinta de la de partida).
 */
@Composable
fun MainMenuScreen(
    viewModel: TetrisViewModel,
    onPlay: () -> Unit,
    onSettings: () -> Unit,
    onRecords: () -> Unit,
    modifier: Modifier = Modifier
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        entered = true
        viewModel.enterMenuMusic()
    }
    val alpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 500),
        label = "menuAlpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.92f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "menuScale"
    )
    val startingLevel by viewModel.startingLevel.collectAsState()

    ArcadeBackground(modifier = modifier.fillMaxSize()) {
        // Estrellas de menú: derivan muy despacio (toque retro sutil).
        MenuStars()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { this.alpha = alpha; scaleX = scale; scaleY = scale }
                .padding(horizontal = MenuHorizontalPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            NeonLogo(text = "TETRIS", fontSize = 58.sp)

            Spacer(Modifier.height(8.dp))

            AutoFitText(
                text = "★  ARCADE CLASSIC  ★",
                fontSize = 13.sp,
                fillFraction = SUBTITLE_FILL_FRACTION,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp,
                color = Color(0xFFFF6EC7).copy(alpha = 0.85f),
                shadow = Shadow(
                    Color.Black.copy(alpha = 0.6f),
                    androidx.compose.ui.geometry.Offset(0f, 1f),
                    4f
                )
            )

            Spacer(Modifier.height(22.dp))

            // Piezas flotando con balanceo suave (fases distintas).
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PieceType.entries.forEachIndexed { index, type ->
                    FloatingPiece(type = type, phase = index * 0.7f)
                }
            }

            Spacer(Modifier.height(28.dp))

            // Selector de NIVEL INICIAL (RC7.x): solo inicios de fase.
            StartingLevelSelector(
                current = startingLevel,
                onChange = { viewModel.setStartingLevel(it) }
            )

            Spacer(Modifier.height(24.dp))

            ArcadeButton(
                text = "JUGAR",
                onClick = onPlay,
                modifier = Modifier.fillMaxWidth().height(60.dp),
                fontSize = 21.sp
            )

            Spacer(Modifier.height(14.dp))

            ArcadeOutlinedButton(
                text = "RÉCORDS",
                onClick = onRecords,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                fontSize = 16.sp
            )

            Spacer(Modifier.height(10.dp))

            ArcadeOutlinedButton(
                text = "AJUSTES",
                onClick = onSettings,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                fontSize = 16.sp
            )
        }
    }
}

/**
 * Selector de nivel inicial RC7.x: "NIVEL INICIAL ◀️ NIVEL 15 ▶️" y debajo
 * "FASE 3". Solo permite niveles 1, 5, 10, 15, 20, 25 (inicios de fase).
 */
@Composable
private fun StartingLevelSelector(
    current: Int,
    onChange: (Int) -> Unit
) {
    val idx = StartingLevelOptions.indexOf(current).coerceAtLeast(0)
    val phase = LevelSystem.phaseForLevel(current)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "NIVEL INICIAL",
            fontSize = 11.sp,
            letterSpacing = 2.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.65f)
        )
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SelectorArrow(text = "◀", enabled = idx > 0) {
                onChange(StartingLevelOptions[idx - 1])
            }
            Box(
                modifier = Modifier
                    .background(Color(0xFF12182B), RoundedCornerShape(12.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 22.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "NIVEL $current",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                    style = TextStyle(
                        brush = androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(Color(0xFF00E5FF), Color(0xFFFF6EC7))
                        ),
                        shadow = Shadow(Color.Black.copy(alpha = 0.6f), androidx.compose.ui.geometry.Offset(0f, 2f), 6f)
                    )
                )
            }
            SelectorArrow(text = "▶", enabled = idx < StartingLevelOptions.lastIndex) {
                onChange(StartingLevelOptions[idx + 1])
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "FASE $phase",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            color = Color(0xFFFFD54F)
        )
    }
}

@Composable
private fun SelectorArrow(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .background(
                if (enabled) Color(0xFF1C2440) else Color(0xFF12182B),
                RoundedCornerShape(10.dp)
            )
            .border(1.dp, Color.White.copy(alpha = if (enabled) 0.25f else 0.08f), RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 18.sp,
            fontWeight = FontWeight.Black,
            color = if (enabled) Color(0xFF00E5FF) else Color.White.copy(alpha = 0.25f)
        )
    }
}

/** Pieza que flota con un balanceo vertical lento. */
@Composable
private fun FloatingPiece(type: PieceType, phase: Float) {
    val transition = rememberInfiniteTransition(label = "floatingPiece")
    val bob by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_200),
            repeatMode = RepeatMode.Restart
        ),
        label = "pieceBob"
    )
    val dy = sin((bob * 2f * kotlin.math.PI.toFloat()) + phase) * 5f
    val glow = 0.75f + 0.25f * sin((bob * 2f * kotlin.math.PI.toFloat()) + phase)
    Box(modifier = Modifier.offset(y = dy.dp).size(48.dp)) {
        PiecePreview(
            type = type,
            cellSize = 12f,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = glow }
        )
    }
}

/** Estrellas de fondo del menú: derivan lentísimo hacia abajo. */
@Composable
private fun MenuStars() {
    val transition = rememberInfiniteTransition(label = "menuStars")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 180_000),
            repeatMode = RepeatMode.Restart
        ),
        label = "starsDrift"
    )
    val stars = remember {
        val rnd = java.util.Random(2026L)
        List(40) {
            Triple(rnd.nextFloat(), rnd.nextFloat(), 0.4f + rnd.nextFloat() * 0.6f)
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        stars.forEach { (fx, fy, tw) ->
            val y = (fy * h + t * h * 0.25f) % h
            val alpha = 0.10f + 0.20f * tw
            drawCircle(
                color = Color.White.copy(alpha = alpha),
                radius = 1.1f + tw * 0.9f,
                center = androidx.compose.ui.geometry.Offset(fx * w, y)
            )
        }
    }
}
