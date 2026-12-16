package it.pingy.sport.wear

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import it.pingy.sport.core.How
import it.pingy.sport.core.Presets
import it.pingy.sport.core.SessionKind
import it.pingy.sport.core.Side
import it.pingy.sport.core.SpeedEstimator
import it.pingy.sport.core.Sport
import it.pingy.sport.core.Stats
import it.pingy.sport.core.StrokeType
import it.pingy.sport.core.Wrist
import kotlinx.coroutines.delay

private val Orange = Color(0xFFFF6B35)
private val Teal = Color(0xFF14B8A6)
private val Gold = Color(0xFFF5B301)
private val Red = Color(0xFFF87171)
private val Panel = Color(0xFF1B2330)

@Composable
fun PingyWearApp() {
    val s by Session.state.collectAsState()
    MaterialTheme {
        Scaffold(timeText = { if (s.screen != Screen.LIVE) TimeText() }) {
            BackHandler(enabled = s.screen != Screen.HOME) { back(s) }
            when (s.screen) {
                Screen.HOME -> Home(s)
                Screen.SPORT -> SportPick(s)
                Screen.FORMAT -> FormatPick(s)
                Screen.SERVE -> ServePick(s)
                Screen.LIVE -> Live(s)
                Screen.SUMMARY -> Summary(s)
                Screen.WARMUP -> WarmupScreen(s)
                Screen.DRILL_PICK -> DrillPick(s)
                Screen.DRILL -> DrillScreen(s)
                Screen.SETTINGS -> SettingsScreen(s)
                Screen.CALIBRATE -> Calibrate(s)
            }
        }
    }
}

/** Indietro: durante la partita non si esce per errore, si va al riepilogo. */
private fun back(s: UiState) = when (s.screen) {
    Screen.LIVE -> Session.finishToSummary()
    Screen.SUMMARY -> Session.go(Screen.LIVE)
    Screen.FORMAT -> Session.go(Screen.SPORT)
    Screen.SERVE -> Session.go(Screen.FORMAT)
    Screen.WARMUP, Screen.DRILL -> Session.stop(save = true)
    Screen.CALIBRATE -> Session.stop(save = false)
    else -> Session.go(Screen.HOME)
}

@Composable
private fun Menu(content: androidx.wear.compose.foundation.lazy.ScalingLazyListScope.() -> Unit) {
    ScalingLazyColumn(modifier = Modifier.fillMaxSize(), content = content)
}

@Composable
private fun Title(text: String) = Text(text, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp))

