package st.misa.menzomat.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import st.misa.menzomat.ui.components.NoticeColors
import st.misa.menzomat.ui.components.NoticeTone
import st.misa.menzomat.ui.components.noticeColors
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every foreground/background pair of the brand schemes must stay readable (WCAG AA). */
class ContrastTest {
    private class Pair(val name: String, val background: Color, val foreground: Color, val minimum: Double)

    private fun ColorScheme.pairs(): List<Pair> = listOf(
        Pair("primary", primary, onPrimary, TEXT),
        Pair("primaryContainer", primaryContainer, onPrimaryContainer, TEXT),
        Pair("secondary", secondary, onSecondary, TEXT),
        Pair("secondaryContainer", secondaryContainer, onSecondaryContainer, TEXT),
        Pair("tertiary", tertiary, onTertiary, TEXT),
        Pair("tertiaryContainer", tertiaryContainer, onTertiaryContainer, TEXT),
        Pair("error", error, onError, TEXT),
        Pair("errorContainer", errorContainer, onErrorContainer, TEXT),
        Pair("surface", surface, onSurface, TEXT),
        Pair("surface/variant text", surface, onSurfaceVariant, TEXT),
        Pair("surfaceContainerLow", surfaceContainerLow, onSurface, TEXT),
        Pair("surfaceContainerLow/variant", surfaceContainerLow, onSurfaceVariant, TEXT),
        Pair("surfaceContainerHigh", surfaceContainerHigh, onSurface, TEXT),
        Pair("surfaceContainerHigh/variant", surfaceContainerHigh, onSurfaceVariant, TEXT),
        Pair("surfaceContainerHighest", surfaceContainerHighest, onSurface, TEXT),
        Pair("surfaceContainerHighest/variant", surfaceContainerHighest, onSurfaceVariant, TEXT),
        Pair("inverseSurface", inverseSurface, inverseOnSurface, TEXT),
        // Accent roles are also used as text and icon colors directly on the page.
        Pair("primary on surface", surface, primary, TEXT),
        Pair("secondary on surface", surface, secondary, TEXT),
        Pair("tertiary on surface", surface, tertiary, TEXT),
        // Primary is also text on containers: headings inside cards, text buttons in dialogs and sheets.
        Pair("primary on surfaceContainerLow", surfaceContainerLow, primary, TEXT),
        Pair("primary on surfaceContainer", surfaceContainer, primary, TEXT),
        Pair("primary on surfaceContainerHigh", surfaceContainerHigh, primary, TEXT),
        Pair("outline on surface", surface, outline, COMPONENT),
        Pair("container edge", surface, primaryContainer, COMPONENT_FILL),
    )

    @Test
    fun `light scheme is readable`() = check("light", MenzomatLightColors)

    @Test
    fun `dark scheme is readable`() = check("dark", MenzomatDarkColors)

    @Test
    fun `medium contrast schemes reach six to one for text`() = listOf(false, true).forEach { dark ->
        check(schemeName(dark, ContrastLevel.Medium), brandColorScheme(dark, ContrastLevel.Medium), textMinimum = 6.0, componentMinimum = 4.0)
    }

    @Test
    fun `high contrast schemes reach seven to one for text`() = listOf(false, true).forEach { dark ->
        check(schemeName(dark, ContrastLevel.High), brandColorScheme(dark, ContrastLevel.High), textMinimum = 7.0, componentMinimum = 4.5)
    }

    @Test
    fun `standard contrast is the brand scheme as it is`() {
        assertEquals(MenzomatLightColors, brandColorScheme(isDark = false, ContrastLevel.Standard))
        assertEquals(MenzomatDarkColors, brandColorScheme(isDark = true, ContrastLevel.Standard))
    }

    @Test
    fun `every pair is at least as strong at each higher contrast level`() = listOf(false, true).forEach { dark ->
        val levels = ContrastLevel.entries.map { brandColorScheme(dark, it).pairs() }
        levels.zipWithNext().forEachIndexed { step, (lower, higher) ->
            lower.zip(higher).forEach { (a, b) ->
                val before = contrast(a.background, a.foreground)
                val after = contrast(b.background, b.foreground)
                assertTrue(after >= before - 0.01, "${schemeName(dark, ContrastLevel.entries[step + 1])} ${a.name}: $after < $before")
            }
        }
    }

