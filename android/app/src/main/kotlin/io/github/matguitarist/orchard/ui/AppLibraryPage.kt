package io.github.matguitarist.orchard.ui


import io.github.matguitarist.orchard.ui.theme.Platter
import io.github.matguitarist.orchard.ui.theme.Surface
import io.github.matguitarist.orchard.ui.theme.LocalIconShape
import io.github.matguitarist.orchard.ui.theme.LocalIconClip
import android.app.ActivityOptions
import android.graphics.Rect
import android.os.Bundle
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.AppKey
import io.github.matguitarist.orchard.data.LibraryGroup
import io.github.matguitarist.orchard.data.Profile
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import io.github.matguitarist.orchard.data.LibraryTile
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

/**
 * The App Library (S-015), the page past the last one: a search field, then every app in glass tiles two
 * across. A tile shows three apps and a 2 × 2 of the next ones; tapping those opens the whole group.
 * Measurements: docs/METRICS.md, "App Library".
 */
@Composable
fun AppLibraryPage(
    tiles: List<LibraryTile>,
    apps: Map<AppKey, AppEntry>,
    look: GlassLook,
    metrics: HomeMetrics,
    safeTop: Dp,
    onOpen: (AppEntry, Rect, Bundle) -> Unit,
    onExpand: (LibraryTile) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    /** A long press on an app: its category menu (S-017), with the icon's bounds in window pixels. */
    onLongPress: (AppEntry, androidx.compose.ui.geometry.Rect) -> Unit = { _, _ -> },
    /** A tap on the paused work tile or the locked private tile (S-042). */
    onUnlock: (Profile) -> Unit = {},
) {
    val s = metrics.scale
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = safeTop + (FIELD_TOP * s).dp, bottom = bottom + (32 * s).dp),
    ) {
        item(key = "search") {
            LibrarySearchField(look, metrics, onSearch, Modifier.padding(horizontal = (SIDE * s).dp))
            Spacer(Modifier.height((32 * s).dp))
        }
        items(tiles.chunked(2), key = { row -> row.first().group.toString() }) { row ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = (SIDE * s).dp).height((ROW_PITCH * s).dp),
                horizontalArrangement = Arrangement.spacedBy((TILE_GAP * s).dp),
            ) {
                row.forEach { tile -> LibraryTileView(tile, apps, look, metrics, onOpen, onExpand, onLongPress, onUnlock) }
            }
        }
    }
}

/** The search capsule at the top: "App Library" with a magnifying glass, on glass. */
@Composable
fun LibrarySearchField(look: GlassLook, metrics: HomeMetrics, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val s = metrics.scale
    val fontScale = LocalDensity.current.fontScale
    val title = stringResource(R.string.library_title)
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .fillMaxWidth()
            .height((FIELD_HEIGHT * s).dp)
            .clip(shape)
            .clickable(onClickLabel = stringResource(R.string.pill_search), role = Role.Button, onClick = onClick)
            .semantics { contentDescription = title },
        contentAlignment = Alignment.Center,
    ) {
        Platter(Surface.SearchField, look.wallpaper, look.wallpaperX, look.frosted, look.dark, shape, metrics.glassBlur, Modifier.matchParentSize())
        Row(verticalAlignment = Alignment.CenterVertically) {
            MagnifierGlyph(LibraryInk, Modifier.size((20 * s).dp))
            Spacer(Modifier.width((10 * s).dp))
            Text(title, maxLines = 1, style = TextStyle(color = LibraryInk, fontSize = (FIELD_FONT * s / fontScale).sp))
        }
    }
}

