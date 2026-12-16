package io.github.matguitarist.orchard.ui


import io.github.matguitarist.orchard.ui.theme.LocalOrchardTheme
import io.github.matguitarist.orchard.ui.theme.Platter
import io.github.matguitarist.orchard.ui.theme.Surface
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.ImageBitmap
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
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

/**
 * Shared dark glass bottom sheet (Customize, Edit Icon, Edit Stack). A tap outside it, or Back, calls [onClose].
 */
@Composable
fun GlassSheet(visible: Boolean, look: GlassLook, metrics: HomeMetrics, onClose: () -> Unit, content: @Composable (ink: Color, s: Float) -> Unit) {
    AnimatedVisibility(
        visible,
        enter = fadeIn(LocalOrchardTheme.current.motion.fadeIn.spec()) + slideInVertically(LocalOrchardTheme.current.motion.slideIn.spec()) { it / 4 },
        exit = fadeOut(LocalOrchardTheme.current.motion.fadeOut.spec()) + slideOutVertically(LocalOrchardTheme.current.motion.slideOut.spec()) { it / 4 },
    ) {
        val s = metrics.scale
        BackHandler(onBack = onClose)
        Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClose)) {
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
                Platter(Surface.Sheet, look.wallpaper, look.wallpaperX, look.frosted, true, shape, metrics.glassBlur, Modifier.matchParentSize())
                content(Color.White, s)
            }
        }
    }
}

/** A sheet page's title, with a back chevron when [onBack] is given. */
@Composable
fun SheetHeader(title: String, ink: Color, s: Float, onBack: (() -> Unit)? = null) {
    Box(Modifier.fillMaxWidth().padding(bottom = (8 * s).dp)) {
        onBack?.let {
            Text(
                "‹",
                modifier = Modifier.align(Alignment.CenterStart).clip(CircleShape).clickable(role = Role.Button, onClickLabel = stringResource(R.string.widget_back), onClick = it)
                    .padding(horizontal = (12 * s).dp),
                style = TextStyle(color = ink, fontSize = sheetSp(28f, s)),
            )
        }
        Text(title, modifier = Modifier.align(Alignment.Center).padding(horizontal = (44 * s).dp), maxLines = 1, style = TextStyle(color = ink, fontSize = sheetSp(17f, s), fontWeight = FontWeight.SemiBold))
    }
}

@Composable
fun PackRow(label: String, icon: ImageBitmap?, selected: Boolean, ink: Color, s: Float, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape((12 * s).dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = (12 * s).dp, vertical = (10 * s).dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((12 * s).dp),
    ) {
        Box(Modifier.size((32 * s).dp)) { icon?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize()) } }
        Text(label, modifier = Modifier.weight(1f), maxLines = 1, style = TextStyle(color = ink, fontSize = sheetSp(15f, s)))
        if (selected) Text("✓", style = TextStyle(color = ink, fontSize = sheetSp(17f, s), fontWeight = FontWeight.SemiBold))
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