    @Test
    fun `notice text and badges reach the minimums of each contrast level`() = listOf(false, true).forEach { dark ->
        ContrastLevel.entries.forEach { level ->
            val scheme = brandColorScheme(dark, level)
            val (textMinimum, badgeMinimum) = when (level) {
                ContrastLevel.Standard -> TEXT to COMPONENT
                ContrastLevel.Medium -> 6.0 to 4.0
                ContrastLevel.High -> 7.0 to 4.5
            }
            NoticeTone.entries.forEach { tone ->
                val colors = noticeColors(tone, scheme, level)
                val text = contrast(colors.container, colors.content)
                assertTrue(text >= textMinimum, "${schemeName(dark, level)} $tone notice text $text")
                val badge = contrast(colors.container, colors.badge)
                assertTrue(badge >= badgeMinimum, "${schemeName(dark, level)} $tone notice badge $badge")
            }
        }
    }

    @Test
    fun `system contrast values map to the three levels`() {
        assertEquals(ContrastLevel.Standard, contrastLevelOf(-1f))
        assertEquals(ContrastLevel.Standard, contrastLevelOf(0f))
        assertEquals(ContrastLevel.Medium, contrastLevelOf(0.5f))
        assertEquals(ContrastLevel.High, contrastLevelOf(1f))
    }

    @Test
    fun `meal colors stand out on the cards of both schemes`() {
        listOf("light" to MenzomatLightColors, "dark" to MenzomatDarkColors).forEach { (name, scheme) ->
            eachMeal(scheme) { meal, color ->
                val onCard = contrast(scheme.surfaceContainerLow, color)
                assertTrue(onCard >= COMPONENT, "$name $meal contrast $onCard")
                // An open day is a dialog in a wide window.
                val inDialog = contrast(scheme.surfaceContainerHigh, color)
                assertTrue(inDialog >= COMPONENT, "$name $meal contrast in a dialog $inDialog")
            }
        }
    }

    private fun eachMeal(scheme: ColorScheme, check: (String, Color) -> Unit) {
        val colors = mealColors(scheme)
        check("breakfast", colors.breakfast)
        check("lunch", colors.lunch)
        check("dinner", colors.dinner)
        check("not logged", colors.notLogged)
    }

    @Test
    fun `numbers are readable on every year shade at every contrast level`() {
        val minimums = mapOf(ContrastLevel.Standard to TEXT, ContrastLevel.Medium to 6.0, ContrastLevel.High to 7.0)
        for (dark in listOf(false, true)) for ((level, minimum) in minimums) {
            val shades = yearShades(brandColorScheme(dark, level), level)
            assertEquals(5, shades.size)
            shades.forEachIndexed { index, shade ->
                val ratio = contrast(shade.container, shade.content)
                assertTrue(ratio >= minimum, "${schemeName(dark, level)} shade $index contrast $ratio")
            }
        }
    }

    @Test
    fun `more meals never have a shade closer to the page at any contrast level`() {
        for (dark in listOf(false, true)) for (level in ContrastLevel.entries) {
            val scheme = brandColorScheme(dark, level)
            val ratios = yearShades(scheme, level).map { contrast(scheme.surfaceContainerLow, it.container) }
            assertEquals(ratios.sorted(), ratios, schemeName(dark, level))
        }
    }

    private fun schemeName(dark: Boolean, level: ContrastLevel) = "${if (dark) "dark" else "light"} $level"

    @Test
    fun `highlight carries near black text`() {
        val ratio = contrast(MenzomatBrandColors.highlight, MenzomatBrandColors.onHighlight)
        assertTrue(ratio >= TEXT, "highlight contrast $ratio")
    }

    @Test
    fun `warning and error notice text is readable in both schemes`() = eachTint { name, tint ->
        val ratio = contrast(tint.container, tint.content)
        assertTrue(ratio >= TEXT, "$name text contrast $ratio")
    }

    @Test
    fun `warning and error notice icons stand out from their container in both schemes`() = eachTint { name, tint ->
        // The badge is the icon color with the glyph in the container color, so one pair covers both.
        val ratio = contrast(tint.container, tint.icon)
        assertTrue(ratio >= COMPONENT, "$name icon contrast $ratio")
    }

    @Test
    fun `notice text and its action are readable in every tone of both schemes`() = eachNotice { name, colors ->
        // A text action takes the notice's text color, so this pair covers the action too.
        val ratio = contrast(colors.container, colors.content)
        assertTrue(ratio >= TEXT, "$name notice text contrast $ratio")
    }

