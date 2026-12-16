package it.pingy.sport.wear

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListScope
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Switch
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.ToggleChip
import it.pingy.sport.core.How
import it.pingy.sport.core.Presets
import it.pingy.sport.core.ScoreView
import it.pingy.sport.core.SessionKind
import it.pingy.sport.core.Side
import it.pingy.sport.core.SpeedEstimator
import it.pingy.sport.core.Sport
import it.pingy.sport.core.Stats
import it.pingy.sport.core.StrokeType
import it.pingy.sport.core.Wrist
import kotlinx.coroutines.delay

/* ═══ Colori: giallo-verde pallina per te, azzurro per l'avversario ═══ */
internal object RC {
    val Volt = Color(0xFFD4F53C)
    val Sky = Color(0xFF4FB3FF)
    val Gold = Color(0xFFFFC53D)
    val Red = Color(0xFFFF6B6B)
    val Bg = Color(0xFF000000)
    val Surface = Color(0xFF161B21)
    val Surface2 = Color(0xFF222A33)
    val Outline = Color(0xFF34404C)
    val Muted = Color(0xFF9AA6B2)
    val Ink = Color(0xFF0B0E11)
    val Text = Color(0xFFF2F5F7)
}

@Composable
internal fun RacquetWearTheme(content: @Composable () -> Unit) = MaterialTheme(
    colors = Colors(
        primary = RC.Volt, primaryVariant = RC.Volt, onPrimary = RC.Ink,
        secondary = RC.Sky, secondaryVariant = RC.Sky, onSecondary = RC.Ink,
        background = RC.Bg, onBackground = RC.Text,
        surface = RC.Surface2, onSurface = RC.Text, onSurfaceVariant = RC.Muted,
        error = RC.Red, onError = RC.Ink,
    ),
    content = content,
)

@Composable
fun PingyWearApp() {
    val s by Session.state.collectAsState()
    WearRoot(s)
}

/** Tutta l'interfaccia a partire da uno stato: la usa l'app e la usano le anteprime. */
@Composable
internal fun WearRoot(s: UiState) = RacquetWearTheme {
    val liveLike = s.screen == Screen.LIVE
    Scaffold(timeText = { if (!liveLike) TimeText() }, modifier = Modifier.background(RC.Bg)) {
        BackHandler(enabled = s.screen != Screen.HOME) { back(s) }
        when (s.screen) {
            Screen.HOME -> Home(s)
            Screen.WELCOME -> Welcome(s)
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

/* ═══ Elementi comuni ═══ */

@Composable
private fun Menu(content: ScalingLazyListScope.() -> Unit) = ScalingLazyColumn(
    modifier = Modifier.fillMaxSize().background(RC.Bg),
    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 28.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
    content = content,
)

@Composable
private fun Title(text: String, color: Color = RC.Text) = Text(
    text, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = color, textAlign = TextAlign.Center,
    modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
)

@Composable
private fun Note(text: String, color: Color = RC.Muted) =
    Text(text, fontSize = 12.sp, color = color, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp))

@Composable
private fun SectionLabel(text: String) = Text(
    text.uppercase(), fontSize = 10.sp, letterSpacing = 1.sp, color = RC.Muted, fontWeight = FontWeight.Bold,
    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
)

@Composable
private fun Item(
    label: String,
    sub: String? = null,
    icon: ImageVector? = null,
    primary: Boolean = false,
    tint: Color = RC.Volt,
    onClick: () -> Unit,
) = Chip(
    onClick = onClick,
    label = { Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold) },
    secondaryLabel = if (sub != null) { { Text(sub, maxLines = 2, overflow = TextOverflow.Ellipsis) } } else null,
    icon = if (icon != null) { { Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp)) } } else null,
    colors = if (primary) ChipDefaults.chipColors(backgroundColor = RC.Volt, contentColor = RC.Ink, secondaryContentColor = RC.Ink.copy(alpha = 0.75f), iconColor = RC.Ink)
    else ChipDefaults.chipColors(backgroundColor = RC.Surface2, contentColor = RC.Text, secondaryContentColor = RC.Muted, iconColor = tint),
    modifier = Modifier.fillMaxWidth(),
)

