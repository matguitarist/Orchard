package io.github.matguitarist.orchard.ui.theme

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/** A spring, for any animated type: `motion.itemMove.spec()` (S-059). */
class Springy(val dampingRatio: Float, val stiffness: Float) {
    fun <T> spec(): SpringSpec<T> = spring(dampingRatio, stiffness)
}

/** A timed curve, for any animated type. */
class Timed(val millis: Int, val easing: Easing = FastOutSlowInEasing) {
    fun <T> spec(): TweenSpec<T> = tween(millis, easing = easing)
}

/**
 * How a style moves (S-059): every spring and timed curve on the Home Screen comes from here.
 * Remove animations (S-039) is the screens' business: they swap a zoom for [fade].
 */
class ThemeMotion(
    /** A Home page settling after a swipe. */
    val pageSettle: Springy,
    /** A folder growing out of its icon. */
    val folderOpen: Springy,
    /** A folder shrinking back into its icon. */
    val folderClose: Springy,
    /** What replaces a zoom when Remove animations is on. */
    val fade: Timed,
    /** Icons, dock apps and page thumbnails sliding to a new place. */
    val itemMove: Springy,
    /** An app joining the one being dragged (S-057). */
    val flightJoin: Springy,
    /** A dragged app landing where it was dropped. */
    val flightLand: Springy,
    /** A dragged app going back when its drop was refused. */
    val flightReject: Springy,
    /** The Today View settling open or shut. */
    val todaySettle: Springy,
    /** The rubber band at the ends of the pages letting go. */
    val rubberBand: Springy,
    /** The drop-target outline around an icon. */
    val iconOutline: Springy,
    /** A pressed icon coming back from dim. */
    val iconRelease: Timed,
    /** One swing of edit mode's jiggle. */
    val jiggle: Timed,
    /** The Search pill turning into page dots and back. */
    val pillMorph: Timed,
    /** Sheets, panels and overlays fading in and out. */
    val fadeIn: Timed,
    val fadeOut: Timed,
    /** Search and the App Library's search fading in and out. */
    val quickFadeIn: Timed,
    val quickFadeOut: Timed,
    /** Sheets sliding up and down. */
    val slideIn: Timed,
    val slideOut: Timed,
    /** Panels (an App Library category, Settings) growing in and shrinking out. */
    val scaleIn: Timed,
    val scaleOut: Timed,
    /** The widget gallery changing page. */
    val crossfadeOut: Timed,
    /** An App Library group opening; a widget stack's dots showing. */
    val groupFade: Timed,
    val stackDots: Timed,
) {
    companion object {
        /**
         * iOS's springs (S-038), matched to the iOS 27 simulator with tools/ios-motion.sh and tools/motion-timings.py,
         * then checked against adb screenrecord on the Pixel. "90 %" is when the screen is nine tenths of the way to
         * where it settles. Measured 2026-11-21:
         * - page settle after a swipe: iOS ~265 ms to 90 %, Orchard was ~305 ms
         * - folder open: iOS ~400 ms to 90 %, with a slight overshoot; Orchard was 201 ms
         * - folder close: iOS ~253 ms to 90 %; Orchard was 141 ms
         * Stiffness scales with 1 / time², so each one is the old stiffness × (old time ÷ iOS time)².
         */
        val Ios = ThemeMotion(
            pageSettle = Springy(1f, 420f),
            folderOpen = Springy(0.82f, 90f),
            folderClose = Springy(1f, 170f),
            fade = Timed(200),
            itemMove = Springy(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
            flightJoin = Springy(0.8f, 500f),
            flightLand = Springy(0.85f, 500f),
            flightReject = Springy(0.45f, 500f),
            todaySettle = Springy(0.9f, 400f),
            rubberBand = Springy(1f, 300f),
            iconOutline = Springy(0.6f, 400f),
            iconRelease = Timed(200),
            jiggle = Timed(560, LinearEasing),
            pillMorph = Timed(200),
            fadeIn = Timed(200),
            fadeOut = Timed(180),
            quickFadeIn = Timed(180),
            quickFadeOut = Timed(160),
            slideIn = Timed(320),
            slideOut = Timed(240),
            scaleIn = Timed(250),
            scaleOut = Timed(200),
            crossfadeOut = Timed(140),
            groupFade = Timed(220),
            stackDots = Timed(250),
        )

        /**
         * One UI's: quicker and smoother than iOS's, with little bounce (S-064). Every spring is at least as stiff
         * and as damped as iOS's, and every timed curve no longer; judged by eye against published Galaxy screens.
         */
        val OneUi = ThemeMotion(
            pageSettle = Springy(1f, 600f),
            folderOpen = Springy(0.95f, 260f),
            folderClose = Springy(1f, 320f),
            fade = Timed(160),
            itemMove = Springy(1f, 700f),
            flightJoin = Springy(0.9f, 700f),
            flightLand = Springy(0.95f, 700f),
            flightReject = Springy(0.75f, 700f),
            todaySettle = Springy(1f, 550f),
            rubberBand = Springy(1f, 450f),
            iconOutline = Springy(0.85f, 600f),
            iconRelease = Timed(150),
            jiggle = Timed(560, LinearEasing),
            pillMorph = Timed(160),
            fadeIn = Timed(170),
            fadeOut = Timed(140),
            quickFadeIn = Timed(150),
            quickFadeOut = Timed(120),
            slideIn = Timed(260),
            slideOut = Timed(200),
            scaleIn = Timed(200),
            scaleOut = Timed(160),
            crossfadeOut = Timed(120),
            groupFade = Timed(180),
            stackDots = Timed(200),
        )

        /**
         * Material motion for Pixel and Nothing (S-065, S-066): quick and settled, little bounce, emphasized curves
         * around 300 ms for what grows and 200 ms for what fades; by eye from Google's motion guidelines.
         */
        val Material = ThemeMotion(
            pageSettle = Springy(1f, 550f),
            folderOpen = Springy(0.9f, 300f),
            folderClose = Springy(1f, 380f),
            fade = Timed(150),
            itemMove = Springy(1f, 600f),
            flightJoin = Springy(0.9f, 600f),
            flightLand = Springy(0.95f, 600f),
            flightReject = Springy(0.75f, 600f),
            todaySettle = Springy(1f, 500f),
            rubberBand = Springy(1f, 400f),
            iconOutline = Springy(0.85f, 600f),
            iconRelease = Timed(150),
            jiggle = Timed(560, LinearEasing),
            pillMorph = Timed(150),
            fadeIn = Timed(200),
            fadeOut = Timed(150),
            quickFadeIn = Timed(150),
            quickFadeOut = Timed(100),
            slideIn = Timed(300),
            slideOut = Timed(200),
            scaleIn = Timed(250),
            scaleOut = Timed(200),
            crossfadeOut = Timed(100),
            groupFade = Timed(200),
            stackDots = Timed(200),
        )
    }
}
