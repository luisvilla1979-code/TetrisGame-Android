package com.tetris.game.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * RC8: sistema de 20 fondos escénicos visibles detrás del tablero.
 * Cada escena es un paisaje decorativo dibujado con formas curvas (arcos,
 * círculos, paths), SIN rectángulos que puedan confundirse con celdas Tetris.
 *
 * Asignación por nivel (4 escenas por fase):
 *   F1: niveles  1-4 = escenas  1-4, nivel  5 = escena 1
 *   F2: niveles  6-9 = escenas  5-8, nivel 10 = escena 5
 *   F3: niveles 11-14 = escenas  9-12, nivel 15 = escena 9
 *   F4: niveles 16-19 = escenas 13-16, nivel 20 = escena 13
 *   F5: niveles 21-24 = escenas 17-20, nivel 25 = VICTORY especial
 *
 * Prioridad: fondos VISIBLES (alpha >= 0.25) con paletas diferenciadas
 * que nunca compiten con los colores brillantes de las piezas.
 */

/** Mapeo nivel → índice de escena (0-based, 0-19; nivel 25 → 20 especial). */
fun sceneIndexForLevel(level: Int): Int {
    return when (level) {
        1 -> 0   // SUNSET
        2 -> 1   // MOUNTAINS
        3 -> 2   // FOREST
        4 -> 3   // OCEAN
        5 -> 0   // SUNSET (fase 1 cierre)
        6 -> 4   // CITY
        7 -> 5   // DESERT
        8 -> 6   // BRIDGE
        9 -> 7   // VOLCANO
        10 -> 4  // CITY (fase 2 cierre)
        11 -> 8  // CASTLE
        12 -> 9  // RUINS
        13 -> 10 // CLOUDS
        14 -> 11 // TEMPLE
        15 -> 8  // CASTLE (fase 3 cierre)
        16 -> 12 // ICE
        17 -> 13 // JUNGLE
        18 -> 14 // PYRAMID
        19 -> 15 // CANYON
        20 -> 12 // ICE (fase 4 cierre)
        21 -> 16 // SPACE
        22 -> 17 // AURORA
        23 -> 18 // NEBULA
        24 -> 19 // GEARS
        25 -> 20 // VICTORY
        else -> (level - 1) % 20
    }
}

/**
 * Fondo escénico visible para el nivel actual.
 * Se renderiza como un Canvas dentro del Box del tablero, debajo de TetrisBoard.
 */
@Composable
fun ScenicBackground(
    level: Int,
    modifier: Modifier = Modifier
) {
    val index = sceneIndexForLevel(level)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawScene(index, w, h)
    }
}

// ----------------------------------------------------------------- scenic painter

private fun DrawScope.drawScene(index: Int, w: Float, h: Float) {
    when (index) {
        0 -> drawSunset(w, h)
        1 -> drawMountains(w, h)
        2 -> drawForest(w, h)
        3 -> drawOcean(w, h)
        4 -> drawCity(w, h)
        5 -> drawDesert(w, h)
        6 -> drawBridge(w, h)
        7 -> drawVolcano(w, h)
        8 -> drawCastle(w, h)
        9 -> drawRuins(w, h)
        10 -> drawClouds(w, h)
        11 -> drawTemple(w, h)
        12 -> drawIce(w, h)
        13 -> drawJungle(w, h)
        14 -> drawPyramid(w, h)
        15 -> drawCanyon(w, h)
        16 -> drawSpace(w, h)
        17 -> drawAurora(w, h)
        18 -> drawNebula(w, h)
        19 -> drawGears(w, h)
        20 -> drawVictoryScene(w, h)
    }
}

// -------------------------------------------------------------- individual scenes

