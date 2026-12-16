package io.github.matguitarist.orchard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** S-044: a JSON round trip keeps the Home Screen and its look; missing apps are skipped and reported. */
class LayoutBackupTest {
    private fun app(name: String, serial: Long = 0) = AppKey("com.$name/.Main", serial)
    private val labels = mapOf("mail" to "Mail", "maps" to "Maps", "chat" to "Chat", "notes" to "Notes", "bank" to "Bank", "bank2" to "Bank Two", "game" to "Game", "work" to "Work Mail")
    private fun ref(key: AppKey) = LayoutBackup.AppRef(
        key.component, if (key.userSerial == 10L) Profile.Work else Profile.Personal, labels.getValue(key.packageName.removePrefix("com.")),
    )
    private val profileOf = { serial: Long -> if (serial == 10L) Profile.Work else Profile.Personal }

    private val folder = FolderKey(7)
    private val clock = WidgetKey(3)
    private val weather = WidgetKey(4)
    private val layout = HomeLayout(
        pageCount = 2,
        items = listOf(
            HomeItem(clock, Place.Cell(0, 0, 0)),
            HomeItem(weather, Place.Cell(0, 2, 0)),
            HomeItem(app("maps"), Place.Cell(0, 0, 2)),
            HomeItem(folder, Place.Cell(0, 1, 2)),
            HomeItem(app("work", 10), Place.Cell(1, 3, 5)),
            HomeItem(app("mail"), Place.Dock(0)),
            HomeItem(app("chat"), Place.Dock(1)),
        ),
        offHome = setOf(app("bank"), app("game")),
        folders = mapOf(folder to Folder(listOf(app("notes"), app("bank2")), Category.Productivity, "Desk", FolderColor.Green)),
        widgets = mapOf(
            clock to BuiltInWidget.Clock.widget(WidgetSize.Small),
            weather to Widget(42, "com.weather/.Big", 0, WidgetSize.Small, stack = listOf(Widget(43, "com.news/.Top", 0, WidgetSize.Small)), shown = 1),
        ),
        hidden = setOf(app("game")),
        locked = setOf(app("bank"), app("maps")),
        style = HomeStyle.OneUi,
    )
    private val appearance = LayoutBackup.Appearance(
        IconStyle(shape = IconShape.Circle, look = IconLook.Tinted, tint = 0xFF336699.toInt(), size = IconSize.Large),
        glassStrength = 0.75f,
        newApps = NewApps.AppLibraryOnly,
    )

    private fun roundTrip(installed: List<AppKey>, work: Long? = 10): LayoutBackup.Restored {
        val json = LayoutBackup.encode(layout, appearance, ::ref, profileOf)
        return LayoutBackup.restore(LayoutBackup.decode(json), installed, { if (it == Profile.Work) work else 0L }, NewApps.AppLibraryOnly)
    }

    private val everything = listOf("mail", "maps", "chat", "notes", "bank", "game").map { app(it) } + app("bank2") + app("work", 10)

    @Test fun pagesDockFoldersAndWidgetsComeBack() {
        val r = roundTrip(everything)
        val l = r.layout
        assertEquals(2, l.pageCount)
        assertEquals(listOf(app("mail"), app("chat")), l.dock.map { it.key })
        assertEquals(Place.Cell(0, 0, 2), l.placeOf(app("maps")))
        assertEquals(Place.Cell(1, 3, 5), l.placeOf(app("work", 10)))
        val (fKey, f) = l.folders.entries.single()
        assertEquals(Place.Cell(0, 1, 2), l.placeOf(fKey))
        assertEquals(Folder(listOf(app("notes"), app("bank2")), Category.Productivity, "Desk", FolderColor.Green), f)
        val widgets = l.widgets.values.sortedBy { it.provider }
        assertEquals(listOf("com.weather/.Big", "orchard/clock"), widgets.map { it.provider })
        assertEquals(BuiltInWidget.Clock, widgets[1].builtIn)
        assertEquals(listOf("com.news/.Top"), widgets[0].stack.map { it.provider })
        assertEquals(1, widgets[0].shown)
        assertEquals(setOf(app("game")), l.hidden)
        assertEquals(setOf(app("bank"), app("maps")), l.locked)
        assertEquals(setOf(app("bank"), app("game")), l.offHome)
        assertTrue(r.missing.isEmpty())
        // The Android widget needs a new host id; the clock doesn't.
        assertEquals(1, r.widgetsToBind.size)
    }

