package io.github.matguitarist.orchard.ui


import io.github.matguitarist.orchard.ui.theme.LocalOrchardTheme
import io.github.matguitarist.orchard.ui.theme.Platter
import io.github.matguitarist.orchard.ui.theme.Surface
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.LibraryGroup
import io.github.matguitarist.orchard.data.Profile
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

/**
 * One App Library tile opened (S-015): all its apps in a glass panel the size of an open folder, three
 * across and scrolling, its name above. Tapping outside, back or Home closes it.
 */
@Composable
fun LibraryGroupPanel(c: HomeController, look: GlassLook, metrics: HomeMetrics, safeTop: Dp) {
    // Kept while it fades out, after the controller let go of it.
    var last by remember { mutableStateOf(c.libraryGroup) }
    c.libraryGroup?.let { last = it }
    val tile = last ?: return
    val s = metrics.scale
    val fontScale = LocalDensity.current.fontScale
    AnimatedVisibility(
        c.libraryGroup != null,
        enter = fadeIn(LocalOrchardTheme.current.motion.fadeIn.spec()) + scaleIn(LocalOrchardTheme.current.motion.scaleIn.spec(), initialScale = 0.9f),
        exit = fadeOut(LocalOrchardTheme.current.motion.fadeOut.spec()) + scaleOut(LocalOrchardTheme.current.motion.scaleOut.spec(), targetScale = 0.9f),
    ) {
        BackHandler { c.libraryGroup = null }
        val name = libraryGroupName(tile.group)
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (look.dark) 0.3f else 0.12f))
                .clickable(remember { MutableInteractionSource() }, indication = null) { c.libraryGroup = null }
                .semantics { paneTitle = name },
        ) {
            Text(
                name,
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = safeTop + ((PANEL_TOP - TITLE_ABOVE) * s).dp)
                    .padding(horizontal = (PANEL_SIDE * s).dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = TextStyle(color = Color.White, fontSize = (TITLE_FONT * s / fontScale).sp, fontWeight = FontWeight.Bold),
            )
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = safeTop + (PANEL_TOP * s).dp)
                    .size((PANEL_WIDTH * s).dp, (PANEL_HEIGHT * s).dp)
                    // Taps inside the panel don't close it.
                    .clickable(remember { MutableInteractionSource() }, indication = null) {},
            ) {
                Platter(Surface.LibraryPanel, look.wallpaper, look.wallpaperX, look.frosted, look.dark, LocalOrchardTheme.current.shapes.libraryPanel, metrics.glassBlur, Modifier.matchParentSize())
                LazyVerticalGrid(
                    GridCells.Fixed(3),
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = (24 * s).dp, horizontal = ((PANEL_WIDTH - 3 * metrics.spec.columnPitch) / 2 * s).dp),
                ) {
                    items(tile.apps.mapNotNull { c.apps[it] }, key = { it.key.toString() }) { app ->
                        val haptics = LocalHapticFeedback.current
                        val iconPx = with(LocalDensity.current) { metrics.iconSize.toPx() }
                        val placed = remember { arrayOfNulls<LayoutCoordinates>(1) }
                        // A long press opens the category menu (S-017); moving on then drags the app out (S-058).
                        Box(
                            Modifier
                                .padding(bottom = (16 * s).dp)
                                .longPressIcon({ placed[0]?.takeIf { it.isAttached }?.boundsInWindow()?.let { r -> imageOf(r, iconPx) } }) { r ->
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    c.categoryMenu = CategoryMenu(app, r)
                                }
                                .onPlaced { placed[0] = it },
                            contentAlignment = Alignment.Center,
                        ) {
                            AppIcon(app, metrics, onOpen = { a, bounds, options -> c.libraryGroup = null; c.open(a, bounds, options) }, showLabel = true)
                        }
                    }
                }
            }
            // The work profile's Pause and the private space's Lock (S-042), under the panel.
            (tile.group as? LibraryGroup.OfProfile)?.profile?.let { profile ->
                GlassCapsuleButton(
                    stringResource(if (profile == Profile.Work) R.string.profile_work_pause else R.string.profile_private_lock),
                    look, metrics,
                    onClick = { c.libraryGroup = null; c.actions.setProfileLocked(profile, true) },
                    modifier = Modifier.align(Alignment.TopCenter).offset(y = safeTop + ((PANEL_TOP + PANEL_HEIGHT + 24) * s).dp),
                )
            }
        }
    }
}

/** The image of an icon laid out in [cell] (its column, the image at the top, centered), [iconPx] wide. */
private fun imageOf(cell: androidx.compose.ui.geometry.Rect, iconPx: Float) =
    androidx.compose.ui.geometry.Rect(cell.left + (cell.width - iconPx) / 2, cell.top, cell.left + (cell.width + iconPx) / 2, cell.top + iconPx)

// The open folder's panel (docs/METRICS.md, "Folders").
private const val PANEL_TOP = 227.5f
private const val PANEL_SIDE = 32.5f
private const val PANEL_WIDTH = 375f
private const val PANEL_HEIGHT = 420f
private const val TITLE_ABOVE = 79.8f
private const val TITLE_FONT = 34f
