package io.github.matguitarist.orchard.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** The Home layout in SQLite (layout.db). Null until the first launch has saved one. */
class LayoutStore(context: Context) : SQLiteOpenHelper(context, "layout.db", null, 15) {
    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE meta (id INTEGER PRIMARY KEY CHECK (id = 0), page_count INTEGER NOT NULL, hidden_pages INTEGER NOT NULL DEFAULT 0, today_set INTEGER NOT NULL DEFAULT 0, grid TEXT, style TEXT)")
        createToday(db)
        // page is -1 for the dock; x is then the dock slot.
        db.execSQL(
            "CREATE TABLE items (component TEXT NOT NULL, user_serial INTEGER NOT NULL, " +
                "page INTEGER NOT NULL, x INTEGER NOT NULL, y INTEGER NOT NULL, " +
                "PRIMARY KEY (component, user_serial))",
        )
        createOffHome(db)
        addHidden(db)
        createFolders(db)
        createShortcuts(db)
        createWidgets(db)
        createStacks(db)
        createLocked(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createOffHome(db)
        if (oldVersion < 3) createFolders(db)
        if (oldVersion < 4) createShortcuts(db)
        // Pages hidden in Edit Pages (S-020), version 5.
        if (oldVersion < 5) db.execSQL("ALTER TABLE meta ADD COLUMN hidden_pages INTEGER NOT NULL DEFAULT 0")
        if (oldVersion < 6) {
            createWidgets(db)
            createStacks(db)
        }
        // Orchard's own widgets (S-025), version 7.
        if (oldVersion in 6 until 7) db.execSQL("ALTER TABLE widgets ADD COLUMN built_in TEXT")
        // Widget stacks (S-027), version 8.
        if (oldVersion in 6 until 8) {
            db.execSQL("ALTER TABLE widgets ADD COLUMN shown INTEGER NOT NULL DEFAULT 0")
            createStacks(db)
        }
        if (oldVersion < 9) addHidden(db)
        // Smart Rotate (S-048), version 10.
        if (oldVersion in 6 until 10) db.execSQL("ALTER TABLE widgets ADD COLUMN smart_rotate INTEGER NOT NULL DEFAULT 0")
        // The Today View (S-050), version 11.
        if (oldVersion < 11) {
            db.execSQL("ALTER TABLE meta ADD COLUMN today_set INTEGER NOT NULL DEFAULT 0")
            createToday(db)
        }
        // Settings › Home Screen Grid, version 12; null is the default grid.
        if (oldVersion < 12) db.execSQL("ALTER TABLE meta ADD COLUMN grid TEXT")
        // Biometric app lock, version 13.
        if (oldVersion < 13) createLocked(db)
        // Settings › Home Screen Style (S-060), version 14; null is iOS.
        if (oldVersion < 14) db.execSQL("ALTER TABLE meta ADD COLUMN style TEXT")
        // One UI folder colors (S-062), version 15; null is the plain folder.
        if (oldVersion < 15) db.execSQL("ALTER TABLE folders ADD COLUMN color TEXT")
    }

    /** Apps that require biometrics to open, version 13. */
    private fun createLocked(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE locked (component TEXT NOT NULL, user_serial INTEGER NOT NULL, PRIMARY KEY (component, user_serial))")
    }

    /** The Today View's widgets (S-050), top to bottom; meta.today_set says whether it was ever changed. */
    private fun createToday(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE today (ord INTEGER PRIMARY KEY, app_widget_id INTEGER NOT NULL, provider TEXT NOT NULL, " +
                "user_serial INTEGER NOT NULL, size TEXT NOT NULL, built_in TEXT)",
        )
    }

    /** Hidden apps (S-043), version 9: an app off the Home Screen that the tiles leave out too. */
    private fun addHidden(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE off_home ADD COLUMN hidden INTEGER NOT NULL DEFAULT 0")
    }

    /** The widgets stacked under a widget (S-027), in order: [host] is the widget's id. */
    private fun createStacks(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE widget_stack (host INTEGER NOT NULL, ord INTEGER NOT NULL, app_widget_id INTEGER NOT NULL, " +
                "provider TEXT NOT NULL, user_serial INTEGER NOT NULL, built_in TEXT, PRIMARY KEY (host, ord))",
        )
    }

    /** Widgets (S-021), version 6: the host's id, the provider and profile, the size, and the top-left cell. */
    private fun createWidgets(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE widgets (id INTEGER PRIMARY KEY, app_widget_id INTEGER NOT NULL, provider TEXT NOT NULL, " +
                "user_serial INTEGER NOT NULL, size TEXT NOT NULL, page INTEGER NOT NULL, x INTEGER NOT NULL, y INTEGER NOT NULL, " +
                "built_in TEXT, shown INTEGER NOT NULL DEFAULT 0, smart_rotate INTEGER NOT NULL DEFAULT 0)",
        )
    }

