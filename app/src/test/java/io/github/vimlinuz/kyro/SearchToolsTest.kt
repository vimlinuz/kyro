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
}