@Composable
private fun Toggle(label: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) = ToggleChip(
    checked = checked,
    onCheckedChange = onChange,
    label = { Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold) },
    secondaryLabel = if (sub != null) { { Text(sub, maxLines = 2, overflow = TextOverflow.Ellipsis) } } else null,
    toggleControl = { Switch(checked = checked) },
    modifier = Modifier.fillMaxWidth(),
)

/** Pulsante rotondo con icona, per le azioni in partita. */
@Composable
private fun RoundButton(icon: ImageVector, description: String, size: Dp, bg: Color, fg: Color, enabled: Boolean = true, onClick: () -> Unit) = Button(
    onClick = onClick,
    enabled = enabled,
    colors = ButtonDefaults.buttonColors(backgroundColor = bg, contentColor = fg),
    modifier = Modifier.size(size).semantics { contentDescription = description },
) { Icon(icon, contentDescription = null, modifier = Modifier.size(size * 0.5f)) }

@Composable
private fun StatRow(label: String, value: String, color: Color = RC.Text) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 1.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 13.sp, color = RC.Muted)
        Text(value, fontSize = 13.sp, color = color, fontWeight = FontWeight.Bold)
    }
}

private fun clockText(ms: Long): String {
    val t = ms / 1000
    return if (t >= 3600) "%d:%02d:%02d".format(t / 3600, t / 60 % 60, t % 60) else "%d:%02d".format(t / 60, t % 60)
}

/** Tempo di gioco, pause escluse: si aggiorna ogni secondo e si ferma in pausa. */
@Composable
private fun Clock(paused: Boolean, fontSize: Int, color: Color = RC.Text) {
    val preview = LocalInspectionMode.current
    var ms by remember { mutableLongStateOf(Session.elapsedMs()) }
    if (!preview) LaunchedEffect(paused) {
        while (true) {
            ms = Session.elapsedMs()
            if (paused) break
            delay(1000)
        }
    }
    Text(clockText(ms), fontSize = fontSize.sp, color = color, fontWeight = FontWeight.SemiBold)
}

/* ═══ Home ═══ */
@Composable
private fun Home(s: UiState) = Menu {
    item {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_racquet_mark), contentDescription = null, tint = RC.Volt, modifier = Modifier.size(14.dp, 24.dp))
                Spacer(Modifier.width(6.dp))
                Text("Racquet", fontSize = 22.sp, fontWeight = FontWeight.Black, color = RC.Volt)
            }
            Text("Segna i punti, al resto pensano i sensori", fontSize = 11.sp, color = RC.Muted, textAlign = TextAlign.Center)
        }
    }
    s.message?.let { m -> item { Note(m, RC.Volt) } }
    val live = Session.hasLive()
    if (live) item { Item("Riprendi la partita", icon = RIcons.Play, primary = true) { Session.go(Screen.LIVE) } }
    item { Item("Partita", "Ping pong, tennis, padel, squash", icon = RIcons.Bolt, primary = !live) { Session.chooseKind(SessionKind.MATCH); Session.go(Screen.SPORT) } }
    item { Item("Riscaldamento", "Ti dice quando sei pronto", icon = RIcons.Run) { Session.chooseKind(SessionKind.WARMUP); Session.go(Screen.SPORT) } }
    item { Item("Allenamento", "Serie di colpi a obiettivo", icon = RIcons.Target) { Session.chooseKind(SessionKind.DRILL); Session.go(Screen.SPORT) } }
    item { Item("Impostazioni", icon = RIcons.Settings, tint = RC.Muted) { Session.go(Screen.SETTINGS) } }
}

