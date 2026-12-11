package dev.couvrefeu.ui.block

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import dev.couvrefeu.ui.theme.Tokens

/** Lune ambre vectorielle (remplace la photo de la maquette, cf. docs/04-design.md). */
@Composable
fun MoonIcon(modifier: Modifier = Modifier) {
    val accent = Tokens.Accent
    Canvas(modifier) {
        val r = size.minDimension / 2
        val c = Offset(size.width / 2, size.height / 2)
        drawCircle(
            brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.25f), Color.Transparent), c, r),
            radius = r,
            center = c
        )
        val moonR = r * 0.62f
        drawCircle(
            brush = Brush.radialGradient(listOf(Color(0xFFFBBF24), accent, Color(0xFFB45309)), c, moonR),
            radius = moonR,
            center = c
        )
        // Cratères discrets
        listOf(
            Triple(-0.3f, -0.25f, 0.16f),
            Triple(0.28f, 0.1f, 0.12f),
            Triple(-0.05f, 0.35f, 0.09f)
        ).forEach { (x, y, s) ->
            drawCircle(Color(0x33000000), radius = moonR * s, center = Offset(c.x + moonR * x, c.y + moonR * y))
        }
    }
}
