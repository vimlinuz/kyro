package io.github.vimlinuz.kyro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchToolsTest {
    @Test fun decimalsPrecedenceAndPercentages() {
        assertEquals("150", calculate("1250 * 12 / 100"))
        assertEquals("0.3", calculate("0.1 + 0.2"))
        assertEquals("-11", calculate("-(2 + 3) × 4 ÷ 2 − 1"))
        assertEquals("31", calculate("1 + 200 * 15%"))
    }

    @Test fun incompleteOrUnsafeExpressionsHaveNoResult() {
        for (text in listOf("", "(", "2+", "1 2", "3/0", "1..3", "1e9999", "(".repeat(5000))) assertNull(calculate(text))
    }

    @Test fun commandsRequireCompleteValidArguments() {
        assertEquals(QuickAction.Timer(900), quickAction("Timer 15m"))
        assertEquals(QuickAction.Alarm(6, 30), quickAction("alarm 6:30"))
        assertEquals(QuickAction.Camera, quickAction("camera"))
        for (text in listOf("timer 0m", "timer 15", "timer 99999h", "alarm 24:00", "alarm 9:60")) assertNull(quickAction(text))
    }
}
