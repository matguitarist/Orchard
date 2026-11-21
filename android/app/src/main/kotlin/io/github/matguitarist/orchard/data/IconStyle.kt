package io.github.matguitarist.orchard.data

/**
 * The mask on every icon (S-028), as corner radii in fractions of the icon's size, top-left first and clockwise.
 * [continuous] corners ease in like iOS's (the curve starts 1.528 radii from the corner); the others are arcs.
 */
enum class IconShape(val id: String, val corners: List<Float>, val continuous: Boolean) {
    /** iOS's: radius 0.2237 of the size, measured on the reference (docs/METRICS.md). */
    Squircle("squircle", List(4) { 0.2237f }, continuous = true),
    Circle("circle", List(4) { 0.5f }, continuous = false),
    RoundedSquare("rounded", List(4) { 0.16f }, continuous = false),
    /** Round but for the bottom-right corner, as Android's own teardrop. */
    Teardrop("teardrop", listOf(0.5f, 0.5f, 0.16f, 0.5f), continuous = false),
    ;

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: Squircle
    }
}

/** How icons are colored (S-032), as iOS's Customize names them. */
enum class IconLook(val id: String) {
    Default("default"), Dark("dark"), Clear("clear"), Tinted("tinted");

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: Default
    }
}

/** Light or dark icons, or following the phone (S-032). */
enum class IconAppearance(val id: String) {
    Light("light"), Dark("dark"), Auto("auto");

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: Light
    }
}

/** Small icons with names, or Large ones without (S-034), as iOS. */
enum class IconSize(val id: String) {
    Small("small"), Large("large");

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: Small
    }
}

/** How every icon is drawn: the settings Customize sets (M4). */
data class IconStyle(
    val shape: IconShape = IconShape.Squircle,
    /** The icon pack's package (S-030), or null for the apps' own icons. */
    val pack: String? = null,
    val packFallback: PackFallback = PackFallback.PackFrame,
    val look: IconLook = IconLook.Default,
    /** Light until the owner chooses, so icons look as before. */
    val appearance: IconAppearance = IconAppearance.Light,
    /** Tinted's color, opaque ARGB (S-033 sets it). */
    val tint: Int = DEFAULT_TINT,
    val size: IconSize = IconSize.Small,
) {
    /** The size icons are drawn at, in dp: Large's are scaled up on screen, so they are drawn larger to stay sharp. */
    val renderDp: Int get() = if (size == IconSize.Large) 80 else 64

    /** Whether icons draw their dark variant, [systemDark] being the phone's dark theme. The Dark look always does. */
    fun darkIcons(systemDark: Boolean) = look == IconLook.Dark || when (appearance) {
        IconAppearance.Light -> false
        IconAppearance.Dark -> true
        IconAppearance.Auto -> systemDark
    }

    companion object {
        const val DEFAULT_TINT = 0xFF6FA8FF.toInt()
    }
}
