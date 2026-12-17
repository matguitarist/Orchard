package io.github.matguitarist.orchard.ui


import io.github.matguitarist.orchard.ui.theme.LocalOrchardTheme
import androidx.compose.ui.graphics.Color
import io.github.matguitarist.orchard.ui.theme.Platter
import io.github.matguitarist.orchard.ui.theme.Surface
import io.github.matguitarist.orchard.ui.theme.LocalIconShape
import io.github.matguitarist.orchard.ui.theme.LocalIconClip
import android.graphics.Rect
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.AppKey
import io.github.matguitarist.orchard.data.Folder
import io.github.matguitarist.orchard.data.Badges
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

/**
 * A folder on a page (S-012): a glass squircle the size of an app icon, with its first 9 apps in a 3×3
 * preview, and its name under it.
 */
@Composable
fun FolderIcon(
    folder: Folder,
    apps: Map<AppKey, AppEntry>,
    look: GlassLook,
    metrics: HomeMetrics,
    onOpen: ((Rect) -> Unit)?,
    showLabel: Boolean,
    modifier: Modifier = Modifier,
    jiggle: (() -> Float)? = null,
    actions: List<CustomAccessibilityAction> = emptyList(),
    highlighted: Boolean = false,
) {
    val name = folderName(folder)
    val shown = folder.apps.mapNotNull { apps[it] }
    val badges = LocalBadges.current
    val badge by remember(badges, folder.apps) { derivedStateOf { Badges.folder(folder.apps, badges.value) } }
    val summary = pluralStringResource(R.plurals.folder_description, shown.size, name, shown.size)
    HomeIcon(
        label = name,
        description = if (badge > 0) pluralStringResource(R.plurals.app_badge_description, badge, summary, badge) else summary,
        badge = badge,
        metrics = metrics,
        onClick = onOpen,
        showLabel = showLabel,
        modifier = modifier,
        jiggle = jiggle,
        actions = actions,
        highlighted = highlighted,
    ) { imageModifier ->
        Box(imageModifier) {
            Platter(Surface.Folder, look.wallpaper, look.wallpaperX, look.frosted, look.dark, LocalIconShape.current, metrics.glassBlur, Modifier.matchParentSize(), tint = folderTint(folder))
            FolderPreview(shown.take(FOLDER_PREVIEW), metrics)
        }
    }
}

/** The 3×3 grid of tiny icons: each a fifth of the icon, a twentieth apart, as measured on iOS. */
@Composable
private fun FolderPreview(apps: List<AppEntry>, metrics: HomeMetrics) {
    val mini = metrics.iconSize * 0.2f
    val gap = metrics.iconSize * 0.05f
    val inset = (metrics.iconSize - mini * 3 - gap * 2) / 2
    Column(Modifier.padding(inset), verticalArrangement = Arrangement.spacedBy(gap)) {
        apps.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { Image(it.icon, contentDescription = null, modifier = Modifier.size(mini).clip(LocalIconClip.current), colorFilter = io.github.matguitarist.orchard.ui.theme.LocalIconFilter.current) }
            }
        }
        if (apps.isEmpty()) Spacer(Modifier.size(mini))
    }
}

/** One UI's folder color (S-062), or nothing in a style without folder colors. */
@Composable
fun folderTint(folder: Folder): Color? =
    if (LocalOrchardTheme.current.folderColors) folder.color?.let { Color(it.argb) } else null

/** A folder's own name, or its category's name in the current language (S-014). */
@Composable
fun folderName(folder: Folder): String = folder.name ?: categoryName(folder.category, LocalContext.current)

private const val FOLDER_PREVIEW = 9