private fun DrawScope.drawSunset(w: Float, h: Float) {
    // Sky gradient: warm orange → pink → purple
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCCFF6B35), Color(0xCCE91E63), Color(0xCC2E0A4A)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Sun: large semicircle at the bottom
    val sunCenter = Offset(w * 0.5f, h * 0.82f)
    drawCircle(Color(0xAAFFD54F), radius = w * 0.30f, center = sunCenter)
    drawCircle(Color(0x66FFAB40), radius = w * 0.38f, center = sunCenter)
    // Rolling hills (curves, not blocks)
    repeat(5) { i ->
        val path = Path().apply {
            moveTo(x = w * (-0.15f + i * 0.30f), y = h * 0.78f)
            cubicTo(
                x1 = w * (0.0f + i * 0.30f), y1 = h * 0.58f,
                x2 = w * (0.22f + i * 0.30f), y2 = h * 0.65f,
                x3 = w * (0.35f + i * 0.30f), y3 = h * 0.78f
            )
            close()
        }
        val colors = listOf(Color(0x881B5E20), Color(0x883E2723), Color(0x884E342E))
        drawPath(path, colors[i % 3])
    }
}

private fun DrawScope.drawMountains(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCC37474F), Color(0xCC263238), Color(0xCC1A237E)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Snow-capped peaks (triangular paths, no rectangles)
    val peaks = listOf(
        Triple(0.15f, 0.45f, 0.65f), // (x, baseY, peakY)
        Triple(0.42f, 0.50f, 0.70f),
        Triple(0.68f, 0.42f, 0.62f),
        Triple(0.88f, 0.48f, 0.68f)
    )
    peaks.forEach { (x, baseY, peakY) ->
        // Mountain body
        val path = Path().apply {
            moveTo(x = w * (x - 0.20f), y = h * baseY)
            lineTo(x = w * x, y = h * peakY)
            lineTo(x = w * (x + 0.20f), y = h * baseY)
            close()
        }
        drawPath(path, Color(0x995D4037))
        // Snow cap
        val capPath = Path().apply {
            moveTo(x = w * (x - 0.06f), y = h * (peakY + 0.06f))
            lineTo(x = w * x, y = h * peakY)
            lineTo(x = w * (x + 0.06f), y = h * (peakY + 0.06f))
            close()
        }
        drawPath(capPath, Color(0xAAECEFF1))
    }
    // Moon
    drawCircle(Color(0xBBFFF9C4), radius = w * 0.07f, center = Offset(w * 0.80f, h * 0.18f))
}

private fun DrawScope.drawForest(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCC4CAF50), Color(0xCC2E7D32), Color(0xCC1B5E20)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Tree canopies (overlapping circles, no rectangles)
    val trees = listOf(
        Pair(0.10f, 0.60f), Pair(0.22f, 0.52f), Pair(0.35f, 0.64f),
        Pair(0.48f, 0.55f), Pair(0.60f, 0.61f), Pair(0.72f, 0.50f),
        Pair(0.85f, 0.58f), Pair(0.94f, 0.65f)
    )
    trees.forEach { (x, baseY) ->
        // Trunk (thin arc)
        drawCircle(Color(0x994E342E), radius = w * 0.012f, center = Offset(w * x, h * baseY))
        // Canopy layers
        drawCircle(Color(0x992E7D32), radius = w * 0.06f, center = Offset(w * x, h * (baseY - 0.08f)))
        drawCircle(Color(0x994CAF50), radius = w * 0.045f, center = Offset(w * x, h * (baseY - 0.12f)))
        drawCircle(Color(0x9966BB6A), radius = w * 0.03f, center = Offset(w * x, h * (baseY - 0.15f)))
    }
    // Sunbeams through trees
    repeat(4) { i ->
        drawCircle(Color(0x55FFEB3B), radius = w * 0.09f, center = Offset(w * (0.18f + i * 0.22f), h * 0.12f))
    }
}

private fun DrawScope.drawOcean(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCC81D4FA), Color(0xCC0288D1), Color(0xCC01579B)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Waves (sinusoidal curves)
    val waveColors = listOf(Color(0x664FC3F7), Color(0x660288D1), Color(0x660279BE))
    repeat(3) { layer ->
        val path = Path().apply {
            moveTo(0f, h * 0.55f)
            var x = 0f
            while (x < w + 20f) {
                lineTo(x + 30f, h * (0.50f + sin(x * 0.012f + layer * 2f) * 0.04f))
                x += 30f
            }
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(path, waveColors[layer])
    }
    // Sun reflection on water
    repeat(5) { i ->
        drawCircle(Color(0x55FFF176), radius = w * (0.02f - i * 0.003f),
            center = Offset(w * 0.45f + i * 0.03f * w, h * 0.62f + i * 0.04f * h))
    }
}

