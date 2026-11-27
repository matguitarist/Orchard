package io.github.matguitarist.orchard.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import io.github.matguitarist.orchard.ui.theme.LocalLargeIcons

/**
 * The icons above the pages while they move: the one being dragged, with the apps carried along (S-057), and
 * the ones flying to where they were dropped. [columnInset] (px) turns an icon's image position into its cell's.
 */
@Composable
internal fun FlyingIcons(c: HomeController, look: GlassLook, metrics: HomeMetrics, largeIcons: Boolean, columnInset: Float) {
    // The item being dragged, or flying to where it was dropped: a little larger, without its label.
    // Apps tapped with another finger ride along under it, with the count on top (S-057).
    c.drag?.let { d ->
        CompositionLocalProvider(LocalLargeIcons provides largeIcons) {
            for (i in d.extras.indices.reversed()) {
                val j = d.extras[i]
                key(j.key) {
                    ItemIcon(
                        c, j.key, look, metrics, showLabel = false, moves = null,
                        modifier = Modifier
                            .offset { (lerp(j.from, c.stackSpot(d, i), j.progress.value) - Offset(columnInset, 0f)).round() }
                            .graphicsLayer { val s = 1f + 0.1f * j.progress.value; scaleX = s; scaleY = s },
                    )
                }
            }
            ItemIcon(
                c, d.key, look, metrics, showLabel = false, moves = null,
                modifier = Modifier
                    .offset { (d.finger - d.grab - Offset(columnInset, 0f)).round() }
                    .graphicsLayer { scaleX = 1.1f; scaleY = 1.1f },
            )
            if (d.extras.isNotEmpty()) {
                // Centered on the dragged icon's top-right corner, as the notification badge sits.
                val box = metrics.notificationBadge * 4
                Box(
                    Modifier
                        .offset { (d.finger - d.grab).round() + IntOffset((metrics.iconSize * 1.05f - box / 2).roundToPx(), (-metrics.iconSize * 0.05f - box / 2).roundToPx()) }
                        .size(box),
                    contentAlignment = Alignment.Center,
                ) { NotificationBadge(d.extras.size + 1, metrics) }
            }
        }
    }
    c.landing.forEach { s ->
        key(s.key) {
            CompositionLocalProvider(LocalLargeIcons provides largeIcons) {
                ItemIcon(
                    c, s.key, look, metrics, showLabel = false, moves = null,
                    modifier = Modifier.offset { (s.position.value - Offset(columnInset, 0f)).round() },
                )
            }
        }
    }
    c.settling?.let { s ->
        CompositionLocalProvider(LocalLargeIcons provides largeIcons) {
            ItemIcon(
                c, s.key, look, metrics, showLabel = false, moves = null,
                modifier = Modifier.offset { (s.position.value - Offset(columnInset, 0f)).round() },
            )
        }
    }
}

/** Edit mode's Edit and Done, beside the page dots and as high, each centered under the dock's outer column. */
@Composable
internal fun BoxScope.EditModeButtons(c: HomeController, look: GlassLook, metrics: HomeMetrics, onDone: () -> Unit) {
    // Beside the page dots and as high, each centered under the dock's outer column, whatever its text's width.
    val bottom = metrics.pillBottom + metrics.dotsHeight / 2 - 24.dp
    val column = Modifier.padding(bottom = bottom).width(metrics.editButtonCenter * 2)
    Box(Modifier.align(Alignment.BottomStart).then(column), contentAlignment = Alignment.Center) {
        GlassCapsuleButton(stringResource(R.string.edit), look, metrics, onClick = { c.editMenu = true }, height = metrics.dotsHeight)
    }
    Box(Modifier.align(Alignment.BottomEnd).then(column), contentAlignment = Alignment.Center) {
        GlassCapsuleButton(stringResource(R.string.done), look, metrics, onClick = onDone, bold = true, height = metrics.dotsHeight)
    }
}
