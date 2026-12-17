package io.github.matguitarist.orchard.ui


import io.github.matguitarist.orchard.ui.theme.LocalOrchardTheme
import io.github.matguitarist.orchard.ui.theme.Platter
import io.github.matguitarist.orchard.ui.theme.Surface
import io.github.matguitarist.orchard.ui.theme.LocalIconClip
import android.app.ActivityOptions
import android.graphics.Rect
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.AppSearch
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import kotlinx.coroutines.launch

/** A row of the search list: a letter heading, or an app. */
private sealed interface SearchRow {
    data class Heading(val letter: String) : SearchRow
    data class App(val app: AppEntry) : SearchRow
}

/**
 * App Library search (S-016): every app A to Z under letter headings, with a side index, narrowed as the
 * owner types. The field shrinks for Cancel. Measurements: docs/METRICS.md, "App Library".
 */
@Composable
fun LibrarySearch(c: HomeController, look: GlassLook, metrics: HomeMetrics, safeTop: Dp) {
    AnimatedVisibility(c.librarySearch, enter = fadeIn(LocalOrchardTheme.current.motion.quickFadeIn.spec()), exit = fadeOut(LocalOrchardTheme.current.motion.quickFadeOut.spec())) {
        val s = metrics.scale
        val fontScale = LocalDensity.current.fontScale
        var query by remember { mutableStateOf("") }
        val close = { c.librarySearch = false }
        BackHandler(onBack = close)
        val all = c.apps.values.toList()
        // Hidden apps (S-043) come up only for a typed search, not in the A to Z list.
        val hidden = c.layout.hidden
        val found = remember(all, query, hidden) { all.filter { AppSearch.matches(it.label, query) && (query.isNotBlank() || it.key !in hidden) } }
        val rows = remember(found, query) {
            if (query.isNotBlank()) found.map<AppEntry, SearchRow> { SearchRow.App(it) } else buildList<SearchRow> {
                found.groupBy { AppSearch.sectionOf(it.label) }
                    .toSortedMap(compareBy { AppSearch.INDEX.indexOf(it) })
                    .forEach { (letter, apps) -> add(SearchRow.Heading(letter)); apps.forEach { add(SearchRow.App(it)) } }
            }
        }
        val list = rememberLazyListState()
        val scope = rememberCoroutineScope()
        val focus = remember { FocusRequester() }
        // The app menu opens over the list: the keyboard would hide its last rows (Hide App, S-043).
        val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
        LaunchedEffect(Unit) { focus.requestFocus() }

        Box(Modifier.fillMaxSize().searchScrim(close).background(Color.Black.copy(alpha = if (look.dark) 0.45f else 0.22f))) {
            Column(Modifier.fillMaxSize().padding(top = safeTop + (32 * s).dp).imePadding()) {
                Row(Modifier.padding(start = (31 * s).dp).height((48 * s).dp), verticalAlignment = Alignment.CenterVertically) {
                    SearchField(query, { query = it }, look, metrics, focus, Modifier.width((303 * s).dp).fillMaxHeight()) {
                        found.firstOrNull()?.let { open(c, it, null) }
                    }
                    Text(
                        stringResource(R.string.cancel),
                        modifier = Modifier
                            .padding(start = (16 * s).dp)
                            .clickable(role = Role.Button, onClick = close),
                        maxLines = 1,
                        style = TextStyle(color = SearchInk, fontSize = (17 * s / fontScale).sp),
                    )
                }
                Spacer(Modifier.height((12 * s).dp))
                if (rows.isEmpty()) {
                    Text(
                        stringResource(R.string.library_no_results),
                        modifier = Modifier.fillMaxWidth().padding(top = (48 * s).dp),
                        style = TextStyle(color = SearchInk.copy(alpha = 0.7f), fontSize = (17 * s / fontScale).sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                    )
                }
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(end = (24 * s).dp, bottom = (24 * s).dp)) {
                        items(rows, key = { row -> when (row) { is SearchRow.Heading -> "h" + row.letter; is SearchRow.App -> row.app.key.toString() } }) { row ->
                            when (row) {
                                is SearchRow.Heading -> Text(
                                    row.letter,
                                    modifier = Modifier.padding(start = (29 * s).dp, top = (12 * s).dp, bottom = (2 * s).dp).semantics { heading() },
                                    style = TextStyle(color = SearchInk.copy(alpha = 0.7f), fontSize = (13 * s / fontScale).sp, fontWeight = FontWeight.SemiBold),
                                )
                                is SearchRow.App -> AppRow(row.app, metrics, onLongPress = { r -> keyboard?.hide(); c.categoryMenu = CategoryMenu(row.app, r) }) { bounds -> open(c, row.app, bounds) }
                            }
                        }
                    }
                    if (query.isBlank() && rows.isNotEmpty()) {
                        SideIndex(metrics, Modifier.align(Alignment.CenterEnd).padding(end = ((440 - 432) * s).dp)) { letter ->
                            // The first heading at or after the letter.
                            val wanted = AppSearch.INDEX.indexOf(letter)
                            val at = rows.indexOfFirst { it is SearchRow.Heading && AppSearch.INDEX.indexOf(it.letter) >= wanted }
                            if (at >= 0) scope.launch { list.scrollToItem(at) }
                        }
                    }
                }
            }
        }
    }
}

