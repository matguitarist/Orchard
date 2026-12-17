package io.github.matguitarist.orchard.ui

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.ui.theme.HomeMetrics
import io.github.matguitarist.orchard.ui.theme.Platter
import io.github.matguitarist.orchard.ui.theme.Surface
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Pixel's date over the first page (S-065): today, in the phone's language, read again each time Orchard comes back. */
@Composable
fun Glance(metrics: HomeMetrics, modifier: Modifier = Modifier) {
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { today = LocalDate.now() }
    val locale = Locale.getDefault()
    val text = remember(today, locale) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEMMMd"), locale).format(today)
            .replaceFirstChar { it.titlecase(locale) }
    }
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        Text(
            text,
            maxLines = 1,
            style = TextStyle(
                color = Color.White,
                fontSize = (17f * metrics.scale / LocalDensity.current.fontScale).sp,
                fontWeight = FontWeight.SemiBold,
                shadow = Shadow(Color(0x59000000), blurRadius = 4f),
            ),
        )
    }
}

/** Pixel's search bar under the dock (S-065): a capsule in the wallpaper's colors that opens Search. */
@Composable
fun HomeSearchBar(look: GlassLook, metrics: HomeMetrics, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.apps_search)
    val ink = if (look.dark) Color.White.copy(alpha = 0.75f) else Color(0xFF1C1B1F).copy(alpha = 0.7f)
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .fillMaxWidth()
            .height(metrics.searchBarHeight)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.CenterStart,
    ) {
        Platter(Surface.SearchField, look.wallpaper, look.wallpaperX, look.frosted, look.dark, shape, metrics.glassBlur, Modifier.matchParentSize())
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Start) {
            MagnifierGlyph(ink, Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, maxLines = 1, style = TextStyle(color = ink, fontSize = (16f * metrics.scale / LocalDensity.current.fontScale).sp))
        }
    }
}