@Composable
private fun Note(text: String, color: Color = Color(0xFFA3B1C2)) = Text(text, fontSize = 12.sp, color = color, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

@Composable
private fun Item(label: String, sub: String? = null, primary: Boolean = false, onClick: () -> Unit) = Chip(
    onClick = onClick,
    label = { Text(label, maxLines = 2) },
    secondaryLabel = if (sub != null) { { Text(sub, maxLines = 2) } } else null,
    colors = if (primary) ChipDefaults.primaryChipColors(backgroundColor = Orange) else ChipDefaults.secondaryChipColors(),
    modifier = Modifier.fillMaxWidth(),
)

/* ═══ Home ═══ */
@Composable
private fun Home(s: UiState) = Menu {
    item { Title("Racquet") }
    s.message?.let { m -> item { Note(m, Teal) } }
    if (Session.hasLive()) item { Item("Riprendi la partita", primary = true) { Session.go(Screen.LIVE) } }
    item { Item("Partita", "Segna i punti, al resto pensano i sensori", primary = !Session.hasLive()) { Session.chooseKind(SessionKind.MATCH); Session.go(Screen.SPORT) } }
    item { Item("Riscaldamento", "Ti dice quando sei pronto") { Session.chooseKind(SessionKind.WARMUP); Session.go(Screen.SPORT) } }
    item { Item("Allenamento", "Esercizi a obiettivo") { Session.chooseKind(SessionKind.DRILL); Session.go(Screen.SPORT) } }
    item { Item("Sincronizza con il telefono") { Session.syncNow() } }
    item { Item("Impostazioni") { Session.go(Screen.SETTINGS) } }
}

/* ═══ Impostazione: sport, formato, chi batte ═══ */
@Composable
private fun SportPick(s: UiState) = Menu {
    item { Title(when (s.kind) { SessionKind.MATCH -> "Che sport?"; SessionKind.WARMUP -> "Riscaldamento"; SessionKind.DRILL -> "Allenamento" }) }
    if (!Session.profile.watchOnRacketArm) item { Note("L'orologio non è sul braccio della racchetta: conto punti, battito e passi, non i colpi.", Gold) }
    for (sp in Sport.values()) item {
        Item(sp.label) {
            when (s.kind) {
                SessionKind.MATCH -> Session.chooseSport(sp)
                SessionKind.WARMUP -> Session.startWarmup(sp)
                SessionKind.DRILL -> { Session.chooseSport(sp); Session.go(Screen.DRILL_PICK) }
            }
        }
    }
}

@Composable
private fun FormatPick(s: UiState) = Menu {
    item { Title("A quanto si gioca?") }
    for (p in Presets.forSport(s.sport)) item { Item(p.name, p.format.describe()) { Session.chooseFormat(p.format) } }
}

@Composable
private fun ServePick(s: UiState) = Menu {
    item { Title("Chi batte per primo?") }
    if (s.format.doubles) {
        item { Item("Noi, batto io", primary = true) { Session.startMatch(Side.ME, true) } }
        item { Item("Noi, batte il compagno") { Session.startMatch(Side.ME, false) } }
        item { Item("Loro, poi batto io") { Session.startMatch(Side.OPP, true) } }
        item { Item("Loro, poi il compagno") { Session.startMatch(Side.OPP, false) } }
    } else {
        item { Item("Io", primary = true) { Session.startMatch(Side.ME, true) } }
        item { Item("Avversario") { Session.startMatch(Side.OPP, true) } }
    }
}

/* ═══ Partita: tocco a sinistra = punto tuo, a destra = avversario; pressione lunga = annulla ═══ */
@Composable
private fun Live(s: UiState) {
    val v = s.view ?: return
    when {
        s.askHowFor != null -> { HowOverlay(s.askHowFor, s.version); return }
        s.question != null -> { QuestionOverlay(s); return }
        s.recap.isNotEmpty() -> { RecapOverlay(s.recap); return }
    }
    if (v.finished) { LaunchedEffect(s.version) { delay(600); Session.finishToSummary() } }
    Box(Modifier.fillMaxSize().background(Color(0xFF0A0E14))) {
        Row(Modifier.fillMaxSize()) {
            Half(Side.ME, v.points.first, v, Orange, Modifier.weight(1f))
            Box(Modifier.fillMaxHeight().width(2.dp).background(Color(0xFF263041)))
            Half(Side.OPP, v.points.second, v, Teal, Modifier.weight(1f))
        }
        Column(Modifier.align(Alignment.TopCenter).padding(top = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val sets = v.completedSets.joinToString(" ") { "${it.first}-${it.second}" }
            val games = if (s.sport.usesGames) "${v.games.first}-${v.games.second}" else "${v.setsWon.first}-${v.setsWon.second}"
            Text(listOf(sets, games).filter { it.isNotBlank() }.joinToString("  "), fontSize = 12.sp, color = Color(0xFFA3B1C2))
            (v.pressure.label(s.sport) ?: v.note)?.let { Text(it, fontSize = 11.sp, color = Gold, fontWeight = FontWeight.Bold) }
        }
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(listOfNotNull(s.hr?.let { "♥ $it" }, if (s.strokeCount > 0) "${s.strokeCount} colpi" else null).joinToString("  "), fontSize = 11.sp, color = Color(0xFFA3B1C2))
            Text("tieni premuto: annulla", fontSize = 9.sp, color = Color(0xFF6B7A8C))
        }
    }
}

@Composable
private fun Half(side: Side, score: String, v: it.pingy.sport.core.ScoreView, color: Color, modifier: Modifier) {
    val serving = v.server == side
    Box(
        modifier.fillMaxHeight().pointerInput(side) {
            detectTapGestures(onTap = { Session.point(side) }, onLongPress = { Session.undo() }, onDoubleTap = { Session.buzzScore() })
        },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (side == Side.ME) "TU" else "AVV", fontSize = 12.sp, color = Color(0xFFA3B1C2), fontWeight = FontWeight.Bold)
            Text(score, fontSize = if (score.length > 2) 34.sp else 46.sp, color = color, fontWeight = FontWeight.Bold)
            Text(if (serving) (if (side == Side.ME && !v.wearerServes) "● compagno" else "● batte") else " ", fontSize = 11.sp, color = Gold)
        }
    }
}

