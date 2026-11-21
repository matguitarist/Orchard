package io.github.matguitarist.orchard.ui

import android.app.ActivityOptions
import android.graphics.Rect
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.data.AppEntry
import io.github.matguitarist.orchard.data.AppsRepository
import io.github.matguitarist.orchard.data.COLUMNS
import io.github.matguitarist.orchard.data.paginate

/**
 * A first, plain Home Screen so the phone stays usable while M1 is built: every app A to Z, 4×6 per page.
 * The measured iOS metrics (S-002), the dock (S-005) and the saved layout (S-003, S-007) replace it.
 */
@Composable
fun HomeScreen(apps: List<AppEntry>, modifier: Modifier = Modifier) {
    val pages = remember(apps) { paginate(apps) }
    val pager = rememberPagerState { pages.size }
    HorizontalPager(pager, modifier.statusBarsPadding().padding(top = 24.dp)) { index ->
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            pages[index].chunked(COLUMNS).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { AppIcon(it, Modifier.weight(1f)) }
                    repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun AppIcon(app: AppEntry, modifier: Modifier) {
    val context = LocalContext.current
    val view = LocalView.current
    val repo = remember { AppsRepository(context.applicationContext) }
    var bounds = remember { Rect() }
    Column(
        modifier
            .onGloballyPositioned { c ->
                val b = c.boundsInWindow()
                bounds = Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
            }
            .clickable {
                val options = ActivityOptions.makeScaleUpAnimation(view, bounds.left, bounds.top, bounds.width(), bounds.height())
                repo.launch(app, bounds, options.toBundle())
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(app.icon, contentDescription = null, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(15.dp)))
        Text(
            app.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = TextStyle(
                color = Color.White, fontSize = 12.sp,
                shadow = Shadow(Color(0x66000000), blurRadius = 4f),
            ),
            modifier = Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp),
        )
    }
}
