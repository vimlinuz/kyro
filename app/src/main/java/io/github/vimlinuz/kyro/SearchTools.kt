package io.github.vimlinuz.kyro

import java.math.BigDecimal
import java.math.MathContext

// Bounded arithmetic only. Never evaluate search text as a script.
internal fun calculate(text: String): String? {
    if (text.length !in 1..160) return null
    return try {
        Arithmetic(text).evaluate().stripTrailingZeros().toPlainString()
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: ArithmeticException) {
        null
    }
}

private class Arithmetic(
    val text: String,
) {
    private var pos = 0
    private val precision = MathContext.DECIMAL128

    fun evaluate(): BigDecimal {
        val result = sum()
        require(pos == text.length)
        return result
    }

    private fun take(vararg options: Char): Boolean {
        while (text.getOrNull(pos)?.isWhitespace() == true) pos++
        if (pos >= text.length || text[pos] !in options) return false
        pos++
        return true
    }

    private fun sum(): BigDecimal {
        var n = product()
        while (true) {
            n =
                when {
                    take('+') -> n.add(product(), precision)
                    take('-', '−') -> n.subtract(product(), precision)
                    else -> return n
                }
        }
    }

    private fun product(): BigDecimal {
        var n = factor()
        while (true) {
            n =
                when {
                    take('*', '×') -> n.multiply(factor(), precision)
                    take('/', '÷') -> n.divide(factor(), precision)
                    else -> return n
                }
        }
    }

    private fun factor(): BigDecimal {
        val negative = take('-', '−')
        val n =
            if (take('(')) {
                sum().also { require(take(')')) }
            } else {
                val start = pos
                while (pos < text.length && (text[pos] in '0'..'9' || text[pos] == '.')) pos++
                text.substring(start, pos).toBigDecimal()
            }
        val signed = if (negative) -n else n
        return if (take('%')) signed.movePointLeft(2) else signed
    }
}

internal sealed interface QuickAction {
    data class Timer(
        val seconds: Int,
    ) : QuickAction

    data class Alarm(
        val hour: Int,
        val minute: Int,
    ) : QuickAction

    data object Camera : QuickAction
}

private val timer = Regex("""timer\s+(\d{1,5})\s*([smh])""")
private val alarm = Regex("""alarm\s+([01]?\d|2[0-3]):([0-5]\d)""")

internal fun quickAction(term: String): QuickAction? {
    val command = term.trim().lowercase()
    if (command == "camera") return QuickAction.Camera
    timer.matchEntire(command)?.let {
        val (n, unit) = it.destructured
        val seconds =
            n.toInt() *
                when (unit) {
                    "h" -> 3600
                    "m" -> 60
                    else -> 1
                }
        if (seconds in 1..86400) return QuickAction.Timer(seconds)
    }
    alarm.matchEntire(command)?.let {
        return QuickAction.Alarm(it.groupValues[1].toInt(), it.groupValues[2].toInt())
    }
    return null
}
