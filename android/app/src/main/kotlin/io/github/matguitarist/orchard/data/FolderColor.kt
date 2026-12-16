package io.github.matguitarist.orchard.data

/**
 * A folder's color (S-062), chosen in One UI's open folder. Kept with the folder (layout.db version 15) and in
 * exported layouts; iOS draws folders in glass and ignores it. Null is the plain frosted folder.
 */
enum class FolderColor(val id: String, val argb: Long) {
    Red("red", 0xFFE5534B), Orange("orange", 0xFFF08A24), Yellow("yellow", 0xFFE8B923), Green("green", 0xFF3FB950),
    Blue("blue", 0xFF3B82F6), Purple("purple", 0xFF8B5CF6), Pink("pink", 0xFFEC4899);

    companion object {
        fun fromId(id: String?): FolderColor? = entries.firstOrNull { it.id == id }
    }
}
