package io.github.matguitarist.orchard.data

import io.github.matguitarist.androidlib.glass.GlassStrength

import org.json.JSONArray
import org.json.JSONObject

/**
 * Export and import of the Home Screen (S-044), as JSON a person can keep in Files or Drive. Apps are named by
 * their activity and profile (personal or work), not by Android's user serials, which change on a reset phone.
 * Android widgets keep their kind and size; their host ids are bound again on import.
 */
object LayoutBackup {
    const val FORMAT = 1

    /** An app as a backup names it: its activity, its profile, and its label for the report. */
    data class AppRef(val component: String, val profile: Profile, val label: String)

    /** What a backup holds besides the layout. */
    data class Appearance(
        val iconStyle: IconStyle,
        val glassStrength: Float,
        val newApps: NewApps,
        val panWallpaper: Boolean = false,
        val showLabels: Boolean = true,
    )

    /** A decoded backup: the layout with apps still named by [AppRef] (in [apps], by a stand-in key). */
    data class Decoded(
        val layout: HomeLayout,
        val apps: Map<AppKey, AppRef>,
        val appearance: Appearance,
        /** Custom App Library categories (S-017), or null in backups from before they were included. */
        val categories: Map<String, Category>? = null,
        /** Per-app icon choices (S-031), or null in backups from before they were included. */
        val iconChoices: Map<String, IconChoice>? = null,
    )

    /** What import made: the layout, the apps it skipped (by label), and widgets that need a new host id. */
    data class Restored(val layout: HomeLayout, val missing: List<String>, val widgetsToBind: List<WidgetKey>)

    class BadBackup(message: String) : Exception(message)

    fun encode(
        layout: HomeLayout,
        appearance: Appearance,
        refOf: (AppKey) -> AppRef,
        profileOf: (Long) -> Profile,
        categories: Map<String, Category> = emptyMap(),
        iconChoices: Map<String, IconChoice> = emptyMap(),
    ): String {
        fun place(p: Place) = JSONObject().apply {
            when (p) {
                is Place.Cell -> { put("page", p.page); put("x", p.x); put("y", p.y) }
                is Place.Dock -> put("dock", p.slot)
            }
        }
        fun app(key: AppKey) = refOf(key).let { r -> JSONObject().put("component", r.component).put("profile", r.profile.name).put("label", r.label) }
        fun widget(w: Widget): JSONObject = JSONObject().apply {
            put("provider", w.provider)
            put("profile", profileOf(w.userSerial).name)
            put("size", w.size.id)
            w.builtIn?.let { put("builtIn", it.id) }
        }
        val items = JSONArray()
        for (item in layout.items) {
            val o = JSONObject().put("place", place(item.place))
            when (val key = item.key) {
                is AppKey -> o.put("app", app(key))
                is FolderKey -> {
                    val f = layout.folders[key] ?: continue
                    o.put("folder", JSONObject().apply {
                        f.name?.let { put("name", it) }
                        f.color?.let { put("color", it.id) }
                        put("category", f.category.id)
                        put("apps", JSONArray(f.apps.map(::app)))
                    })
                }
                is ShortcutKey -> o.put("shortcut", JSONObject().put("package", key.packageName).put("id", key.id).put("profile", profileOf(key.userSerial).name))
                is WidgetKey -> {
                    val w = layout.widgets[key] ?: continue
                    o.put("widget", widget(w).put("shown", w.shown).put("smartRotate", w.smartRotate).put("stack", JSONArray(w.stack.map(::widget))))
                }
            }
            items.put(o)
        }
        val style = appearance.iconStyle
        return JSONObject().apply {
            put("orchard", FORMAT)
            put("pageCount", layout.pageCount)
            put("hiddenPages", layout.hiddenPages)
            put("grid", layout.grid.id)
            put("style", layout.style.id)
            put("items", items)
            put("offHome", JSONArray((layout.offHome - layout.hidden).map(::app)))
            put("hidden", JSONArray(layout.hidden.map(::app)))
            put("locked", JSONArray(layout.locked.map(::app)))
            layout.today?.let { put("today", JSONArray(it.map(::widget))) }
            put("appearance", JSONObject().apply {
                put("shape", style.shape.id)
                style.pack?.let { put("pack", it) }
                put("packFallback", style.packFallback.id)
                put("look", style.look.id)
                put("appearance", style.appearance.id)
                put("tint", style.tint)
                put("size", style.size.id)
                put("glass", appearance.glassStrength.toDouble())
                put("newApps", appearance.newApps.id)
                put("panWallpaper", appearance.panWallpaper)
                put("showLabels", appearance.showLabels)
            })
            put("categories", JSONObject().apply { categories.forEach { (pkg, cat) -> put(pkg, cat.id) } })
            put("iconChoices", JSONObject().apply { iconChoices.forEach { (comp, choice) -> put(comp, IconChoices.encode(choice)) } })
        }.toString(2)
    }

