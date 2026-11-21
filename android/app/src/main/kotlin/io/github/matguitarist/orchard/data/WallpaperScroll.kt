package io.github.matguitarist.orchard.data

/**
 * How the wallpaper pans with the Home pages, the way Android launchers report it to WallpaperManager:
 * 0 is the wallpaper's left edge, 1 its right edge, and each page is one equal step.
 */
object WallpaperScroll {
    /** The step between two pages; 0 when there is one page (nothing to pan). */
    fun step(pageCount: Int): Float = if (pageCount <= 1) 0f else 1f / (pageCount - 1)

    /** The offset for a pager [position] (page index plus the fraction swiped). One page stays centered. */
    fun offset(position: Float, pageCount: Int): Float =
        if (pageCount <= 1) 0.5f else (position * step(pageCount)).coerceIn(0f, 1f)

    /**
     * The offset Orchard uses (S-046): centered and still when [pan] is off, as on iOS; otherwise one step per
     * page across [pageCount] pages, the App Library counting as the last.
     */
    fun of(position: Float, pageCount: Int, pan: Boolean): Float = if (pan) offset(position, pageCount) else 0.5f
}