/** Secondo tocco: come è finito il punto. Le scritte cambiano in base a chi lo ha vinto. */
@Composable
private fun HowOverlay(winner: Side, version: Int) {
    LaunchedEffect(version) { delay(4500); Session.how(null) }
    val mine = winner == Side.ME
    Menu {
        item { Title(if (mine) "Punto tuo: come?" else "Punto avversario: come?") }
        item { Item(if (mine) "Tuo vincente" else "Suo vincente", primary = true) { Session.how(How.WINNER) } }
        item { Item(if (mine) "Suo errore forzato" else "Tuo errore forzato") { Session.how(How.FORCED) } }
        item { Item(if (mine) "Suo errore gratuito" else "Tuo errore gratuito") { Session.how(How.UNFORCED) } }
        item { Item("Salta") { Session.how(null) } }
    }
}

@Composable
private fun QuestionOverlay(s: UiState) {
    val q = s.question ?: return
    LaunchedEffect(q) { delay(8000); Session.answer(null) }
    Menu {
        item { Title(q.prompt) }
        item { Note("Aiuta l'orologio a riconoscere i tuoi colpi") }
        for (o in q.options) item { Item(o.label) { Session.answer(o) } }
        item { Item("Non so") { Session.answer(null) } }
    }
}

@Composable
private fun RecapOverlay(lines: List<String>) {
    LaunchedEffect(lines) { delay(10_000); Session.closeRecap() }
    Menu {
        item { Title("Cambio campo") }
        for (l in lines) item { Text(l, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) }
        item { Item("Continua", primary = true) { Session.closeRecap() } }
    }
}

/* ═══ Riepilogo e salvataggio ═══ */
@Composable
private fun Summary(s: UiState) {
    val r = s.summary ?: return
    val sum = remember(r) { Stats.summarize(r) }
    Menu {
        item { Title(if (r.finished) (if (r.winner == Side.ME) "Hai vinto!" else "Partita persa") else "Partita in corso") }
        item { Note(r.scoreText.ifBlank { "Nessun set concluso" }) }
        item { Note("Punti ${sum.pointsWon}-${sum.pointsLost} · ${sum.strokesTotal} colpi · ${sum.durationMin} min") }
        sum.hrAvg?.let { item { Note("Battito medio $it, massimo ${sum.hrMax}") } }
        sum.focus.score?.let { item { Note("Focus $it (indicativo)") } }
        item { Item(if (r.finished) "Salva" else "Salva come incompleta", primary = true) { Session.stop(save = true) } }
        if (r.points.isNotEmpty()) item { Item("Annulla ultimo punto") { Session.undo(); Session.go(Screen.LIVE) } }
        if (!r.finished) item { Item("Torna alla partita") { Session.go(Screen.LIVE) } }
        item { Item("Scarta") { Session.stop(save = false) } }
    }
}

/* ═══ Riscaldamento ═══ */
@Composable
private fun WarmupScreen(s: UiState) {
    val r = s.readiness
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(progress = r?.score ?: 0f, modifier = Modifier.fillMaxSize().padding(4.dp), indicatorColor = if ((r?.score ?: 0f) >= 0.99f) Teal else Orange, strokeWidth = 6.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Text(r?.message ?: "Inizia a palleggiare", textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Note(listOfNotNull(s.hr?.let { "♥ $it" }, "${s.strokeCount} colpi").joinToString(" · "))
            Spacer(Modifier.height(6.dp))
            Button(onClick = { Session.stop(save = true); Session.chooseKind(SessionKind.MATCH); Session.chooseSport(s.sport) }, colors = ButtonDefaults.buttonColors(backgroundColor = Orange), modifier = Modifier.size(52.dp)) { Text("Gioca", fontSize = 11.sp) }
        }
    }
}

