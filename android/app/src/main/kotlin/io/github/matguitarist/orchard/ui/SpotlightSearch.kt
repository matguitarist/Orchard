package io.github.matguitarist.orchard.ui

import io.github.matguitarist.orchard.ui.theme.LocalOrchardTheme
import io.github.matguitarist.orchard.system.onGpu
import android.app.ActivityOptions
import android.content.Intent
import android.graphics.Rect
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.Calc
import io.github.matguitarist.orchard.data.Profile
import io.github.matguitarist.orchard.data.ShortcutEntry
import io.github.matguitarist.orchard.data.AppKey
import io.github.matguitarist.orchard.data.ContactHit
import io.github.matguitarist.orchard.data.LaunchStats
import io.github.matguitarist.orchard.data.SettingsPage
import io.github.matguitarist.orchard.data.Spotlight
import io.github.matguitarist.orchard.system.ContactsSource
import io.github.matguitarist.orchard.system.PhoneSettings
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Search from any page (S-049), opened by a swipe down or the Search pill: before a query, the apps opened
 * last; then apps (hidden ones too), contacts and the phone's settings. Same field and rows as App Library
 * search (S-016). A tap on an empty spot, or Back, closes it.
 */
@Composable
fun SpotlightSearch(c: HomeController, look: GlassLook, metrics: HomeMetrics, safeTop: Dp, launches: Map<AppKey, LaunchStats>) {
    AnimatedVisibility(c.spotlight, enter = fadeIn(LocalOrchardTheme.current.motion.quickFadeIn.spec()), exit = fadeOut(LocalOrchardTheme.current.motion.quickFadeOut.spec())) {
        val s = metrics.scale
        val fontScale = LocalDensity.current.fontScale
        val context = LocalContext.current
        var query by remember { mutableStateOf("") }
        val close = { c.spotlight = false }
        BackHandler(onBack = close)
        // Read again when Orchard resumes: after the contacts permission's dialog, say.
        var resumed by remember { mutableIntStateOf(0) }
        androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { resumed++ }
        val contacts by produceState(emptyList<ContactHit>(), resumed) {
            value = if (ContactsSource.hasAccess(context)) withContext(Dispatchers.IO) { ContactsSource.all(context) } else emptyList()
        }
        val settings = remember { PhoneSettings.all(context) }
        val settingsIcon by produceState<ImageBitmap?>(null) {
            value = withContext(Dispatchers.IO) {
                runCatching { context.packageManager.getActivityIcon(Intent(Settings.ACTION_SETTINGS)).onGpu() }.getOrNull()
            }
        }
        // The contacts are asked for on the first search that could show them, not before.
        LaunchedEffect(query.isNotBlank()) { if (query.isNotBlank()) c.actions.askContacts() }
        val apps = remember(c.apps) { c.apps.values.toList() }
        val results = remember(query, apps, contacts, settings) { Spotlight.search(query, apps, AppEntry::label, contacts, settings) }
        val suggestions = remember(apps, launches) { Spotlight.suggestions(apps, AppEntry::key, launches) }
        // Arithmetic and offline unit conversions get answered first, as on the Pixel and iOS.
        val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
        val answer = remember(query, locale) { Calc.answer(query, locale) }
        // Every app's shortcuts, read once as Search opens; icons only for the ones a query finds.
        val allShortcuts by produceState(emptyList<android.content.pm.ShortcutInfo>()) { value = withContext(Dispatchers.IO) { c.actions.allShortcuts() } }
        val privateUsers = remember(apps) { apps.filter { it.profile == Profile.Private }.mapTo(HashSet()) { it.user } }
        val shortcutHits = remember(query, allShortcuts, privateUsers) {
            Spotlight.matching(query, allShortcuts.filter { it.userHandle !in privateUsers }, { (it.shortLabel ?: it.longLabel ?: "").toString() }, Spotlight.MAX_SHORTCUTS)
        }
        val shortcuts by produceState(emptyList<ShortcutEntry>(), shortcutHits) { value = withContext(Dispatchers.IO) { shortcutHits.mapNotNull { c.actions.shortcutEntry(it) } } }
        fun appName(s: ShortcutEntry) = apps.firstOrNull { it.component.packageName == s.info.`package` && it.user == s.info.userHandle }?.label
        // The query handed to the phone's search app or browser; Orchard itself never goes online.
        val webSearch = remember { Intent(Intent.ACTION_WEB_SEARCH).takeIf { it.resolveActivity(context.packageManager) != null } }
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocus() }

        fun start(intent: Intent) {
            close()
            runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        fun openApp(app: AppEntry, bounds: Rect?) {
            close()
            c.open(app, bounds ?: Rect(), ActivityOptions.makeBasic().toBundle())
        }
        fun openShortcut(s: ShortcutEntry) {
            close()
            c.actions.openShortcut(s, null, null)
        }
        fun searchWeb() {
            webSearch?.let { start(Intent(it).putExtra(android.app.SearchManager.QUERY, query.trim())) }
        }
        fun copy(text: String) {
            context.getSystemService(android.content.ClipboardManager::class.java)
                ?.setPrimaryClip(android.content.ClipData.newPlainText(text, text))
        }

        // A tap anywhere but a result or the field closes Search; nothing under it gets the touch.
        Box(Modifier.fillMaxSize().searchScrim(close).background(Color.Black.copy(alpha = if (look.dark) 0.45f else 0.22f))) {
            Column(Modifier.fillMaxSize().padding(top = safeTop + (32 * s).dp).imePadding()) {
                SearchField(
                    query, { query = it }, look, metrics, focus,
                    Modifier.padding(horizontal = (31 * s).dp).fillMaxWidth().height((48 * s).dp),
                    placeholder = stringResource(R.string.pill_search),
                ) {
                    // The search key opens the top hit: an app, then a shortcut, else it searches the web.
                    val app = results.apps.firstOrNull()
                    val shortcut = shortcuts.firstOrNull()
                    when {
                        app != null -> openApp(app, null)
                        shortcut != null -> openShortcut(shortcut)
                        answer == null && query.isNotBlank() -> searchWeb()
                    }
                }
                Spacer(Modifier.height((12 * s).dp))
                if (query.isNotBlank() && results.isEmpty && answer == null && shortcuts.isEmpty()) {
                    Text(
                        stringResource(R.string.library_no_results),
                        modifier = Modifier.fillMaxWidth().padding(top = (48 * s).dp),
                        style = TextStyle(color = SearchInk.copy(alpha = 0.7f), fontSize = (17 * s / fontScale).sp, textAlign = TextAlign.Center),
                    )
                }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(end = (24 * s).dp, bottom = (24 * s).dp)) {
                    if (query.isBlank()) {
                        if (suggestions.isNotEmpty()) {
                            item("hs") { Heading(stringResource(R.string.library_suggestions), metrics) }
                            item("suggestions") { Suggestions(suggestions, metrics) { app, bounds -> openApp(app, bounds) } }
                        }
                    } else {
                        answer?.let { shown ->
                            item("hm") { Heading(stringResource(R.string.search_calculator), metrics) }
                            item("m") { AnswerRow(shown, metrics) { copy(shown) } }
                        }
                        if (results.apps.isNotEmpty()) item("ha") { Heading(stringResource(R.string.search_apps), metrics) }
                        results.apps.forEach { app ->
                            item("a" + app.key) { AppRow(app, metrics, onLongPress = {}) { bounds -> openApp(app, bounds) } }
                        }
                        if (shortcuts.isNotEmpty()) item("hs") { Heading(stringResource(R.string.search_shortcuts), metrics) }
                        shortcuts.forEach { s ->
                            item("s" + s.key) { ShortcutRow(s, appName(s), metrics) { openShortcut(s) } }
                        }
                        if (results.contacts.isNotEmpty()) item("hc") { Heading(stringResource(R.string.search_contacts), metrics) }
                        results.contacts.forEach { contact ->
                            item("c" + contact.id) { ContactRow(contact, metrics) { start(ContactsSource.openIntent(contact)) } }
                        }
                        if (results.settings.isNotEmpty()) item("hp") { Heading(stringResource(R.string.search_settings), metrics) }
                        results.settings.forEach { page ->
                            item("p" + page.action) { SettingRow(page, settingsIcon, metrics) { start(Intent(page.action)) } }
                        }
                        if (webSearch != null) item("w") { WebRow(query.trim(), metrics) { searchWeb() } }
                    }
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String, metrics: HomeMetrics) {
    val s = metrics.scale
    Text(
        text,
        modifier = Modifier.padding(start = (29 * s).dp, top = (14 * s).dp, bottom = (4 * s).dp).semantics { heading() },
        style = TextStyle(color = SearchInk.copy(alpha = 0.7f), fontSize = (13 * s / LocalDensity.current.fontScale).sp, fontWeight = FontWeight.SemiBold),
    )
}

/** The apps opened last, as icons in a row. */
@Composable
private fun Suggestions(apps: List<AppEntry>, metrics: HomeMetrics, onOpen: (AppEntry, Rect?) -> Unit) {
    val s = metrics.scale
    val fontScale = LocalDensity.current.fontScale
    Row(Modifier.fillMaxWidth().padding(start = (24 * s).dp, top = (6 * s).dp), horizontalArrangement = Arrangement.spacedBy((12 * s).dp)) {
        apps.forEach { app ->
            Column(
                Modifier.width((84 * s).dp).clickable(role = Role.Button) { onOpen(app, null) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(app.icon, contentDescription = null, modifier = Modifier.size((60 * s).dp).clip(io.github.matguitarist.orchard.ui.theme.LocalIconClip.current), colorFilter = io.github.matguitarist.orchard.ui.theme.LocalIconFilter.current)
                Text(
                    app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = (6 * s).dp),
                    style = TextStyle(color = SearchInk, fontSize = (12 * s / fontScale).sp, textAlign = TextAlign.Center),
                )
            }
        }
    }
}

/** A contact: a round badge with its initials where an app has its icon. */
@Composable
private fun ContactRow(contact: ContactHit, metrics: HomeMetrics, onOpen: () -> Unit) {
    val s = metrics.scale
    val fontScale = LocalDensity.current.fontScale
    val initials = contact.name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }
    ResultRow(contact.name, metrics, onOpen) {
        Box(Modifier.size((52 * s).dp).clip(CircleShape).background(Color(0xFF8E8E93)), contentAlignment = Alignment.Center) {
            Text(initials, maxLines = 1, style = TextStyle(color = Color.White, fontSize = (20 * s / fontScale).sp, fontWeight = FontWeight.SemiBold))
        }
    }
}

/** The calculator's answer, large; a tap copies it. */
@Composable
private fun AnswerRow(answer: String, metrics: HomeMetrics, onCopy: () -> Unit) {
    val s = metrics.scale
    val fontScale = LocalDensity.current.fontScale
    val hint = stringResource(R.string.search_copy_hint)
    Column(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = hint, onClick = onCopy).padding(start = (29 * s).dp, top = (6 * s).dp, bottom = (10 * s).dp),
    ) {
        Text("= $answer", maxLines = 2, style = TextStyle(color = SearchInk, fontSize = (30 * s / fontScale).sp, fontWeight = FontWeight.SemiBold))
        Text(hint, style = TextStyle(color = SearchInk.copy(alpha = 0.6f), fontSize = (13 * s / fontScale).sp))
    }
}

/** An app's shortcut: its icon, its name, then the app's. */
@Composable
private fun ShortcutRow(shortcut: ShortcutEntry, app: String?, metrics: HomeMetrics, onOpen: () -> Unit) {
    val s = metrics.scale
    ResultRow(if (app != null) "${shortcut.label} · $app" else shortcut.label, metrics, onOpen) {
        val icon = shortcut.icon
        if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size((52 * s).dp).clip(io.github.matguitarist.orchard.ui.theme.LocalIconClip.current), colorFilter = io.github.matguitarist.orchard.ui.theme.LocalIconFilter.current)
        else Box(Modifier.size((52 * s).dp).clip(CircleShape).background(Color(0xFF8E8E93)))
    }
}