/* ═══ Primo avvio: polso e mano, perché i colpi si leggono solo sul braccio della racchetta ═══ */
@Composable
private fun Welcome(s: UiState) {
    @Suppress("UNUSED_VARIABLE") val refresh = s.prefs
    val p = Session.profile
    Menu {
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(painterResource(R.drawable.ic_racquet_mark), contentDescription = null, tint = RC.Volt, modifier = Modifier.size(20.dp, 34.dp))
                Text("Racquet", fontSize = 20.sp, fontWeight = FontWeight.Black, color = RC.Volt)
            }
        }
        item { Note("Due domande e si gioca") }
        item { SectionLabel("Orologio al polso") }
        item { Item("Sinistro", icon = if (p.wrist == Wrist.LEFT) RIcons.Check else null, primary = p.wrist == Wrist.LEFT) { Session.updateProfile { it.copy(wrist = Wrist.LEFT) } } }
        item { Item("Destro", icon = if (p.wrist == Wrist.RIGHT) RIcons.Check else null, primary = p.wrist == Wrist.RIGHT) { Session.updateProfile { it.copy(wrist = Wrist.RIGHT) } } }
        item { SectionLabel("Racchetta in mano") }
        item { Item("Destra", icon = if (p.racketHandRight) RIcons.Check else null, primary = p.racketHandRight) { Session.updateProfile { it.copy(racketHandRight = true) } } }
        item { Item("Sinistra", icon = if (!p.racketHandRight) RIcons.Check else null, primary = !p.racketHandRight) { Session.updateProfile { it.copy(racketHandRight = false) } } }
        item {
            Note(
                if (p.watchOnRacketArm) "Perfetto: l'orologio è sul braccio della racchetta e legge anche i colpi."
                else "Così conto punti, battito e passi. Per leggere anche i colpi sposta l'orologio sul polso della racchetta.",
                if (p.watchOnRacketArm) RC.Volt else RC.Gold,
            )
        }
        item { Item("Inizia", icon = RIcons.Play, primary = true) { Session.finishWelcome() } }
    }
}

/* ═══ Impostazione: sport, formato, chi batte ═══ */
@Composable
private fun SportPick(s: UiState) = Menu {
    item { Title(when (s.kind) { SessionKind.MATCH -> "Che sport?"; SessionKind.WARMUP -> "Riscaldamento"; SessionKind.DRILL -> "Allenamento" }) }
    if (!Session.profile.watchOnRacketArm) item { Note("Orologio sul polso senza racchetta: niente colpi", RC.Gold) }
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
    item { Note(s.sport.label) }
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

/* ═══ Partita: metà sinistra = punto tuo, metà destra = avversario ═══ */
@Composable
private fun Live(s: UiState) {
    val v = s.view ?: return
    when {
        s.paused -> { PauseScreen(s, v); return }
        s.askHowFor != null -> { HowOverlay(s.askHowFor, s.version); return }
        s.question != null -> { QuestionOverlay(s); return }
        s.recap.isNotEmpty() -> { RecapOverlay(s.recap); return }
    }
    val preview = LocalInspectionMode.current
    if (v.finished && !preview) LaunchedEffect(s.version) { delay(700); Session.finishToSummary() }
    Box(Modifier.fillMaxSize().background(RC.Bg)) {
        Row(Modifier.fillMaxSize()) {
            Half(Side.ME, v, RC.Volt, if (s.lastWinner == Side.ME) s.version else null, Modifier.weight(1f))
            Half(Side.OPP, v, RC.Sky, if (s.lastWinner == Side.OPP) s.version else null, Modifier.weight(1f))
        }
        Box(Modifier.align(Alignment.Center).width(1.dp).fillMaxHeight(0.34f).background(RC.Outline))

        Column(Modifier.align(Alignment.TopCenter).padding(top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            RoundButton(RIcons.Pause, "Pausa", 30.dp, RC.Surface2, RC.Text) { Session.pause() }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Clock(paused = false, fontSize = 11, color = RC.Muted)
                val line = scoreLine(s.sport, v)
                if (line.isNotBlank()) Text("  ·  $line", fontSize = 11.sp, color = RC.Muted)
            }
            val alert = v.pressure.label(s.sport) ?: v.note
            Text(alert ?: " ", fontSize = 11.sp, color = RC.Gold, fontWeight = FontWeight.Bold)
        }

        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (s.hr != null) {
                    Icon(RIcons.Heart, contentDescription = null, tint = RC.Red, modifier = Modifier.size(11.dp))
                    Text(" ${s.hr}", fontSize = 11.sp, color = RC.Muted)
                }
                if (s.strokeCount > 0) Text((if (s.hr != null) "  ·  " else "") + "${s.strokeCount} colpi", fontSize = 11.sp, color = RC.Muted)
            }
            Spacer(Modifier.height(3.dp))
            RoundButton(RIcons.Undo, "Annulla ultimo punto", 40.dp, RC.Surface2, RC.Text, enabled = s.pointsPlayed > 0) { Session.undo() }
        }
    }
}

private fun scoreLine(sport: Sport, v: ScoreView): String {
    val sets = v.completedSets.joinToString("  ") { "${it.first}-${it.second}" }
    val now = if (sport.usesGames) "game ${v.games.first}-${v.games.second}" else "${sport.unitName} ${v.setsWon.first}-${v.setsWon.second}"
    return listOf(sets, now).filter { it.isNotBlank() }.joinToString("  ·  ")
}

