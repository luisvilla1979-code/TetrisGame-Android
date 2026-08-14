package com.tetris.game.ui.theme

import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// Paleta arcade: azul-noche profundo + neones cyan/violeta, alto contraste.
private val DarkColors = darkColorScheme(
    primary = Color(0xFF00E5FF),
    onPrimary = Color(0xFF001418),
    secondary = Color(0xFF7C4DFF),
    onSecondary = Color(0xFF16063B),
    tertiary = Color(0xFFFF6EC7),
    background = Color(0xFF0B0E1A),
    onBackground = Color(0xFFEAF0FF),
    surface = Color(0xFF161B2E),
    onSurface = Color(0xFFEAF0FF),
    surfaceVariant = Color(0xFF1E2438),
    onSurfaceVariant = Color(0xFFB8C0D8),
    outline = Color(0xFF4A5370),
    error = Color(0xFFFF6B6B)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF00697A),
    onPrimary = Color.White,
    secondary = Color(0xFF5B2FD6),
    onSecondary = Color.White,
    background = Color(0xFFF4F6FF),
    onBackground = Color(0xFF11162B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF11162B),
    error = Color(0xFFB00020)
)

/** Degradado de fondo base (modo arcade nocturno). */
val TetrisBackgroundGradient: Brush = Brush.verticalGradient(
    colors = listOf(Color(0xFF0B0E1A), Color(0xFF141A30), Color(0xFF0B0E1A))
)

/** Degradado arcade para botones y acentos. */
val ArcadeGradient: Brush = Brush.linearGradient(
    colors = listOf(Color(0xFF00E5FF), Color(0xFF7C4DFF))
)

/**
 * Fondo de pantalla arcade: degradado vertical + halos radiales tenues.
 * Usado por todas las pantallas para mantener una identidad visual coherente.
 */
@Composable
fun ArcadeBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier.background(TetrisBackgroundGradient)) {
        Canvas(Modifier.fillMaxSize()) {
            val glowCyan = Brush.radialGradient(
                colors = listOf(Color(0xFF00E5FF).copy(alpha = 0.10f), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.22f),
                radius = size.minDimension * 0.85f
            )
            drawCircle(
                brush = glowCyan,
                radius = size.minDimension * 0.85f,
                center = Offset(size.width * 0.5f, size.height * 0.22f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF7C4DFF).copy(alpha = 0.09f), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.88f),
                    radius = size.minDimension * 0.7f
                ),
                radius = size.minDimension * 0.7f,
                center = Offset(size.width * 0.88f, size.height * 0.88f)
            )
        }
        content()
    }
}

/** Tema Material 3 de TetrisGame: oscuro por defecto (juego), claro opcional. */
@Composable
fun TetrisTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors

    // Barras del sistema del color del marco: el perímetro de la pantalla
    // (status bar y navigation bar) se funde con el fondo de la interfaz en
    // lugar de mostrar bandas negras/grises del sistema.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colors.surface.toArgb()
            window.navigationBarColor = colors.surface.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colors,
        content = content
    )
}
