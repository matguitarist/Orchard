package io.github.matguitarist.orchard.ui

import io.github.matguitarist.orchard.ui.theme.ThemeMotion
import androidx.compose.animation.core.animate
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs
import kotlin.math.sign

/**
 * iOS's rubber band for a horizontal pager: pulling past the first or last page moves the pages less and
 * less, and letting go springs them back. Replaces Android's stretch.
 */
class RubberBandOverscroll(
    private val start: EdgePull? = null,
    /** The theme's motion, read when a pull lets go (S-059). */
    private val motion: () -> ThemeMotion = { ThemeMotion.Ios },
) : OverscrollEffect {
    /** How far the finger went past the edge, before resistance. Positive pulls from the left edge. */
    private var pull by mutableFloatStateOf(0f)
    private var width = 1f

    /** How far the pages are drawn off their place. */
    val offset: Float get() = rubberBand(pull, width)

    override val isInProgress: Boolean get() = pull != 0f

    override fun applyToScroll(delta: Offset, source: NestedScrollSource, performScroll: (Offset) -> Offset): Offset {
        // While the Today View is coming in (S-050), the finger moves it and the pages stay.
        // The pager's own moves after a fling (SideEffect) are eaten: they used to stop its settle half way.
        if (start != null && start.inProgress) {
            if (source == NestedScrollSource.UserInput) start.drag(delta.x)
            return delta
        }
        // Moving back toward the edge undoes the pull before the pages scroll again.
        var relaxed = 0f
        if (pull != 0f && sign(delta.x) == -sign(pull)) {
            val next = if (abs(delta.x) >= abs(pull)) 0f else pull + delta.x
            relaxed = next - pull
            pull = next
        }
        val rest = Offset(delta.x - relaxed, delta.y)
        val scrolled = performScroll(rest)
        val leftOver = rest.x - scrolled.x
        // Pulling right past the first page brings in the Today View instead of the rubber band.
        if (start != null && pull == 0f && leftOver > 0.5f && source == NestedScrollSource.UserInput) {
            start.drag(leftOver)
            return Offset(relaxed + scrolled.x + leftOver, scrolled.y)
        }
        val pulled = if (source == NestedScrollSource.UserInput && abs(leftOver) > 0.5f) leftOver else 0f
        pull += pulled
        return Offset(relaxed + scrolled.x + pulled, scrolled.y)
    }

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        if (start != null && start.inProgress) {
            start.release(velocity.x)
            performFling(Velocity.Zero)
            return
        }
        if (pull == 0f) {
            performFling(velocity)
            return
        }
        animate(pull, 0f, animationSpec = motion().rubberBand.spec()) { value, _ -> pull = value }
        performFling(Velocity.Zero)
    }

    override val node: DelegatableNode = object : Modifier.Node(), DrawModifierNode, LayoutAwareModifierNode {
        override fun ContentDrawScope.draw() {
            val dx = offset
            if (dx == 0f) drawContent() else translate(left = dx) { this@draw.drawContent() }
        }

        override fun onRemeasured(size: IntSize) {
            width = size.width.toFloat().coerceAtLeast(1f)
        }
    }
}

/** What a pull past the pages' first edge drives instead of the rubber band: the Today View (S-050). */
interface EdgePull {
    /** Partly or fully in: the finger's moves are its. */
    val inProgress: Boolean
    fun drag(delta: Float)
    fun release(velocity: Float)
}

/** UIScrollView's rubber band: (1 − 1 ÷ (x × c ÷ d + 1)) × d, with c = 0.55 and d the page width. */
fun rubberBand(pull: Float, dimension: Float, c: Float = 0.55f): Float =
    sign(pull) * (1f - 1f / (abs(pull) * c / dimension + 1f)) * dimension