private fun DrawScope.drawCity(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCC1A237E), Color(0xCC311B92), Color(0xCC4A148C)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Buildings (trapezoidal shapes, no rectangles)
    val blds = listOf(
        Triple(0.08f, 0.35f, 0.65f), Triple(0.20f, 0.30f, 0.58f),
        Triple(0.35f, 0.28f, 0.62f), Triple(0.50f, 0.40f, 0.70f),
        Triple(0.65f, 0.25f, 0.55f), Triple(0.78f, 0.32f, 0.60f),
        Triple(0.88f, 0.38f, 0.68f)
    )
    blds.forEach { (x, topH, baseH) ->
        val wBld = w * 0.10f
        val path = Path().apply {
            moveTo(x = w * x - wBld * 0.4f, y = h * baseH)
            lineTo(x = w * x - wBld * 0.3f, y = h * topH)
            lineTo(x = w * x + wBld * 0.3f, y = h * topH)
            lineTo(x = w * x + wBld * 0.4f, y = h * baseH)
            close()
        }
        drawPath(path, Color(0x88424242))
        // Windows (dots)
        repeat(3) { row ->
            drawCircle(Color(0xCCFFEE58), radius = 2f,
                center = Offset(w * x, h * (topH + 0.06f + row * 0.08f)))
        }
    }
    // Stars
    repeat(15) { i ->
        drawCircle(Color(0xAAFFFFFF), radius = 1.5f + (i % 3),
            center = Offset(w * (0.03f + i * 0.065f), h * (0.03f + (i % 4) * 0.04f)))
    }
}

private fun DrawScope.drawDesert(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCCFDCA40), Color(0xCCF57F17), Color(0xCCBF360C)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Sand dunes (curves, not blocks)
    repeat(4) { i ->
        val path = Path().apply {
            moveTo(x = w * (-0.1f + i * 0.28f), y = h * 0.80f)
            cubicTo(
                x1 = w * (0.05f + i * 0.28f), y1 = h * 0.52f,
                x2 = w * (0.18f + i * 0.28f), y2 = h * 0.60f,
                x3 = w * (0.30f + i * 0.28f), y3 = h * 0.80f
            )
            close()
        }
        drawPath(path, Color(0x88E65100 + i * 0x101010))
    }
    // Sun
    drawCircle(Color(0xBBFFEA00), radius = w * 0.09f, center = Offset(w * 0.78f, h * 0.15f))
    // Cactus silhouette
    val cactus = Path().apply {
        moveTo(w * 0.22f, h * 0.78f)
        lineTo(w * 0.22f, h * 0.65f)
        arcTo(
            rect = androidx.compose.ui.geometry.Rect(
                offset = Offset(w * 0.22f, h * 0.60f), size = Size(w * 0.035f, h * 0.06f)),
            startAngleDegrees = 180f, sweepAngleDegrees = 180f, forceMoveTo = false)
        lineTo(w * 0.255f, h * 0.72f)
        lineTo(w * 0.255f, h * 0.68f)
        arcTo(
            rect = androidx.compose.ui.geometry.Rect(
                offset = Offset(w * 0.238f, h * 0.62f), size = Size(w * 0.04f, h * 0.07f)),
            startAngleDegrees = 180f, sweepAngleDegrees = 180f, forceMoveTo = false)
        lineTo(w * 0.278f, h * 0.78f)
        close()
    }
    drawPath(cactus, Color(0x881B5E20))
}

