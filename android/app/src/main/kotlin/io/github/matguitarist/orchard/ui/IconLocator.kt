package io.github.matguitarist.orchard.ui

import android.graphics.RectF
import io.github.matguitarist.orchard.data.AppKey

/** Finds an app's icon on screen, in pixels, or null when it isn't showing (S-009). Set by the Home Screen. */
class IconLocator {
    var find: (AppKey) -> RectF? = { null }
}
