package io.github.matguitarist.orchard.system

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.UserManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import io.github.matguitarist.orchard.data.BadgeKey
import io.github.matguitarist.orchard.data.BadgeNote
import io.github.matguitarist.orchard.data.Badges
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Counts each app's notifications for the red badges (S-041). Android binds it once the owner allows
 * notification access; Orchard reads only who posted and how many, never the text.
 */
class BadgeListener : NotificationListenerService() {
    private val users by lazy { getSystemService(UserManager::class.java) }

    override fun onListenerConnected() = publish()

    override fun onListenerDisconnected() {
        counts.value = emptyMap()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?, rankingMap: RankingMap?) = publish()
    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?) = publish()
    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) = publish()

    private fun publish() {
        val active = try {
            activeNotifications ?: return
        } catch (e: SecurityException) {
            Log.w(TAG, "not connected", e)
            return
        }
        val rankings = currentRanking
        val ranking = Ranking()
        val notes = active.map { sbn ->
            val shows = rankings?.getRanking(sbn.key, ranking) != true || ranking.canShowBadge()
            BadgeNote(
                packageName = sbn.packageName,
                userSerial = users.getSerialNumberForUser(sbn.user),
                number = sbn.notification.number,
                canShowBadge = shows,
                groupSummary = sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0,
                ongoing = sbn.isOngoing,
            )
        }
        counts.value = Badges.count(notes)
    }

    companion object {
        private const val TAG = "Orchard.Badges"
        private val counts = MutableStateFlow<Map<BadgeKey, Int>>(emptyMap())
        /** Each app's count; empty while access is off. */
        val badges: StateFlow<Map<BadgeKey, Int>> = counts.asStateFlow()

        private fun component(context: Context) = ComponentName(context, BadgeListener::class.java)

        fun hasAccess(context: Context): Boolean =
            context.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(component(context))

        /** Android's switch for Orchard's notification access. */
        fun accessIntent(context: Context): Intent =
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component(context).flattenToString())
    }
}
