package io.github.matguitarist.orchard.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import io.github.matguitarist.orchard.data.IconLook
import io.github.matguitarist.orchard.data.IconSize
import io.github.matguitarist.orchard.data.IconAppearance
import io.github.matguitarist.orchard.data.IconColors
import io.github.matguitarist.orchard.data.TintMath
import io.github.matguitarist.orchard.ui.theme.LocalTintPreview
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.launch
import io.github.matguitarist.orchard.data.PackFallback
import io.github.matguitarist.orchard.system.IconPack
import io.github.matguitarist.orchard.system.WallpaperSource
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import io.github.matguitarist.orchard.ui.theme.composeShape

/**
 * Customize (M4): a glass sheet at the bottom of the Home Screen, as on iOS, that changes every icon at once.
 * A tap outside it, or Back, closes it.
 */
@Composable
fun CustomizeSheet(c: HomeController, style: IconStyle, look: GlassLook, metrics: HomeMetrics) {
    GlassSheet(c.customizing, look, metrics, onClose = c.actions.closeCustomize) { ink, s ->
        // One page at a time: the main page, or Icon Pack's, Icon Shape's, or Wallpaper's.
        var page by remember { mutableStateOf(SheetPage.Main) }
        if (page != SheetPage.Main) BackHandler {
            if (page == SheetPage.Wallpaper) c.actions.clearPickedWallpaper()
            page = SheetPage.Main
        }
        when (page) {
            SheetPage.Packs -> IconPacksPage(c, style, ink, s, onBack = { page = SheetPage.Main })
            SheetPage.Shape -> Column(Modifier.fillMaxWidth().padding((16 * s).dp)) {
                SheetHeader(stringResource(R.string.customize_shape), ink, s, onBack = { page = SheetPage.Main })
                ShapeRow(c, style, ink, s)
            }
            SheetPage.Wallpaper -> WallpaperPage(c, ink, s, onBack = { c.actions.clearPickedWallpaper(); page = SheetPage.Main })
            SheetPage.Main -> Column(
                Modifier.fillMaxWidth().padding(vertical = (18 * s).dp, horizontal = (16 * s).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy((12 * s).dp),
            ) {
                Text(stringResource(R.string.customize), style = TextStyle(color = ink, fontSize = sheetSp(17f, s), fontWeight = FontWeight.SemiBold))
                LookSection(c, style, ink, s)
                SizeRow(c, style, ink, s)
                val packs by produceState<List<IconPack>>(emptyList()) { value = withContext(Dispatchers.IO) { c.actions.iconPacks() } }
                val packName = packs.firstOrNull { it.packageName == style.pack }?.label ?: stringResource(R.string.icon_pack_none)
                SheetRow(stringResource(R.string.icon_pack), packName, ink, s, onClick = { page = SheetPage.Packs })
                SheetRow(stringResource(R.string.customize_shape), shapeName(style.shape), ink, s, onClick = { page = SheetPage.Shape })
                SheetRow(stringResource(R.string.customize_wallpaper), "", ink, s, onClick = { page = SheetPage.Wallpaper })
            }
        }
    }
}

private enum class SheetPage { Main, Packs, Shape, Wallpaper }

/** Customize › Wallpaper: pick a photo and apply to Home/Lock/Both, or open Android's system wallpaper picker. */
@Composable
private fun WallpaperPage(c: HomeController, ink: Color, s: Float, onBack: () -> Unit) {
    val preview by c.actions.pickedWallpaper.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxWidth().padding((16 * s).dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((12 * s).dp),
    ) {
        SheetHeader(stringResource(R.string.customize_wallpaper), ink, s, onBack = onBack)
        val photo = preview
        if (photo != null) {
            Image(
                bitmap = photo,
                contentDescription = stringResource(R.string.customize_wallpaper),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = (128 * s).dp, height = (200 * s).dp)
                    .clip(RoundedCornerShape((18 * s).dp)),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy((8 * s).dp)) {
                WallpaperTargetButton(stringResource(R.string.wallpaper_target_home), ink, s, Modifier.weight(1f)) {
                    c.actions.applyWallpaper(WallpaperSource.WallpaperTarget.Home)
                }
                WallpaperTargetButton(stringResource(R.string.wallpaper_target_lock), ink, s, Modifier.weight(1f)) {
                    c.actions.applyWallpaper(WallpaperSource.WallpaperTarget.Lock)
                }
                WallpaperTargetButton(stringResource(R.string.wallpaper_target_both), ink, s, Modifier.weight(1f)) {
                    c.actions.applyWallpaper(WallpaperSource.WallpaperTarget.Both)
                }
            }
            SheetRow(stringResource(R.string.wallpaper_choose_another), "", ink, s, onClick = c.actions.pickWallpaper)
        } else {
            SheetRow(stringResource(R.string.wallpaper_choose_photo), "", ink, s, onClick = c.actions.pickWallpaper)
            SheetRow(stringResource(R.string.wallpaper_system), "", ink, s, onClick = c.actions.openSystemWallpaper)
        }
    }
}