@Composable
private fun LibraryTileView(
    tile: LibraryTile,
    apps: Map<AppKey, AppEntry>,
    look: GlassLook,
    metrics: HomeMetrics,
    onOpen: (AppEntry, Rect, Bundle) -> Unit,
    onExpand: (LibraryTile) -> Unit,
    onLongPress: (AppEntry, androidx.compose.ui.geometry.Rect) -> Unit,
    onUnlock: (Profile) -> Unit,
) {
    val s = metrics.scale
    val fontScale = LocalDensity.current.fontScale
    val shown = tile.apps.mapNotNull { apps[it] }
    val name = libraryGroupName(tile.group)
    // The work and private tiles (S-042) open as a whole, to their panel with its Pause or Lock button;
    // paused or locked, a tap turns them on, with Android's screen lock first when it asks.
    val profile = (tile.group as? LibraryGroup.OfProfile)?.profile
    val unlockLabel = stringResource(if (profile == Profile.Work) R.string.profile_work_resume else R.string.profile_private_unlock)
    val lockedDescription = stringResource(if (profile == Profile.Work) R.string.profile_work_paused else R.string.profile_private_locked, name)
    val whole = if (profile == null) Modifier else Modifier
        .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClickLabel = if (tile.locked) unlockLabel else null) {
            if (tile.locked) onUnlock(profile) else onExpand(tile)
        }
        .semantics { contentDescription = if (tile.locked) lockedDescription else name }
    // Four apps or fewer fill the slots; more leave the fourth slot to a 2 × 2 of the rest.
    val large = if (shown.size <= SLOTS) shown else shown.take(SLOTS - 1)
    val rest = shown.drop(large.size)
    Column(Modifier.width((TILE * s).dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size((TILE * s).dp).then(whole)) {
            Platter(Surface.LibraryTile, look.wallpaper, look.wallpaperX, look.frosted, look.dark, LocalIconShape.current, metrics.glassBlur, Modifier.matchParentSize())
            if (tile.locked && profile != null) ProfileGlyph(profile, LibraryInk, Modifier.align(Alignment.Center).size((GLYPH * s).dp))
            else repeat(SLOTS) { slot ->
                val x = ((TILE_PADDING + (slot % 2) * (SLOT + SLOT_GAP) + (SLOT - IMAGE) / 2) * s).dp
                val y = ((TILE_PADDING + (slot / 2) * (SLOT + SLOT_GAP) + (SLOT - IMAGE) / 2) * s).dp
                val at = Modifier.offset(x, y).size((IMAGE * s).dp)
                when {
                    slot < large.size -> LibraryIcon(large[slot], onOpen, at, onLongPress)
                    slot == SLOTS - 1 && rest.isNotEmpty() -> MiniCluster(
                        rest.take(4), metrics,
                        description = pluralStringResource(R.plurals.library_show_all, shown.size, shown.size, name),
                        onClick = { onExpand(tile) },
                        modifier = at,
                    )
                }
            }
        }
        Text(
            name,
            modifier = Modifier.padding(top = (8 * s).dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = TextStyle(color = LibraryInk, fontSize = (LABEL_FONT * s / fontScale).sp),
        )
    }
}

/** An app's image that opens it, growing out of where it is; dimmed while pressed, like the Home Screen's. */
@Composable
fun LibraryIcon(
    app: AppEntry,
    onOpen: (AppEntry, Rect, Bundle) -> Unit,
    modifier: Modifier,
    onLongPress: ((AppEntry, androidx.compose.ui.geometry.Rect) -> Unit)? = null,
) {
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val placed = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val label = appDescription(app)
    Image(
        app.icon,
        contentDescription = label,
        colorFilter = io.github.matguitarist.orchard.ui.theme.LocalIconFilter.current,
        modifier = modifier
            .onPlaced { placed[0] = it }
            .graphicsLayer { alpha = if (pressed) 0.6f else 1f }
            .clip(LocalIconClip.current)
            .combinedClickable(
                interaction,
                indication = null,
                onLongClickLabel = if (onLongPress != null) stringResource(R.string.category_change) else null,
                onLongClick = onLongPress?.let { press ->
                    {
                        placed[0]?.takeIf { it.isAttached }?.boundsInWindow()?.let { r ->
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            press(app, r)
                        }
                    }
                },
            ) {
                val r = placed[0]?.takeIf { it.isAttached }?.boundsInWindow() ?: return@combinedClickable
                val bounds = Rect(r.left.toInt(), r.top.toInt(), r.right.toInt(), r.bottom.toInt())
                val options = ActivityOptions.makeScaleUpAnimation(view, bounds.left, bounds.top, bounds.width(), bounds.height())
                onOpen(app, bounds, options.toBundle())
            },
    )
}

