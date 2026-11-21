package io.github.matguitarist.orchard.system

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log

/**
 * Opens the notification shade, as a swipe down on a page does on iOS and the Pixel Launcher (S-010).
 * StatusBarManager.expandNotificationsPanel is hidden API, reached by reflection, and needs
 * EXPAND_STATUS_BAR (a normal permission, in the manifest). Launchers have used it since Android 4.
 */
object NotificationShade {
    @SuppressLint("WrongConstant")
    fun expand(context: Context): Boolean = try {
        val manager = context.getSystemService("statusbar")
        manager!!.javaClass.getMethod("expandNotificationsPanel").invoke(manager)
        true
    } catch (e: Exception) {
        // Should a future Android close this door, the top-edge swipe still opens the shade.
        Log.w(TAG, "Couldn't open the notification shade; swipe down from the top edge instead", e)
        false
    }

    private const val TAG = "Orchard.Shade"
}
