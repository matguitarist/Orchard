package io.github.matguitarist.orchard.ui

import io.github.matguitarist.orchard.ui.theme.LocalOrchardTheme
import io.github.matguitarist.androidlib.glass.ContinuousCornerShape

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.Today
import io.github.matguitarist.orchard.data.AppSearch
import io.github.matguitarist.orchard.data.WidgetSize
import io.github.matguitarist.orchard.system.WidgetApp
import io.github.matguitarist.orchard.system.WidgetChoice
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The widget gallery (S-021), from the edit menu's Add Widget: a sheet with a search field and the apps
 * that offer widgets, A to Z (07-widget-gallery). An app opens its widgets, each with its sizes and Add.
 */
@Composable
fun WidgetGallery(c: HomeController, look: GlassLook, metrics: HomeMetrics, safeTop: Dp) {
    AnimatedVisibility(
        c.widgetGallery,
        enter = fadeIn(LocalOrchardTheme.current.motion.fadeIn.spec()) + slideInVertically(LocalOrchardTheme.current.motion.slideIn.spec()) { it / 3 },
        exit = fadeOut(LocalOrchardTheme.current.motion.fadeOut.spec()) + slideOutVertically(LocalOrchardTheme.current.motion.slideOut.spec()) { it / 3 },
    ) {
        val s = metrics.scale
        val density = LocalDensity.current
        val ink = if (look.dark) Color.White else Color.Black
        val sheet = if (look.dark) Color(0xFF1C1C1E) else Color(0xFFF4F4F4)
        var open by remember { mutableStateOf<WidgetApp?>(null) }
        val close = c::closeWidgetGallery
        BackHandler { if (open != null) open = null else close() }
        val pitch = with(density) { metrics.columnPitch.toPx() to metrics.rowPitch.toPx() }
        val apps by produceState<List<WidgetApp>?>(null) {
            value = withContext(Dispatchers.IO) { c.actions.widgetGallery(pitch.first, pitch.second) }
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (look.dark) 0.45f else 0.22f))
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = close),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(top = safeTop + (72 * s).dp)
                    .clip(RoundedCornerShape(topStart = (38 * s).dp, topEnd = (38 * s).dp))
                    .background(sheet)
                    .clickable(remember { MutableInteractionSource() }, indication = null) {}
                    .imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // The grabber; tapping it closes the sheet, as a swipe down would.
                Box(
                    Modifier
                        .padding(top = (12 * s).dp, bottom = (20 * s).dp)
                        .size((60 * s).dp, (5 * s).dp)
                        .clip(CircleShape)
                        .background(ink.copy(alpha = 0.22f))
                        .clickable(onClick = close),
                )
                val motion = LocalOrchardTheme.current.motion
                AnimatedContent(open, transitionSpec = { fadeIn(motion.quickFadeIn.spec()) togetherWith fadeOut(motion.crossfadeOut.spec()) }, label = "gallery") { app ->
                    if (app == null) {
                        AppList(apps, ink, metrics) { open = it }
                    } else {
                        AppWidgets(c, app, ink, metrics, onBack = { open = null }) { choice, size ->
                            val page = if (c.galleryForToday) Today.PAGE else c.pager.currentPage.coerceIn(0, c.layout.pageCount - 1)
                            close()
                            c.actions.addWidget(choice, size, page)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppList(apps: List<WidgetApp>?, ink: Color, metrics: HomeMetrics, onOpen: (WidgetApp) -> Unit) {
    val s = metrics.scale
    val fontScale = LocalDensity.current.fontScale
    var query by remember { mutableStateOf("") }
    val found = remember(apps, query) {
        apps.orEmpty().filter { app -> AppSearch.matches(app.label, query) || app.widgets.any { AppSearch.matches(it.label, query) } }
    }
    Column(Modifier.fillMaxSize()) {
        val style = TextStyle(color = ink, fontSize = (19 * s / fontScale).sp)
        BasicTextField(
            query, { query = it },
            singleLine = true,
            textStyle = style,
            cursorBrush = SolidColor(ink),
            modifier = Modifier
                .padding(horizontal = (31 * s).dp)
                .fillMaxWidth()
                .height((44 * s).dp)
                .clip(CircleShape)
                .background(ink.copy(alpha = 0.05f))
                .border(1.dp, ink.copy(alpha = 0.10f), CircleShape),
            decorationBox = { field ->
                // Centered while empty, as on iOS; the whole capsule takes the tap.
                Row(
                    Modifier.fillMaxSize().padding(horizontal = (16 * s).dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (query.isEmpty()) Arrangement.Center else Arrangement.Start,
                ) {
                    MagnifierGlyph(ink.copy(alpha = 0.5f), Modifier.size((19 * s).dp))
                    Spacer(Modifier.width((8 * s).dp))
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text(stringResource(R.string.widget_search), maxLines = 1, style = style.copy(color = ink.copy(alpha = 0.45f)))
                        field()
                    }
                }
            },
        )
        Spacer(Modifier.height((20 * s).dp))
        if (apps != null && found.isEmpty()) {
            Text(
                stringResource(R.string.library_no_results),
                modifier = Modifier.fillMaxWidth().padding(top = (40 * s).dp),
                style = TextStyle(color = ink.copy(alpha = 0.5f), fontSize = (17 * s / fontScale).sp, textAlign = TextAlign.Center),
            )
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = (24 * s).dp)) {
            items(found, key = { it.packageName + "/" + it.user.hashCode() }) { app ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height((72 * s).dp)
                        .clickable(role = Role.Button) { onOpen(app) }
                        .padding(start = (31 * s).dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val icon = app.icon
                    if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size((48 * s).dp))
                    else Box(Modifier.size((48 * s).dp).clip(RoundedCornerShape((11 * s).dp)).background(ink.copy(alpha = 0.1f)))
                    Box(Modifier.padding(start = (17 * s).dp).fillMaxSize()) {
                        Text(
                            app.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.CenterStart).padding(end = (24 * s).dp),
                            style = TextStyle(color = ink, fontSize = (17 * s / fontScale).sp, fontWeight = FontWeight.Medium),
                        )
                        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.08f)))
                    }
                }
            }
        }
    }
}