private fun DrawScope.drawBridge(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCC37474F), Color(0xCC455A64), Color(0xCC263238)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Water
    drawRect(Color(0x880288D1), topLeft = Offset(0f, h * 0.65f), size = Size(w, h * 0.35f))
    // Bridge arch
    val arch = Path().apply {
        moveTo(w * 0.15f, h * 0.60f)
        cubicTo(w * 0.35f, h * 0.30f, w * 0.65f, h * 0.30f, w * 0.85f, h * 0.60f)
    }
    drawPath(arch, Color(0x99616161), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f))
    // Towers (rounded)
    listOf(0.18f, 0.82f).forEach { x ->
        drawCircle(Color(0x99757575), radius = w * 0.028f, center = Offset(w * x, h * 0.58f))
        drawCircle(Color(0x99616161), radius = w * 0.015f, center = Offset(w * x, h * 0.52f))
    }
    // Cables (thin lines)
    repeat(6) { i ->
        val x = 0.22f + i * 0.12f
        drawLine(Color(0x88BDBDBD), Offset(w * x, h * 0.50f), Offset(w * x, h * 0.59f))
    }
}

private fun DrawScope.drawVolcano(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCC311B92), Color(0xCCB71C1C), Color(0xCC4E342E)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Volcano cone
    val cone = Path().apply {
        moveTo(w * 0.15f, h * 0.78f)
        lineTo(w * 0.50f, h * 0.28f)
        lineTo(w * 0.85f, h * 0.78f)
        close()
    }
    drawPath(cone, Color(0xAA5D4037))
    drawPath(cone, Color(0x553E2723), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f))
    // Crater
    drawCircle(Color(0xBBFF6F00), radius = w * 0.05f, center = Offset(w * 0.50f, h * 0.30f))
    drawCircle(Color(0x99FFD54F), radius = w * 0.03f, center = Offset(w * 0.50f, h * 0.29f))
    // Lava flows
    repeat(3) { i ->
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.33f + i * 0.02f)
            cubicTo(w * 0.42f, h * (0.45f + i * 0.05f), w * 0.35f, h * (0.55f + i * 0.05f), w * 0.30f, h * 0.78f)
        }
        drawPath(path, Color(0xAAE65100), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f))
    }
}

private fun DrawScope.drawCastle(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCCBBDEFB), Color(0xCC90CAF9), Color(0xCC42A5F5)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Ground
    drawRect(Color(0x994CAF50), topLeft = Offset(0f, h * 0.72f), size = Size(w, h * 0.28f))
    // Main keep
    val keep = Path().apply {
        moveTo(w * 0.32f, h * 0.72f)
        lineTo(w * 0.32f, h * 0.40f)
        lineTo(w * 0.68f, h * 0.40f)
        lineTo(w * 0.68f, h * 0.72f)
        close()
    }
    drawPath(keep, Color(0x998E8E8E))
    // Turrets (circles on top)
    listOf(0.28f, 0.50f, 0.72f).forEach { x ->
        drawCircle(Color(0x999E9E9E), radius = w * 0.04f, center = Offset(w * x, h * 0.42f))
        // Crenellations
        repeat(3) { j ->
            drawCircle(Color(0x99BDBDBD), radius = w * 0.015f, center = Offset(w * (x - 0.03f + j * 0.03f), h * 0.38f))
        }
    }
    // Gate arch
    drawCircle(Color(0x885D4037), radius = w * 0.05f, center = Offset(w * 0.50f, h * 0.72f))
    // Flag
    drawLine(Color(0xAA616161), Offset(w * 0.50f, h * 0.42f), Offset(w * 0.50f, h * 0.28f))
    val flag = Path().apply {
        moveTo(w * 0.50f, h * 0.28f)
        lineTo(w * 0.58f, h * 0.30f)
        lineTo(w * 0.50f, h * 0.33f)
        close()
    }
    drawPath(flag, Color(0xBBE53935))
}

