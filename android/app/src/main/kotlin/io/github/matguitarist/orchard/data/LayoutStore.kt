package io.github.matguitarist.orchard.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** The Home layout in SQLite (layout.db). Null until the first launch has saved one. */
class LayoutStore(context: Context) : SQLiteOpenHelper(context, "layout.db", null, 7) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE meta (id INTEGER PRIMARY KEY CHECK (id = 0), page_count INTEGER NOT NULL, hidden_pages INTEGER NOT NULL DEFAULT 0)")
        // page is -1 for the dock; x is then the dock slot.
        db.execSQL(
            "CREATE TABLE items (component TEXT NOT NULL, user_serial INTEGER NOT NULL, " +
                "page INTEGER NOT NULL, x INTEGER NOT NULL, y INTEGER NOT NULL, " +
                "PRIMARY KEY (component, user_serial))",
        )
        createOffHome(db)
        createFolders(db)
        createShortcuts(db)
        createWidgets(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createOffHome(db)
        if (oldVersion < 3) createFolders(db)
        if (oldVersion < 4) createShortcuts(db)
        // Pages hidden in Edit Pages (S-020), version 5.
        if (oldVersion < 5) db.execSQL("ALTER TABLE meta ADD COLUMN hidden_pages INTEGER NOT NULL DEFAULT 0")
        if (oldVersion < 6) createWidgets(db)
        // Orchard's own widgets (S-025), version 7.
        if (oldVersion in 6 until 7) db.execSQL("ALTER TABLE widgets ADD COLUMN built_in TEXT")
    }

    /** Widgets (S-021), version 6: the host's id, the provider and profile, the size, and the top-left cell. */
    private fun createWidgets(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE widgets (id INTEGER PRIMARY KEY, app_widget_id INTEGER NOT NULL, provider TEXT NOT NULL, " +
                "user_serial INTEGER NOT NULL, size TEXT NOT NULL, page INTEGER NOT NULL, x INTEGER NOT NULL, y INTEGER NOT NULL, " +
                "built_in TEXT)",
        )
    }

    /** Folders (S-012), version 3: where each sits, its name, and its apps in order. page is -1 for the dock. */
    private fun createFolders(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE folders (id INTEGER PRIMARY KEY, name TEXT, category TEXT NOT NULL, " +
                "page INTEGER NOT NULL, x INTEGER NOT NULL, y INTEGER NOT NULL)",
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
        val (pageCount, hiddenPages) = rawQuery("SELECT page_count, hidden_pages FROM meta", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) to c.getInt(1) else return null
        }
        val items = rawQuery("SELECT component, user_serial, page, x, y FROM items", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(HomeItem(AppKey(c.getString(0), c.getLong(1)), place(c.getInt(2), c.getInt(3), c.getInt(4))))
                }
            }
        }
        val offHome = rawQuery("SELECT component, user_serial FROM off_home", null).use { c ->
            buildSet { while (c.moveToNext()) add(AppKey(c.getString(0), c.getLong(1))) }
        }
        val folderApps = rawQuery("SELECT folder_id, component, user_serial FROM folder_apps ORDER BY folder_id, position", null).use { c ->
            buildList { while (c.moveToNext()) add(c.getLong(0) to AppKey(c.getString(1), c.getLong(2))) }
        }.groupBy({ it.first }, { it.second })
        val folders = HashMap<FolderKey, Folder>()
        val folderItems = rawQuery("SELECT id, name, category, page, x, y FROM folders", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val key = FolderKey(c.getLong(0))
                    folders[key] = Folder(
                        apps = folderApps[key.id].orEmpty(),
                        category = Category.fromId(c.getString(2)) ?: Category.Other,
                        name = if (c.isNull(1)) null else c.getString(1),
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
        val widgetItems = rawQuery("SELECT id, app_widget_id, provider, user_serial, size, page, x, y, built_in FROM widgets", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val size = WidgetSize.fromId(c.getString(4)) ?: continue
                    val key = WidgetKey(c.getLong(0))
                    widgets[key] = Widget(c.getInt(1), c.getString(2), c.getLong(3), size, BuiltInWidget.fromId(c.getString(8)))
                    add(HomeItem(key, Place.Cell(c.getInt(5), c.getInt(6), c.getInt(7))))
                }
            }
        }
        HomeLayout(pageCount, items + folderItems + shortcutItems + widgetItems, offHome, folders, hiddenPages, widgets)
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
            insertOrThrow("meta", null, ContentValues().apply { put("id", 0); put("page_count", layout.pageCount); put("hidden_pages", layout.hiddenPages) })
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
                            put("page", page); put("x", x); put("y", y)
                        })
                    }
                    is FolderKey -> {
                        val folder = layout.folders[key] ?: continue
                        insertOrThrow("folders", null, ContentValues().apply {
                            put("id", key.id)
                            put("name", folder.name)
                            put("category", folder.category.id)
                            put("page", page); put("x", x); put("y", y)
                        })
                        folder.apps.forEachIndexed { i, app ->
                            insertOrThrow("folder_apps", null, ContentValues().apply {
                                put("folder_id", key.id); put("position", i)
                                put("component", app.component); put("user_serial", app.userSerial)
                            })
                        }
                    }
                }
            }
            for (app in layout.offHome) {
                insertOrThrow("off_home", null, ContentValues().apply {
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
