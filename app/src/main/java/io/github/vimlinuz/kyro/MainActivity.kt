package io.github.vimlinuz.kyro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        setContent {
            MaterialTheme(
                colorScheme =
                    darkColorScheme(
                        onBackground = Color(0xFFF2F4F7),
                        onSurfaceVariant = Color(0xFF9198A1),
                        primary = Color(0xFFF2F4F7),
                    ),
            ) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.64f)).safeDrawingPadding()) {
                    Home()
                }
            }
        }
    }
}