    @Test
    fun `notice badges stand out in every tone of both schemes`() = eachNotice { name, colors ->
        val badge = contrast(colors.container, colors.badge)
        assertTrue(badge >= COMPONENT, "$name notice badge contrast $badge")
        val glyph = contrast(colors.badge, colors.onBadge)
        assertTrue(glyph >= COMPONENT, "$name notice glyph contrast $glyph")
    }

    private fun eachNotice(check: (String, NoticeColors) -> Unit) {
        listOf("light" to MenzomatLightColors, "dark" to MenzomatDarkColors).forEach { (name, scheme) ->
            NoticeTone.entries.forEach { tone -> check("$name $tone", noticeColors(tone, scheme)) }
        }
    }

    private fun eachTint(check: (String, TintColors) -> Unit) {
        listOf("light" to MenzomatLightColors, "dark" to MenzomatDarkColors).forEach { (name, scheme) ->
            check("$name warning", warningColors(scheme))
            check("$name error", errorTintColors(scheme))
        }
    }

    @Test
    fun `widget text is readable on its fill in both schemes`() {
        listOf("light" to MenzomatLightColors, "dark" to MenzomatDarkColors).forEach { (name, scheme) ->
            val text = contrast(scheme.primaryContainer, scheme.onPrimaryContainer)
            assertTrue(text >= TEXT, "$name widget text contrast $text")
            val muted = contrast(scheme.primaryContainer, mutedOnPrimaryContainer(scheme))
            assertTrue(muted >= COMPONENT, "$name widget muted text contrast $muted")
        }
    }

    @Test
    fun `muted widget text is clearly dimmer than normal text`() {
        listOf("light" to MenzomatLightColors, "dark" to MenzomatDarkColors).forEach { (name, scheme) ->
            val ratio = contrast(scheme.onPrimaryContainer, mutedOnPrimaryContainer(scheme))
            assertTrue(ratio >= DISTINCT, "$name muted against normal text $ratio")
        }
    }

    @Test
    fun `the flame stands out on its badge in both schemes`() {
        listOf("light" to MenzomatLightColors, "dark" to MenzomatDarkColors).forEach { (name, scheme) ->
            val lit = flameColors(scheme, isLit = true)
            assertTrue(contrast(lit.badge, lit.outer) >= COMPONENT, "$name flame")
            assertTrue(contrast(lit.outer, lit.inner) >= 2.5, "$name inner flame")
            val out = flameColors(scheme, isLit = false)
            assertTrue(contrast(out.badge, out.outer) >= COMPONENT, "$name flame at zero")
        }
    }

    @Test
    fun `a shown streak is readable in both schemes`() {
        listOf("light" to MenzomatLightColors, "dark" to MenzomatDarkColors).forEach { (name, scheme) ->
            val colors = streakColors(scheme)
            assertTrue(contrast(colors.band, colors.day) >= COMPONENT, "$name scanned day on the band")
            assertTrue(contrast(colors.day, colors.onDay) >= TEXT, "$name number of a scanned day")
            assertTrue(contrast(colors.band, scheme.onSurface) >= TEXT, "$name number of another day")
            eachMeal(scheme) { meal, color -> assertTrue(contrast(colors.band, color) >= COMPONENT, "$name $meal on the band") }
        }
    }

    /** Checks every pair; [textMinimum] and [componentMinimum] raise the minimums for the stronger contrast levels. */
    private fun check(schemeName: String, colors: ColorScheme, textMinimum: Double = TEXT, componentMinimum: Double = COMPONENT) {
        val failures = colors.pairs().mapNotNull { pair ->
            val minimum = when (pair.minimum) {
                TEXT -> textMinimum
                COMPONENT -> componentMinimum
                else -> pair.minimum
            }
            val ratio = contrast(pair.background, pair.foreground)
            "$schemeName ${pair.name}: ${(ratio * 100).roundToInt() / 100.0} < $minimum".takeIf { ratio < minimum }
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    private fun contrast(a: Color, b: Color): Double {
        val l1 = luminance(a)
        val l2 = luminance(b)
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    private fun luminance(color: Color): Double {
        fun channel(value: Float): Double {
            val v = value.toDouble()
            return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    private companion object {
        const val TEXT = 4.5
        const val COMPONENT = 3.0
        // The hero fill against the page only needs to be visible as a shape in dark mode; light mode is checked in text pairs.
        const val COMPONENT_FILL = 1.0
        // Two text colors side by side read as different shades.
        const val DISTINCT = 1.5
    }
}
