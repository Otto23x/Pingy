package it.pingy.sport.wear

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import it.pingy.sport.core.Presets
import it.pingy.sport.core.Readiness
import it.pingy.sport.core.SessionKind
import it.pingy.sport.core.Side
import it.pingy.sport.core.Sport
import it.pingy.sport.core.Stats
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Anteprime delle schermate dell'orologio, salvate in build/anteprime per controllarle a occhio. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w227dp-h227dp-small-notlong-round-watch-xhdpi")
class ScreensPreviewTest {

    private fun shot(name: String, s: UiState) = captureRoboImage("build/anteprime/orologio-$name.png") {
        CompositionLocalProvider(LocalInspectionMode provides true) { WearRoot(s) }
    }

    private val tennis = Presets.forSport(Sport.TENNIS).first().format
    private fun liveState(points: Int, seed: Int = 3): UiState {
        val lm = Samples.live(tennis, points, seed)
        return UiState(screen = Screen.LIVE, sport = Sport.TENNIS, format = tennis, view = lm.view(), hr = 142, strokeCount = 87, pointsPlayed = lm.points.size)
    }

    @Test fun benvenuto() = shot("00-benvenuto", UiState(screen = Screen.WELCOME))
    @Test fun home() = shot("01-home", UiState())
    @Test fun sport() = shot("02-sport", UiState(screen = Screen.SPORT))
    @Test fun formato() = shot("03-formato", UiState(screen = Screen.FORMAT, sport = Sport.TENNIS))
    @Test fun partita() = shot("04-partita", liveState(37))
    @Test fun partitaPingPong() {
        val f = Presets.forSport(Sport.TABLE_TENNIS).first().format
        val lm = Samples.live(f, 14, 5)
        shot("05-partita-pingpong", UiState(screen = Screen.LIVE, sport = Sport.TABLE_TENNIS, format = f, view = lm.view(), hr = 131, pointsPlayed = lm.points.size))
    }
    @Test fun partitaPressione() {
        val lm = Samples.live(tennis, 60, 8, 0.7)
        shot("04b-partita-tiebreak", UiState(screen = Screen.LIVE, sport = Sport.TENNIS, format = tennis, view = lm.view(), hr = 158, strokeCount = 140, pointsPlayed = lm.points.size))
    }
    @Test fun pausa() = shot("06-pausa", liveState(37).copy(paused = true))
    @Test fun come() = shot("07-come-punto-mio", liveState(37).copy(askHowFor = Side.ME))
    @Test fun comeAvv() = shot("08-come-punto-avversario", liveState(37).copy(askHowFor = Side.OPP))
    @Test fun riepilogo() {
        val m = Samples.match(Sport.TENNIS, 0, 11, 0.6)
        shot("09-riepilogo", UiState(screen = Screen.SUMMARY, sport = Sport.TENNIS, summary = m))
    }
    @Test fun riscaldamento() = shot("10-riscaldamento", UiState(screen = Screen.WARMUP, kind = SessionKind.WARMUP, hr = 118, strokeCount = 46, readiness = Readiness(0.65f, true, true, false, "Ancora un paio di minuti")))
    @Test fun impostazioni() = shot("11-impostazioni", UiState(screen = Screen.SETTINGS))
    @Test fun calcolaStats() { Stats.summarize(Samples.match(Sport.PADEL, 0, 13)) }
}
