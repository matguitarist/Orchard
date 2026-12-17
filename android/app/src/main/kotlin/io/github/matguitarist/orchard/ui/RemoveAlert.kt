package io.github.matguitarist.orchard.ui


import io.github.matguitarist.orchard.ui.theme.LocalOrchardTheme
import io.github.matguitarist.orchard.ui.theme.AlertLayout
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Row
import io.github.matguitarist.orchard.ui.theme.Platter
import io.github.matguitarist.orchard.ui.theme.Surface
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

/**
 * The alert behind the "–" badge (S-008), as on iOS: a glass card naming the app, with Uninstall (red,
 * when the app can be uninstalled), Remove from Home Screen, and Cancel as stacked capsules.
 */
@Composable
fun RemoveAlert(
    app: AppEntry,
    look: GlassLook,
    metrics: HomeMetrics,
    onRemoveFromHome: () -> Unit,
    onUninstall: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.remove_title, app.label)
    val ink = if (look.dark) Color.White else Color.Black
    val shape = RoundedCornerShape(metrics.alertCorner)
    val layout = LocalOrchardTheme.current.alertLayout
    // Buttons side by side in One UI's and Material's alerts; One UI's spans the screen.
    val bottom = layout != AlertLayout.Centered
    Box((if (layout == AlertLayout.Bottom) modifier.fillMaxWidth() else modifier.width(metrics.alertWidth)).semantics { paneTitle = title }) {
        Platter(Surface.Alert, look.wallpaper, look.wallpaperX, look.frosted, look.dark, shape, metrics.glassBlur, Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(if (look.dark) Color.Black.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.6f), shape))
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                title,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = TextStyle(color = ink, fontSize = (17f * metrics.scale).sp, fontWeight = FontWeight.SemiBold),
            )
            Text(
                stringResource(R.string.remove_message),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                textAlign = TextAlign.Center,
                style = TextStyle(color = ink.copy(alpha = 0.8f), fontSize = (13f * metrics.scale).sp),
            )
            if (bottom) {
                // One UI: the buttons side by side, Cancel first.
                Row(Modifier.fillMaxWidth()) {
                    SideButton(stringResource(R.string.cancel), ink, metrics, onCancel, Modifier.weight(1f))
                    SideButton(stringResource(R.string.remove_from_home), ink, metrics, onRemoveFromHome, Modifier.weight(1f))
                    if (app.canUninstall) SideButton(stringResource(R.string.uninstall), DestructiveRed, metrics, onUninstall, Modifier.weight(1f))
                }
            } else {
                if (app.canUninstall) AlertButton(stringResource(R.string.uninstall), DestructiveRed, look, metrics, onUninstall)
                AlertButton(stringResource(R.string.remove_from_home), ink, look, metrics, onRemoveFromHome)
                AlertButton(stringResource(R.string.cancel), ink, look, metrics, onCancel, bold = true)
            }
        }
    }
}

/** The alert behind a widget's "–" (S-023): its app's name, Remove in red, and Cancel. */
@Composable
fun RemoveWidgetAlert(
    label: String,
    look: GlassLook,
    metrics: HomeMetrics,
    onRemove: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.widget_remove_title, label)
    val ink = if (look.dark) Color.White else Color.Black
    val shape = RoundedCornerShape(metrics.alertCorner)
    val layout = LocalOrchardTheme.current.alertLayout
    // Buttons side by side in One UI's and Material's alerts; One UI's spans the screen.
    val bottom = layout != AlertLayout.Centered
    Box((if (layout == AlertLayout.Bottom) modifier.fillMaxWidth() else modifier.width(metrics.alertWidth)).semantics { paneTitle = title }) {
        Platter(Surface.Alert, look.wallpaper, look.wallpaperX, look.frosted, look.dark, shape, metrics.glassBlur, Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(if (look.dark) Color.Black.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.6f), shape))
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                title,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = TextStyle(color = ink, fontSize = (17f * metrics.scale).sp, fontWeight = FontWeight.SemiBold),
            )
            Text(
                stringResource(R.string.widget_remove_message),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                textAlign = TextAlign.Center,
                style = TextStyle(color = ink.copy(alpha = 0.8f), fontSize = (13f * metrics.scale).sp),
            )
            if (bottom) {
                Row(Modifier.fillMaxWidth()) {
                    SideButton(stringResource(R.string.cancel), ink, metrics, onCancel, Modifier.weight(1f))
                    SideButton(stringResource(R.string.widget_remove_button), DestructiveRed, metrics, onRemove, Modifier.weight(1f))
                }
            } else {
                AlertButton(stringResource(R.string.widget_remove_button), DestructiveRed, look, metrics, onRemove)
                AlertButton(stringResource(R.string.cancel), ink, look, metrics, onCancel, bold = true)
            }
        }
    }
}

/** One UI's text button: no capsule, its words in bold, in a 48 dp target. */
@Composable
private fun SideButton(label: String, color: Color, metrics: HomeMetrics, onClick: () -> Unit, modifier: Modifier) {
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            textAlign = TextAlign.Center,
            maxLines = 2,
            style = TextStyle(color = color, fontSize = (16f * metrics.scale).sp, fontWeight = FontWeight.SemiBold),
        )
    }
}

@Composable
private fun AlertButton(label: String, color: Color, look: GlassLook, metrics: HomeMetrics, onClick: () -> Unit, bold: Boolean = false) {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(if (look.dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f), RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            textAlign = TextAlign.Center,
            style = TextStyle(color = color, fontSize = (17f * metrics.scale).sp, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal),
        )
    }
}

private val DestructiveRed = Color(0xFFFF453A)
