package com.tetris.game.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tetris.game.data.highscores.ScoreEntry
import com.tetris.game.ui.components.ArcadeOutlinedButton
import com.tetris.game.ui.theme.ArcadeBackground
import com.tetris.game.ui.theme.ArcadeGradient
import com.tetris.game.ui.viewmodel.TetrisViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Colores de medalla para las 3 primeras posiciones. */
private val MEDAL_COLORS = listOf(
    Color(0xFFFFD700), // oro
    Color(0xFFC0C0C0), // plata
    Color(0xFFCD7F32)  // bronce
)

/** Pantalla de récords: TOP 10 arcade con posición, iniciales y datos. */
@Composable
fun RecordsScreen(
    viewModel: TetrisViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val entries by viewModel.highScoreEntries.collectAsState()

    // La pantalla de récords suena con música de menú.
    LaunchedEffect(Unit) { viewModel.enterMenuMusic() }

    ArcadeBackground(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(20.dp)
        ) {
            Text(
                text = "TOP 10",
                fontSize = 32.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 5.sp,
                style = TextStyle(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF00E5FF), Color(0xFF7C4DFF), Color(0xFFFF6EC7))
                    ),
                    shadow = Shadow(Color.Black.copy(alpha = 0.6f), androidx.compose.ui.geometry.Offset(0f, 3f), 8f)
                )
            )
            Spacer(Modifier.height(14.dp))

            if (entries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "SIN RÉCORDS TODAVÍA\n¡SÉ EL PRIMERO!",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        lineHeight = 28.sp
                    )
                }
            } else {
                // Cabecera de columnas.
                RecordRowHeader()
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    entries.forEachIndexed { index, entry ->
                        RecordRow(position = index + 1, entry = entry)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            ArcadeOutlinedButton(
                text = "VOLVER",
                onClick = {
                    viewModel.playButtonSound()
                    onBack()
                },
                modifier = Modifier.fillMaxWidth().height(54.dp)
            )
        }
    }
}

@Composable
private fun RecordRowHeader() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        HeaderCell("#", Modifier.weight(0.7f))
        HeaderCell("NOMBRE", Modifier.weight(1.6f))
        HeaderCell("PUNTOS", Modifier.weight(1.4f))
        HeaderCell("NIV", Modifier.weight(0.7f))
        HeaderCell("LÍN", Modifier.weight(0.7f))
        HeaderCell("FECHA", Modifier.weight(1.4f))
    }
}

@Composable
private fun HeaderCell(text: String, weight: androidx.compose.ui.Modifier) {
    Text(
        text = text,
        fontSize = 10.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 1.sp,
        color = MaterialTheme.colorScheme.primary,
        modifier = weight
    )
}

@Composable
private fun RecordRow(position: Int, entry: ScoreEntry) {
    val medal = MEDAL_COLORS.getOrNull(position - 1)
    val borderColor = medal ?: MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = position.toString(),
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                color = medal ?: MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(0.7f)
            )
            Text(
                text = entry.initials,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp,
                color = if (medal != null) medal else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1.6f)
            )
            Text(
                text = entry.score.toString(),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1.4f)
            )
            Text(
                text = entry.level.toString(),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(0.7f)
            )
            Text(
                text = entry.lines.toString(),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(0.7f)
            )
            Text(
                text = formatDate(entry.dateMillis),
                fontSize = 10.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1.4f)
            )
        }
    }
}

private val dateFormatter = SimpleDateFormat("dd/MM/yy", Locale.getDefault())

private fun formatDate(millis: Long): String = dateFormatter.format(Date(millis))
