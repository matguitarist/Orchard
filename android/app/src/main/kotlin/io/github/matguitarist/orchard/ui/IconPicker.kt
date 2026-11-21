package io.github.matguitarist.orchard.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.IconChoice
import io.github.matguitarist.orchard.system.IconPack
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Edit Icon (S-031): from an app's long-press menu, a sheet to give it one icon of any installed pack, or back
 * its own. The choice beats the pack Customize picked and stays when that pack changes.
 */
@Composable
fun IconPicker(c: HomeController, look: GlassLook, metrics: HomeMetrics) {
    // Keep the last app while the sheet slides away.
    var app by remember { mutableStateOf<AppEntry?>(null) }
    c.editingIcon?.let { app = it }
    val close = { c.editingIcon = null }
    GlassSheet(c.editingIcon != null, look, metrics, onClose = close) { ink, s ->
        val current = app ?: return@GlassSheet
        var pack by remember(current) { mutableStateOf<IconPack?>(null) }
        val chosen by produceState<IconChoice?>(null, current) { value = withContext(Dispatchers.IO) { c.actions.iconChoiceOf(current) } }
        val own by produceState<ImageBitmap?>(null, current) { value = withContext(Dispatchers.IO) { c.actions.ownIcon(current) } }
        val choose = { choice: IconChoice? -> c.actions.setAppIcon(current, choice); close() }
        Column(
            Modifier.fillMaxWidth().heightIn(max = (560 * s).dp).padding(vertical = (16 * s).dp, horizontal = (16 * s).dp),
            verticalArrangement = Arrangement.spacedBy((6 * s).dp),
        ) {
            val shown = pack
            if (shown == null) {
                SheetHeader(stringResource(R.string.edit_icon), ink, s)
                val packs by produceState<List<IconPack>?>(null) { value = withContext(Dispatchers.IO) { c.actions.iconPacks() } }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    PackRow(stringResource(R.string.edit_icon_own), own, chosen == null, ink, s) { choose(null) }
                    packs.orEmpty().forEach { p ->
                        PackRow(p.label, p.icon, chosen?.pack == p.packageName, ink, s) { pack = p }
                    }
                    if (packs?.isEmpty() == true) {
                        Text(stringResource(R.string.icon_pack_empty), modifier = Modifier.padding((12 * s).dp), style = TextStyle(color = ink.copy(alpha = 0.6f), fontSize = sheetSp(13f, s)))
                    }
                }
            } else {
                BackHandler { pack = null }
                SheetHeader(shown.label, ink, s, onBack = { pack = null })
                val names by produceState<List<String>?>(null, shown) { value = withContext(Dispatchers.IO) { c.actions.iconsIn(shown.packageName, current) } }
                LazyVerticalGrid(
                    GridCells.Fixed(5),
                    Modifier.fillMaxWidth().heightIn(max = (420 * s).dp),
                    horizontalArrangement = Arrangement.spacedBy((10 * s).dp),
                    verticalArrangement = Arrangement.spacedBy((10 * s).dp),
                ) {
                    items(names.orEmpty(), key = { it }) { name ->
                        PackIcon(c, shown.packageName, name, selected = chosen == IconChoice(shown.packageName, name), ink, s) {
                            choose(IconChoice(shown.packageName, name))
                        }
                    }
                }
            }
        }
    }
}

/** One icon of a pack, read when it scrolls into view. */
@Composable
private fun PackIcon(c: HomeController, pack: String, name: String, selected: Boolean, ink: Color, s: Float, onClick: () -> Unit) {
    val px = with(LocalDensity.current) { (52 * s).dp.roundToPx() }
    val image by produceState<ImageBitmap?>(null, pack, name) { value = withContext(Dispatchers.IO) { c.actions.iconPreview(pack, name, px) } }
    Box(
        Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape((12 * s).dp))
            .background(if (selected) ink.copy(alpha = 0.22f) else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = name.replace('_', ' '); this.selected = selected }
            .padding((5 * s).dp),
    ) {
        image?.let { Image(it, contentDescription = null, modifier = Modifier.matchParentSize()) }
    }
}
