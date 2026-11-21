package io.github.matguitarist.orchard.data

/** An app in one profile, as notifications name it: a package and its user's serial. */
data class BadgeKey(val packageName: String, val userSerial: Long)

val AppKey.badgeKey: BadgeKey get() = BadgeKey(component.substringBefore('/'), userSerial)

/** What a badge needs to know about one posted notification (S-041). */
data class BadgeNote(
    val packageName: String,
    val userSerial: Long,
    /** The count the app set on it (Notification.number), or 0. */
    val number: Int,
    /** False when the app's channel, or the phone, has notification dots off. */
    val canShowBadge: Boolean = true,
    val groupSummary: Boolean = false,
    /** Music, navigation, a running service: not something waiting to be read. */
    val ongoing: Boolean = false,
)

object Badges {
    /** The red count of each app: its notifications, or the numbers they carry; summaries and ongoing ones don't count. */
    fun count(notes: List<BadgeNote>): Map<BadgeKey, Int> {
        val counts = HashMap<BadgeKey, Int>()
        for (n in notes) {
            if (!n.canShowBadge || n.groupSummary || n.ongoing) continue
            val key = BadgeKey(n.packageName, n.userSerial)
            counts[key] = (counts[key] ?: 0) + n.number.coerceAtLeast(1)
        }
        return counts
    }

    /** A folder's badge: the sum of its apps' (iOS). */
    fun folder(apps: List<AppKey>, counts: Map<BadgeKey, Int>): Int = apps.sumOf { counts[it.badgeKey] ?: 0 }
}
