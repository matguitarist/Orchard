package io.github.matguitarist.orchard.ui


import io.github.matguitarist.orchard.ui.theme.LocalOrchardTheme
import io.github.matguitarist.orchard.ui.theme.Platter
import io.github.matguitarist.orchard.ui.theme.Surface
import io.github.matguitarist.orchard.ui.theme.LocalIconShape
import io.github.matguitarist.orchard.ui.theme.LocalIconClip
import io.github.matguitarist.orchard.ui.theme.LocalTintPreview
import io.github.matguitarist.orchard.ui.theme.LocalLargeIcons
import io.github.matguitarist.orchard.ui.theme.LARGE_ICON_SCALE
import android.app.ActivityOptions
import android.graphics.Rect
import android.os.Bundle
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.res.pluralStringResource
import io.github.matguitarist.orchard.data.BadgeKey
import io.github.matguitarist.orchard.data.badgeKey
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

/**
 * One app: the icon image in the continuous shape and its label under it, centered in a column-wide cell.
 * In edit mode it jiggles, carries the "–" badge, doesn't open, and offers TalkBack move actions.
 */
@Composable
fun AppIcon(
    app: AppEntry,
    metrics: HomeMetrics,
    /** Null in edit mode: tapping an icon does nothing then. */
    onOpen: ((AppEntry, Rect, Bundle) -> Unit)?,
    showLabel: Boolean,
    modifier: Modifier = Modifier,
    /** The rotation in degrees, read while drawing; null keeps the icon still. */
    jiggle: (() -> Float)? = null,
    /** Shows the "–" badge (S-008). */
    onRemove: (() -> Unit)? = null,
    actions: List<CustomAccessibilityAction> = emptyList(),
    highlighted: Boolean = false,
) {
    val view = LocalView.current
    // TalkBack reads the label, plus "work" for an app of the work profile; a double-tap opens it.
    val name = appDescription(app)
    val locked = app.key in LocalLockedApps.current
    val badges = LocalBadges.current
    val badgeKey = app.key.badgeKey
    val badge by remember(badges, badgeKey) { derivedStateOf { badges.value[badgeKey] ?: 0 } }
    val description = if (badge > 0 && !locked) pluralStringResource(R.plurals.app_badge_description, badge, name, badge) else name
    HomeIcon(
        label = app.label,
        description = description,
        metrics = metrics,
        onClick = onOpen?.let { open ->
            { bounds: Rect ->
                val options = ActivityOptions.makeScaleUpAnimation(view, bounds.left, bounds.top, bounds.width(), bounds.height())
                open(app, bounds, options.toBundle())
            }
        },
        showLabel = showLabel,
        modifier = modifier,
        jiggle = jiggle,
        onRemove = onRemove,
        removeLabel = stringResource(R.string.remove_badge, app.label),
        actions = actions,
        highlighted = highlighted,
        badge = badge,
        badgeDotOnly = locked,
    ) { imageModifier -> Image(app.icon, contentDescription = null, modifier = imageModifier, colorFilter = io.github.matguitarist.orchard.ui.theme.LocalIconFilter.current) }
}

/**
 * What apps and folders share on a page: the image in the continuous shape, dimmed while pressed, the label
 * under it, the jiggle and the "–" badge of edit mode. [image] draws into the modifier it's given.
 */