@Composable
private fun WallpaperTargetButton(label: String, ink: Color, s: Float, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(CircleShape)
            .background(ink.copy(alpha = 0.16f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = (10 * s).dp, vertical = (10 * s).dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, maxLines = 1, textAlign = TextAlign.Center, style = TextStyle(color = ink, fontSize = sheetSp(13f, s), fontWeight = FontWeight.SemiBold))
    }
}

/** Small or Large icons (S-034): a name, then the two choices as capsules. */
@Composable
private fun SizeRow(c: HomeController, style: IconStyle, ink: Color, s: Float) {
    Row(Modifier.fillMaxWidth().padding(start = (8 * s).dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.customize_size), modifier = Modifier.weight(1f), style = TextStyle(color = ink.copy(alpha = 0.6f), fontSize = sheetSp(13f, s), fontWeight = FontWeight.Medium))
        IconSize.entries.forEach { size ->
            val selected = style.size == size
            Text(
                stringResource(if (size == IconSize.Small) R.string.size_small else R.string.size_large),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) ink.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable(role = Role.RadioButton) { c.actions.setIconStyle(style.copy(size = size)) }
                    .semantics { this.selected = selected }
                    .padding(horizontal = (14 * s).dp, vertical = (6 * s).dp),
                style = TextStyle(color = ink.copy(alpha = if (selected) 1f else 0.7f), fontSize = sheetSp(15f, s), fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
            )
        }
    }
}

/** The four icon shapes (S-028), each previewed. */
@Composable
private fun ShapeRow(c: HomeController, style: IconStyle, ink: Color, s: Float) {
    Row(Modifier.fillMaxWidth().padding(vertical = (8 * s).dp)) {
        IconShape.entries.forEach { shape ->
            Choice(shapeName(shape), selected = style.shape == shape, ink, s, Modifier.weight(1f), onClick = { c.actions.setIconStyle(style.copy(shape = shape)) }) {
                Box(Modifier.size((44 * s).dp).clip(shape.composeShape()).background(ink.copy(alpha = 0.85f)))
            }
        }
    }
}

/** The looks (S-032), each previewed as a small icon, then Light, Dark or Auto for all but Dark. */
@Composable
private fun LookSection(c: HomeController, style: IconStyle, ink: Color, s: Float) {
    Section(stringResource(R.string.customize_look), ink, s) {
        Row(Modifier.fillMaxWidth()) {
            IconLook.entries.forEach { look ->
                Choice(lookName(look), selected = style.look == look, ink, s, Modifier.weight(1f), onClick = { c.actions.setIconStyle(style.copy(look = look)) }) {
                    LookPreview(look, style.tint, style.shape, s)
                }
            }
        }
        if (style.look == IconLook.Tinted) TintControls(c, style, ink, s)
        if (style.look != IconLook.Dark) {
            Row(Modifier.fillMaxWidth().padding(top = (2 * s).dp)) {
                IconAppearance.entries.forEach { a ->
                    Choice(appearanceName(a), selected = style.appearance == a, ink, s, Modifier.weight(1f), onClick = { c.actions.setIconStyle(style.copy(appearance = a)) }) {}
                }
            }
        }
    }
}