    @Test fun theLookComesBack() {
        val full = appearance.copy(panWallpaper = true, showLabels = false)
        val json = LayoutBackup.encode(layout, full, ::ref, profileOf)
        assertEquals(full, LayoutBackup.decode(json).appearance)
    }

    @Test fun explicitJsonNullsStayNull() {
        val json = LayoutBackup.encode(layout, appearance, ::ref, profileOf)
            .replace("\"name\": \"Desk\"", "\"name\": null")
            .replace("\"shape\":", "\"pack\": null, \"shape\":")
        val decoded = LayoutBackup.decode(json)
        assertEquals(null, decoded.appearance.iconStyle.pack)
        assertEquals(null, decoded.layout.folders.values.single().name)
    }

    @Test fun missingAppsAreSkippedAndReported() {
        val r = roundTrip(everything - app("maps") - app("bank2"), work = null)
        // Maps and Bank Two aren't installed; the phone has no work profile for Work Mail.
        assertEquals(setOf("Maps", "Bank Two", "Work Mail"), r.missing.toSet())
        // The folder lost one of its two apps: it turns back into Notes, in its place.
        assertEquals(Place.Cell(0, 1, 2), r.layout.placeOf(app("notes")))
        assertTrue(r.layout.folders.isEmpty())
    }

    @Test fun somethingElseIsRefused() {
        val refused = runCatching { LayoutBackup.decode("{\"hello\": 1}") }.exceptionOrNull()
        assertTrue(refused is LayoutBackup.BadBackup)
        assertTrue(runCatching { LayoutBackup.decode("not json") }.exceptionOrNull() is LayoutBackup.BadBackup)
    }

    @Test fun categoriesAndIconChoicesRoundTrip() {
        val cats = mapOf("com.mail" to Category.Productivity, "com.game" to Category.Games)
        val icons = mapOf("com.maps/com.maps.Main" to IconChoice("com.pack.icons", "ic_maps"))
        val json = LayoutBackup.encode(layout, appearance, ::ref, profileOf, cats, icons)
        val decoded = LayoutBackup.decode(json)
        assertEquals(cats, decoded.categories)
        assertEquals(icons, decoded.iconChoices)
    }

    @Test fun olderBackupWithoutCategoriesOrIconsDecodesNull() {
        val raw = org.json.JSONObject(LayoutBackup.encode(layout, appearance, ::ref, profileOf)).apply {
            remove("categories")
            remove("iconChoices")
        }.toString()
        val decoded = LayoutBackup.decode(raw)
        assertEquals(null, decoded.categories)
        assertEquals(null, decoded.iconChoices)
    }

    /** S-060: the style travels with the layout; a backup from before it opens as iOS. */
    @Test fun theStyleComesBackAndOlderBackupsAreIos() {
        val json = LayoutBackup.encode(layout, appearance, ::ref, profileOf)
        assertEquals(HomeStyle.OneUi, LayoutBackup.decode(json).layout.style)
        val older = org.json.JSONObject(json).apply { remove("style") }.toString()
        assertEquals(HomeStyle.Ios, LayoutBackup.decode(older).layout.style)
        assertEquals(HomeStyle.OneUi, roundTrip(listOf(app("maps"), app("mail"))).layout.style)
    }

    /** S-062: a folder's One UI color comes back; a folder saved without one stays plain. */
    @Test fun folderColorsComeBack() {
        val json = LayoutBackup.encode(layout, appearance, ::ref, profileOf)
        assertEquals(FolderColor.Green, LayoutBackup.decode(json).layout.folders.values.single().color)
        val plain = LayoutBackup.encode(layout.copy(folders = layout.folders.mapValues { it.value.copy(color = null) }), appearance, ::ref, profileOf)
        assertEquals(null, LayoutBackup.decode(plain).layout.folders.values.single().color)
        assertEquals(FolderColor.Green, LayoutPlanner.recolorFolder(layout.copy(folders = layout.folders.mapValues { it.value.copy(color = null) }), folder, FolderColor.Green).folders[folder]?.color)
    }
}
