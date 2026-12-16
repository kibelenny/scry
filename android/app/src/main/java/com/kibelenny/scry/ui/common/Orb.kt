package com.kibelenny.scry.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The scry mark, "the orb": a ring with an ember glint up and to the right (docs/design/logo.png).
 * The ring is 8% of the size (10% below 24 dp, so it survives small sizes); the dot 30% of the diameter.
 */
@Composable
fun Orb(size: Dp = 24.dp, modifier: Modifier = Modifier, ring: Color = MaterialTheme.colorScheme.onSurface, glint: Color = MaterialTheme.colorScheme.primary) {
    Canvas(modifier.size(size)) {
        val stroke = this.size.minDimension * if (size < 24.dp) 0.10f else 0.08f
        val radius = (this.size.minDimension - stroke) / 2
        drawCircle(ring, radius = radius, style = Stroke(stroke))
        val dot = this.size.minDimension * 0.30f / 2
        drawCircle(glint, radius = dot, center = center + Offset(radius * 0.36f, -radius * 0.36f))
    }
}
