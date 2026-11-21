package io.github.matguitarist.orchard.data

/** Which of the phone's profiles an app lives in (S-042). */
enum class Profile { Personal, Work, Private }

/** A work profile or a private space, and whether it's paused or locked now (its apps unreadable). */
data class ProfileState(val kind: Profile, val serial: Long, val locked: Boolean)

/** The phone's profiles as Orchard last read them: the personal one, and the work profile and private space. */
data class Profiles(val others: List<ProfileState> = emptyList(), val personalSerial: Long = 0) {
    /** The kind of the profile with [serial]; personal when it's none of the others. */
    fun kindOf(serial: Long): Profile = others.firstOrNull { it.serial == serial }?.kind ?: Profile.Personal

    /** Any profile of [kind], locked or not, for pausing or locking it. */
    fun serialOf(kind: Profile): Long? = if (kind == Profile.Personal) personalSerial else others.firstOrNull { it.kind == kind }?.serial

    /**
     * Where an imported layout's apps go (S-044): the personal profile, the work profile while it's on, and
     * never the private space, whose apps stay off the pages.
     */
    fun importSerialOf(kind: Profile): Long? = when (kind) {
        Profile.Personal -> personalSerial
        Profile.Work -> others.firstOrNull { it.kind == Profile.Work && !it.locked }?.serial
        Profile.Private -> null
    }
}
