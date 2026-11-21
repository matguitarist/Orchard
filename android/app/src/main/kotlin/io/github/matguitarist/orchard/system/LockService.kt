package io.github.matguitarist.orchard.system

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager

/**
 * Double-tap to lock, as on the Pixel Launcher. Only an accessibility service can lock the screen the way the
 * power button does (fingerprint and face unlock still work after); device admin's lockNow asks for the PIN.
 * It reads no events and no window content: the owner turns it on in Android's Accessibility settings.
 */
class LockService : AccessibilityService() {
    override fun onServiceConnected() {
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile private var instance: LockService? = null

        /** Locks the phone; false when the service is off. */
        fun lock(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) == true

        private fun component(context: Context) = ComponentName(context, LockService::class.java)

        fun isOn(context: Context): Boolean {
            val mine = component(context)
            return context.getSystemService(AccessibilityManager::class.java)
                .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .any { it.resolveInfo.serviceInfo.let { s -> s.packageName == mine.packageName && s.name == mine.className } }
        }

        /**
         * Android's Accessibility list, where Orchard's switch is. Its page of Orchard alone needs a permission
         * only the system holds (Android 17 throws a SecurityException).
         */
        fun settingsIntent(): Intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    }
}