@Composable
private fun Half(side: Side, v: ScoreView, color: Color, flashKey: Int?, modifier: Modifier) {
    val score = if (side == Side.ME) v.points.first else v.points.second
    val pulse = remember { Animatable(0f) }
    val preview = LocalInspectionMode.current
    if (!preview) LaunchedEffect(flashKey) {
        if (flashKey != null) { pulse.snapTo(1f); pulse.animateTo(0f, tween(500)) }
    }
    Box(
        modifier.fillMaxHeight()
            .background(color.copy(alpha = 0.09f + 0.35f * pulse.value))
            .semantics { contentDescription = if (side == Side.ME) "Punto mio" else "Punto avversario" }
            .pointerInput(side) {
                detectTapGestures(onTap = { Session.point(side) }, onLongPress = { Session.undo() }, onDoubleTap = { Session.buzzScore() })
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(score, fontSize = if (score.length > 2) 34.sp else 48.sp, color = color, fontWeight = FontWeight.Black)
            Row(Modifier.height(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (side == Side.ME) "TU" else "AVV", fontSize = 11.sp, letterSpacing = 1.sp, color = RC.Muted, fontWeight = FontWeight.Bold)
                if (v.server == side) {
                    Spacer(Modifier.width(5.dp))
                    Box(Modifier.size(7.dp).clip(CircleShape).background(RC.Gold))
                    Text(if (side == Side.ME && !v.wearerServes) " comp." else " batte", fontSize = 10.sp, color = RC.Gold)
                }
            }
        }
    }
}

/** Pausa: cronometro fermo, sensori spenti, punti bloccati finché non riprendi. */
@Composable
private fun PauseScreen(s: UiState, v: ScoreView) {
    Column(Modifier.fillMaxSize().background(RC.Bg).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("IN PAUSA", fontSize = 11.sp, letterSpacing = 2.sp, color = RC.Gold, fontWeight = FontWeight.Bold)
        Clock(paused = true, fontSize = 26)
        Text("${v.points.first} - ${v.points.second}" + scoreLine(s.sport, v).let { if (it.isBlank()) "" else "  ·  $it" }, fontSize = 12.sp, color = RC.Muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RoundButton(RIcons.Play, "Riprendi", 58.dp, RC.Volt, RC.Ink) { Session.resume() }
                Text("Riprendi", fontSize = 11.sp, color = RC.Text)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RoundButton(RIcons.Stop, "Termina partita", 44.dp, RC.Surface2, RC.Text) { Session.finishToSummary() }
                Text("Termina", fontSize = 11.sp, color = RC.Muted)
            }
        }
    }
}

/** Secondo tocco: come è finito il punto, scritto dal punto di vista giusto. Sparisce da solo. */
@Composable
private fun HowOverlay(winner: Side, version: Int) {
    val mine = winner == Side.ME
    val accent = if (mine) RC.Volt else RC.Sky
    val preview = LocalInspectionMode.current
    val left = remember(version) { Animatable(1f) }
    if (!preview) LaunchedEffect(version) {
        left.animateTo(0f, tween(4500, easing = LinearEasing))
        Session.how(null)
    }
    Box(Modifier.fillMaxSize().background(RC.Bg)) {
        Menu {
            item { Title(if (mine) "Punto tuo: come?" else "Punto suo: come?", accent) }
            item { Item(if (mine) "Mio vincente" else "Suo vincente", icon = RIcons.Bolt, tint = accent) { Session.how(How.WINNER) } }
            item { Item(if (mine) "Suo errore forzato" else "Mio errore forzato", sub = if (mine) "L'ho messo in difficoltà" else "Mi ha messo in difficoltà") { Session.how(How.FORCED) } }
            item { Item(if (mine) "Suo errore gratuito" else "Mio errore gratuito", sub = "Sbagliato senza pressione") { Session.how(How.UNFORCED) } }
            item { Item("Annulla il punto", icon = RIcons.Undo, tint = RC.Red) { Session.undo() } }
        }
        CircularProgressIndicator(
            progress = left.value, modifier = Modifier.fillMaxSize().padding(1.dp),
            indicatorColor = accent, trackColor = Color.Transparent, strokeWidth = 3.dp,
        )
    }
}