@Composable
fun HomeIcon(
    label: String,
    description: String,
    metrics: HomeMetrics,
    /** Called with the image's bounds in the window; null makes the icon inert (edit mode). */
    onClick: ((Rect) -> Unit)?,
    showLabel: Boolean,
    modifier: Modifier = Modifier,
    jiggle: (() -> Float)? = null,
    onRemove: (() -> Unit)? = null,
    removeLabel: String = "",
    actions: List<CustomAccessibilityAction> = emptyList(),
    /** A dragged app is held over this one: it grows a folder outline (S-012). */
    highlighted: Boolean = false,
    /** The red notification count (S-041); 0 shows none. */
    badge: Int = 0,
    /** Locked apps show a plain red dot without leaking the notification count. */
    badgeDotOnly: Boolean = false,
    image: @Composable (Modifier) -> Unit,
) {
    // Where the icon is, read only when it's tapped (not on every frame of a swipe).
    val placed = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val interaction = remember { MutableInteractionSource() }
    // iOS darkens a pressed icon at once and lets it come back on release.
    val pressed by interaction.collectIsPressedAsState()
    val dim by animateFloatAsState(
        targetValue = if (pressed && onClick != null) PRESSED_DIM else 0f,
        animationSpec = if (pressed) snap() else LocalOrchardTheme.current.motion.iconRelease.spec(),
        label = "dim",
    )
    val outline by animateFloatAsState(if (highlighted) 1f else 0f, LocalOrchardTheme.current.motion.iconOutline.spec(), label = "outline")
    val inset = (metrics.columnPitch - metrics.iconSize) / 2
    val large = LocalLargeIcons.current
    // Layers only when they do something: two dozen icons a page, each built again as the page scrolls in.
    Box(modifier.width(metrics.columnPitch).then(if (jiggle != null) Modifier.graphicsLayer { rotationZ = jiggle() } else Modifier)) {
        Column(Modifier.width(metrics.columnPitch), horizontalAlignment = Alignment.CenterHorizontally) {
            // Large icons (S-034) grow around their center in the same grid; their names go.
            Box(if (large) Modifier.graphicsLayer { scaleX = LARGE_ICON_SCALE; scaleY = LARGE_ICON_SCALE } else Modifier, contentAlignment = Alignment.Center) {
                if (outline > 0.01f) {
                    // The folder it would become: a light squircle growing around the icon.
                    Box(
                        Modifier
                            .size(metrics.iconSize)
                            .graphicsLayer { scaleX = 1f + 0.24f * outline; scaleY = 1f + 0.24f * outline; alpha = outline.coerceIn(0f, 1f) }
                            .background(Color.White.copy(alpha = 0.32f), LocalIconShape.current),
                    )
                }
                val tintPreview = LocalTintPreview.current
                val clipShape = LocalIconClip.current
                LocalIconGlass.current?.let { g ->
                    Platter(Surface.ClearIcon, g.wallpaper, g.wallpaperX, g.frosted, g.dark, LocalIconShape.current, metrics.clearGlass, Modifier.size(metrics.iconSize))
                }
                image(
                    Modifier
                        .size(metrics.iconSize)
                        .onPlaced { placed[0] = it }
                        .semantics {
                            contentDescription = description
                            if (actions.isNotEmpty()) customActions = actions
                        }
                        // One layer, not four: the shrink under a folder outline, the clip to the icon's shape, Tinted's
                        // preview, and an offscreen pass only while pressed, so the dim darkens the icon's own pixels.
                        .graphicsLayer {
                            val s = 1f - 0.08f * outline
                            scaleX = s
                            scaleY = s
                            shape = clipShape
                            clip = true
                            renderEffect = tintPreview.effect()
                            compositingStrategy = if (dim > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                        }
                        .drawWithContent {
                            drawContent()
                            if (dim > 0f) drawRect(Color.Black.copy(alpha = dim), blendMode = BlendMode.SrcAtop)
                        }
                        .clickable(interactionSource = interaction, indication = null, enabled = onClick != null) {
                            val b = placed[0]?.takeIf { it.isAttached }?.boundsInWindow()
                            val bounds = if (b == null) Rect() else Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                            onClick?.invoke(bounds)
                        },
                )
            }
            if (showLabel && !large) IconLabel(label, metrics, Modifier.padding(top = metrics.labelGap, start = 2.dp, end = 2.dp))
        }
        if (badge > 0) {
            // Centered 3.3 pt inside the image's top-right corner, which moves out with Large icons.
            val s = if (large) LARGE_ICON_SCALE else 1f
            val half = metrics.iconSize / 2
            val reach = (half - metrics.badgeInset) * s
            val box = metrics.notificationBadge * 4
            Box(
                Modifier.offset(x = inset + half + reach - box / 2, y = half - reach - box / 2).size(box),
                contentAlignment = Alignment.Center,
            ) { NotificationBadge(badge, metrics, dotOnly = badgeDotOnly) }
        }
        if (onRemove != null) {
            // A 48 dp target centered on the badge, which sits 3.3 pt inside the icon's top-left corner.
            Box(
                Modifier
                    .offset(x = inset + metrics.badgeInset - HomeGeometry.BADGE_TOUCH / 2, y = metrics.badgeInset - HomeGeometry.BADGE_TOUCH / 2)
                    .size(HomeGeometry.BADGE_TOUCH)
                    .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onRemove)
                    .semantics { contentDescription = removeLabel },
                contentAlignment = Alignment.Center,
            ) {
                RemoveBadge(Modifier.size(metrics.deleteBadge))
            }
        }
    }
}

