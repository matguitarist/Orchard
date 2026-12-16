package io.github.matguitarist.orchard.ui.theme

import io.github.matguitarist.orchard.data.HomeStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** S-059: every screen takes its look from the theme, so a second style is a new theme and not a fork of every screen. */
class ThemeRulesTest {
    private val sources = File("src/main/kotlin/io/github/matguitarist/orchard")

    /** What only ui/theme may touch: iOS's numbers and shapes, glass drawn directly, and springs or curves written inline. */
    private val forbidden = listOf(
        Regex("""\bHomeMetrics\.[A-Za-z]""") to "HomeMetrics' constants",
        Regex("""\bHomeMetrics\(""") to "a HomeMetrics built outside the theme",
        Regex("""\bOrchardShapes\.""") to "OrchardShapes",
        Regex("""\bGlassPlatter\(""") to "GlassPlatter (use Platter with a Surface)",
        Regex("""\bspring\(""") to "an inline spring",
        Regex("""\btween\(""") to "an inline tween",
        Regex("""\bSpring\.(Stiffness|DampingRatio)""") to "a spring constant",
    )

    @Test fun noScreenReadsTheIosLookDirectly() {
        assertTrue("sources not found from ${File(".").absolutePath}", sources.isDirectory)
        val found = sources.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && !it.path.contains("/ui/theme/") }
            .flatMap { f ->
                f.readLines().withIndex()
                    .filterNot { (_, line) -> line.trimStart().startsWith("import ") || line.trimStart().startsWith("*") || line.trimStart().startsWith("//") }
                    .flatMap { (i, line) -> forbidden.filter { it.first.containsMatchIn(line) }.map { "${f.relativeTo(sources)}:${i + 1} ${it.second}" } }
            }
            .toList()
        assertEquals("Take these from LocalOrchardTheme:\n" + found.joinToString("\n"), emptyList<String>(), found)
    }

    @Test fun theIosThemeIsTodaysIos() {
        val t = OrchardTheme.Ios
        assertEquals(HomeStyle.Ios, t.style)
        assertEquals(AppsScreen.Library, t.appsScreen)
        Surface.entries.forEach { assertEquals(Material.LiquidGlass, t.material(it)) }
        // The springs measured against iOS 27 (S-038).
        assertEquals(420f, t.motion.pageSettle.stiffness, 0f)
        assertEquals(0.82f, t.motion.folderOpen.dampingRatio, 0f)
        assertEquals(90f, t.motion.folderOpen.stiffness, 0f)
        assertEquals(170f, t.motion.folderClose.stiffness, 0f)
        // Its metrics are the ones HomeMetricsTest checks.
        val m = t.metrics(352.65f, 24f, io.github.matguitarist.orchard.data.Grid.Default, 0f, 0f)
        val plain = HomeMetrics(352.65f, HomeMetrics.liftFor(352.65f, 24f))
        assertEquals(plain.iconSize.value, m.iconSize.value, 0f)
        assertEquals(plain.dockBottomInset.value, m.dockBottomInset.value, 0f)
        assertEquals(plain.pillBottom.value, m.pillBottom.value, 0f)
    }
}
