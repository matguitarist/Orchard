package io.github.matguitarist.orchard.ui

import io.github.matguitarist.orchard.ui.theme.ThemeMotion
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * How far the Today View (S-050) has come in over the first page: 0 hidden, 1 in. A pull past the first page
 * and a swipe on the view itself move it; letting go settles it in or out with a spring.
 */
class TodayReveal(private val scope: CoroutineScope, private val motion: () -> ThemeMotion = { ThemeMotion.Ios }) : EdgePull {
    var share by mutableFloatStateOf(0f)
        private set
    var width = 1f
    var editing by mutableStateOf(false)
    private var settle: Job? = null

    /** Derived, so composition that asks only recomposes when the view comes or goes, not on every frame of the slide. */
    private val open = derivedStateOf { share > 0f }
    val isOpen get() = open.value
    override val inProgress get() = share > 0f

    override fun drag(delta: Float) {
        if (delta == 0f) return
        settle?.cancel()
        share = (share + delta / width).coerceIn(0f, 1f)
    }

    override fun release(velocity: Float) {
        val fling = velocity / width
        to(if (fling > 0.8f || (fling > -0.8f && share > 0.4f)) 1f else 0f)
    }

    fun close() = to(0f)

    private fun to(target: Float) {
        settle?.cancel()
        if (target == 0f) editing = false
        settle = scope.launch { animate(share, target, animationSpec = motion().todaySettle.spec()) { v, _ -> share = v } }
    }
}