/** What TalkBack reads for an app: its name, with "work" or "private space" for those profiles' apps. */
@Composable
fun appDescription(app: AppEntry): String = when (app.profile) {
    io.github.matguitarist.orchard.data.Profile.Work -> stringResource(R.string.app_work_description, app.label)
    io.github.matguitarist.orchard.data.Profile.Private -> stringResource(R.string.app_private_description, app.label)
    io.github.matguitarist.orchard.data.Profile.Personal -> app.label
}

/** An icon's label: one line, white with a soft shadow, 12 pt whatever the text size setting, as on iOS. */
@Composable
fun IconLabel(text: String, metrics: HomeMetrics, modifier: Modifier = Modifier) {
    Text(
        text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        style = TextStyle(
            color = Color.White, fontWeight = FontWeight.Normal, letterSpacing = (-0.1).sp,
            fontFamily = LocalOrchardTheme.current.type.label,
            fontSize = (metrics.labelFont.value / LocalDensity.current.fontScale).sp,
            shadow = Shadow(Color(0x59000000), blurRadius = 3f),
        ),
        // The label is already read through the image's description.
        modifier = modifier.clearAndSetSemantics {},
    )
}

/** The red count of an app's notifications (S-041): a disc that stretches into a capsule, or a plain dot when [dotOnly]. */
@Composable
fun NotificationBadge(count: Int, metrics: HomeMetrics, modifier: Modifier = Modifier, dotOnly: Boolean = false) {
    if (dotOnly) {
        Box(modifier.clearAndSetSemantics {}.size(metrics.notificationBadge * 0.55f).background(NotificationRed, CircleShape))
        return
    }
    Box(
        modifier
            .clearAndSetSemantics {}
            .height(metrics.notificationBadge)
            .widthIn(min = metrics.notificationBadge)
            .background(NotificationRed, CircleShape)
            .padding(horizontal = metrics.notificationBadge * 0.28f),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            count.toString(),
            maxLines = 1,
            style = TextStyle(
                color = Color.White,
                fontSize = (metrics.notificationBadgeFont.value / LocalDensity.current.fontScale).sp,
                fontWeight = FontWeight.Medium,
                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
            ),
        )
    }
}

/** Each app's notification count, from [io.github.matguitarist.orchard.system.BadgeListener]. */
val LocalBadges = staticCompositionLocalOf<State<Map<BadgeKey, Int>>> { mutableStateOf(emptyMap()) }

/** Apps that require biometrics to open; their badges hide numeric counts. */
val LocalLockedApps = compositionLocalOf<Set<io.github.matguitarist.orchard.data.AppKey>> { emptySet() }

/** The "–" badge: a light grey disc with a dark bar, as in iOS edit mode. */
@Composable
fun RemoveBadge(modifier: Modifier = Modifier) {
    Canvas(modifier.clip(CircleShape).background(BadgeFill)) {
        val bar = size.width * 0.42f
        val y = size.height / 2
        drawLine(BadgeInk, Offset((size.width - bar) / 2, y), Offset((size.width + bar) / 2, y), size.width * 0.1f, StrokeCap.Round)
    }
}

private val NotificationRed = Color(0xFFFF3B30)
private val BadgeFill = Color(0xF0E5E5EA)
private val BadgeInk = Color(0xFF1C1C1E)
private const val PRESSED_DIM = 0.35f
