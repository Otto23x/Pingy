package it.pingy.sport.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Repo.init(this)
        setContent { RacquetTheme { PingyPhoneApp() } }
    }

    override fun onResume() {
        super.onResume()
        Repo.reload()
        // sincronizzazione automatica a ogni apertura: le partite arrivano anche se il telefono era spento
        Repo.syncNow(silent = true)
    }
}