@Composable
private fun QuestionOverlay(s: UiState) {
    val q = s.question ?: return
    if (!LocalInspectionMode.current) LaunchedEffect(q) { delay(8000); Session.answer(null) }
    Menu {
        item { Title(q.prompt) }
        item { Note("Aiuta l'orologio a riconoscere i tuoi colpi") }
        for (o in q.options) item { Item(o.label) { Session.answer(o) } }
        item { Item("Non so", tint = RC.Muted) { Session.answer(null) } }
    }
}

@Composable
private fun RecapOverlay(lines: List<String>) {
    if (!LocalInspectionMode.current) LaunchedEffect(lines) { delay(10_000); Session.closeRecap() }
    Menu {
        item { Title("Cambio campo", RC.Gold) }
        for (l in lines) item { Text(l, fontSize = 13.sp, textAlign = TextAlign.Center, color = RC.Text, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) }
        item { Item("Continua", icon = RIcons.Play, primary = true) { Session.closeRecap() } }
    }
}

/* ═══ Riepilogo e salvataggio ═══ */
@Composable
private fun Summary(s: UiState) {
    val r = s.summary ?: return
    val sum = remember(r) { Stats.summarize(r) }
    Menu {
        item {
            val (txt, col) = when {
                !r.finished -> "Partita in corso" to RC.Gold
                r.winner == Side.ME -> "Hai vinto!" to RC.Volt
                else -> "Partita persa" to RC.Sky
            }
            Title(txt, col)
        }
        item { Text(r.scoreText.ifBlank { "Nessun set concluso" }, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = RC.Text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
        item { StatRow("Punti", "${sum.pointsWon} - ${sum.pointsLost}") }
        item { StatRow("Durata", "${sum.durationMin} min") }
        if (sum.strokesTotal > 0) item { StatRow("Colpi", "${sum.strokesTotal}") }
        sum.hrAvg?.let { item { StatRow("Battito medio / max", "$it / ${sum.hrMax}") } }
        sum.focus.score?.let { item { StatRow("Focus (indicativo)", "$it") } }
        item { Spacer(Modifier.height(4.dp)) }
        item { Item(if (r.finished) "Salva" else "Salva come incompleta", sub = "Va al telefono da sola", icon = RIcons.Check, primary = true) { Session.stop(save = true) } }
        if (!r.finished) item { Item("Torna alla partita", icon = RIcons.Play) { Session.go(Screen.LIVE) } }
        if (r.points.isNotEmpty()) item { Item("Annulla ultimo punto", icon = RIcons.Undo) { Session.undo(); Session.go(Screen.LIVE) } }
        item { Item("Scarta", icon = RIcons.Close, tint = RC.Red) { Session.stop(save = false) } }
    }
}

/* ═══ Riscaldamento ═══ */
@Composable
private fun WarmupScreen(s: UiState) {
    val r = s.readiness
    val ready = (r?.score ?: 0f) >= 0.99f
    Box(Modifier.fillMaxSize().background(RC.Bg), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = r?.score ?: 0f, modifier = Modifier.fillMaxSize().padding(4.dp),
            indicatorColor = if (ready) RC.Volt else RC.Gold, trackColor = RC.Surface2, strokeWidth = 7.dp,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(28.dp)) {
            Text(if (ready) "PRONTO" else "RISCALDAMENTO", fontSize = 10.sp, letterSpacing = 1.5.sp, color = if (ready) RC.Volt else RC.Gold, fontWeight = FontWeight.Bold)
            Text(r?.message ?: "Inizia a palleggiare", textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = RC.Text)
            Spacer(Modifier.height(4.dp))
            Note(listOfNotNull(s.hr?.let { "♥ $it" }, "${s.strokeCount} colpi").joinToString("  ·  "))
            Spacer(Modifier.height(8.dp))
            RoundButton(RIcons.Bolt, "Gioca", 50.dp, RC.Volt, RC.Ink) { Session.stop(save = true); Session.chooseKind(SessionKind.MATCH); Session.chooseSport(s.sport) }
            Text("Gioca", fontSize = 11.sp, color = RC.Text)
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
    val count = d?.count ?: 0
    val done = count >= s.drillTarget
    Box(Modifier.fillMaxSize().background(RC.Bg), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = if (s.drillTarget > 0) (count.toFloat() / s.drillTarget).coerceIn(0f, 1f) else 0f,
            modifier = Modifier.fillMaxSize().padding(4.dp), indicatorColor = RC.Volt, trackColor = RC.Surface2, strokeWidth = 7.dp,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(26.dp)) {
            Text(s.drillStroke.label.uppercase(), fontSize = 10.sp, letterSpacing = 1.5.sp, color = RC.Muted, fontWeight = FontWeight.Bold)
            Text("$count", fontSize = 44.sp, fontWeight = FontWeight.Black, color = if (done) RC.Volt else RC.Text)
            Text("su ${s.drillTarget}", fontSize = 12.sp, color = RC.Muted)
            d?.regularity?.let { Note("Regolarità $it/100") }
            d?.avgSpeed?.let { Note("Racchetta ${SpeedEstimator.text(it.first, it.second, false)}") }
            Spacer(Modifier.height(6.dp))
            RoundButton(RIcons.Check, "Fine", 42.dp, RC.Surface2, RC.Text) { Session.stop(save = true) }
        }
    }
}

/* ═══ Calibrazione ═══ */
@Composable
private fun Calibrate(s: UiState) {
    Box(Modifier.fillMaxSize().background(RC.Bg), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = s.calibrationCount / 5f, modifier = Modifier.fillMaxSize().padding(4.dp),
            indicatorColor = RC.Volt, trackColor = RC.Surface2, strokeWidth = 7.dp,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(28.dp)) {
            Text("CALIBRAZIONE ${s.calibrationStep + 1}/2", fontSize = 10.sp, letterSpacing = 1.5.sp, color = RC.Muted, fontWeight = FontWeight.Bold)
            Text(if (s.calibrationStep == 0) "5 dritti a vuoto" else "5 rovesci a vuoto", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = RC.Text, textAlign = TextAlign.Center)
            Text("${s.calibrationCount}/5", fontSize = 36.sp, fontWeight = FontWeight.Black, color = RC.Volt)
            Note("Movimenti completi, come in partita")
        }
    }
}

/* ═══ Impostazioni ═══ */
@Composable
private fun SettingsScreen(s: UiState) {
    @Suppress("UNUSED_VARIABLE") val refresh = s.prefs // si ridisegna quando cambia un'opzione
    val st = Session.settings
    val p = Session.profile
    Menu {
        item { Title("Impostazioni") }
        s.message?.let { m -> item { Note(m, RC.Volt) } }
        item { SectionLabel("Al polso") }
        item { Item("Orologio al polso", if (p.wrist == Wrist.LEFT) "Sinistro" else "Destro", icon = RIcons.Watch) { Session.updateProfile { it.copy(wrist = if (it.wrist == Wrist.LEFT) Wrist.RIGHT else Wrist.LEFT) } } }
        item { Item("Racchetta in mano", if (p.racketHandRight) "Destra" else "Sinistra") { Session.updateProfile { it.copy(racketHandRight = !it.racketHandRight) } } }
        if (!p.watchOnRacketArm) item { Note("Per leggere i colpi metti l'orologio sul braccio della racchetta", RC.Gold) }
        item { Item("Calibra i colpi", "5 dritti e 5 rovesci a vuoto", icon = RIcons.Target) { Session.startCalibration(s.sport) } }
        item { Item("Sensibilità ai colpi", listOf("Automatica", "Alta", "Massima")[st.sensitivity.coerceIn(0, 2)]) { Session.updateSettings { it.copy(sensitivity = (it.sensitivity + 1) % 3) } } }
        item { SectionLabel("In partita") }
        item { Toggle("Come è finito il punto", "Secondo tocco dopo il punto", st.askHow) { v -> Session.updateSettings { it.copy(askHow = v) } } }
        item { Toggle("Vibrazioni", "Doppio tocco: senti il punteggio", st.haptics) { v -> Session.updateSettings { it.copy(haptics = v) } } }
        item { Toggle("Schermo sempre acceso", "Consuma più batteria", st.keepScreenOn) { v -> Session.updateSettings { it.copy(keepScreenOn = v) } } }
        item { Toggle("Contribuisci", "Ogni tanto una domanda su un colpo incerto", st.contribute) { v -> Session.updateSettings { it.copy(contribute = v) } } }
        item { SectionLabel("Telefono") }
        item { Item("Sincronizza ora", "Di solito avviene da sola", icon = RIcons.Sync) { Session.syncNow() } }
    }
}
