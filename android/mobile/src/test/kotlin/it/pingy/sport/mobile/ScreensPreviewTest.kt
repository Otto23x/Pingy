package it.pingy.sport.mobile

import androidx.compose.runtime.Composable
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import androidx.compose.foundation.layout.size
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Anteprime delle schermate del telefono, in tema scuro e chiaro, salvate in build/anteprime. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class ScreensPreviewTest {
    private val history = Samples.history()

    private fun shot(name: String, dark: Boolean = true, content: @Composable () -> Unit) =
        captureRoboImage("build/anteprime/telefono-$name${if (dark) "" else "-chiaro"}.png") { RacquetTheme(dark = dark) { content() } }

    @Test fun partite() = shot("01-partite") { PhoneRoot(Tab.MATCHES, null, history, {}, {}) }
    @Test fun partiteChiaro() = shot("01-partite", dark = false) { PhoneRoot(Tab.MATCHES, null, history, {}, {}) }
    @Test fun vuoto() = shot("02-vuoto") { PhoneRoot(Tab.MATCHES, null, emptyList(), {}, {}) }
    @Test fun dettaglio() = shot("03-dettaglio") { PhoneRoot(Tab.MATCHES, history.first().setup.id, history, {}, {}) }
    @Test fun dettaglioChiaro() = shot("03-dettaglio", dark = false) { PhoneRoot(Tab.MATCHES, history.first().setup.id, history, {}, {}) }
    @Test fun progressi() = shot("04-progressi") { PhoneRoot(Tab.PROGRESS, null, history, {}, {}) }
    @Test fun obiettivi() = shot("05-obiettivi") { PhoneRoot(Tab.GOALS, null, history, {}, {}) }
    @Test fun allenati() = shot("06-allenati") { PhoneRoot(Tab.TRAIN, null, history, {}, {}) }
    @Test fun icona() = captureRoboImage("build/anteprime/telefono-00-icona.png") {
        // l'icona adattiva non passa da painterResource: la disegna una ImageView
        androidx.compose.ui.viewinterop.AndroidView(
            factory = { android.widget.ImageView(it).apply { setImageResource(R.mipmap.ic_launcher) } },
            modifier = androidx.compose.ui.Modifier.size(androidx.compose.ui.unit.Dp(192f)),
        )
    }
    @Test fun impostazioni() = shot("07-impostazioni") { PhoneRoot(Tab.SETTINGS, null, history, {}, {}) }
    @Test fun impostazioniChiaro() = shot("07-impostazioni", dark = false) { PhoneRoot(Tab.SETTINGS, null, history, {}, {}) }
}
