package io.github.vimlinuz.kyro

import androidx.datastore.preferences.core.mutablePreferencesOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioLevelsTest {
    @Test fun silenceAndExtremesAreBounded() {
        val input = ByteArray(512)
        for (count in listOf(5, 9, 20, 32, 56)) {
            val levels = FloatArray(count)
            input.fill(0)
            sampleLevels(input, levels, false)
            assertTrue(levels.all { it == 0f })
            input[2] = -128
            input[511] = 127
            sampleLevels(input, levels, false)
            assertEquals(1f, levels.first())
            assertEquals(1f, levels.last())
            input.fill(-128)
            sampleLevels(input, levels, true)
            assertTrue(levels.all { it in 0.49f..0.51f })
        }
    }

    @Test fun backupNeverEnablesOutputCapture() {
        val values = mutablePreferencesOf()
        MusicPage.entries.forEach { values[it.visual.reactive.key] = true }
        assertTrue(SettingsBackup.decode(SettingsBackup.encode(values).inputStream()).asMap().isEmpty())
    }
}