    /** Reads a backup. Apps get stand-in keys (serial −1, −2, …) until [restore] matches them to this phone. */
    fun decode(text: String): Decoded {
        val root = try { JSONObject(text) } catch (e: org.json.JSONException) { throw BadBackup("not JSON") }
        if (root.optInt("orchard", 0) !in 1..FORMAT) throw BadBackup("not an Orchard layout")
        val refs = LinkedHashMap<AppRef, AppKey>()
        fun app(o: JSONObject): AppKey {
            val ref = AppRef(o.getString("component"), profileNamed(o.optString("profile")), o.optString("label", o.getString("component")))
            return refs.getOrPut(ref) { AppKey(ref.component, -(refs.size + 1L)) }
        }
        fun place(o: JSONObject): Place = if (o.has("dock")) Place.Dock(o.getInt("dock")) else Place.Cell(o.getInt("page"), o.getInt("x"), o.getInt("y"))
        fun widget(o: JSONObject, size: WidgetSize? = null): Widget? {
            val s = size ?: WidgetSize.fromId(o.optString("size")) ?: return null
            val builtIn = BuiltInWidget.fromId(o.optString("builtIn", ""))
            // The profile rides in the serial until restore: 0 personal, 1 work.
            return Widget(BuiltInWidget.NO_ID, o.getString("provider"), profileNamed(o.optString("profile")).ordinal.toLong(), s, builtIn)
        }
        val items = ArrayList<HomeItem>()
        val folders = HashMap<FolderKey, Folder>()
        val widgets = HashMap<WidgetKey, Widget>()
        val list = root.getJSONArray("items")
        for (i in 0 until list.length()) {
            val o = list.getJSONObject(i)
            val at = place(o.getJSONObject("place"))
            when {
                o.has("app") -> items += HomeItem(app(o.getJSONObject("app")), at)
                o.has("folder") -> {
                    val f = o.getJSONObject("folder")
                    val key = FolderKey(i + 1L)
                    val apps = f.getJSONArray("apps").let { a -> (0 until a.length()).map { app(a.getJSONObject(it)) } }
                    folders[key] = Folder(
                        apps, Category.fromId(f.optString("category")) ?: Category.Other, if (!f.isNull("name")) f.getString("name") else null,
                        FolderColor.fromId(f.optString("color", "")),
                    )
                    items += HomeItem(key, at)
                }
                o.has("shortcut") -> {
                    val s = o.getJSONObject("shortcut")
                    items += HomeItem(ShortcutKey(s.getString("package"), s.getString("id"), profileNamed(s.optString("profile")).ordinal.toLong()), at)
                }
                o.has("widget") -> {
                    val w = o.getJSONObject("widget")
                    val front = widget(w) ?: continue
                    val stack = w.optJSONArray("stack")?.let { a -> (0 until a.length()).mapNotNull { widget(a.getJSONObject(it), front.size) } }.orEmpty()
                    val key = WidgetKey(i + 1L)
                    widgets[key] = front.copy(stack = stack, shown = w.optInt("shown", 0).coerceIn(0, stack.size), smartRotate = w.optBoolean("smartRotate", false))
                    items += HomeItem(key, at)
                }
            }
        }
        fun apps(name: String): Set<AppKey> = root.optJSONArray(name)?.let { a -> (0 until a.length()).mapTo(LinkedHashSet()) { app(a.getJSONObject(it)) } }.orEmpty()
        val hidden = apps("hidden")
        val layout = HomeLayout(
            pageCount = root.optInt("pageCount", 1).coerceAtLeast(1),
            items = items,
            offHome = apps("offHome") + hidden,
            folders = folders,
            hiddenPages = root.optInt("hiddenPages", 0).coerceAtLeast(0),
            widgets = widgets,
            hidden = hidden,
            today = root.optJSONArray("today")?.let { a -> (0 until a.length()).mapNotNull { widget(a.getJSONObject(it)) } },
            // Backups from before the grid setting were 4 by 6.
            grid = Grid.fromId(root.optString("grid", Grid.Default.id)),
            // Backups from before Home Screen Style (S-060) were iOS.
            style = HomeStyle.fromId(root.optString("style", HomeStyle.Ios.id)),
            locked = apps("locked"),
        )
        val a = root.optJSONObject("appearance") ?: JSONObject()
        val appearance = Appearance(
            IconStyle(
                shape = IconShape.fromId(a.optString("shape")),
                pack = if (!a.isNull("pack")) a.getString("pack") else null,
                packFallback = PackFallback.fromId(a.optString("packFallback")),
                look = IconLook.fromId(a.optString("look")),
                appearance = IconAppearance.fromId(a.optString("appearance")),
                tint = a.optInt("tint", IconStyle.DEFAULT_TINT),
                size = IconSize.fromId(a.optString("size")),
            ),
            glassStrength = a.optDouble("glass", GlassStrength.DEFAULT.toDouble()).toFloat().coerceIn(0f, 1f),
            newApps = NewApps.entries.firstOrNull { it.id == a.optString("newApps") } ?: NewApps.HomeScreen,
            panWallpaper = a.optBoolean("panWallpaper", false),
            showLabels = a.optBoolean("showLabels", true),
        )
        val categories = root.optJSONObject("categories")?.let { o ->
            val raw = buildMap { o.keys().forEach { k -> put(k, o.optString(k)) } }
            CategoryChoices.decode(raw)
        }
        val iconChoices = root.optJSONObject("iconChoices")?.let { o ->
            val raw = buildMap { o.keys().forEach { k -> put(k, o.optString(k)) } }
            IconChoices.decode(raw)
        }
        return Decoded(layout, refs.entries.associate { (ref, key) -> key to ref }, appearance, categories, iconChoices)
    }