/** Last, the query handed to the phone's search app. */
@Composable
private fun WebRow(query: String, metrics: HomeMetrics, onSearch: () -> Unit) {
    val s = metrics.scale
    ResultRow(stringResource(R.string.search_web, query), metrics, onSearch) {
        Box(Modifier.size((52 * s).dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            MagnifierGlyph(SearchInk, Modifier.size((24 * s).dp))
        }
    }
}

/** A page of the phone's Settings, under the Settings app's icon. */
@Composable
private fun SettingRow(page: SettingsPage, icon: ImageBitmap?, metrics: HomeMetrics, onOpen: () -> Unit) {
    val s = metrics.scale
    ResultRow(page.label, metrics, onOpen) {
        if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size((52 * s).dp).clip(io.github.matguitarist.orchard.ui.theme.LocalIconClip.current), colorFilter = io.github.matguitarist.orchard.ui.theme.LocalIconFilter.current)
        else Box(Modifier.size((52 * s).dp).clip(CircleShape).background(Color(0xFF8E8E93)))
    }
}

/** A row like App Library search's: the picture at x 29, the name at x 95, a hairline under the name. */
@Composable
private fun ResultRow(label: String, metrics: HomeMetrics, onOpen: () -> Unit, picture: @Composable () -> Unit) {
    val s = metrics.scale
    val fontScale = LocalDensity.current.fontScale
    Box(Modifier.fillMaxWidth().height((72 * s).dp).clickable(role = Role.Button, onClick = onOpen)) {
        Box(Modifier.align(Alignment.CenterStart).offset(x = (29 * s).dp)) { picture() }
        Text(
            label,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = (95 * s).dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(color = SearchInk, fontSize = (17 * s / fontScale).sp),
        )
        Box(Modifier.align(Alignment.BottomStart).padding(start = (95 * s).dp).fillMaxWidth().height(0.5.dp).background(Hairline))
    }
}
