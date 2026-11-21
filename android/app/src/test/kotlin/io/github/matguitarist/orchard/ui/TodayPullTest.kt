package io.github.matguitarist.orchard.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import org.junit.Assert.assertEquals
import org.junit.Test

/** The pull past the first page that brings in the Today View (S-050). */
class TodayPullTest {
    private class Pull : EdgePull {
        val drags = mutableListOf<Float>()
        override var inProgress = false
        override fun drag(delta: Float) { drags += delta; inProgress = true }
        override fun release(velocity: Float) = Unit
    }

    @Test fun theFingerMovesTheTodayView() {
        val pull = Pull().apply { inProgress = true }
        val effect = RubberBandOverscroll(pull)
        effect.applyToScroll(Offset(40f, 0f), NestedScrollSource.UserInput) { Offset.Zero }
        assertEquals(listOf(40f), pull.drags)
    }

    @Test fun thePagersSettleAfterLettingGoLeavesItAlone() {
        // The pager snapping after the release used to drag it, which stopped its spring half way.
        val pull = Pull().apply { inProgress = true }
        val effect = RubberBandOverscroll(pull)
        val consumed = effect.applyToScroll(Offset(0f, 0f), NestedScrollSource.SideEffect) { it }
        effect.applyToScroll(Offset(-3f, 0f), NestedScrollSource.SideEffect) { it }
        assertEquals(emptyList<Float>(), pull.drags)
        assertEquals(Offset.Zero, consumed)
    }
}