    /**
     * Matches a decoded backup to this phone: each app to the installed one with its activity in its profile
     * ([serialOf] gives the profile's serial, or null when the phone has none). Apps that aren't there are
     * skipped and named in [Restored.missing]; folders left with one app turn back into it; Android widgets come
     * back without a host id, listed in [Restored.widgetsToBind]. Installed apps the backup doesn't place go
     * where [newApps] says, as on any load.
     */
    fun restore(decoded: Decoded, installed: List<AppKey>, serialOf: (Profile) -> Long?, newApps: NewApps = NewApps.HomeScreen): Restored {
        val present = installed.toSet()
        val missing = LinkedHashSet<String>()
        val mapped = HashMap<AppKey, AppKey>()
        for ((stand, ref) in decoded.apps) {
            val serial = serialOf(ref.profile)
            val real = serial?.let { AppKey(ref.component, it) }
            if (real != null && real in present) mapped[stand] = real else missing += ref.label
        }
        val l = decoded.layout
        val items = l.items.mapNotNull { item ->
            when (val key = item.key) {
                is AppKey -> mapped[key]?.let { item.copy(key = it) }
                is ShortcutKey -> serialOf(Profile.entries[key.userSerial.toInt()])?.let { item.copy(key = key.copy(userSerial = it)) }
                else -> item
            }
        }.distinctBy { it.key }
        val folders = l.folders.mapValues { (_, f) -> f.copy(apps = f.apps.mapNotNull { mapped[it] }.distinct()) }
        fun widgetSerial(w: Widget): Widget? {
            if (w.builtIn != null) return w.copy(userSerial = 0)
            val serial = serialOf(Profile.entries[w.userSerial.toInt()]) ?: return null
            return w.copy(userSerial = serial)
        }
        val widgets = l.widgets.mapNotNull { (key, w) ->
            val front = widgetSerial(w) ?: return@mapNotNull null
            key to front.copy(stack = w.stack.mapNotNull(::widgetSerial), shown = w.shown.coerceIn(0, w.stack.mapNotNull(::widgetSerial).size))
        }.toMap()
        val kept = items.filter { it.key !is WidgetKey || it.key in widgets }
        val offHome = l.offHome.mapNotNullTo(HashSet()) { mapped[it] }
        val hidden = l.hidden.mapNotNullTo(HashSet()) { mapped[it] }
        val locked = l.locked.mapNotNullTo(HashSet()) { mapped[it] }
        val restored = HomeLayout(l.pageCount, kept, offHome, folders, l.hiddenPages, widgets, hidden, l.today?.mapNotNull(::widgetSerial), l.grid, locked, l.style)
        val readSerials = listOfNotNull(serialOf(Profile.Personal), serialOf(Profile.Work)).toSet()
        val layout = LayoutPlanner.reconcile(restored, installed, readSerials, newApps)
        val toBind = layout.widgets.filterValues { w -> w.members.any { it.builtIn == null } }.keys.toList()
        return Restored(layout, missing.toList(), toBind)
    }

    /**
     * Gives the Android widgets of [keys] new host ids with [bind] (null when Android refuses). A stack keeps the
     * members that bound; a widget none of whose members bound leaves the page. Returns the layout and how many
     * widgets were lost.
     */
    fun rebind(layout: HomeLayout, keys: List<WidgetKey>, bind: (Widget) -> Int?): Pair<HomeLayout, Int> {
        var out = layout
        var lost = 0
        for (key in keys) {
            val w = out.widgets[key] ?: continue
            val bound = w.members.mapNotNull { m -> if (m.builtIn != null) m else bind(m)?.let { m.copy(appWidgetId = it) } }
            lost += w.members.size - bound.size
            out = if (bound.isEmpty()) LayoutPlanner.removeWidget(out, key)
            else out.copy(widgets = out.widgets + (key to bound.first().copy(stack = bound.drop(1), shown = w.shown.coerceIn(0, bound.size - 1))))
        }
        return out to lost
    }

    private fun profileNamed(name: String?): Profile = when (name) {
        Profile.Work.name -> Profile.Work
        else -> Profile.Personal
    }
}
