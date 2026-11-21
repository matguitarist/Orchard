package io.github.matguitarist.orchard.data

/**
 * An icon pack's appfilter (S-030): which drawable replaces which app, and the frame for the apps it doesn't
 * cover (iconback under the icon, iconmask cut out of it, iconupon over it, the icon scaled by scale).
 */
data class AppFilter(
    val items: Map<String, String> = emptyMap(),
    val backs: List<String> = emptyList(),
    val masks: List<String> = emptyList(),
    val upons: List<String> = emptyList(),
    val scale: Float = 1f,
) {
    /** The pack's drawable for [component] ("pkg/cls"): the exact activity, else any of the same app. */
    fun drawableFor(component: String): String? {
        items[component]?.let { return it }
        val pkg = component.substringBefore('/')
        return items.entries.firstOrNull { it.key.substringBefore('/') == pkg }?.value
    }

    /** One of the pack's frames, picked by the app so it stays the same: null when the pack has none. */
    fun frameFor(component: String): Frame? {
        if (backs.isEmpty() && masks.isEmpty() && upons.isEmpty()) return null
        val n = component.hashCode().let { if (it == Int.MIN_VALUE) 0 else kotlin.math.abs(it) }
        return Frame(backs.getOrNull(n % maxOf(1, backs.size)), masks.firstOrNull(), upons.firstOrNull(), scale)
    }

    data class Frame(val back: String?, val mask: String?, val upon: String?, val scale: Float)

    companion object {
        /** Builds the filter from tags and their attributes, as a compiled res/xml or a text file gives them. */
        fun from(tags: Sequence<Pair<String, Map<String, String>>>): AppFilter {
            val items = LinkedHashMap<String, String>()
            val backs = mutableListOf<String>(); val masks = mutableListOf<String>(); val upons = mutableListOf<String>()
            var scale = 1f
            for ((tag, attrs) in tags) when (tag) {
                "item" -> {
                    val component = attrs["component"]?.let(::componentOf) ?: continue
                    val drawable = attrs["drawable"]?.takeIf { it.isNotBlank() } ?: continue
                    items.putIfAbsent(component, drawable)
                }
                "iconback" -> backs += attrs.imgs()
                "iconmask" -> masks += attrs.imgs()
                "iconupon" -> upons += attrs.imgs()
                "scale" -> attrs["factor"]?.toFloatOrNull()?.takeIf { it in 0.1f..2f }?.let { scale = it }
            }
            return AppFilter(items, backs, masks, upons, scale)
        }

        /** Reads appfilter.xml as text (res/raw or assets). */
        fun parse(text: String): AppFilter = from(
            TAG.findAll(text).map { m -> m.groupValues[1] to ATTR.findAll(m.groupValues[2]).associate { it.groupValues[1] to it.groupValues[2] } },
        )

        /** "ComponentInfo{pkg/cls}" as "pkg/fully.qualified.Cls"; null when it isn't one. */
        fun componentOf(value: String): String? {
            val inner = value.trim().removePrefix("ComponentInfo{").removeSuffix("}")
            val pkg = inner.substringBefore('/', "").trim()
            val cls = inner.substringAfter('/', "").trim()
            if (pkg.isEmpty() || cls.isEmpty()) return null
            return "$pkg/" + if (cls.startsWith('.')) pkg + cls else cls
        }

        private fun Map<String, String>.imgs() = entries.filter { it.key.startsWith("img") }.sortedBy { it.key }.map { it.value }.filter { it.isNotBlank() }
        private val TAG = Regex("""<\s*(\w+)\b([^>]*)/?>""")
        private val ATTR = Regex("""(\w+)\s*=\s*"([^"]*)"""")
    }
}

/** What the pack does to the apps it doesn't cover (S-030): frame them as its own, or keep their icon on the shape. */
enum class PackFallback(val id: String) {
    PackFrame("frame"), OwnIcon("own");

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: PackFrame
    }
}
