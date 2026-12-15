package io.github.matguitarist.orchard.data

/**
 * Widget placement, resizing, stacking, and page reflow rules (S-021 to S-027, S-048).
 * Called through [LayoutPlanner].
 */
internal object WidgetPlanner {
    fun addWidget(layout: HomeLayout, widget: Widget, page: Int): HomeLayout = GridPlanner.onShown(layout) { shown ->
        val key = WidgetKey((shown.widgets.keys.maxOfOrNull { it.id } ?: 0) + 1)
        val with = shown.copy(widgets = shown.widgets + (key to widget))
        (page.coerceIn(0, with.pageCount - 1) until with.pageCount + 1).firstNotNullOf { placeWidget(with, key, it, null) }
    }!!

    fun resizeWidget(layout: HomeLayout, key: WidgetKey, size: WidgetSize): HomeLayout? = GridPlanner.onShown(layout) { l ->
        val widget = l.widgets[key] ?: return@onShown null
        val cell = l.placeOf(key) as? Place.Cell ?: return@onShown null
        if (widget.size == size) return@onShown l
        placeWidget(l.copy(widgets = l.widgets + (key to widget.copy(size = size))), key, cell.page, cell)
    }

    fun stackWidget(layout: HomeLayout, key: WidgetKey, onto: WidgetKey): HomeLayout? {
        if (key == onto) return null
        val dropped = layout.widgets[key] ?: return null
        val target = layout.widgets[onto] ?: return null
        if (dropped.size != target.size || layout.placeOf(onto) !is Place.Cell) return null
        val joined = target.copy(stack = target.stack + dropped.members, shown = target.members.size)
        return LayoutPlanner.remove(layout, key).copy(widgets = layout.widgets - key + (onto to joined))
    }

    fun showInStack(layout: HomeLayout, key: WidgetKey, index: Int): HomeLayout {
        val widget = layout.widgets[key] ?: return layout
        val shown = index.coerceIn(0, widget.stack.size)
        return if (shown == widget.shown) layout else layout.copy(widgets = layout.widgets + (key to widget.copy(shown = shown)))
    }

    fun unstack(layout: HomeLayout, key: WidgetKey): HomeLayout? {
        val widget = layout.widgets[key] ?: return null
        if (widget.stack.isEmpty()) return null
        val page = (layout.placeOf(key) as? Place.Cell)?.page ?: return null
        val members = widget.members
        val out = members[widget.shown.coerceIn(members.indices)]
        val rest = members.filterIndexed { i, _ -> i != widget.shown.coerceIn(members.indices) }
        val left = rest.first().copy(size = widget.size, stack = rest.drop(1), shown = widget.shown.coerceAtMost(rest.size - 1), smartRotate = widget.smartRotate && rest.size > 1)
        return addWidget(layout.copy(widgets = layout.widgets + (key to left)), out.copy(size = widget.size), page)
    }

    fun setSmartRotate(layout: HomeLayout, key: WidgetKey, on: Boolean): HomeLayout {
        val widget = layout.widgets[key] ?: return layout
        return layout.copy(widgets = layout.widgets + (key to widget.copy(smartRotate = on)))
    }

    fun reorderStack(layout: HomeLayout, key: WidgetKey, from: Int, to: Int): HomeLayout {
        val widget = layout.widgets[key] ?: return layout
        val members = widget.members.toMutableList()
        if (from !in members.indices || to !in members.indices || from == to) return layout
        val moved = members.removeAt(from)
        members.add(to, moved)
        val shownMember = widget.front
        val nextShown = members.indexOf(shownMember).coerceAtLeast(0)
        val updated = members.first().copy(stack = members.drop(1), shown = nextShown, smartRotate = widget.smartRotate)
        return layout.copy(widgets = layout.widgets + (key to updated))
    }

