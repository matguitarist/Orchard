package io.github.matguitarist.orchard.data

/** The hands of the Clock widget's dial (S-025), in degrees clockwise from 12. */
data class ClockHands(val hour: Float, val minute: Float, val second: Float) {
    companion object {
        /** The hands at [hour] (0–23), [minute] and [second]; the hour and minute hands move between marks. */
        fun at(hour: Int, minute: Int, second: Int): ClockHands = ClockHands(
            hour = ((hour % 12) * 30f + minute * 0.5f + second / 120f),
            minute = minute * 6f + second * 0.1f,
            second = second * 6f,
        )
    }
}
