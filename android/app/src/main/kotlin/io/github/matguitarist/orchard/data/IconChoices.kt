package io.github.matguitarist.orchard.data

import android.content.Context

/** One app's own icon choice (S-031): a drawable of an icon pack. */
data class IconChoice(val pack: String, val drawable: String)

/** Where an app's icon comes from, once the owner's choices and the pack are weighed. */
sealed interface IconSource {
    /** The owner chose this drawable for this app: it beats the pack, whatever pack is on. */
    data class Chosen(val choice: IconChoice) : IconSource
    /** The pack Customize picked, or its fallback. */
    data class FromPack(val pack: String) : IconSource
    /** The app's own icon, in the shape. */
    data object Own : IconSource

    companion object {
        fun of(component: String, style: IconStyle, choices: Map<String, IconChoice>): IconSource =
            choices[component]?.let(::Chosen) ?: style.pack?.let(::FromPack) ?: Own
    }
}

/**
 * The icons the owner chose app by app (S-031), by component ("pkg/cls"), in every profile. Kept apart from
 * IconStyle so choosing another pack, or none, leaves them.
 */
class IconChoices(context: Context) {
    private val prefs = context.getSharedPreferences("icons", Context.MODE_PRIVATE)

    fun read(): Map<String, IconChoice> = decode(prefs.all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap())

    /** null goes back to the app's own icon, or the pack's. */
    fun choose(component: String, choice: IconChoice?) {
        prefs.edit().apply { if (choice == null) remove(component) else putString(component, encode(choice)) }.apply()
    }

    /** Replaces every saved per-app icon choice (used when restoring a layout backup). */
    fun replaceAll(choices: Map<String, IconChoice>) {
        prefs.edit().apply {
            clear()
            choices.forEach { (component, choice) -> putString(component, encode(choice)) }
        }.apply()
    }

    companion object {
        fun encode(choice: IconChoice) = "${choice.pack}|${choice.drawable}"

        /** "pack|drawable"; anything else is skipped. */
        fun decode(stored: Map<String, String>): Map<String, IconChoice> = stored.mapNotNull { (component, value) ->
            val pack = value.substringBefore('|', "")
            val drawable = value.substringAfter('|', "")
            if (pack.isEmpty() || drawable.isEmpty()) null else component to IconChoice(pack, drawable)
        }.toMap()
    }
}