/** One app's widgets: each with its preview at the size picked, its sizes, and Add Widget. */
@Composable
private fun AppWidgets(
    c: HomeController,
    app: WidgetApp,
    ink: Color,
    metrics: HomeMetrics,
    onBack: () -> Unit,
    onAdd: (WidgetChoice, WidgetSize) -> Unit,
) {
    val s = metrics.scale
    val fontScale = LocalDensity.current.fontScale
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height((44 * s).dp)) {
            val back = stringResource(R.string.widget_back)
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = (16 * s).dp)
                    .size((44 * s).dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onBack)
                    .semantics { contentDescription = back },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size((18 * s).dp)) {
                    val w = size.width
                    val stroke = w * 0.14f
                    drawLine(ink, Offset(w * 0.68f, w * 0.12f), Offset(w * 0.3f, w * 0.5f), stroke, StrokeCap.Round)
                    drawLine(ink, Offset(w * 0.3f, w * 0.5f), Offset(w * 0.68f, w * 0.88f), stroke, StrokeCap.Round)
                }
            }
            Text(
                app.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = (72 * s).dp).semantics { heading() },
                style = TextStyle(color = ink, fontSize = (17 * s / fontScale).sp, fontWeight = FontWeight.SemiBold),
            )
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = (31 * s).dp, end = (31 * s).dp, top = (16 * s).dp, bottom = (32 * s).dp),
            verticalArrangement = Arrangement.spacedBy((36 * s).dp),
        ) {
            items(app.widgets, key = { it.key }) { choice -> WidgetCard(c, choice, ink, metrics, onAdd) }
        }
    }
}

@Composable
private fun WidgetCard(c: HomeController, choice: WidgetChoice, ink: Color, metrics: HomeMetrics, onAdd: (WidgetChoice, WidgetSize) -> Unit) {
    val s = metrics.scale
    val fontScale = LocalDensity.current.fontScale
    var size by remember(choice) { mutableStateOf(choice.sizes.first()) }
    val preview by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, choice) {
        val info = choice.info ?: return@produceState
        value = withContext(Dispatchers.IO) { c.actions.widgetPreview(info) }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // The preview at the size picked, as large as it shows on the page.
        Box(
            Modifier
                .size(metrics.widgetWidth(size.columns), metrics.widgetHeight(size.rows).coerceAtMost((360 * s).dp))
                .clip(ContinuousCornerShape(metrics.widgetCorner))
                .background(ink.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center,
        ) {
            // Orchard's own widgets preview live, at the size picked.
            val builtIn = choice.builtIn
            if (builtIn != null) BuiltInWidgetContent(builtIn, size, dark = ink == Color.White, clear = false, metrics, c.actions, Modifier.fillMaxSize())
            else preview?.let { Image(it, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding((8 * s).dp)) }
        }
        Spacer(Modifier.height((14 * s).dp))
        Text(choice.label, maxLines = 2, textAlign = TextAlign.Center, style = TextStyle(color = ink, fontSize = (19 * s / fontScale).sp, fontWeight = FontWeight.SemiBold))
        choice.description?.takeIf { it.isNotBlank() && it != choice.label }?.let {
            Text(it, maxLines = 3, textAlign = TextAlign.Center, modifier = Modifier.padding(top = (4 * s).dp), style = TextStyle(color = ink.copy(alpha = 0.6f), fontSize = (15 * s / fontScale).sp))
        }
        if (choice.sizes.size > 1) {
            Spacer(Modifier.height((14 * s).dp))
            Row(
                Modifier.clip(CircleShape).background(ink.copy(alpha = 0.07f)).padding((3 * s).dp),
                horizontalArrangement = Arrangement.spacedBy((2 * s).dp),
            ) {
                choice.sizes.forEach { option ->
                    val picked = option == size
                    Text(
                        stringResource(widgetSizeName(option)),
                        maxLines = 1,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (picked) (if (ink == Color.White) Color(0xFF636366) else Color.White) else Color.Transparent)
                            .clickable(role = Role.Tab) { size = option }
                            .semantics { selected = picked }
                            .padding(horizontal = (14 * s).dp, vertical = (7 * s).dp),
                        style = TextStyle(color = ink, fontSize = (14 * s / fontScale).sp, fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Normal),
                    )
                }
            }
        }
        Spacer(Modifier.height((16 * s).dp))
        Text(
            stringResource(R.string.add_widget),
            maxLines = 1,
            modifier = Modifier
                .clip(CircleShape)
                .background(AddBlue)
                .clickable(role = Role.Button) { onAdd(choice, size) }
                .padding(horizontal = (28 * s).dp, vertical = (12 * s).dp),
            style = TextStyle(color = Color.White, fontSize = (17 * s / fontScale).sp, fontWeight = FontWeight.SemiBold),
        )
    }
}


private val AddBlue = Color(0xFF0A7AFF)
