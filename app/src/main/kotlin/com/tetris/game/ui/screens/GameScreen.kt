package com.tetris.game.ui.screens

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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowLeft
import androidx.compose.material.icons.filled.ArrowRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tetris.game.core.game.Board
import com.tetris.game.core.game.StarterBlocksDebug
import com.tetris.game.ui.components.ConfettiRain
import com.tetris.game.ui.components.PiecePreview
import com.tetris.game.ui.components.RetroDancer
import com.tetris.game.ui.components.TetrisBoard
import com.tetris.game.ui.theme.ArcadeGradient
import com.tetris.game.ui.viewmodel.TetrisViewModel
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlin.math.cos
import kotlin.math.sin

private val TWO_PI = (2.0 * kotlin.math.PI).toFloat()

/**
 * Pantalla de juego: tablero responsive + HUD + controles táctiles.
 *
 * El tamaño de celda se calcula con [BoxWithConstraints] para que el tablero
 * completo (10x20) quepa SIEMPRE en pantalla, con márgenes laterales y
 * superiores, en móviles pequeños, grandes y tablets.
 */
@Composable
fun GameScreen(
    viewModel: TetrisViewModel,
    onExit: () -> Unit,
    onShowRecords: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gameState by viewModel.gameState.collectAsState()
    val hasStarted by viewModel.hasStarted.collectAsState()
    val settings by viewModel.settingsState.collectAsState()
    val pendingInitials by viewModel.initialsPending.collectAsState()

    // RC8: diálogo de confirmación al pulsar Back durante el juego.
    val showBackConfirm by viewModel.showBackConfirm.collectAsState()

    // Auto-arranque la primera vez que se entra en la pantalla.
    LaunchedEffect(Unit) {
        if (!hasStarted) {
            viewModel.startGame()
        }
    }

    // (diagnóstico RC5) recepción del GameState en la UI: se registra la
    // presencia de starters en el snapshot que llega a la pantalla.
    LaunchedEffect(gameState.level, gameState.board) {
        if (StarterBlocksDebug.enabled && StarterBlocksDebug.hasStarters()) {
            StarterBlocksDebug.log(
                "GameScreen: recibido GameState nivel=${gameState.level} líneas=${gameState.lines} " +
                    "startersEnSnapshot=${StarterBlocksDebug.countStartersIn(gameState.board)}"
            )
        }
    }

    // Repetición táctil según la dificultad elegida en ajustes
    // (0 = Fácil, 1 = Normal, 2 = Difícil): el mismo valor que fija la
    // velocidad base de caída vía LevelSystem.difficultyFactor.
    val (repeatInitial, repeatRate) = repeatTimings(settings.repeatSpeed)

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 2.dp)
        ) {
            val maxW = maxWidth
            val maxH = maxHeight
            val topBarH = 38.dp
            val controlsH = 74.dp
            val gaps = 8.dp
            val availH = maxH - topBarH - controlsH - gaps
            // El panel lateral aloja las tarjetas HOLD/NEXT y las estadísticas.
            val sidePanelW = (maxW * 0.175f).coerceIn(60.dp, 118.dp)
            // Previews (HOLD/NEXT): PiecePreview recalcula la celda con el
            // espacio real del contenedor (cellSize = null → auto-fit): las
            // piezas llenan el recuadro centradas y sin recortes en ninguna
            // orientación.
            val boardW = maxW - sidePanelW * 2 - 10.dp
            // cellW fija el ancho del tablero, cellH estira para llenar toda la altura disponible
            val cellW = (boardW / Board.BOARD_COLUMNS).coerceAtLeast(11.dp)
            val cellH = (availH / Board.BOARD_ROWS).coerceAtLeast(11.dp)
            val boardH = cellH * Board.BOARD_ROWS

            Column(modifier = Modifier.fillMaxSize()) {
                // ------------------------------------------------ Barra superior
                Row(
                    modifier = Modifier.fillMaxWidth().height(topBarH).padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        shadowElevation = 3.dp
                    ) {
                        IconButton(
                            onClick = {
                                viewModel.requestBackAndPause()
                            },
                            modifier = Modifier.size(40.dp),
                            enabled = !gameState.isCelebrating && !gameState.isGameOver && !gameState.isFinished
                        ) {
                            Icon(
                                Icons.Default.ArrowBack,
                                contentDescription = "Salir",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Text(
                        text = "TETRIS",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 4.sp,
                        style = TextStyle(
                            brush = Brush.linearGradient(
                                listOf(Color(0xFF00E5FF), Color(0xFF7C4DFF))
                            ),
                            shadow = Shadow(Color.Black.copy(alpha = 0.6f), androidx.compose.ui.geometry.Offset(0f, 2f), 6f)
                        )
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        shadowElevation = 3.dp
                    ) {
                        IconButton(
                            onClick = { viewModel.togglePause() },
                            modifier = Modifier.size(40.dp),
                            enabled = !gameState.isCelebrating
                        ) {
                            Icon(
                                if (gameState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = "Pausa",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                // ------------------------------------------------ Tablero + paneles
                Row(
                    modifier = Modifier.fillMaxWidth().height(boardH).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // Panel izquierdo: hold + stats. Los bloques se reparten
                    // uniformemente por toda la altura del panel (sin zonas
                    // vacías) con los valores centrados en cada tarjeta.
                    Column(
                        modifier = Modifier.width(sidePanelW).padding(end = 5.dp).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatPanel(label = "HOLD", modifier = Modifier.weight(1f)) {
                            PreviewCard {
                                PiecePreview(
                                    type = gameState.holdPiece,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        StatPanel(label = "SCORE", modifier = Modifier.weight(1f)) {
                            StatValue(gameState.score.toString())
                        }
                        StatPanel(label = "LÍNEAS", modifier = Modifier.weight(1f)) {
                            StatValue(gameState.lines.toString())
                        }
                        StatPanel(label = "NIVEL · F${gameState.phase}", modifier = Modifier.weight(1f)) {
                            StatValue(gameState.level.toString())
                        }
                        StatPanel(label = "OBJETIVO", modifier = Modifier.weight(1f)) {
                            StatValue(gameState.levelGoal.toString())
                        }
                    }

                    // Tablero (centro) — fondo escénico RC8 + gestos táctiles.
                    //   FONDO ESCÉNICO ↓ TABLERO ↓ BLOQUES REALES ↓ PIEZA ↓ GHOST
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clipToBounds()
                    ) {
                        // RC8: fondo escénico visible detrás del tablero.
                        ScenicBackground(
                            level = gameState.level,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(cellW, cellH, gameState.isCelebrating) {
                                val hThreshold = cellW.toPx() * 1.1f
                                val vThreshold = cellH.toPx() * 0.6f
                                val hardDropThreshold = cellH.toPx() * 2.4f
                                awaitEachGesture {
                                    if (gameState.isCelebrating) return@awaitEachGesture
                                    awaitFirstDown().also { it.consume() }
                                    var horizontal = 0f
                                    var vertical = 0f
                                    var moved = false
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull() ?: break
                                        if (change.pressed) {
                                            horizontal += change.positionChange().x
                                            vertical += change.positionChange().y
                                            change.consume()
                                            moved = true
                                            // Acumulador: 1 movimiento por celda recorrida.
                                            while (horizontal >= hThreshold) {
                                                viewModel.moveRight()
                                                horizontal -= hThreshold
                                            }
                                            while (horizontal <= -hThreshold) {
                                                viewModel.moveLeft()
                                                horizontal += hThreshold
                                            }
                                            // Caída rápida suave: 1 celda por medio bloque.
                                            while (vertical >= vThreshold) {
                                                viewModel.softDrop()
                                                vertical -= vThreshold
                                            }
                                        } else {
                                            if (!moved) {
                                                viewModel.rotateCW() // tap = giro instantáneo
                                            } else if (vertical >= hardDropThreshold) {
                                                viewModel.hardDrop() // swipe abajo = caída dura
                                            }
                                            break
                                        }
                                    }
                                }
                            },
                            contentAlignment = Alignment.Center
                        ) {
                            TetrisBoard(state = gameState, cellSize = cellW, cellHeight = cellH)
                        }
                    }

                    // Panel derecho: next (2 piezas) + récord + combo. La
                    // previsualización ocupa el doble de espacio que las
                    // estadísticas y la franja de mensajes tiene altura fija.
                    Column(
                        modifier = Modifier.width(sidePanelW).padding(start = 5.dp).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatPanel(label = "NEXT", modifier = Modifier.weight(2f)) {
                            Column(
                                modifier = Modifier.fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                gameState.nextPieces.take(2).forEach { type ->
                                    PreviewCard(modifier = Modifier.weight(1f)) {
                                        PiecePreview(
                                            type = type,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }
                        StatPanel(label = "RÉCORD", modifier = Modifier.weight(1f)) {
                            StatValue(gameState.highScore.toString())
                        }
                        StatPanel(label = "COMBO", modifier = Modifier.weight(1f)) {
                            StatValue(
                                if (gameState.combo > 0) "x${gameState.combo}" else "-",
                                accent = gameState.combo > 0
                            )
                        }
                        Box(
                            modifier = Modifier.fillMaxWidth().height(18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val msg = gameState.message
                            if (msg != null) {
                                Text(
                                    text = msg,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFF6EC7),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // ------------------------------------------------ Controles táctiles
                // El marco inferior es UNA pieza única (fondo del tema) que llega
                // hasta el borde inferior de la pantalla: los suelos/líneas de los
                // escenarios animados no se filtran entre botones ni en los laterales.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().height(controlsH).padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ControlButton(
                            icon = Icons.Default.ArrowLeft,
                            description = "Izquierda",
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            repeatDelay = repeatInitial to repeatRate,
                            enabled = !gameState.isCelebrating,
                            onClick = { viewModel.moveLeft() }
                        )
                        ControlButton(
                            icon = Icons.Default.SwapHoriz,
                            description = "Hold",
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            enabled = !gameState.isCelebrating,
                            onClick = { viewModel.hold() }
                        )
                        ControlButton(
                            icon = Icons.Default.ArrowDownward,
                            description = "Bajar",
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            repeatDelay = repeatInitial to (repeatRate * 0.6).toLong(),
                            enabled = !gameState.isCelebrating,
                            onClick = { viewModel.softDrop() }
                        )
                        ControlButton(
                            icon = Icons.Default.ArrowRight,
                            description = "Derecha",
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            repeatDelay = repeatInitial to repeatRate,
                            enabled = !gameState.isCelebrating,
                            onClick = { viewModel.moveRight() }
                        )
                        ControlButton(
                            icon = Icons.Default.Refresh,
                            description = "Rotar",
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            enabled = !gameState.isCelebrating,
                            onClick = { viewModel.rotateCW() }
                        )
                    }
                }
            }
        }

        // ------------------------------------------------ Overlays
        if (gameState.isCelebrating) {
            key(gameState.level) {
                LevelUpOverlay(
                    level = gameState.level,
                    phase = gameState.phase,
                    isPhaseTransition = gameState.isPhaseTransition,
                    onDismiss = { viewModel.skipCelebration() }
                )
            }
        }
        // Victoria: nivel 25 completado (isFinished && !isGameOver = triunfo).
        // RC7: primero se ve la pantalla de victoria; al pulsar el botón se
        // inicia la siguiente vuelta (nivel 1 con velocidad ligeramente mayor).
        if (gameState.isFinished && !gameState.isGameOver) {
            VictoryOverlay(
                score = gameState.score,
                level = gameState.level,
                lines = gameState.lines,
                vuelta = gameState.vuelta,
                onNextVuelta = { viewModel.startNextVuelta() },
                onMainMenu = onExit
            )
        }
        if (gameState.isPaused && !gameState.isGameOver && !gameState.isFinished && !showBackConfirm) {
            OverlayPanel(title = "PAUSA") {
                Button(
                    onClick = { viewModel.togglePause() },
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) {
                    Text("REANUDAR", fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                }
            }
        }
        // RC8: confirmación de salida durante el juego.
        if (showBackConfirm && !gameState.isGameOver && !gameState.isFinished) {
            OverlayPanel(title = "¿SALIR DE LA PARTIDA?") {
                Text(
                    text = "Perderás el progreso actual.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            viewModel.dismissBackConfirm()
                        },
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Text("SEGUIR JUGANDO", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            viewModel.abandonGame()
                            onExit()
                        },
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Text("SALIR", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (gameState.isGameOver) {
            val pending = pendingInitials
            if (pending != null) {
                // La puntuación entró en el Top 10: pedir iniciales (arcade).
                InitialsScreen(
                    entry = pending,
                    onSubmit = { viewModel.submitInitials(it) },
                    onSkip = { viewModel.skipInitials() }
                )
            } else {
                OverlayPanel(title = "GAME OVER") {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "PUNTOS: ${gameState.score}",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "NIVEL ${gameState.level}  ·  ${gameState.lines} LÍNEAS" +
                                if (gameState.vuelta > 1) "  ·  VUELTA ${gameState.vuelta}" else "",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(14.dp))
                        // RC8: créditos arcade — CONTINUAR disponible mientras queden créditos.
                        if (gameState.credits > 0) {
                            Button(
                                onClick = { viewModel.continueGame() },
                                modifier = Modifier.fillMaxWidth().height(54.dp)
                            ) {
                                Text("CONTINUAR ×${gameState.credits}", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        Button(
                            onClick = { viewModel.newGameFromGameOver() },
                            modifier = Modifier.fillMaxWidth().height(54.dp)
                        ) {
                            Text("NUEVA PARTIDA", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onShowRecords,
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Text("VER RÉCORDS", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onExit,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("SALIR", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * RC8.3 — Celebración de subida de nivel con diferenciación de fase.
 *
 * Cuando [isPhaseTransition] es true muestra "FASE X" (X = 2..5) con
 * bailarina y confeti específicos de la fase; la transición ocurre al
 * completar los niveles 5, 10, 15 y 20 (el 25 es victoria, no celebración).
 * En subidas normales muestra "LEVEL UP!" / "LEVEL COMPLETED!".
 * Duración ~2.5 s (controlada por el ViewModel); el jugador puede saltarla
 * con un solo toque en cualquier zona de la pantalla.
 *
 * 🐛 BUG #2 CORREGIDO: confeti reducido de 52 a 15 partículas para reducir
 * presión sobre el hilo principal durante la animación y evitar saturación
 * que contribuía al ANR.
 */
@Composable
private fun LevelUpOverlay(
    level: Int,
    phase: Int,
    isPhaseTransition: Boolean,
    onDismiss: () -> Unit
) {
    // Instrumentación (temporal): ciclo de vida del composable de celebración.
    val lifecycleStart = System.currentTimeMillis()
    DisposableEffect(level) {
        android.util.Log.i("TETRIS_CELEB", "LevelUpOverlay ENTRÓ en composición | level=$level phase=$phase isPhase=$isPhaseTransition t=$lifecycleStart")
        onDispose {
            android.util.Log.i(
                "TETRIS_CELEB",
                "LevelUpOverlay SALE de composición | level=$level duración=${System.currentTimeMillis() - lifecycleStart}ms"
            )
        }
    }
    val variant = (level - 1) / 5
    val (message, signText) = if (isPhaseTransition) {
        "¡FASE $phase!" to "FASE\n$phase"
    } else {
        when {
            level % 10 == 0 -> "LEVEL COMPLETED!" to "LEVEL\n$level"
            else -> "LEVEL UP!" to "LEVEL\n$level"
        }
    }
    val transition = rememberInfiniteTransition(label = "levelUp")
    val pop by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "levelUpPop"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .background(Color.Black.copy(alpha = 0.62f))
            // Modal exclusivo: consume TODOS los eventos de puntero (tap, doble
            // tap, pulsaciones rápidas, multitouch, mantener pulsado, arrastre)
            // para que nada llegue al tablero, controles ni HUD. El primer toque
            // en cualquier zona cierra la celebración de forma controlada; las
            // pulsaciones adicionales se consumen sin efecto (el ViewModel hace
            // el skip idempotente y la transición es de un solo frame).
            .pointerInput(Unit) {
                var dismissed = false
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    if (!dismissed) {
                        dismissed = true
                        onDismiss()
                    }
                    // Consumir el resto del gesto (movimientos y dedos extra).
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Confeti cayendo por toda la pantalla (por detrás del conjunto).
        ConfettiRain(modifier = Modifier.fillMaxSize(), count = 15)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer { scaleX = pop; scaleY = pop }
        ) {
            Text(
                text = message,
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 4.sp,
                style = TextStyle(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFFFFD54F), Color(0xFFFF6EC7), Color(0xFF00E5FF))
                    ),
                    shadow = Shadow(Color.Black.copy(alpha = 0.75f), androidx.compose.ui.geometry.Offset(0f, 3f), 10f)
                )
            )
            Spacer(Modifier.height(10.dp))
            // Bailarina sosteniendo el cartel "LEVEL X" (X = nivel que empieza).
            RetroDancer(
                variant = variant,
                signText = signText,
                modifier = Modifier.size(width = 220.dp, height = 250.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (isPhaseTransition) "¡NUEVA FASE!" else "¡NEXT LEVEL!",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp,
                color = Color(0xFFFF6EC7).copy(alpha = 0.95f),
                style = TextStyle(
                    shadow = Shadow(Color.Black.copy(alpha = 0.7f), androidx.compose.ui.geometry.Offset(0f, 2f), 6f)
                )
            )
        }
    }
}

// ------------------------------------------------------------------ helpers UI

/** Temporizadores de repetición según la velocidad configurada. */
private fun repeatTimings(speed: Int): Pair<Long, Long> = when (speed) {
    0 -> 480L to 170L
    2 -> 220L to 55L
    else -> 320L to 90L
}

@Composable
private fun StatPanel(
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 10.sp,
            letterSpacing = 1.4.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

/**
 * Tarjeta con valor numérico, alto contraste y fuente monoespaciada: así los
 * dígitos mantienen la misma anchura y los números quedan perfectamente
 * alineados al cambiar de cifras (9 → 10 → 100).
 */
@Composable
private fun StatValue(text: String, accent: Boolean = false) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        shape = RoundedCornerShape(10.dp),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        // El tamaño se adapta al panel: en móviles pequeños los números de
        // 5-6 cifras (SCORE/RÉCORD) caben completos y nunca se rompen.
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            val fontSize = when {
                maxWidth < 56.dp -> 13.sp
                maxWidth < 64.dp -> 15.sp
                else -> 17.sp
            }
            Text(
                text = text,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = if (accent) Color(0xFFFF6EC7) else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Tarjeta contenedora de previews (hold/next). */
@Composable
private fun PreviewCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        shape = RoundedCornerShape(10.dp),
        shadowElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier.padding(vertical = 5.dp, horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

/**
 * Botón de control arcade. Con [repeatDelay] no nulo, mantiene la pulsación
 * para repetir: acción inmediata -> pausa inicial -> repetición continua.
 * Sin él: un toque = una acción (giro/hold instantáneo).
 */
@Composable
private fun ControlButton(
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    repeatDelay: Pair<Long, Long>? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val repeatPressed = remember { mutableStateOf(false) }
    val isPressed = pressed || repeatPressed.value
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.86f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "controlScale"
    )

    val pressModifier: Modifier = if (repeatDelay != null) {
        Modifier.pointerInput(repeatDelay) {
            awaitEachGesture {
                awaitFirstDown().also {
                    it.consume()
                    repeatPressed.value = true
                }
                onClick()
                var interval = repeatDelay.first
                var active = true
                while (active) {
                    val released = try {
                        withTimeout(interval) {
                            waitForUpOrCancellation()?.consume()
                            true
                        }
                    } catch (e: TimeoutCancellationException) {
                        false
                    }
                    if (released) {
                        repeatPressed.value = false
                        active = false
                    } else {
                        onClick()
                        interval = repeatDelay.second
                    }
                }
            }
        }
    } else {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
    }

    Box(
        modifier = modifier
            .then(if (enabled) pressModifier else Modifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .shadow(5.dp, RoundedCornerShape(16.dp), spotColor = Color.Black.copy(alpha = 0.5f))
            .background(ArcadeGradient, RoundedCornerShape(16.dp))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = Color.White,
            modifier = Modifier.size(27.dp)
        )
    }
}

/** Overlay de pausa / game over con estilo arcade. */
@Composable
private fun OverlayPanel(
    title: String,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .background(Color.Black.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.padding(28.dp).fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 3.sp,
                    style = TextStyle(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFF00E5FF), Color(0xFF7C4DFF))
                        ),
                        shadow = Shadow(Color.Black.copy(alpha = 0.6f), androidx.compose.ui.geometry.Offset(0f, 2f), 6f)
                    )
                )
                Spacer(Modifier.height(18.dp))
                content()
            }
        }
    }
}

/**
 * Pantalla de victoria épica al completar el nivel 25 (RC7).
 * Fuegos artificiales, confeti, destellos, mensaje enorme y el botón para
 * iniciar la SIGUIENTE VUELTA (nivel 1 con velocidad ligeramente mayor).
 * El reinicio a la vuelta 2 SOLO ocurre al pulsar el botón (la pantalla de
 * victoria se ve primero, nunca se salta).
 */
@Composable
private fun VictoryOverlay(
    score: Int,
    level: Int,
    lines: Int,
    vuelta: Int,
    onNextVuelta: () -> Unit,
    onMainMenu: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "victory")
    val firework by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3_200), repeatMode = RepeatMode.Restart),
        label = "firework"
    )
    val glow by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2_500), repeatMode = RepeatMode.Reverse),
        label = "glow"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .background(Color.Black.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center
    ) {
        // Fuegos artificiales (Canvas animado)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            val rnd = java.util.Random(42L)
            repeat(8) { i ->
                val phase = (firework + i * 0.125f) % 1f
                val cx = w * (0.15f + (i % 4) * 0.22f + rnd.nextFloat() * 0.04f)
                val cy = h * (0.12f + (i / 4) * 0.18f)
                val radius = w * 0.18f * (0.5f + 0.5f * sin(phase * TWO_PI))
                val alpha = (1f - phase).coerceAtLeast(0f) * 0.45f
                if (phase < 0.85f) {
                    for (j in 0..11) {
                        val a = j * (360f / 12f) * kotlin.math.PI.toFloat() / 180f
                        drawCircle(
                            color = Color(0xFFFFD54F).copy(alpha = alpha),
                            radius = w * 0.008f,
                            center = Offset(cx + cos(a).toFloat() * radius, cy + sin(a).toFloat() * radius)
                        )
                    }
                }
                // Explosión central
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFFFF6EC7).copy(alpha = alpha * 0.7f), Color.Transparent),
                        center = Offset(cx, cy), radius = radius * 0.6f
                    ),
                    radius = radius * 0.6f, center = Offset(cx, cy)
                )
            }
        }

        // Confeti
        ConfettiRain(modifier = Modifier.fillMaxSize(), count = 15)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                scaleX = 0.97f + glow * 0.06f
                scaleY = 0.97f + glow * 0.06f
            }
        ) {
            Text(
                text = "¡¡HAS GANADO!!",
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFFFFD54F), Color(0xFFFF6EC7), Color(0xFF00E5FF), Color(0xFFFFD54F))
                    ),
                    shadow = Shadow(Color.Black.copy(alpha = 0.8f), Offset(0f, 4f), 12f)
                )
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Enhorabuena, has completado los 25 niveles" +
                    if (vuelta > 1) " (vuelta $vuelta)" else "",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.9f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(Modifier.height(18.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                shadowElevation = 8.dp,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "PUNTOS: $score",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFFD54F)
                    )
                    Text(
                        text = "Nivel $level  ·  $lines líneas",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onNextVuelta,
                modifier = Modifier.fillMaxWidth(0.7f).height(54.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = if (vuelta == 1) "SIGUIENTE VUELTA (2)" else "SIGUIENTE VUELTA (${vuelta + 1})",
                    fontSize = 17.sp, fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onMainMenu,
                modifier = Modifier.fillMaxWidth(0.7f).height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Menú principal", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
