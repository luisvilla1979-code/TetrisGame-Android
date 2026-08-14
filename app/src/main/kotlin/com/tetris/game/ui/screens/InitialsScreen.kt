package com.tetris.game.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tetris.game.data.highscores.ScoreEntry
import com.tetris.game.ui.components.ArcadeButton
import com.tetris.game.ui.theme.ArcadeGradient

/**
 * Pantalla arcade de introducción de iniciales (3 letras A-Z).
 *
 * Compatible con pantalla táctil (botones ▲▼ y ◀▶) y con teclado/mando
 * (flechas + Enter): el contenedor pide foco y procesa KeyEvents.
 */
@Composable
fun InitialsScreen(
    entry: ScoreEntry,
    onSubmit: (String) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    var letters by remember { mutableStateOf(listOf('A', 'A', 'A')) }
    var selected by remember { mutableIntStateOf(0) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.82f))
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.DirectionLeft -> { selected = (selected + 2) % 3; true }
                        Key.DirectionRight -> { selected = (selected + 1) % 3; true }
                        Key.DirectionUp -> {
                            val updated = letters.toMutableList()
                            updated[selected] = if (letters[selected] == 'Z') 'A' else letters[selected] + 1
                            letters = updated
                            true
                        }
                        Key.DirectionDown -> {
                            val updated = letters.toMutableList()
                            updated[selected] = if (letters[selected] == 'A') 'Z' else letters[selected] - 1
                            letters = updated
                            true
                        }
                        Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> {
                            onSubmit(letters.joinToString(""))
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.padding(24.dp).fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 14.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "¡NUEVO RÉCORD!",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp,
                    style = TextStyle(
                        brush = ArcadeGradient,
                        shadow = Shadow(Color.Black.copy(alpha = 0.6f), androidx.compose.ui.geometry.Offset(0f, 2f), 6f)
                    )
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "INTRODUCE TUS INICIALES",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(20.dp))

                // Slots de letras.
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    for (i in 0..2) {
                        LetterSlot(
                            letter = letters[i],
                            active = selected == i,
                            onUp = {
                                val updated = letters.toMutableList()
                                updated[i] = if (letters[i] == 'Z') 'A' else letters[i] + 1
                                letters = updated
                            },
                            onDown = {
                                val updated = letters.toMutableList()
                                updated[i] = if (letters[i] == 'A') 'Z' else letters[i] - 1
                                letters = updated
                            }
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Resumen de la partida.
                Text(
                    text = "PUNTOS ${entry.score}   ·   NIVEL ${entry.level}   ·   ${entry.lines} LÍNEAS",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )

                Spacer(Modifier.height(20.dp))

                ArcadeButton(
                    text = "ACEPTAR (${letters.joinToString("")})",
                    onClick = { onSubmit(letters.joinToString("")) },
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                )

                Spacer(Modifier.height(10.dp))

                // Navegación táctil entre slots + salto.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Flechas del mando también funcionan",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        onClick = onSkip,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "SALTAR",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/** Un slot de letra con botones ▲/▼ (táctil). */
@Composable
private fun LetterSlot(
    letter: Char,
    active: Boolean,
    onUp: () -> Unit,
    onDown: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        ArrowChip(Icons.Default.KeyboardArrowUp, "Letra anterior", onUp)
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .size(width = 62.dp, height = 66.dp)
                .then(
                    if (active) {
                        Modifier.background(ArcadeGradient, RoundedCornerShape(14.dp))
                    } else {
                        Modifier.background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp))
                    }
                )
                .border(
                    2.dp,
                    if (active) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.outline,
                    RoundedCornerShape(14.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = letter.toString(),
                fontSize = 38.sp,
                fontWeight = FontWeight.Black,
                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                style = TextStyle(
                    shadow = Shadow(
                        if (active) Color.Black.copy(alpha = 0.5f) else Color.Transparent,
                        androidx.compose.ui.geometry.Offset(0f, 2f), 4f
                    )
                )
            )
        }
        Spacer(Modifier.height(6.dp))
        ArrowChip(Icons.Default.KeyboardArrowDown, "Letra siguiente", onDown)
    }
}

@Composable
private fun ArrowChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(width = 62.dp, height = 30.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f), RoundedCornerShape(10.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
    }
}
