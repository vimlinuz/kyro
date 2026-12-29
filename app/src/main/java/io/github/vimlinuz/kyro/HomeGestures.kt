package io.github.vimlinuz.kyro

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource

class HomeGestures : AccessibilityService() {
    override fun onServiceConnected() {
        connected = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (connected === this) connected = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    companion object {
        private var connected: HomeGestures? = null

        fun notifications() = connected?.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) == true

        val available get() = connected != null

        fun quickSettings() = connected?.performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS) == true

        fun recents() = connected?.performGlobalAction(GLOBAL_ACTION_RECENTS) == true

        fun lock() = Build.VERSION.SDK_INT >= 28 && connected?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) == true
    }
}

@Composable
internal fun GestureSetup(dismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Enable Kyro gestures?") },
        text = {
            Text(stringResource(R.string.gesture_description) + "\n\nIn Accessibility, select Kyro gestures under installed services.")
        },
        confirmButton = {
            TextButton(onClick = {
                dismiss()
                context.openExternal(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }) { Text("Open Accessibility") }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } },
    )
}
