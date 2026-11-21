package io.github.matguitarist.orchard.system

import android.content.ComponentName
import android.content.Intent
import android.graphics.RectF
import android.os.Bundle
import android.os.Message
import android.os.RemoteException
import android.os.UserHandle
import android.util.Log
import android.view.SurfaceControl

/**
 * Swipe home into the icon (S-009). With gesture navigation, Android 17 adds a "gesture_nav_contract_v1"
 * bundle to the Home intent when the user swipes up from an app: which app, and a callback. The launcher
 * answers with where that app's icon is on screen, and the system shrinks the app's window onto it.
 * The keys are the ones Launcher3's GestureNavContract uses.
 */
class GestureNavContract(val component: ComponentName, val user: UserHandle, private val reply: Message) {

    /** Answers with the icon's bounds in screen pixels. Not answering lets the system use its own animation. */
    fun sendEndPosition(position: RectF) {
        val result = Bundle().apply {
            putParcelable(EXTRA_ICON_POSITION, position)
            putParcelable(EXTRA_ICON_SURFACE, null as SurfaceControl?)
        }
        Log.d(TAG, "Icon of ${component.shortClassName} at $position")
        val message = Message.obtain()
        message.copyFrom(reply)
        message.data = result
        try {
            reply.replyTo.send(message)
        } catch (e: RemoteException) {
            Log.w(TAG, "The system's swipe home ended before Orchard answered", e)
        }
    }

    companion object {
        private const val TAG = "Orchard.Gesture"
        private const val EXTRA_GESTURE_CONTRACT = "gesture_nav_contract_v1"
        private const val EXTRA_ICON_POSITION = "gesture_nav_contract_icon_position"
        private const val EXTRA_ICON_SURFACE = "gesture_nav_contract_surface_control"
        private const val EXTRA_REMOTE_CALLBACK = "android.intent.extra.REMOTE_CALLBACK"

        /** Reads and removes the contract from a Home intent; null when it has none. */
        fun from(intent: Intent): GestureNavContract? {
            val extras = intent.getBundleExtra(EXTRA_GESTURE_CONTRACT) ?: return null
            intent.removeExtra(EXTRA_GESTURE_CONTRACT)
            val component = extras.getParcelable(Intent.EXTRA_COMPONENT_NAME, ComponentName::class.java)
            val user = extras.getParcelable(Intent.EXTRA_USER, UserHandle::class.java)
            val callback = extras.getParcelable(EXTRA_REMOTE_CALLBACK, Message::class.java)
            if (component == null || user == null || callback?.replyTo == null) return null
            return GestureNavContract(component, user, callback)
        }
    }
}
