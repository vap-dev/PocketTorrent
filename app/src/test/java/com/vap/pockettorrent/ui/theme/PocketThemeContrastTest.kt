package com.vap.pockettorrent.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.pow
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Регрессия светлой темы: после перехода экранов на цвета MaterialTheme
 * семантические цвета должны оставаться читаемыми на light/dark поверхностях.
 */
class PocketThemeContrastTest {

    @Test
    fun lightThemeSemanticColorsMeetContrastOnBackgroundAndSurface() {
        assertReadable(LightColors)
    }

    @Test
    fun darkThemeSemanticColorsMeetContrastOnBackgroundAndSurface() {
        assertReadable(DarkColors)
    }

    private fun assertReadable(scheme: ColorScheme) {
        val backgrounds = listOf("background" to scheme.background, "surface" to scheme.surface)
        val roles = listOf(
            "primary" to scheme.primary,
            "secondary" to scheme.secondary,
            "tertiary" to scheme.tertiary,
            "error" to scheme.error,
            "onSurfaceVariant" to scheme.onSurfaceVariant
        )
        roles.forEach { (roleName, role) ->
            backgrounds.forEach { (backgroundName, background) ->
                assertContrast("$roleName on $backgroundName", role, background)
            }
        }

        assertContrast("onBackground on background", scheme.onBackground, scheme.background)
        assertContrast("onSurface on surface", scheme.onSurface, scheme.surface)
        assertContrast("onPrimary on primary", scheme.onPrimary, scheme.primary)
        assertContrast("onSecondary on secondary", scheme.onSecondary, scheme.secondary)
        assertContrast("onTertiary on tertiary", scheme.onTertiary, scheme.tertiary)
        assertContrast("onError on error", scheme.onError, scheme.error)
    }

    private fun assertContrast(label: String, foreground: Color, background: Color) {
        val ratio = contrastRatio(foreground, background)
        assertTrue(
            "$label: contrast $ratio < 4.5",
            ratio >= 4.5
        )
    }

    private fun contrastRatio(first: Color, second: Color): Double {
        val l1 = relativeLuminance(first)
        val l2 = relativeLuminance(second)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(color: Color): Double {
        val r = linearize(color.red.toDouble())
        val g = linearize(color.green.toDouble())
        val b = linearize(color.blue.toDouble())
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun linearize(channel: Double): Double =
        if (channel <= 0.03928) channel / 12.92
        else ((channel + 0.055) / 1.055).pow(2.4)
}
