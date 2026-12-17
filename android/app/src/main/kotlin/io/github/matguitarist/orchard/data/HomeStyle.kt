package io.github.matguitarist.orchard.data

/**
 * Settings › Home Screen Style (S-060): whose Home Screen Orchard dresses up as. Saved with the layout
 * (layout.db version 14) and in exported layouts; anything older is iOS.
 */
enum class HomeStyle(val id: String) {
    Ios("ios"), OneUi("oneui"), Pixel("pixel"), Nothing("nothing");

    companion object {
        fun fromId(id: String?): HomeStyle = entries.firstOrNull { it.id == id } ?: Ios
    }
}
