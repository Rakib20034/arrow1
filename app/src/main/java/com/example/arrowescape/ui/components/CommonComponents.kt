package com.example.arrowescape.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.arrowescape.core.theme.LocalArrowPalette

/**
 * Original minimalist geometric logo: two interlocking rounded bent arrows in lavender and accent blue.
 */
@Composable
fun GeometricArrowLogo(
    modifier: Modifier = Modifier,
    size: Dp = 88.dp
) {
    val palette = LocalArrowPalette.current
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeW = w * 0.115f

        // Lavender top-left U-arrow pointing right
        val lavPath = Path().apply {
            moveTo(w * 0.44f, h * 0.56f)
            lineTo(w * 0.24f, h * 0.56f)
            quadraticTo(w * 0.16f, h * 0.56f, w * 0.16f, h * 0.48f)
            lineTo(w * 0.16f, h * 0.28f)
            quadraticTo(w * 0.16f, h * 0.20f, w * 0.24f, h * 0.20f)
            lineTo(w * 0.54f, h * 0.20f)
        }
        drawPath(
            path = lavPath,
            color = palette.primaryLavender,
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val lavHead = Path().apply {
            moveTo(w * 0.68f, h * 0.20f)
            lineTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.50f, h * 0.32f)
            close()
        }
        drawPath(lavHead, color = palette.primaryLavender)

        // Electric blue bottom-right U-arrow pointing left
        val bluePath = Path().apply {
            moveTo(w * 0.56f, h * 0.44f)
            lineTo(w * 0.76f, h * 0.44f)
            quadraticTo(w * 0.84f, h * 0.44f, w * 0.84f, h * 0.52f)
            lineTo(w * 0.84f, h * 0.72f)
            quadraticTo(w * 0.84f, h * 0.80f, w * 0.76f, h * 0.80f)
            lineTo(w * 0.46f, h * 0.80f)
        }
        drawPath(
            path = bluePath,
            color = palette.accentBlue,
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val blueHead = Path().apply {
            moveTo(w * 0.32f, h * 0.80f)
            lineTo(w * 0.50f, h * 0.68f)
            lineTo(w * 0.50f, h * 0.92f)
            close()
        }
        drawPath(blueHead, color = palette.accentBlue)

        // Subtle center symmetry dot
        drawCircle(
            color = palette.secondaryLavender.copy(alpha = 0.25f),
            radius = strokeW * 0.22f,
            center = Offset(w * 0.5f, h * 0.5f)
        )
    }
}

@Composable
fun ResourceIndicatorPill(
    stars: Int,
    hints: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalArrowPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(palette.secondaryBackground)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = "Total Stars",
                tint = palette.starGold,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stars.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = palette.primaryText
            )
        }

        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(palette.disabledText)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Lightbulb,
                contentDescription = "Available Hints",
                tint = palette.primaryLavender,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = hints.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = palette.primaryText
            )
        }
    }
}
