package io.github.matguitarist.orchard.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

/**
 * Orchard's offline Photos widget: displays a chosen local photo edge-to-edge inside the widget frame.
 * Tapping lets the user choose or change the photo via Android's Photo Picker.
 */
@Composable
fun PhotosWidget(photo: ImageBitmap?, dark: Boolean, clear: Boolean, metrics: HomeMetrics, modifier: Modifier) {
    val label = stringResource(if (photo != null) R.string.widget_photos else R.string.widget_photos_empty)
    if (photo != null) {
        Image(
            bitmap = photo,
            contentDescription = label,
            contentScale = ContentScale.Crop,
            modifier = modifier.fillMaxSize(),
        )
        return
    }
    val s = metrics.scale
    val fontScale = LocalDensity.current.fontScale
    val background = when {
        clear -> Color.Transparent
        dark -> Color(0xFF1C1C1E)
        else -> Color.White
    }
    val ink = if (dark || clear) Color.White else Color.Black
    Box(
        modifier
            .fillMaxSize()
            .background(background)
            .clearAndSetSemantics { contentDescription = label }
            .padding((16 * s).dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy((8 * s).dp),
        ) {
            Canvas(Modifier.size((32 * s).dp)) {
                val stroke = Stroke(width = size.minDimension * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val pad = size.minDimension * 0.1f
                drawRoundRect(
                    color = ink.copy(alpha = 0.65f),
                    topLeft = Offset(pad, pad * 1.4f),
                    size = Size(size.width - pad * 2, size.height - pad * 2.8f),
                    cornerRadius = CornerRadius(size.minDimension * 0.14f),
                    style = stroke,
                )
                drawCircle(
                    color = ink.copy(alpha = 0.65f),
                    radius = size.minDimension * 0.07f,
                    center = Offset(size.width * 0.34f, size.height * 0.38f),
                )
                val mountain = Path().apply {
                    moveTo(pad + size.width * 0.06f, size.height - pad * 1.8f)
                    lineTo(size.width * 0.44f, size.height * 0.54f)
                    lineTo(size.width * 0.60f, size.height * 0.68f)
                    lineTo(size.width * 0.72f, size.height * 0.56f)
                    lineTo(size.width - pad - size.width * 0.06f, size.height - pad * 1.8f)
                }
                drawPath(mountain, ink.copy(alpha = 0.65f), style = stroke)
            }
            Text(
                text = stringResource(R.string.widget_photos_empty),
                textAlign = TextAlign.Center,
                style = TextStyle(
                    color = ink.copy(alpha = 0.6f),
                    fontSize = (13f * s / fontScale).sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }
    }
}