    /** Folders (S-012), version 3: where each sits, its name, and its apps in order. page is -1 for the dock. */
    private fun createFolders(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE folders (id INTEGER PRIMARY KEY, name TEXT, category TEXT NOT NULL, " +
                "page INTEGER NOT NULL, x INTEGER NOT NULL, y INTEGER NOT NULL, color TEXT)",
        )
        db.execSQL(
            "CREATE TABLE folder_apps (folder_id INTEGER NOT NULL, position INTEGER NOT NULL, " +
                "component TEXT NOT NULL, user_serial INTEGER NOT NULL, PRIMARY KEY (component, user_serial))",
        )
    }

    /** Pinned shortcuts (S-018), version 4: the app's package, the shortcut's id and profile, where it sits. */
    private fun createShortcuts(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE shortcuts (package TEXT NOT NULL, shortcut_id TEXT NOT NULL, user_serial INTEGER NOT NULL, " +
                "page INTEGER NOT NULL, x INTEGER NOT NULL, y INTEGER NOT NULL, PRIMARY KEY (package, shortcut_id, user_serial))",
        )
    }

    /** Apps taken off the Home Screen (S-008), version 2. */
    private fun createOffHome(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE off_home (component TEXT NOT NULL, user_serial INTEGER NOT NULL, PRIMARY KEY (component, user_serial))")
    }