/**
 * Tinted's color (S-033): hue and saturation sliders that preview live on every icon, and the wallpaper's color.
 * The icons are drawn again when the finger lifts.
 */
@Composable
private fun TintControls(c: HomeController, style: IconStyle, ink: Color, s: Float) {
    val preview = LocalTintPreview.current
    var dragging by remember { mutableStateOf<Int?>(null) }
    val (hue, sat) = TintMath.hueSat(dragging ?: style.tint)
    // The preview stays on the new tint until the icons drawn in it land.
    val commit = { tint: Int -> preview.target = tint; c.actions.setIconStyle(style.copy(tint = tint)); dragging = null }
    fun preview(tint: Int) { dragging = tint; preview.target = tint }
    Column(Modifier.fillMaxWidth().padding(top = (6 * s).dp), verticalArrangement = Arrangement.spacedBy((10 * s).dp)) {
        val rainbow = remember { Brush.horizontalGradient((0..6).map { Color(TintMath.fromHueSat(it * 60f, 1f)) }) }
        TintSlider(stringResource(R.string.tint_hue), hue / 360f, rainbow, s, onChange = { preview(TintMath.fromHueSat(it * 360f, sat)) }, onDone = { dragging?.let(commit) })
        val satBrush = Brush.horizontalGradient(listOf(Color.White, Color(TintMath.fromHueSat(hue, 1f))))
        TintSlider(stringResource(R.string.tint_saturation), sat, satBrush, s, onChange = { preview(TintMath.fromHueSat(hue, it)) }, onDone = { dragging?.let(commit) })
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        Text(
            stringResource(R.string.tint_wallpaper),
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .clip(CircleShape)
                .background(ink.copy(alpha = 0.10f))
                .clickable(role = Role.Button) { scope.launch { withContext(Dispatchers.IO) { c.actions.wallpaperTint() }?.let(commit) } }
                .padding(horizontal = (16 * s).dp, vertical = (8 * s).dp),
            style = TextStyle(color = ink, fontSize = sheetSp(14f, s)),
        )
    }
}

/** A gradient track with a round thumb, dragged or tapped; [value] from 0 to 1. */
@Composable
private fun TintSlider(label: String, value: Float, track: Brush, s: Float, onChange: (Float) -> Unit, onDone: () -> Unit) {
    val height = (28 * s).dp
    val change by androidx.compose.runtime.rememberUpdatedState(onChange)
    val done by androidx.compose.runtime.rememberUpdatedState(onDone)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(height)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                setProgress { change(it.coerceIn(0f, 1f)); done(); true }
            }
            .pointerInput(Unit) {
                fun at(x: Float) = (x / size.width).coerceIn(0f, 1f)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    change(at(down.position.x))
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { if (it.pressed) { change(at(it.position.x)); it.consume() } }
                    } while (event.changes.any { it.pressed })
                    done()
                }
            },
    ) {
        Box(Modifier.fillMaxWidth().height(height * 0.4f).align(Alignment.CenterStart).clip(CircleShape).background(track))
        val thumb = height
        Box(
            Modifier
                .offset { IntOffset(((maxWidth - thumb).toPx() * value).toInt(), 0) }
                .size(thumb)
                .shadow((2 * s).dp, CircleShape)
                .background(Color.White, CircleShape),
        )
    }
}

/** A small icon in [look]: its plate and a round glyph. */
@Composable
private fun LookPreview(look: IconLook, tint: Int, shape: IconShape, s: Float) {
    val (plate, glyph) = when (look) {
        IconLook.Default -> Color.White to Color(0xFF34C759)
        IconLook.Dark -> Color(0xFF1C1C1E) to Color(0xFF34C759)
        IconLook.Clear -> Color.White.copy(alpha = 0.22f) to Color.White
        IconLook.Tinted -> Color(IconColors.tintedPlate(tint, dark = true)) to Color(tint)
    }
    Box(Modifier.size((44 * s).dp).clip(shape.composeShape()).background(plate), contentAlignment = Alignment.Center) {
        Box(Modifier.size((20 * s).dp).clip(CircleShape).background(glyph))
    }
}

