package io.github.matguitarist.orchard

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** S-001: Orchard declares what a Home app needs. */
class ManifestTest {
    private val ns = "http://schemas.android.com/apk/res/android"
    private val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        .newDocumentBuilder().parse(File("src/main/AndroidManifest.xml"))

    private fun elements(tag: String) = doc.getElementsByTagName(tag).let { list -> (0 until list.length).map { list.item(it) as Element } }

    @Test fun homeActivityHasHomeAndDefaultCategories() {
        val home = elements("activity").single { it.getAttributeNS(ns, "name") == ".HomeActivity" }
        val categories = home.getElementsByTagName("category").let { l -> (0 until l.length).map { (l.item(it) as Element).getAttributeNS(ns, "name") } }
        assertTrue("android.intent.category.HOME" in categories)
        assertTrue("android.intent.category.DEFAULT" in categories)
        assertEquals("singleTask", home.getAttributeNS(ns, "launchMode"))
    }

    @Test fun asksForWallpaperAndShadePermissions() {
        val permissions = elements("uses-permission").map { it.getAttributeNS(ns, "name") }
        assertTrue("android.permission.EXPAND_STATUS_BAR" in permissions)
        assertTrue("android.permission.MANAGE_EXTERNAL_STORAGE" in permissions)
    }

    @Test fun canAskToUninstallApps() {
        val permissions = elements("uses-permission").map { it.getAttributeNS(ns, "name") }
        assertTrue("android.permission.REQUEST_DELETE_PACKAGES" in permissions)
        assertTrue("android.permission.USE_BIOMETRIC" in permissions)
    }
}