private fun open(c: HomeController, app: AppEntry, bounds: Rect?) {
    c.librarySearch = false
    val b = bounds ?: Rect()
    c.open(app, b, ActivityOptions.makeBasic().toBundle())
}

/**
 * The dimmed backdrop of a search list: it takes every touch that lands on it, so the icons and pages under it
 * never open, and a tap on an empty spot runs [onTap]. Rows and the field keep their own taps.
 */
internal fun Modifier.searchScrim(onTap: () -> Unit): Modifier = pointerInput(onTap) { detectTapGestures { onTap() } }

@Composable
internal fun SearchField(
    query: String,
    onQuery: (String) -> Unit,
    look: GlassLook,
    metrics: HomeMetrics,
    focus: FocusRequester,
    modifier: Modifier,
    placeholder: String = stringResource(R.string.library_title),
    onSearch: () -> Unit,
) {
    val s = metrics.scale
    val fontScale = LocalDensity.current.fontScale
    val shape = RoundedCornerShape(50)
    val style = TextStyle(color = SearchInk, fontSize = (20 * s / fontScale).sp)
    Box(modifier.clip(shape), contentAlignment = Alignment.CenterStart) {
        Platter(Surface.SearchField, look.wallpaper, look.wallpaperX, look.frosted, look.dark, shape, metrics.glassBlur, Modifier.matchParentSize())
        Row(Modifier.padding(horizontal = (18 * s).dp), verticalAlignment = Alignment.CenterVertically) {
            MagnifierGlyph(SearchInk, Modifier.size((20 * s).dp))
            Spacer(Modifier.width((10 * s).dp))
            Box(contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) Text(placeholder, maxLines = 1, style = style.copy(color = SearchInk.copy(alpha = 0.6f)))
                BasicTextField(
                    query, onQuery,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    singleLine = true,
                    textStyle = style,
                    cursorBrush = SolidColor(Color.White),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                )
            }
        }
    }
}

/** One app: its icon 52 pt at x 29, its name at x 95, a hairline under the name. */
@Composable
internal fun AppRow(app: AppEntry, metrics: HomeMetrics, onLongPress: (androidx.compose.ui.geometry.Rect) -> Unit, onOpen: (Rect?) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val s = metrics.scale
    val fontScale = LocalDensity.current.fontScale
    val placed = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val label = if (app.isWork) stringResource(R.string.app_work_description, app.label) else app.label
    Box(
        Modifier
            .fillMaxWidth()
            .height((72 * s).dp)
            .combinedClickable(
                remember { MutableInteractionSource() },
                indication = null,
                onLongClickLabel = stringResource(R.string.category_change),
                onLongClick = {
                    placed[0]?.takeIf { it.isAttached }?.boundsInWindow()?.let { r ->
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress(r)
                    }
                },
            ) {
                onOpen(placed[0]?.takeIf { it.isAttached }?.boundsInWindow()?.let { Rect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt()) })
            }
            .semantics(mergeDescendants = true) { contentDescription = label },
    ) {
        Image(
            app.icon, contentDescription = null, colorFilter = io.github.matguitarist.orchard.ui.theme.LocalIconFilter.current,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (29 * s).dp)
                .size((52 * s).dp)
                .onPlaced { placed[0] = it }
                .clip(LocalIconClip.current),
        )
        Text(
            app.label,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = (95 * s).dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(color = SearchInk, fontSize = (17 * s / fontScale).sp),
        )
        Box(Modifier.align(Alignment.BottomStart).padding(start = (95 * s).dp).fillMaxWidth().height(0.5.dp).background(Hairline))
    }
}

/** A to Z then #: touching or sliding along it jumps to that letter. */
@Composable
private fun SideIndex(metrics: HomeMetrics, modifier: Modifier, onLetter: (String) -> Unit) {
    val s = metrics.scale
    val fontScale = LocalDensity.current.fontScale
    val haptics = LocalHapticFeedback.current
    val letters = AppSearch.INDEX
    val pick by rememberUpdatedState(onLetter)
    Column(
        modifier.pointerInput(Unit) {
            awaitEachGesture {
                var last = -1
                fun at(y: Float) {
                    val i = (y / size.height * letters.size).toInt().coerceIn(0, letters.lastIndex)
                    if (i != last) { last = i; haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); pick(letters[i]) }
                }
                val down = awaitFirstDown()
                at(down.position.y)
                down.consume()
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    at(change.position.y)
                    change.consume()
                }
            }
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((1.5f * s).dp),
    ) {
        letters.forEach {
            Text(it, style = TextStyle(color = SearchInk, fontSize = (11 * s / fontScale).sp, fontWeight = FontWeight.SemiBold))
        }
    }
}

internal val SearchInk = Color.White.copy(alpha = 0.92f)
internal val Hairline = Color.White.copy(alpha = 0.22f)
