package io.github.matguitarist.orchard.data

/** The Today View (S-050): a column of widgets left of the first page, kept apart from the pages. */
object Today {
    /** What the gallery's Add passes as the page when it adds to the Today View. */
    const val PAGE = -2

    /** The first time: Orchard's Clock and Calendar, Medium. */
    val DEFAULT: List<Widget> = listOf(BuiltInWidget.Clock.widget(WidgetSize.Medium), BuiltInWidget.Calendar.widget(WidgetSize.Medium))

    fun widgets(layout: HomeLayout): List<Widget> = layout.today ?: DEFAULT

    /** [widget] at the top, as the gallery adds one on iOS. */
    fun add(layout: HomeLayout, widget: Widget): HomeLayout = layout.copy(today = listOf(widget) + widgets(layout))

    /** The widget at [index] taken out; its host id is for the caller to give back. */
    fun remove(layout: HomeLayout, index: Int): Pair<HomeLayout, Widget?> {
        val list = widgets(layout)
        val gone = list.getOrNull(index) ?: return layout to null
        return layout.copy(today = list.filterIndexed { i, _ -> i != index }) to gone
    }

    /** The widget at [from] moved to [to]. */
    fun move(layout: HomeLayout, from: Int, to: Int): HomeLayout {
        val list = widgets(layout).toMutableList()
        if (from !in list.indices) return layout
        val w = list.removeAt(from)
        list.add(to.coerceIn(0, list.size), w)
        return layout.copy(today = list)
    }

    /** Groups adjacent Small widgets into side-by-side pairs, as on iOS. */
    fun rows(widgets: List<Widget>): List<List<IndexedValue<Widget>>> = buildList {
        var i = 0
        while (i < widgets.size) {
            val current = IndexedValue(i, widgets[i])
            if (current.value.size == WidgetSize.Small && i + 1 < widgets.size && widgets[i + 1].size == WidgetSize.Small) {
                add(listOf(current, IndexedValue(i + 1, widgets[i + 1])))
                i += 2
            } else {
                add(listOf(current))
                i += 1
            }
        }
    }
}
