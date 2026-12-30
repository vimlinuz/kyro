package io.github.vimlinuz.benchmark

import android.os.SystemClock
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test

private const val LAUNCHER = "io.github.vimlinuz.kyro"

@OptIn(androidx.benchmark.macro.ExperimentalMacrobenchmarkApi::class)
class LauncherBenchmark {
    @get:Rule
    val benchmark = MacrobenchmarkRule()

    @Test
    fun openSearch() = frames { search() }

    @Test
    fun singleKey() =
        frames(setup = { search() }) {
            device.executeShellCommand("input text c")
            check(device.wait(Until.hasObject(By.text("c").clazz("android.widget.EditText")), 2000))
        }

    @Test
    fun typeQuery() =
        frames(setup = { search() }) {
            device.executeShellCommand("input text calc")
            check(device.wait(Until.hasObject(By.text("calc")), 2000))
        }

    @Test
    fun dismissKeyboard() =
        frames(setup = { search() }) {
            device.pressBack()
        }

    @Test
    fun scrubAlphabet() =
        frames(setup = { rail(65, 28) }) {
            rail(28, 65)
        }

    private fun MacrobenchmarkScope.search() {
        val w = device.displayWidth
        val y = device.displayHeight * 42 / 100
        device.swipe(w * 82 / 100, y, w * 14 / 100, y, 64)
        check(device.wait(Until.hasObject(By.clazz("android.widget.EditText").pkg(LAUNCHER).focused(true)), 2000))
    }

    private fun MacrobenchmarkScope.rail(
        start: Int,
        end: Int,
    ) {
        val x = device.displayWidth * 945 / 1000
        val h = device.displayHeight
        device.swipe(x, h * start / 100, x, h * end / 100, 110)
        check(device.wait(Until.hasObject(By.descStartsWith("Jump to letter")), 2000))
    }

    private fun frames(
        setup: MacrobenchmarkScope.() -> Unit = {},
        action: MacrobenchmarkScope.() -> Unit,
    ) = benchmark.measureRepeated(
        packageName = LAUNCHER,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Ignore(),
        iterations = 5,
        setupBlock = {
            startActivityAndWait()
            SystemClock.sleep(600)
            setup()
            SystemClock.sleep(600)
        },
    ) {
        action()
        SystemClock.sleep(600)
    }
}
