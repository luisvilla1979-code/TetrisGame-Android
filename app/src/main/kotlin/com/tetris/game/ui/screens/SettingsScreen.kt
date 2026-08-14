package com.tetris.game.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tetris.game.ui.components.ArcadeButton
import com.tetris.game.ui.components.ArcadeOutlinedButton
import com.tetris.game.ui.theme.ArcadeBackground
import com.tetris.game.ui.theme.ArcadeGradient
import com.tetris.game.ui.viewmodel.TetrisViewModel

/** Pantalla de ajustes: música, efectos, vibración y velocidad de repetición. */
@Composable
fun SettingsScreen(
    viewModel: TetrisViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settingsState.collectAsState()
    val s = settings

    ArcadeBackground(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "AJUSTES",
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 4.sp,
                style = TextStyle(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF00E5FF), Color(0xFF7C4DFF))
                    ),
                    shadow = Shadow(Color.Black.copy(alpha = 0.6f), androidx.compose.ui.geometry.Offset(0f, 3f), 8f)
                )
            )

            Spacer(Modifier.height(6.dp))

            SettingRow(
                label = "Música de fondo",
                checked = s.musicEnabled,
                onCheckedChange = {
                    viewModel.playButtonSound()
                    viewModel.updateSettings(it, s.sfxEnabled, s.vibrationEnabled)
                }
            )
            SettingRow(
                label = "Efectos de sonido",
                checked = s.sfxEnabled,
                onCheckedChange = {
                    viewModel.playButtonSound()
                    viewModel.updateSettings(s.musicEnabled, it, s.vibrationEnabled)
                }
            )
            SettingRow(
                label = "Vibración",
                checked = s.vibrationEnabled,
                onCheckedChange = {
                    viewModel.playButtonSound()
                    viewModel.updateSettings(s.musicEnabled, s.sfxEnabled, it)
                }
            )

            Spacer(Modifier.height(4.dp))

            // Dificultad: ajusta la velocidad base de caída (la progresión de
            // los 20 niveles se mantiene idéntica en las tres opciones).
            Text(
                text = "DIFICULTAD",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RepeatOption("🟢 Fácil", 0, s.repeatSpeed, viewModel, Modifier.weight(1f))
                RepeatOption("🟡 Normal", 1, s.repeatSpeed, viewModel, Modifier.weight(1f))
                RepeatOption("🔴 Difícil", 2, s.repeatSpeed, viewModel, Modifier.weight(1f))
            }
            Text(
                text = "Solo cambia la velocidad base: Fácil ×0.80, Difícil ×1.20. La progresión de niveles no se altera.",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )

            Spacer(Modifier.weight(1f))

            ArcadeOutlinedButton(
                text = "VOLVER",
                onClick = {
                    viewModel.playButtonSound()
                    onBack()
                },
                modifier = Modifier.fillMaxWidth().height(56.dp)
            )
        }
    }
}

@Composable
private fun RepeatOption(
    label: String,
    value: Int,
    current: Int,
    viewModel: TetrisViewModel,
    modifier: Modifier = Modifier
) {
    val active = current == value
    if (active) {
        ArcadeButton(
            text = label,
            onClick = { viewModel.playButtonSound(); viewModel.setRepeatSpeed(value) },
            fontSize = 12.sp,
            modifier = modifier.height(46.dp)
        )
    } else {
        Surface(
            onClick = { viewModel.playButtonSound(); viewModel.setRepeatSpeed(value) },
            modifier = modifier.height(46.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
            border = androidx.compose.foundation.BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline
            )
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.fillMaxSize().padding(horizontal = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        shadowElevation = 3.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                    uncheckedBorderColor = MaterialTheme.colorScheme.outline
                )
            )
        }
    }
}