private fun DrawScope.drawRuins(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCCFFCC80), Color(0xCCFFA726), Color(0xCCE65100)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Broken columns (vertical arcs)
    listOf(
        Pair(0.20f, 0.45f), Pair(0.35f, 0.55f), Pair(0.55f, 0.40f),
        Pair(0.70f, 0.50f), Pair(0.85f, 0.42f)
    ).forEach { (x, top) ->
        drawCircle(Color(0x88BCAAA4), radius = w * 0.03f, center = Offset(w * x, h * top))
        drawCircle(Color(0x88A0897A), radius = w * 0.022f, center = Offset(w * x, h * top - 0.03f * h))
    }
    // Fallen stones
    repeat(8) { i ->
        drawCircle(Color(0x77BCAAA4), radius = w * (0.02f + i * 0.003f),
            center = Offset(w * (0.10f + i * 0.10f), h * (0.72f + sin(i.toFloat()) * 0.03f)))
    }
    // Overgrown vines (squiggly lines)
    repeat(3) { i ->
        val path = Path().apply {
            moveTo(w * (0.15f + i * 0.30f), h * 0.72f)
            var y = h * 0.72f
            for (j in 1..6) {
                y -= h * 0.06f
                lineTo(w * (0.15f + i * 0.30f + sin(j.toFloat()) * 0.05f), y)
            }
        }
        drawPath(path, Color(0x882E7D32), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f))
    }
}

private fun DrawScope.drawClouds(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCC81D4FA), Color(0xCCB3E5FC), Color(0xCC4FC3F7)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Fluffy cloud clusters
    val cloudCenters = listOf(
        Pair(0.18f, 0.25f), Pair(0.42f, 0.18f), Pair(0.65f, 0.28f),
        Pair(0.85f, 0.20f), Pair(0.55f, 0.35f)
    )
    cloudCenters.forEach { (cx, cy) ->
        val pts = listOf(
            Offset(w * (cx - 0.06f), h * cy),
            Offset(w * cx, h * (cy - 0.04f)),
            Offset(w * (cx + 0.06f), h * cy),
            Offset(w * (cx + 0.04f), h * (cy + 0.03f)),
            Offset(w * (cx - 0.04f), h * (cy + 0.03f))
        )
        pts.forEach { pt ->
            drawCircle(Color(0xBBFFFFFF), radius = w * 0.04f, center = pt)
        }
    }
    // Distant birds (V shapes)
    repeat(4) { i ->
        val x = w * (0.15f + i * 0.22f)
        val y = h * (0.12f + i * 0.04f)
        drawLine(Color(0x66333333), Offset(x - w * 0.015f, y + h * 0.01f), Offset(x, y))
        drawLine(Color(0x66333333), Offset(x, y), Offset(x + w * 0.015f, y + h * 0.01f))
    }
}

private fun DrawScope.drawTemple(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCCFFCC80), Color(0xCCFFB74D), Color(0xCCF57F17)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Stepped pyramid (trapezoids stacked)
    val baseW = 0.70f
    repeat(5) { step ->
        val frac = step / 5f
        val stepW = baseW * (1f - frac * 0.5f)
        val stepH = 0.06f
        val topY = h * (0.42f + frac * stepH * 5f)
        val x = 0.5f - stepW / 2f
        val path = Path().apply {
            moveTo(w * x, h * (topY + stepH * 5f))
            lineTo(w * (x - 0.03f), h * topY)
            lineTo(w * (x + stepW + 0.03f), h * topY)
            lineTo(w * (x + stepW), h * (topY + stepH * 5f))
            close()
        }
        drawPath(path, Color(0x88A68E6A))  // stepped pyramid stone color
    }
    // Torches on sides
    listOf(0.15f, 0.85f).forEach { x ->
        drawCircle(Color(0xAAFF9800), radius = w * 0.025f, center = Offset(w * x, h * 0.55f))
        drawCircle(Color(0x88FFEB3B), radius = w * 0.015f, center = Offset(w * x, h * 0.53f))
    }
}

