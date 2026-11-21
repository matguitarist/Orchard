package io.github.matguitarist.orchard.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** The Home layout in SQLite (layout.db). Null until the first launch has saved one. */
class LayoutStore(context: Context) : SQLiteOpenHelper(context, "layout.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE meta (id INTEGER PRIMARY KEY CHECK (id = 0), page_count INTEGER NOT NULL)")
        // page is -1 for the dock; x is then the dock slot.
        db.execSQL(
            "CREATE TABLE items (component TEXT NOT NULL, user_serial INTEGER NOT NULL, " +
                "page INTEGER NOT NULL, x INTEGER NOT NULL, y INTEGER NOT NULL, " +
                "PRIMARY KEY (component, user_serial))",
        )
        createOffHome(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createOffHome(db)
    }

    /** Apps taken off the Home Screen (S-008), version 2. */
    private fun createOffHome(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE off_home (component TEXT NOT NULL, user_serial INTEGER NOT NULL, PRIMARY KEY (component, user_serial))")
    }

    fun load(): HomeLayout? = readableDatabase.run {
        val pageCount = rawQuery("SELECT page_count FROM meta", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else return null
        }
        val items = rawQuery("SELECT component, user_serial, page, x, y FROM items", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val app = AppKey(c.getString(0), c.getLong(1))
                    val page = c.getInt(2)
                    val place = if (page == DOCK) Place.Dock(c.getInt(3)) else Place.Cell(page, c.getInt(3), c.getInt(4))
                    add(HomeItem(app, place))
                }
            }
        }
        val offHome = rawQuery("SELECT component, user_serial FROM off_home", null).use { c ->
            buildSet { while (c.moveToNext()) add(AppKey(c.getString(0), c.getLong(1))) }
        }
        HomeLayout(pageCount, items, offHome)
    }

    fun save(layout: HomeLayout) = writableDatabase.run {
        beginTransaction()
        try {
            delete("meta", null, null)
            delete("items", null, null)
            delete("off_home", null, null)
            insertOrThrow("meta", null, ContentValues().apply { put("id", 0); put("page_count", layout.pageCount) })
            for (item in layout.items) {
                val (page, x, y) = when (val p = item.place) {
                    is Place.Cell -> Triple(p.page, p.x, p.y)
                    is Place.Dock -> Triple(DOCK, p.slot, 0)
                }
                insertOrThrow("items", null, ContentValues().apply {
                    put("component", item.app.component)
                    put("user_serial", item.app.userSerial)
                    put("page", page); put("x", x); put("y", y)
                })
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

    private companion object {
        const val DOCK = -1
    }
}
