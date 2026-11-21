package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IconPackTest {
    private val text = """
        <?xml version="1.0" encoding="utf-8"?>
        <resources>
            <iconback img1="back_a" img2="back_b" />
            <iconmask img1="mask" />
            <iconupon img1="upon" />
            <scale factor="0.75" />
            <item component="ComponentInfo{com.google.android.gm/com.google.android.gm.ConversationListActivityGmail}" drawable="gmail" />
            <item component="ComponentInfo{com.android.chrome/com.google.android.apps.chrome.Main}" drawable="chrome"/>
            <item component="ComponentInfo{com.example.app/.MainActivity}" drawable="example" />
            <item component=":LAUNCHER_ACTION_APP_DRAWER" drawable="drawer" />
            <item component="ComponentInfo{com.empty/.A}" drawable="" />
        </resources>
    """.trimIndent()

    @Test fun readsItemsAndTheFrame() {
        val f = AppFilter.parse(text)
        assertEquals("gmail", f.drawableFor("com.google.android.gm/com.google.android.gm.ConversationListActivityGmail"))
        assertEquals("chrome", f.drawableFor("com.android.chrome/com.google.android.apps.chrome.Main"))
        // A class written from the package is completed.
        assertEquals("example", f.drawableFor("com.example.app/com.example.app.MainActivity"))
        assertEquals(listOf("back_a", "back_b"), f.backs)
        assertEquals(listOf("mask"), f.masks)
        assertEquals(listOf("upon"), f.upons)
        assertEquals(0.75f, f.scale, 0f)
        // Not components, or no drawable: left out.
        assertEquals(3, f.items.size)
    }

    @Test fun anotherActivityOfACoveredAppTakesItsIcon() {
        val f = AppFilter.parse(text)
        assertEquals("chrome", f.drawableFor("com.android.chrome/org.chromium.Other"))
        assertNull(f.drawableFor("org.unknown/.Main"))
    }

    @Test fun anUncoveredAppGetsAFrameThatStaysTheSame() {
        val f = AppFilter.parse(text)
        val frame = f.frameFor("org.unknown/.Main")!!
        assertEquals(frame, f.frameFor("org.unknown/.Main"))
        assertEquals("mask", frame.mask)
        assertEquals(0.75f, frame.scale, 0f)
        assertNull(AppFilter().frameFor("org.unknown/.Main"))
    }

    @Test fun compiledXmlTagsGiveTheSameFilter() {
        val tags = sequenceOf(
            "resources" to emptyMap(),
            "item" to mapOf("component" to "ComponentInfo{com.android.chrome/com.google.android.apps.chrome.Main}", "drawable" to "chrome"),
            "scale" to mapOf("factor" to "0.8"),
        )
        val f = AppFilter.from(tags)
        assertEquals("chrome", f.drawableFor("com.android.chrome/com.google.android.apps.chrome.Main"))
        assertEquals(0.8f, f.scale, 0f)
    }
}