    fun removeFromStack(layout: HomeLayout, key: WidgetKey, index: Int): Pair<HomeLayout, Widget?> {
        val widget = layout.widgets[key] ?: return layout to null
        val members = widget.members.toMutableList()
        if (index !in members.indices) return layout to null
        val removed = members.removeAt(index)
        if (members.isEmpty()) return removeWidget(layout, key) to removed
        val nextShown = widget.shown.coerceIn(0, members.lastIndex)
        val updated = members.first().copy(
            stack = members.drop(1),
            shown = if (members.size == 1) 0 else nextShown,
            smartRotate = if (members.size == 1) false else widget.smartRotate,
        )
        return layout.copy(widgets = layout.widgets + (key to updated)) to removed
    }

    fun removeWidget(layout: HomeLayout, key: WidgetKey): HomeLayout =
        LayoutPlanner.remove(layout, key).copy(widgets = layout.widgets - key)

    /**
     * Puts widget [key] on [page] at [anchor] (rounded to an even column, and kept inside the page), or at
     * the first spot it fits when [anchor] is null. Null when it would cover another widget.
     */
    fun placeWidget(layout: HomeLayout, key: WidgetKey, page: Int, anchor: Place.Cell?): HomeLayout? {
        val size = layout.widgets[key]?.size ?: return null
        val g = layout.grid
        val others = covered(layout, page, except = key)
        fun fits(x: Int, y: Int) = x in 0..g.columns - size.columns && y in 0..g.rows - size.rows &&
            cellsOf(g, x, y, size).none { it in others }
        val spot = if (anchor != null) {
            val x = ((anchor.x.coerceIn(0, g.columns - size.columns) + 1) / 2 * 2).coerceAtMost(g.columns - size.columns)
            val y = anchor.y.coerceIn(0, g.rows - size.rows)
            (x to y).takeIf { fits(x, y) } ?: return null
        } else {
            (0 until g.cells).map { it % g.columns to it / g.columns }.firstOrNull { (x, y) -> fits(x, y) } ?: return null
        }
        val placed = layout.copy(
            pageCount = maxOf(layout.pageCount, page + 1),
            items = layout.items.filter { it.key != key } + HomeItem(key, Place.Cell(page, spot.first, spot.second)),
        )
        return reflow(placed, page)
    }

    /**
     * Moves the icons a widget now covers on [page] to the next free cells, keeping their order and every
     * one before them where it is; those that no longer fit start the next page.
     */
    private fun reflow(layout: HomeLayout, page: Int): HomeLayout {
        val g = layout.grid
        val blocked = covered(layout, page)
        val moved = HashMap<ItemKey, Place>()
        val overflow = mutableListOf<HomeItem>()
        var cursor = 0
        for (item in LayoutPlanner.singles(layout.items, page).sortedBy { g.index(it.place as Place.Cell) }) {
            var at = maxOf(g.index(item.place as Place.Cell), cursor)
            while (at < g.cells && at in blocked) at++
            if (at >= g.cells) { overflow += item; continue }
            moved[item.key] = g.cellAt(page, at)
            cursor = at + 1
        }
        var out = layout.copy(items = (layout.items - overflow.toSet()).map { moved[it.key]?.let { p -> it.copy(place = p) } ?: it })
        for (item in overflow.asReversed()) out = LayoutPlanner.insert(out, item.key, Place.Cell(page + 1, 0, 0))
        return out
    }

    /** The cells, as indexes, that [layout]'s widgets cover on [page], leaving out [except]. */
    fun covered(layout: HomeLayout, page: Int, except: WidgetKey? = null): Set<Int> = buildSet {
        for (item in layout.items) {
            val key = item.key as? WidgetKey ?: continue
            val cell = item.place as? Place.Cell ?: continue
            if (key == except || cell.page != page) continue
            val size = layout.widgets[key]?.size ?: continue
            addAll(cellsOf(layout.grid, cell.x, cell.y, size))
        }
    }

    private fun cellsOf(g: Grid, x: Int, y: Int, size: WidgetSize): List<Int> =
        (0 until size.rows).flatMap { dy -> (0 until size.columns).map { dx -> (y + dy) * g.columns + x + dx } }
}
