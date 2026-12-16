package it.pingy.sport.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Repo.init(this)
        setContent {
            val dark = isSystemInDarkTheme()
            val scheme = if (dark) darkColorScheme(primary = Accent, secondary = Opp, background = Color(0xFF0B0F14), surface = Color(0xFF141A22))
            else lightColorScheme(primary = Accent, secondary = Opp, background = Color(0xFFF4F6F9), surface = Color.White)
            MaterialTheme(colorScheme = scheme) { PingyPhoneApp() }
        }
    }

    override fun onResume() {
        super.onResume()
        Repo.reload()
    }
}

val Accent = Color(0xFFFF6B35)
val Opp = Color(0xFF14B8A6)
val Gold = Color(0xFFF5B301)
val Danger = Color(0xFFEF4444)
