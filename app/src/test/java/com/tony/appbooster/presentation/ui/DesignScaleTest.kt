package com.tony.appbooster.presentation.ui

import com.tony.appbooster.presentation.ui.theme.designDensityFactor
import com.tony.appbooster.presentation.ui.theme.designFontScale
import org.junit.Assert.assertEquals
import org.junit.Test

/** Verifies that zoomed phones keep the proportions of the 390 dp design. */
class DesignScaleTest {

    @Test
    fun `narrow phones shrink to the design width`() {
        assertEquals(320f / 390f, designDensityFactor(320), 0.0001f)
        assertEquals(360f / 390f, designDensityFactor(360), 0.0001f)
    }

    @Test
    fun `design width and wider keep the system density`() {
        listOf(390, 411, 600, 0).forEach { assertEquals(1f, designDensityFactor(it), 0f) }
    }

    @Test
    fun `tiny windows never shrink beyond a readable size`() {
        assertEquals(300f / 390f, designDensityFactor(200), 0.0001f)
    }

    @Test
    fun `manufacturer text enlargement is absorbed`() {
        listOf(1f, 1.15f, 1.3f).forEach { assertEquals(1f, designFontScale(it), 0f) }
    }

    @Test
    fun `accessibility text sizes still enlarge and small text stays small`() {
        assertEquals(2f / 1.3f, designFontScale(2f), 0.0001f)
        assertEquals(0.85f, designFontScale(0.85f), 0f)
    }
}
