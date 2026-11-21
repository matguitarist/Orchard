package io.github.matguitarist.orchard.system

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.provider.Settings
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.ContactHit
import io.github.matguitarist.orchard.data.SettingsPage

/** The phone's contacts, for Search (S-049). Read only with the owner's permission. */
object ContactsSource {
    fun hasAccess(context: Context) = context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    /** Every contact with a name. Off the main thread. */
    fun all(context: Context): List<ContactHit> = runCatching {
        val projection = arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.LOOKUP_KEY, ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
        context.contentResolver.query(ContactsContract.Contacts.CONTENT_URI, projection, null, null, null)?.use { c ->
            buildList {
                while (c.moveToNext()) {
                    val name = c.getString(2) ?: continue
                    add(ContactHit(c.getLong(0), c.getString(1) ?: continue, name))
                }
            }
        }.orEmpty()
    }.getOrDefault(emptyList())

    fun openIntent(contact: ContactHit): Intent =
        Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.getLookupUri(contact.id, contact.lookupKey))
}

/** The pages of Android's Settings that Search finds by name (S-049), named as the Pixel names them. */
object PhoneSettings {
    private val pages = listOf(
        Settings.ACTION_WIFI_SETTINGS to R.string.phone_setting_wifi,
        Settings.ACTION_BLUETOOTH_SETTINGS to R.string.phone_setting_bluetooth,
        Settings.ACTION_WIRELESS_SETTINGS to R.string.phone_setting_network,
        Settings.ACTION_AIRPLANE_MODE_SETTINGS to R.string.phone_setting_airplane,
        Settings.ACTION_DISPLAY_SETTINGS to R.string.phone_setting_display,
        Settings.ACTION_SOUND_SETTINGS to R.string.phone_setting_sound,
        Intent.ACTION_POWER_USAGE_SUMMARY to R.string.phone_setting_battery,
        Settings.ACTION_APPLICATION_SETTINGS to R.string.phone_setting_apps,
        Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS to R.string.phone_setting_default_apps,
        Settings.ACTION_INTERNAL_STORAGE_SETTINGS to R.string.phone_setting_storage,
        Settings.ACTION_LOCATION_SOURCE_SETTINGS to R.string.phone_setting_location,
        Settings.ACTION_SECURITY_SETTINGS to R.string.phone_setting_security,
        Settings.ACTION_ACCESSIBILITY_SETTINGS to R.string.phone_setting_accessibility,
        Settings.ACTION_DATE_SETTINGS to R.string.phone_setting_date,
        Settings.ACTION_LOCALE_SETTINGS to R.string.phone_setting_languages,
        Intent.ACTION_SET_WALLPAPER to R.string.phone_setting_wallpaper,
        Settings.ACTION_DEVICE_INFO_SETTINGS to R.string.phone_setting_about,
    )

    fun all(context: Context): List<SettingsPage> = pages.map { (action, label) -> SettingsPage(action, context.getString(label)) }
}
