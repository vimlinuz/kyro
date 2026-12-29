package io.github.vimlinuz.kyro

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperTest {
    @Test
    fun contrastAccountsForDimming() {
        assertTrue(darkInk(Color.White, 0f))
        assertTrue(darkInk(Color.White, 0.25f))
        assertFalse(darkInk(Color.White, 0.64f))
        assertFalse(darkInk(Color.Black, 0f))
    }
}
