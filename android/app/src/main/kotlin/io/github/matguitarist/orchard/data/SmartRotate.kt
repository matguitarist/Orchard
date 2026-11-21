package io.github.matguitarist.orchard.data

/**
 * Smart Rotate (S-048): which widget a stack shows when Orchard comes back. The Calendar when an event starts
 * within the hour; otherwise the widget of the app opened last, if that was in the last two hours; otherwise
 * the stack stays as it is.
 */
object SmartRotate {
    const val EVENT_SOON_MS = 60 * 60 * 1000L
    const val RECENT_APP_MS = 2 * 60 * 60 * 1000L

    /**
     * The index of [stack]'s member to show, or null to leave it. [nextEventStart]: the start of today's next
     * timed event, if any. [lastOpened]: when each app (by package) was last opened from Orchard.
     */
    fun pick(stack: Widget, nextEventStart: Long?, lastOpened: Map<String, Long>, now: Long): Int? {
        if (!stack.smartRotate || stack.stack.isEmpty()) return null
        val members = stack.members
        if (nextEventStart != null && nextEventStart > now && nextEventStart - now <= EVENT_SOON_MS) {
            members.indexOfFirst { it.builtIn == BuiltInWidget.Calendar }.takeIf { it >= 0 }?.let { return it }
        }
        return members.withIndex()
            .mapNotNull { (i, m) -> m.packageName?.let { lastOpened[it] }?.takeIf { now - it in 0..RECENT_APP_MS }?.let { i to it } }
            .maxByOrNull { it.second }?.first
    }

    /** Every stack with Smart Rotate on, turned as [pick] says. */
    fun apply(layout: HomeLayout, nextEventStart: Long?, lastOpened: Map<String, Long>, now: Long): HomeLayout {
        var out = layout
        for ((key, widget) in layout.widgets) {
            val index = pick(widget, nextEventStart, lastOpened, now) ?: continue
            out = LayoutPlanner.showInStack(out, key, index)
        }
        return out
    }

    /** When each package was last opened, from Orchard's launch log. */
    fun lastOpened(launches: Map<AppKey, LaunchStats>): Map<String, Long> =
        launches.entries.groupBy({ it.key.packageName }, { it.value.last }).mapValues { (_, v) -> v.max() }
}
