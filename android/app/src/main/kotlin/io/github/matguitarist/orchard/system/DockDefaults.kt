package io.github.matguitarist.orchard.system

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Telephony
import android.telecom.TelecomManager

/**
 * The apps the Pixel Launcher puts in its dock: the default phone, messages, browser and camera apps,
 * in that order. Orchard can't read the Pixel Launcher's own database, so it asks Android for the same
 * defaults the Pixel Launcher's dock is built from.
 */
object DockDefaults {
    fun packages(context: Context): List<String> {
        val pm = context.packageManager
        return listOfNotNull(
            context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage,
            Telephony.Sms.getDefaultSmsPackage(context),
            resolve(pm, Intent(Intent.ACTION_VIEW, Uri.parse("https://")).addCategory(Intent.CATEGORY_BROWSABLE))
                ?: resolve(pm, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)),
            resolve(pm, Intent(MediaStore.ACTION_IMAGE_CAPTURE))
                ?: resolve(pm, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
        )
    }

    /**
     * The app that opens [intent] without asking. When Android would show its chooser instead, the one
     * system app that handles it (as Launcher3 does), or null when there are several or none.
     */
    private fun resolve(pm: PackageManager, intent: Intent): String? {
        pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
            ?.takeIf { it != "android" }
            ?.let { return it }
        return pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            .map { it.activityInfo.applicationInfo }
            .filter { it.flags and ApplicationInfo.FLAG_SYSTEM != 0 }
            .map { it.packageName }
            .distinct()
            .singleOrNull()
    }
}