@Composable
private fun lookName(look: IconLook) = stringResource(
    when (look) {
        IconLook.Default -> R.string.look_default
        IconLook.Dark -> R.string.look_dark
        IconLook.Clear -> R.string.look_clear
        IconLook.Tinted -> R.string.look_tinted
    },
)

@Composable
private fun appearanceName(a: IconAppearance) = stringResource(
    when (a) {
        IconAppearance.Light -> R.string.appearance_light
        IconAppearance.Dark -> R.string.appearance_dark
        IconAppearance.Auto -> R.string.appearance_auto
    },
)

/** A row that opens a page of the sheet: its name, its value, a chevron. */
@Composable
private fun SheetRow(title: String, value: String, ink: Color, s: Float, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape((14 * s).dp))
            .background(ink.copy(alpha = 0.08f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = (16 * s).dp, vertical = (12 * s).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, modifier = Modifier.weight(1f), style = TextStyle(color = ink, fontSize = sheetSp(15f, s)))
        Text(value, maxLines = 1, style = TextStyle(color = ink.copy(alpha = 0.6f), fontSize = sheetSp(15f, s)))
        Text(" ›", style = TextStyle(color = ink.copy(alpha = 0.45f), fontSize = sheetSp(17f, s)))
    }
}

/**
 * The icon packs (S-030): None and each installed pack, the chosen one checked; then what happens to the apps
 * the pack doesn't cover.
 */
@Composable
private fun IconPacksPage(c: HomeController, style: IconStyle, ink: Color, s: Float, onBack: () -> Unit) {
    val packs by produceState<List<IconPack>?>(null) { value = withContext(Dispatchers.IO) { c.actions.iconPacks() } }
    Column(
        Modifier.fillMaxWidth().heightIn(max = (520 * s).dp).padding(vertical = (16 * s).dp, horizontal = (16 * s).dp),
        verticalArrangement = Arrangement.spacedBy((6 * s).dp),
    ) {
        SheetHeader(stringResource(R.string.icon_packs), ink, s, onBack)
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            PackRow(stringResource(R.string.icon_pack_none), null, style.pack == null, ink, s) { c.actions.setIconStyle(style.copy(pack = null)) }
            packs.orEmpty().forEach { pack ->
                PackRow(pack.label, pack.icon, style.pack == pack.packageName, ink, s) { c.actions.setIconStyle(style.copy(pack = pack.packageName)) }
            }
            if (packs?.isEmpty() == true) {
                Text(stringResource(R.string.icon_pack_empty), modifier = Modifier.padding((12 * s).dp), style = TextStyle(color = ink.copy(alpha = 0.6f), fontSize = sheetSp(13f, s)))
            }
        }
        if (style.pack != null) {
            Section(stringResource(R.string.icon_pack_fallback), ink, s) {
                Row(Modifier.fillMaxWidth()) {
                    PackFallback.entries.forEach { f ->
                        Choice(fallbackName(f), selected = style.packFallback == f, ink, s, Modifier.weight(1f), onClick = { c.actions.setIconStyle(style.copy(packFallback = f)) }) {}
                    }
                }
            }
        }
    }
}

@Composable
private fun fallbackName(f: PackFallback) = stringResource(
    when (f) {
        PackFallback.PackFrame -> R.string.icon_pack_frame
        PackFallback.OwnIcon -> R.string.icon_pack_own
    },
)

/** A labeled group of choices in the sheet. */
@Composable
private fun Section(title: String, ink: Color, s: Float, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy((10 * s).dp)) {
        Text(title, modifier = Modifier.padding(start = (8 * s).dp), style = TextStyle(color = ink.copy(alpha = 0.6f), fontSize = sheetSp(13f, s), fontWeight = FontWeight.Medium))
        content()
    }
}

@Composable
private fun shapeName(shape: IconShape) = stringResource(
    when (shape) {
        IconShape.Squircle -> R.string.shape_squircle
        IconShape.Circle -> R.string.shape_circle
        IconShape.RoundedSquare -> R.string.shape_rounded
        IconShape.Teardrop -> R.string.shape_teardrop
    },
)