private fun DrawScope.drawIce(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCCE3F2FD), Color(0xCCB3E5FC), Color(0xCC4FC3F7)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Ice pillars (irregular elongated hexagons)
    repeat(5) { i ->
        val x = 0.10f + i * 0.20f
        val path = Path().apply {
            moveTo(w * x, h * 0.35f)
            lineTo(w * (x - 0.04f), h * 0.50f)
            lineTo(w * (x - 0.03f), h * 0.70f)
            lineTo(w * (x + 0.03f), h * 0.70f)
            lineTo(w * (x + 0.04f), h * 0.50f)
            close()
        }
        drawPath(path, Color(0x99B3E6FC))
        // Frost lines
        drawLine(Color(0x88FFFFFF), Offset(w * (x - 0.02f), h * 0.48f), Offset(w * (x + 0.02f), h * 0.48f))
        drawLine(Color(0x88FFFFFF), Offset(w * (x - 0.015f), h * 0.58f), Offset(w * (x + 0.015f), h * 0.58f))
    }
    // Snowflakes (cross patterns)
    repeat(10) { i ->
        val sx = w * (0.03f + i * 0.10f)
        val sy = h * (0.05f + (i % 5) * 0.08f)
        drawCircle(Color(0xCCFFFFFF), radius = 2f, center = Offset(sx, sy))
        drawLine(Color(0x88FFFFFF), Offset(sx - 5f, sy), Offset(sx + 5f, sy))
        drawLine(Color(0x88FFFFFF), Offset(sx, sy - 5f), Offset(sx, sy + 5f))
    }
}

private fun DrawScope.drawJungle(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCC43A047), Color(0xCC2E7D32), Color(0xCC1B5E20)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Large fern-like canopies
    repeat(7) { i ->
        val x = 0.08f + i * 0.14f
        val baseY = 0.65f + (i % 3) * 0.05f
        drawCircle(Color(0x99388E3C), radius = w * 0.07f, center = Offset(w * x, h * baseY))
        drawCircle(Color(0x994CAF50), radius = w * 0.05f, center = Offset(w * x, h * (baseY - 0.06f)))
        drawCircle(Color(0x9966BB6A), radius = w * 0.035f, center = Offset(w * x, h * (baseY - 0.10f)))
    }
    // Vines hanging
    repeat(5) { i ->
        val x = 0.18f + i * 0.18f
        val path = Path().apply {
            moveTo(w * x, h * 0.20f)
            var y = h * 0.20f
            for (j in 1..8) {
                y += h * 0.05f
                lineTo(w * (x + sin(j.toFloat() * 1.5f) * 0.015f), y)
            }
        }
        drawPath(path, Color(0x552E7D32), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f))
    }
}

private fun DrawScope.drawPyramid(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCCFFECB3), Color(0xCCFFD54F), Color(0xCCFF8F00)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Main pyramid
    val pyramid = Path().apply {
        moveTo(w * 0.50f, h * 0.20f)
        lineTo(w * 0.18f, h * 0.72f)
        lineTo(w * 0.82f, h * 0.72f)
        close()
    }
    drawPath(pyramid, Color(0xAAFFB74D))
    // Stone lines
    repeat(4) { row ->
        val y = 0.28f + row * 0.11f
        val xOff = (row + 1) * 0.04f
        drawLine(Color(0x889E7B42), Offset(w * (0.50f - xOff), h * y), Offset(w * (0.50f + xOff), h * y))
    }
    // Smaller pyramids
    listOf(0.28f, 0.72f).forEach { x ->
        val sp = Path().apply {
            moveTo(w * x, h * 0.50f)
            lineTo(w * (x - 0.08f), h * 0.72f)
            lineTo(w * (x + 0.08f), h * 0.72f)
            close()
        }
        drawPath(sp, Color(0x99FFCC80))
    }
    // Sun
    drawCircle(Color(0xCCFFF176), radius = w * 0.10f, center = Offset(w * 0.50f, h * 0.10f))
}