/* ═══ Allenamento a obiettivo ═══ */
@Composable
private fun DrillPick(s: UiState) = Menu {
    item { Title("Che esercizio?") }
    for (t in StrokeType.forSport(s.sport)) for (n in listOf(25, 50, 100)) {
        if (n == 50 || t == StrokeType.FOREHAND || t == StrokeType.BACKHAND) item { Item("$n ${t.label.lowercase()}") { Session.startDrill(s.sport, t, n) } }
    }
}

@Composable
private fun DrillScreen(s: UiState) {
    val d = s.drill
    Column(Modifier.fillMaxSize().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Note(s.drillStroke.label)
        Text("${d?.count ?: 0}/${s.drillTarget}", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = if ((d?.count ?: 0) >= s.drillTarget) Teal else Orange)
        d?.regularity?.let { Note("Regolarità $it/100") }
        d?.avgSpeed?.let { Note("Racchetta ${SpeedEstimator.text(it.first, it.second, false)} (stima)") }
        Spacer(Modifier.height(6.dp))
        Button(onClick = { Session.stop(save = true) }, modifier = Modifier.size(48.dp)) { Text("Fine", fontSize = 11.sp) }
    }
}

/* ═══ Calibrazione ═══ */
@Composable
private fun Calibrate(s: UiState) {
    Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Title(if (s.calibrationStep == 0) "Fai 5 dritti a vuoto" else "Ora 5 rovesci a vuoto")
        Text("${s.calibrationCount}/5", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = Orange)
        Note("Movimenti completi, come in partita")
    }
}

/* ═══ Impostazioni ═══ */
@Composable
private fun SettingsScreen(s: UiState) {
    @Suppress("UNUSED_VARIABLE") val refresh = s.prefs // si ridisegna quando cambia un'opzione
    val st = Session.settings
    val p = Session.profile
    fun onOff(b: Boolean) = if (b) "Attivo" else "Disattivo"
    Menu {
        item { Title("Impostazioni") }
        s.message?.let { m -> item { Note(m, Teal) } }
        item { Item("Orologio al polso", if (p.wrist == Wrist.LEFT) "Sinistro" else "Destro") { Session.updateProfile { it.copy(wrist = if (it.wrist == Wrist.LEFT) Wrist.RIGHT else Wrist.LEFT) } } }
        item { Item("Racchetta in mano", if (p.racketHandRight) "Destra" else "Sinistra") { Session.updateProfile { it.copy(racketHandRight = !it.racketHandRight) } } }
        if (!p.watchOnRacketArm) item { Note("Per leggere i colpi metti l'orologio sul braccio della racchetta", Gold) }
        item { Item("Come è finito il punto", onOff(st.askHow) + " · secondo tocco dopo il punto") { Session.updateSettings { it.copy(askHow = !it.askHow) } } }
        item { Item("Contribuisci al miglioramento", onOff(st.contribute) + " · una domanda ogni tanto su un colpo incerto") { Session.updateSettings { it.copy(contribute = !it.contribute) } } }
        item { Item("Vibrazioni", onOff(st.haptics) + " · doppio tocco in partita per sentire il punteggio") { Session.updateSettings { it.copy(haptics = !it.haptics) } } }
        item { Item("Sensibilità ai colpi", listOf("Automatica", "Alta", "Massima")[st.sensitivity.coerceIn(0, 2)]) { Session.updateSettings { it.copy(sensitivity = (it.sensitivity + 1) % 3) } } }
        item { Item("Schermo acceso in partita", onOff(st.keepScreenOn)) { Session.updateSettings { it.copy(keepScreenOn = !it.keepScreenOn) } } }
        item { Item("Calibra i colpi", "5 dritti e 5 rovesci a vuoto") { Session.startCalibration(s.sport) } }
        item { Item("Sincronizza con il telefono", "Invia le sessioni e riceve profilo e opzioni") { Session.syncNow() } }
    }
}