/** The fourth slot of a full tile: four small icons, 30 pt each, 8 pt apart. */
@Composable
private fun MiniCluster(apps: List<AppEntry>, metrics: HomeMetrics, description: String, onClick: () -> Unit, modifier: Modifier) {
    val s = metrics.scale
    Box(
        modifier
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
    ) {
        apps.forEachIndexed { i, app ->
            Image(
                app.icon,
                contentDescription = null,
                colorFilter = io.github.matguitarist.orchard.ui.theme.LocalIconFilter.current,
                modifier = Modifier
                    .offset(((i % 2) * (MINI + MINI_GAP) * s).dp, ((i / 2) * (MINI + MINI_GAP) * s).dp)
                    .size((MINI * s).dp)
                    .clip(LocalIconClip.current),
            )
        }
    }
}

/** A tile's name: Suggestions, Recently Added, or its category's, in the current language. */
@Composable
fun libraryGroupName(group: LibraryGroup): String = when (group) {
    LibraryGroup.Suggestions -> stringResource(R.string.library_suggestions)
    LibraryGroup.RecentlyAdded -> stringResource(R.string.library_recent)
    is LibraryGroup.Of -> categoryName(group.category, LocalContext.current)
    is LibraryGroup.OfProfile -> stringResource(if (group.profile == Profile.Private) R.string.library_private else R.string.library_work)
}

/** A locked private space's padlock, or a paused work profile's pause bars (S-042). */
@Composable
fun ProfileGlyph(profile: Profile, ink: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        if (profile == Profile.Work) {
            val bar = w * 0.16f
            val h = w * 0.62f
            val top = (size.height - h) / 2
            listOf(w * 0.28f, w * 0.56f).forEach { left ->
                drawRoundRect(ink, Offset(left, top), Size(bar, h), CornerRadius(bar / 2))
            }
        } else {
            val bodyTop = w * 0.44f
            val shackle = w * 0.44f
            drawArc(
                ink, 180f, 180f, useCenter = false,
                topLeft = Offset((w - shackle) / 2, w * 0.14f), size = Size(shackle, shackle),
                style = Stroke(width = w * 0.09f),
            )
            drawLine(ink, Offset((w - shackle) / 2, w * 0.36f), Offset((w - shackle) / 2, bodyTop), w * 0.09f)
            drawLine(ink, Offset((w + shackle) / 2, w * 0.36f), Offset((w + shackle) / 2, bodyTop), w * 0.09f)
            drawRoundRect(ink, Offset(w * 0.18f, bodyTop), Size(w * 0.64f, w * 0.46f), CornerRadius(w * 0.1f))
        }
    }
}

private val LibraryInk = Color.White.copy(alpha = 0.92f)

// iOS points, from docs/METRICS.md.
private const val SIDE = 31f
private const val FIELD_TOP = 32f
private const val FIELD_HEIGHT = 48f
private const val FIELD_FONT = 20f
private const val TILE = 176.7f
private const val GLYPH = 56f
private const val TILE_GAP = 24.6f
private const val ROW_PITCH = 220f
private const val TILE_PADDING = 12f
private const val SLOT = 72f
private const val SLOT_GAP = 8.7f
private const val IMAGE = 68f
private const val SLOTS = 4
private const val MINI = 30f
private const val MINI_GAP = 8f
private const val LABEL_FONT = 13f