    fun load(): HomeLayout? = readableDatabase.run {
        var grid = Grid.Default
        var style = HomeStyle.Ios
        val (pageCount, hiddenPages, todaySet) = rawQuery("SELECT page_count, hidden_pages, today_set, grid, style FROM meta", null).use { c ->
            if (!c.moveToFirst()) return null
            grid = Grid.fromId(c.getString(3))
            style = HomeStyle.fromId(c.getString(4))
            Triple(c.getInt(0), c.getInt(1), c.getInt(2) != 0)
        }
        val today = if (!todaySet) null else rawQuery("SELECT app_widget_id, provider, user_serial, size, built_in FROM today ORDER BY ord", null).use { c ->
            buildList<Widget> {
                while (c.moveToNext()) {
                    val size = WidgetSize.fromId(c.getString(3)) ?: continue
                    add(Widget(c.getInt(0), c.getString(1), c.getLong(2), size, BuiltInWidget.fromId(c.getString(4))))
                }
            }
        }
        val items = rawQuery("SELECT component, user_serial, page, x, y FROM items", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(HomeItem(AppKey(c.getString(0), c.getLong(1)), place(c.getInt(2), c.getInt(3), c.getInt(4))))
                }
            }
        }
        val hidden = HashSet<AppKey>()
        val offHome = rawQuery("SELECT component, user_serial, hidden FROM off_home", null).use { c ->
            buildSet {
                while (c.moveToNext()) {
                    val app = AppKey(c.getString(0), c.getLong(1))
                    add(app)
                    if (c.getInt(2) != 0) hidden += app
                }
            }
        }
        val folderApps = rawQuery("SELECT folder_id, component, user_serial FROM folder_apps ORDER BY folder_id, position", null).use { c ->
            buildList { while (c.moveToNext()) add(c.getLong(0) to AppKey(c.getString(1), c.getLong(2))) }
        }.groupBy({ it.first }, { it.second })
        val folders = HashMap<FolderKey, Folder>()
        val folderItems = rawQuery("SELECT id, name, category, page, x, y, color FROM folders", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val key = FolderKey(c.getLong(0))
                    folders[key] = Folder(
                        apps = folderApps[key.id].orEmpty(),
                        category = Category.fromId(c.getString(2)) ?: Category.Other,
                        name = if (c.isNull(1)) null else c.getString(1),
                        color = FolderColor.fromId(c.getString(6)),
                    )
                    add(HomeItem(key, place(c.getInt(3), c.getInt(4), c.getInt(5))))
                }
            }
        }
        val shortcutItems = rawQuery("SELECT package, shortcut_id, user_serial, page, x, y FROM shortcuts", null).use { c ->
            buildList {
                while (c.moveToNext()) add(HomeItem(ShortcutKey(c.getString(0), c.getString(1), c.getLong(2)), place(c.getInt(3), c.getInt(4), c.getInt(5))))
            }
        }
        val widgets = HashMap<WidgetKey, Widget>()
        val widgetItems = rawQuery("SELECT id, app_widget_id, provider, user_serial, size, page, x, y, built_in, shown, smart_rotate FROM widgets", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val size = WidgetSize.fromId(c.getString(4)) ?: continue
                    val key = WidgetKey(c.getLong(0))
                    widgets[key] = Widget(c.getInt(1), c.getString(2), c.getLong(3), size, BuiltInWidget.fromId(c.getString(8)), shown = c.getInt(9), smartRotate = c.getInt(10) != 0)
                    add(HomeItem(key, Place.Cell(c.getInt(5), c.getInt(6), c.getInt(7))))
                }
            }
        }
        rawQuery("SELECT host, app_widget_id, provider, user_serial, built_in FROM widget_stack ORDER BY host, ord", null).use { c ->
            while (c.moveToNext()) {
                val key = WidgetKey(c.getLong(0))
                val host = widgets[key] ?: continue
                val member = Widget(c.getInt(1), c.getString(2), c.getLong(3), host.size, BuiltInWidget.fromId(c.getString(4)))
                widgets[key] = host.copy(stack = host.stack + member)
            }
        }
        val locked = rawQuery("SELECT component, user_serial FROM locked", null).use { c ->
            buildSet {
                while (c.moveToNext()) add(AppKey(c.getString(0), c.getLong(1)))
            }
        }
        HomeLayout(pageCount, items + folderItems + shortcutItems + widgetItems, offHome, folders, hiddenPages, widgets, hidden, today, grid, locked, style)
    }

    fun save(layout: HomeLayout) = writableDatabase.run {
        beginTransaction()
        try {
            delete("meta", null, null)
            delete("items", null, null)
            delete("off_home", null, null)
            delete("folders", null, null)
            delete("folder_apps", null, null)
            delete("shortcuts", null, null)
            delete("widgets", null, null)
            delete("widget_stack", null, null)
            delete("today", null, null)
            delete("locked", null, null)
            insertOrThrow("meta", null, ContentValues().apply {
                put("id", 0); put("page_count", layout.pageCount); put("hidden_pages", layout.hiddenPages)
                put("today_set", if (layout.today != null) 1 else 0)
                put("grid", layout.grid.id)
                put("style", layout.style.id)
            })
            layout.today?.forEachIndexed { i, w ->
                insertOrThrow("today", null, ContentValues().apply {
                    put("ord", i); put("app_widget_id", w.appWidgetId); put("provider", w.provider)
                    put("user_serial", w.userSerial); put("size", w.size.id); put("built_in", w.builtIn?.id)
                })
            }
            for (item in layout.items) {
                val (page, x, y) = when (val p = item.place) {
                    is Place.Cell -> Triple(p.page, p.x, p.y)
                    is Place.Dock -> Triple(DOCK, p.slot, 0)
                }
                when (val key = item.key) {
                    is AppKey -> insertOrThrow("items", null, ContentValues().apply {
                        put("component", key.component)
                        put("user_serial", key.userSerial)
                        put("page", page); put("x", x); put("y", y)
                    })
                    is ShortcutKey -> insertOrThrow("shortcuts", null, ContentValues().apply {
                        put("package", key.packageName)
                        put("shortcut_id", key.id)
                        put("user_serial", key.userSerial)
                        put("page", page); put("x", x); put("y", y)
                    })
                    is WidgetKey -> {
                        val widget = layout.widgets[key] ?: continue
                        insertOrThrow("widgets", null, ContentValues().apply {
                            put("id", key.id)
                            put("app_widget_id", widget.appWidgetId)
                            put("provider", widget.provider)
                            put("user_serial", widget.userSerial)
                            put("size", widget.size.id)
                            put("built_in", widget.builtIn?.id)
                            put("shown", widget.shown)
                            put("smart_rotate", if (widget.smartRotate) 1 else 0)
                            put("page", page); put("x", x); put("y", y)
                        })
                        widget.stack.forEachIndexed { i, member ->
                            insertOrThrow("widget_stack", null, ContentValues().apply {
                                put("host", key.id)
                                put("ord", i)
                                put("app_widget_id", member.appWidgetId)
                                put("provider", member.provider)
                                put("user_serial", member.userSerial)
                                put("built_in", member.builtIn?.id)
                            })
                        }
                    }
                    is FolderKey -> {
                        val folder = layout.folders[key] ?: continue
                        insertOrThrow("folders", null, ContentValues().apply {
                            put("id", key.id)
                            put("name", folder.name)
                            put("category", folder.category.id)
                            put("color", folder.color?.id)
                            put("page", page); put("x", x); put("y", y)
                        })
                        folder.apps.forEachIndexed { i, app ->
                            insertWithOnConflict("folder_apps", null, ContentValues().apply {
                                put("folder_id", key.id); put("position", i)
                                put("component", app.component); put("user_serial", app.userSerial)
                            }, SQLiteDatabase.CONFLICT_REPLACE)
                        }
                    }
                }
            }
            for (app in layout.offHome) {
                insertOrThrow("off_home", null, ContentValues().apply {
                    put("component", app.component)
                    put("user_serial", app.userSerial)
                    put("hidden", if (app in layout.hidden) 1 else 0)
                })
            }
            for (app in layout.locked) {
                insertOrThrow("locked", null, ContentValues().apply {
                    put("component", app.component)
                    put("user_serial", app.userSerial)
                })
            }
            setTransactionSuccessful()
        } finally {
            endTransaction()
        }
    }

    private fun place(page: Int, x: Int, y: Int): Place = if (page == DOCK) Place.Dock(x) else Place.Cell(page, x, y)

    private companion object {
        const val DOCK = -1
    }
}
