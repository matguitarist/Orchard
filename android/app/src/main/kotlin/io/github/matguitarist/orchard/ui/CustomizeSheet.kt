package io.github.matguitarist.orchard.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.IconShape
import io.github.matguitarist.orchard.data.IconStyle
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import io.github.matguitarist.orchard.ui.theme.composeShape

/**
 * Customize (M4): a glass sheet at the bottom of the Home Screen, as on iOS, that changes every icon at once.
 * A tap outside it, or Back, closes it.
 */
@Composable
fun CustomizeSheet(c: HomeController, style: IconStyle, look: GlassLook, metrics: HomeMetrics) {
    AnimatedVisibility(
        c.customizing,
        enter = fadeIn(tween(200)) + slideInVertically(tween(320)) { it / 4 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(240)) { it / 4 },
    ) {
        val s = metrics.scale
        val close = c.actions.closeCustomize
        BackHandler(onBack = close)
        // Dark glass and white text in both appearances, as iOS's sheet.
        val ink = Color.White
        Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null, onClick = close)) {
            val shape = RoundedCornerShape((40 * s).dp)
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = (9 * s).dp, end = (9 * s).dp, bottom = (9 * s).dp)
                    .fillMaxWidth()
                    .clip(shape)
                    .clickable(remember { MutableInteractionSource() }, indication = null) {},
            ) {
                GlassPlatter(look.wallpaper, look.wallpaperX, look.frosted, true, shape, metrics.glassBlur, Modifier.matchParentSize())
                Column(
                    Modifier.fillMaxWidth().padding(vertical = (22 * s).dp, horizontal = (16 * s).dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy((18 * s).dp),
                ) {
                    Text(stringResource(R.string.customize), style = TextStyle(color = ink, fontSize = sheetSp(17f, s), fontWeight = FontWeight.SemiBold))
                    Section(stringResource(R.string.customize_shape), ink, s) {
                        Row(Modifier.fillMaxWidth()) {
                            IconShape.entries.forEach { shape ->
                                Choice(shapeName(shape), selected = style.shape == shape, ink, s, Modifier.weight(1f), onClick = { c.actions.setIconStyle(style.copy(shape = shape)) }) {
                                    Box(Modifier.size((44 * s).dp).clip(shape.composeShape()).background(ink.copy(alpha = 0.85f)))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A labeled group of choices in the sheet. */
@Composable
private fun Section(title: String, ink: Color, s: Float, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy((10 * s).dp)) {
        Text(title, modifier = Modifier.padding(start = (8 * s).dp), style = TextStyle(color = ink.copy(alpha = 0.6f), fontSize = sheetSp(13f, s), fontWeight = FontWeight.Medium))
        content()
    }
}

/** One choice: a preview over its name, the chosen one's name in a capsule, as iOS's looks. */
@Composable
fun Choice(label: String, selected: Boolean, ink: Color, s: Float, modifier: Modifier, onClick: () -> Unit, preview: @Composable () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape((14 * s).dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(vertical = (4 * s).dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((8 * s).dp),
    ) {
        preview()
        Text(
            label,
            maxLines = 2,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .clip(CircleShape)
                .background(if (selected) ink.copy(alpha = 0.16f) else Color.Transparent)
                .padding(horizontal = (10 * s).dp, vertical = (4 * s).dp),
            style = TextStyle(color = ink.copy(alpha = if (selected) 1f else 0.75f), fontSize = sheetSp(13f, s), fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
        )
    }
}

/** Sheet text keeps its size whatever the font scale, like the rest of the Home Screen. */
@Composable
fun sheetSp(v: Float, s: Float) = (v * s / LocalDensity.current.fontScale).sp

@Composable
private fun shapeName(shape: IconShape) = stringResource(
    when (shape) {
        IconShape.Squircle -> R.string.shape_squircle
        IconShape.Circle -> R.string.shape_circle
        IconShape.RoundedSquare -> R.string.shape_rounded
        IconShape.Teardrop -> R.string.shape_teardrop
    },
)