private fun DrawScope.drawCanyon(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCCFF7043), Color(0xCCBF360C), Color(0xCC6E2C00)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Canyon walls (converging curves)
    val leftWall = Path().apply {
        moveTo(0f, 0f)
        cubicTo(w * 0.25f, h * 0.30f, w * 0.40f, h * 0.55f, w * 0.42f, h)
        lineTo(0f, h)
        close()
    }
    drawPath(leftWall, Color(0xAA8D6E63))
    val rightWall = Path().apply {
        moveTo(w, 0f)
        cubicTo(w * 0.75f, h * 0.30f, w * 0.60f, h * 0.55f, w * 0.58f, h)
        lineTo(w, h)
        close()
    }
    drawPath(rightWall, Color(0xAA8D6E63))
    // River at bottom
    drawRect(Color(0x884FC3F7), topLeft = Offset(w * 0.30f, h * 0.80f), size = Size(w * 0.40f, h * 0.20f))
    // Eagle
    val eagle = Path().apply {
        moveTo(w * 0.45f, h * 0.22f)
        cubicTo(w * 0.42f, h * 0.18f, w * 0.40f, h * 0.20f, w * 0.43f, h * 0.24f)
        cubicTo(w * 0.46f, h * 0.20f, w * 0.48f, h * 0.18f, w * 0.45f, h * 0.22f)
    }
    drawPath(eagle, Color(0x774E342E))
}

private fun DrawScope.drawSpace(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCC0D0221), Color(0xCC1A0A3E), Color(0xCC0B0C10)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Stars
    repeat(40) { i ->
        val sx = w * ((i * 137.5f) % w / w)
        val sy = h * ((i * 97.3f) % h / h)
        val r = 1f + (i % 3)
        drawCircle(Color(0xBBFFFFFF), radius = r, center = Offset(sx, sy))
    }
    // Planet (ringed)
    drawCircle(Color(0xBB4FC3F7), radius = w * 0.10f, center = Offset(w * 0.68f, h * 0.30f))
    // Belt
    drawOval(Color(0x8890A4AE), topLeft = Offset(w * 0.50f, h * 0.28f),
        size = Size(w * 0.36f, h * 0.04f))
    // Moon
    drawCircle(Color(0xCCECEFF1), radius = w * 0.04f, center = Offset(w * 0.18f, h * 0.22f))
    // Nebula burst
    repeat(8) { i ->
        val angle = i * 45f * PI.toFloat() / 180f
        drawCircle(Color(0x33CE93D8), radius = w * 0.08f,
            center = Offset(w * 0.22f + cos(angle) * w * 0.12f, h * 0.55f + sin(angle) * h * 0.08f))
    }
}

private fun DrawScope.drawAurora(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCC001F3F), Color(0xCC0D47A1), Color(0xCC1A237E)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Aurora curtains (wavy vertical gradients)
    repeat(4) { i ->
        val x = 0.10f + i * 0.25f
        // Draw wavy band using circles
        repeat(12) { j ->
            val frac = j / 12f
            val y = h * (0.05f + frac * 0.35f)
            val rx = x + sin(frac * 3f * PI.toFloat()) * 0.06f
            drawCircle(
                Color(0x6666BB6A + i * 0x102020),
                radius = w * 0.05f,
                center = Offset(w * rx, y)
            )
        }
    }
    // Stars
    repeat(20) { i ->
        drawCircle(Color(0x99FFFFFF), radius = 1.2f,
            center = Offset(w * ((i * 173f) % w / w), h * ((i * 89f) % 0.45f * h / h)))
    }
    // Snowy ground
    drawRect(Color(0x88E8EAF6), topLeft = Offset(0f, h * 0.78f), size = Size(w, h * 0.22f))
}

private fun DrawScope.drawNebula(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCC1A0033), Color(0xCC3D0B60), Color(0xCC1A0A3E)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Nebula clouds (overlapping soft circles)
    val centers = listOf(
        Pair(0.30f, 0.35f), Pair(0.55f, 0.25f), Pair(0.40f, 0.45f),
        Pair(0.70f, 0.40f), Pair(0.25f, 0.50f)
    )
    centers.forEach { (cx, cy) ->
        drawCircle(Color(0x55CE93D8), radius = w * 0.15f, center = Offset(w * cx, h * cy))
        drawCircle(Color(0x44AB47BC), radius = w * 0.10f, center = Offset(w * cx, h * cy))
    }
    // Bright center
    drawCircle(Color(0x7700E5FF), radius = w * 0.05f, center = Offset(w * 0.45f, h * 0.35f))
    // Stars
    repeat(30) { i ->
        drawCircle(Color(0xCCFFFFFF), radius = 0.8f + (i % 4) * 0.4f,
            center = Offset(w * ((i * 179f) % w / w), h * ((i * 73f) % h / h)))
    }
}

