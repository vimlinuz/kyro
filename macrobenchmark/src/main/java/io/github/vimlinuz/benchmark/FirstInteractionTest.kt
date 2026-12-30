package io.github.vimlinuz.benchmark

import android.os.Bundle
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Test

class FirstInteractionTest {
    @Test
    fun coldSearch() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(instrumentation)
        val pkg = "io.github.vimlinuz.kyro.startup"
        val component = "$pkg/io.github.vimlinuz.kyro.MainActivity"
        val w = device.displayWidth
        val y = device.displayHeight * 42 / 100
        repeat(5) {
            device.pressHome()
            device.executeShellCommand("am force-stop $pkg")
            SystemClock.sleep(1000)
            val start = SystemClock.elapsedRealtime()
            val output = device.executeShellCommand("am start -W -n $component")
            check("LaunchState: COLD" in output) { output }
            device.swipe(w * 82 / 100, y, w * 14 / 100, y, 24)
            check(device.wait(Until.hasObject(By.pkg(pkg).clazz("android.widget.EditText").focused(true)), 3000))
            val focused = SystemClock.elapsedRealtime() - start
            device.executeShellCommand("input text calc")
            check(device.wait(Until.hasObject(By.pkg(pkg).text("calc")), 3000))
            check(device.wait(Until.hasObject(By.pkg(pkg).text("Calculator")), 3000))
            val result = SystemClock.elapsedRealtime() - start
            instrumentation.sendStatus(
                0,
                Bundle().apply { putString("stream", "coldSearch focusMs=$focused resultMs=$result\n") },
            )
        }
    }
}
