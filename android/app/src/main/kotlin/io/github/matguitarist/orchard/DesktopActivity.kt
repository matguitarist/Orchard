package io.github.matguitarist.orchard

import android.app.ActivityOptions
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.AppKey
import io.github.matguitarist.orchard.data.AppsRepository
import io.github.matguitarist.orchard.data.CategoryChoices
import io.github.matguitarist.orchard.data.IconChoices
import io.github.matguitarist.orchard.data.LayoutStore
import io.github.matguitarist.orchard.data.Prefs
import io.github.matguitarist.orchard.data.Profile
import io.github.matguitarist.orchard.ui.theme.ContinuousRoundedShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Orchard on an external display (desktop mode, a first try): Android starts it as the Home app's
 * SECONDARY_HOME on a monitor. A dock of the phone's dock apps and a grid of every app; an app opens on this
 * display, where Android's desktop windowing gives it a window. It reads the layout, never writes it.
 */
class DesktopActivity : ComponentActivity() {
    private lateinit var apps: AppsRepository
    private var installed by mutableStateOf<List<AppEntry>>(emptyList())
    private var dock by mutableStateOf<List<AppKey>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        apps = AppsRepository(this)
        apps.onChange = ::load
        load()
        setContent { Desktop(installed, dock, ::open) }
    }

    override fun onDestroy() {
        apps.close()
        super.onDestroy()
    }

    private fun load() {
        lifecycleScope.launch {
            val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val (list, keys) = withContext(Dispatchers.IO) {
                val prefs = Prefs(this@DesktopActivity)
                val all = apps.load(CategoryChoices(this@DesktopActivity).read(), prefs.iconStyle, IconChoices(this@DesktopActivity).read(), dark)
                    .apps.filter { it.profile != Profile.Private }
                val store = LayoutStore(this@DesktopActivity)
                val layout = try { store.load() } finally { store.close() }
                all to layout?.dock?.mapNotNull { it.key as? AppKey }.orEmpty()
            }
            installed = list
            dock = keys
        }
    }

    /** Opens [app] on this display, not the phone's. */
    private fun open(app: AppEntry) {
        val displayId = display?.displayId ?: return
        val options = ActivityOptions.makeBasic().setLaunchDisplayId(displayId)
        runCatching { apps.launch(app, null, options.toBundle()) }
    }
}

@Composable
private fun Desktop(apps: List<AppEntry>, dock: List<AppKey>, open: (AppEntry) -> Unit) {
    var grid by remember { mutableStateOf(false) }
    val byKey = remember(apps) { apps.associateBy { it.key } }
    val title = stringResource(R.string.desktop_title)
    // Clear of Android's own taskbar and status bar on the monitor.
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).semantics { paneTitle = title }) {
        AnimatedVisibility(grid, enter = fadeIn(), exit = fadeOut()) {
            BackHandler { grid = false }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable(indication = null, interactionSource = null) { grid = false }) {
                LazyVerticalGrid(
                    GridCells.Adaptive(112.dp),
                    Modifier.fillMaxSize().padding(horizontal = 96.dp),
                    contentPadding = PaddingValues(top = 64.dp, bottom = 140.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    items(apps, key = { it.key.toString() }) { app -> DesktopIcon(app, labeled = true) { grid = false; open(app) } }
                }
            }
        }
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White.copy(alpha = 0.22f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val allApps = stringResource(R.string.desktop_all_apps)
            Box(
                Modifier
                    .size(56.dp)
                    .clip(ContinuousRoundedShape.Icon)
                    .background(Color.White.copy(alpha = 0.35f))
                    .clickable(role = Role.Button) { grid = !grid }
                    .semantics { contentDescription = allApps },
                contentAlignment = Alignment.Center,
            ) { Text("⋯", style = TextStyle(color = Color.White, fontSize = 28.sp)) }
            dock.mapNotNull(byKey::get).forEach { app -> DesktopIcon(app, labeled = false) { open(app) } }
        }
    }
}

@Composable
private fun DesktopIcon(app: AppEntry, labeled: Boolean, onOpen: () -> Unit) {
    Column(
        Modifier.width(if (labeled) 112.dp else 56.dp).clickable(role = Role.Button, onClick = onOpen).semantics { contentDescription = app.label },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(app.icon, contentDescription = null, modifier = Modifier.size(if (labeled) 72.dp else 56.dp))
        if (labeled) {
            Text(
                app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp),
                style = TextStyle(color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center),
            )
        }
    }
}