private fun DrawScope.drawGears(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCC37474F), Color(0xCC455A64), Color(0xCC263238)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Large gear
    drawGear(center = Offset(w * 0.35f, h * 0.40f), radius = w * 0.12f, teeth = 8, color = Color(0x9990A4AE))
    // Medium gear
    drawGear(center = Offset(w * 0.60f, h * 0.55f), radius = w * 0.09f, teeth = 6, color = Color(0x99B0BEC5))
    // Small gear
    drawGear(center = Offset(w * 0.45f, h * 0.65f), radius = w * 0.06f, teeth = 5, color = Color(0x9978909C))
    // Connecting rods
    drawLine(Color(0x6690A4AE), Offset(w * 0.18f, h * 0.35f), Offset(w * 0.25f, h * 0.40f))
    drawLine(Color(0x6690A4AE), Offset(w * 0.68f, h * 0.50f), Offset(w * 0.82f, h * 0.52f))
}

/** Draw a single gear as a toothed circle. */
private fun DrawScope.drawGear(center: Offset, radius: Float, teeth: Int, color: Color) {
    // Outer ring with teeth
    val path = Path()
    val angleStep = (2f * PI / teeth).toFloat()
    for (i in 0 until teeth) {
        val a1 = i * angleStep
        val a2 = a1 + angleStep * 0.5f
        path.arcTo(
            rect = androidx.compose.ui.geometry.Rect(
                center = center, radius = radius * 1.15f
            ),
            startAngleDegrees = Math.toDegrees(a1.toDouble()).toFloat(),
            sweepAngleDegrees = Math.toDegrees((angleStep * 0.5f).toDouble()).toFloat(),
            forceMoveTo = i == 0
        )
        path.lineTo(
            center.x + cos(a2) * radius * 0.75f,
            center.y + sin(a2) * radius * 0.75f
        )
    }
    path.close()
    drawPath(path, color)
    // Center hole
    drawCircle(Color(0xCC37474F), radius = radius * 0.25f, center = center)
}

private fun DrawScope.drawVictoryScene(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xCCFFD54F), Color(0xCCFF9800), Color(0xCCE65100)),
            startY = 0f, endY = h
        ),
        size = Size(w, h)
    )
    // Trophy
    val trophyBase = Path().apply {
        moveTo(w * 0.42f, h * 0.55f)
        lineTo(w * 0.42f, h * 0.38f)
        cubicTo(w * 0.38f, h * 0.38f, w * 0.38f, h * 0.30f, w * 0.50f, h * 0.30f)
        cubicTo(w * 0.62f, h * 0.30f, w * 0.62f, h * 0.38f, w * 0.58f, h * 0.38f)
        lineTo(w * 0.58f, h * 0.55f)
        close()
    }
    drawPath(trophyBase, Color(0xCCFFD54F))
    // Handles
    drawCircle(Color(0xCCFFC107), radius = w * 0.03f, center = Offset(w * 0.38f, h * 0.40f))
    drawCircle(Color(0xCCFFC107), radius = w * 0.03f, center = Offset(w * 0.62f, h * 0.40f))
    // Sparkles
    repeat(12) { i ->
        val angle = i * 30f * PI.toFloat() / 180f
        val rad = w * 0.15f
        val sx = w * 0.50f + cos(angle) * rad
        val sy = h * 0.25f + sin(angle) * rad
        drawCircle(Color(0xAAFFFFFF), radius = 3f, center = Offset(sx, sy))
    }
    // Confetti dots
    repeat(20) { i ->
        drawCircle(Color(0x99FF4081 + i * 0x080804), radius = 2.5f + (i % 3),
            center = Offset(w * ((i * 127f) % w / w), h * ((i * 93f) % h / h)))
    }
}
