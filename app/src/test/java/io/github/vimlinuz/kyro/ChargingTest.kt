package io.github.vimlinuz.kyro

import android.os.BatteryManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChargingTest {
    @Test fun tracksChargingWithDifferentBatteryScales() {
        assertEquals(72, chargingPercent(BatteryManager.BATTERY_STATUS_CHARGING, 144, 200))
        assertEquals(0, chargingPercent(BatteryManager.BATTERY_STATUS_CHARGING, 0, 100))
    }

    @Test fun stopsWhenChargingEndsOrIsSuspended() {
        for (status in listOf(
            BatteryManager.BATTERY_STATUS_DISCHARGING,
            BatteryManager.BATTERY_STATUS_NOT_CHARGING,
            BatteryManager.BATTERY_STATUS_FULL,
            BatteryManager.BATTERY_STATUS_UNKNOWN,
        )) {
            assertNull(chargingPercent(status, 100, 100))
        }
    }

    @Test fun rejectsInvalidBatteryReadings() {
        assertNull(chargingPercent(BatteryManager.BATTERY_STATUS_CHARGING, 0, 0))
        assertNull(chargingPercent(BatteryManager.BATTERY_STATUS_CHARGING, -1, 100))
        assertNull(chargingPercent(BatteryManager.BATTERY_STATUS_CHARGING, 101, 100))
    }
}
