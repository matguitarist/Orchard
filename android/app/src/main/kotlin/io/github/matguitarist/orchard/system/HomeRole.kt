package io.github.matguitarist.orchard.system

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent

/** Becoming the Home app through the system role dialog (S-001). */
object HomeRole {
    fun isHeld(context: Context): Boolean {
        val roles = context.getSystemService(RoleManager::class.java) ?: return false
        return roles.isRoleAvailable(RoleManager.ROLE_HOME) && roles.isRoleHeld(RoleManager.ROLE_HOME)
    }

    /** The system dialog, or null when the role can't be asked for (then Settings › Default apps is the way). */
    fun requestIntent(context: Context): Intent? {
        val roles = context.getSystemService(RoleManager::class.java) ?: return null
        if (!roles.isRoleAvailable(RoleManager.ROLE_HOME)) return null
        return roles.createRequestRoleIntent(RoleManager.ROLE_HOME)
    }
}
