package com.servicescout.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.servicescout.app.ui.theme.AppColors

/** CanvasTop → Canvas over the top 20% of the screen, then flat Canvas. [Figma 9:253] */
fun Modifier.canvasBackground() = drawBehind {
    drawRect(AppColors.Canvas)
    drawRect(
        Brush.verticalGradient(
            0f to AppColors.CanvasTop,
            1f to AppColors.Canvas,
            startY = 0f,
            endY = size.height * 0.2f,
        ),
        size = size.copy(height = size.height * 0.2f),
    )
}

/** Ambient glow behind the creation sheet, processing screen and onboarding. [Figma 9:254] */
fun Modifier.ambientGlow() = drawBehind {
    drawRect(AppColors.GlowBase)
    drawCircle(
        Brush.radialGradient(
            listOf(AppColors.GlowA, Color.Transparent),
            center = Offset(size.width * 0.15f, size.height * 0.18f),
            radius = size.width * 0.9f,
        ),
        radius = size.width * 0.9f,
        center = Offset(size.width * 0.15f, size.height * 0.18f),
    )
    drawCircle(
        Brush.radialGradient(
            listOf(AppColors.GlowB, Color.Transparent),
            center = Offset(size.width * 0.9f, size.height * 0.5f),
            radius = size.width,
        ),
        radius = size.width,
        center = Offset(size.width * 0.9f, size.height * 0.5f),
    )
    drawCircle(
        Brush.radialGradient(
            listOf(AppColors.GlowC, Color.Transparent),
            center = Offset(size.width * 0.5f, size.height),
            radius = size.width,
        ),
        radius = size.width,
        center = Offset(size.width * 0.5f, size.height),
    )
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun AmbientGlowPreview() {
    Box(Modifier.fillMaxSize().ambientGlow())
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun CanvasBackgroundPreview() {
    Box(Modifier.fillMaxSize().canvasBackground())
}
