@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package it.pingy.sport.mobile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.pingy.sport.core.Awards
import it.pingy.sport.core.Coach
import it.pingy.sport.core.Goals
import it.pingy.sport.core.Load
import it.pingy.sport.core.MatchRecord
import it.pingy.sport.core.PointKind
import it.pingy.sport.core.SessionKind
import it.pingy.sport.core.Side
import it.pingy.sport.core.SpeedEstimator
import it.pingy.sport.core.Stats
import it.pingy.sport.core.StrokeSignature
import it.pingy.sport.core.StrokeType
import it.pingy.sport.core.Wrist
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal enum class Tab(val label: String) { MATCHES("Partite"), PROGRESS("Progressi"), GOALS("Obiettivi"), TRAIN("Allenati"), SETTINGS("Impostazioni") }

private fun Tab.icon(): ImageVector = when (this) {
    Tab.MATCHES -> RIcons.List
    Tab.PROGRESS -> RIcons.Trend
    Tab.GOALS -> RIcons.Trophy
    Tab.TRAIN -> RIcons.Bulb
    Tab.SETTINGS -> RIcons.Settings
}

private val dateFmt = SimpleDateFormat("EEE d MMM, HH:mm", Locale.ITALIAN)
private val timeFmt = SimpleDateFormat("HH:mm", Locale.ITALIAN)

@Composable
fun PingyPhoneApp() {
    var tab by rememberSaveable { mutableStateOf(Tab.MATCHES) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val matches by Repo.matches.collectAsState()
    PhoneRoot(tab, open, matches, onTab = { tab = it; open = null }, onOpen = { open = it })
}

/** Tutta l'interfaccia a partire dallo stato: la usa l'app e la usano le anteprime. */
@Composable
internal fun PhoneRoot(tab: Tab, open: String?, matches: List<MatchRecord>, onTab: (Tab) -> Unit, onOpen: (String?) -> Unit) {
    BackHandler(enabled = open != null) { onOpen(null) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                for (t in Tab.values()) NavigationBarItem(
                    selected = tab == t,
                    onClick = { onTab(t) },
                    icon = { Icon(t.icon(), contentDescription = null) },
                    label = { Text(t.label, maxLines = 1, softWrap = false, fontSize = 10.sp, letterSpacing = 0.sp) },
                )
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            val sel = matches.firstOrNull { it.setup.id == open }
            when {
                sel != null -> MatchDetail(sel, matches) { onOpen(null) }
                tab == Tab.MATCHES -> MatchList(matches) { onOpen(it) }
                tab == Tab.PROGRESS -> Progress(matches)
                tab == Tab.GOALS -> GoalsScreen(matches)
                tab == Tab.TRAIN -> Train(matches)
                tab == Tab.SETTINGS -> SettingsScreen()
            }
        }
    }
}

/* ═══ Elementi comuni ═══ */

@Composable
private fun Page(title: String, sub: String? = null, header: (@Composable () -> Unit)? = null, content: LazyListScope.() -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(Modifier.padding(top = 16.dp, bottom = 4.dp)) {
                Text(title, style = MaterialTheme.typography.headlineLarge)
                if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, color = Tone.muted)
                if (header != null) { Spacer(Modifier.height(12.dp)); header() }
            }
        }
        content()
    }
}

@Composable
private fun Section(title: String, note: String? = null, icon: ImageVector? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) { Icon(icon, contentDescription = null, tint = Tone.me, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = Tone.muted, modifier = Modifier.padding(top = 2.dp))
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun KV(k: String, v: String, color: Color? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(k, color = Tone.muted, modifier = Modifier.weight(1f).padding(end = 12.dp))
        Text(v, fontWeight = FontWeight.SemiBold, color = color ?: MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.End)
    }
}

/** Numero grande con etichetta, per le tessere di riepilogo. */
@Composable
private fun Stat(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier.clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = color, maxLines = 1, softWrap = false)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Tone.muted, maxLines = 1)
    }
}

private fun title(r: MatchRecord): String = r.setup.format.sport.label + if (r.setup.kind != SessionKind.MATCH) " · " + r.setup.kind.label else ""

/** Stato dell'orologio: collegato o no, ultima sincronizzazione. Un tocco sincronizza subito. */
@Composable
private fun WatchStatus() {
    val syncing by Repo.syncing.collectAsState()
    val connected by Repo.watchConnected.collectAsState()
    val last by Repo.lastSync.collectAsState()
    val status by Repo.syncStatus.collectAsState()
    val dot: Color
    val text: String
    when {
        syncing -> { dot = Tone.warn; text = "Sincronizzo con l'orologio…" }
        connected == true -> { dot = Tone.me; text = "Orologio collegato" + (last?.let { " · aggiornato alle ${timeFmt.format(Date(it))}" } ?: "") }
        connected == false -> { dot = Tone.bad; text = "Orologio non raggiungibile: le partite arrivano appena si collega" }
        else -> { dot = Tone.muted; text = "Sincronizzazione automatica via Bluetooth" }
    }
    Column {
        Surface(onClick = { Repo.syncNow() }, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (syncing) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = dot)
                else Box(Modifier.size(9.dp).clip(CircleShape).background(dot))
                Spacer(Modifier.width(10.dp))
                Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                Icon(RIcons.Sync, contentDescription = "Sincronizza ora", tint = Tone.muted, modifier = Modifier.size(18.dp))
            }
        }
        val msg = status
        if (msg != null && !syncing) Text(msg, style = MaterialTheme.typography.bodySmall, color = Tone.muted, modifier = Modifier.padding(top = 6.dp, start = 4.dp))
    }
}

/* ═══ Partite ═══ */
@Composable
private fun MatchList(list: List<MatchRecord>, onOpen: (String) -> Unit) = Page("Partite", header = { WatchStatus() }) {
    val games = list.filter { it.setup.kind == SessionKind.MATCH && it.finished }
    if (games.isNotEmpty()) item {
        val won = games.count { it.winner == Side.ME }
        val pts = games.sumOf { r -> r.points.count { it.winner == Side.ME } }
        val tot = games.sumOf { it.points.size }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("${games.size}", "partite", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            Stat("$won", "vinte", Tone.me, Modifier.weight(1f))
            Stat(if (tot > 0) "${pts * 100 / tot}%" else "—", "punti vinti", Tone.opp, Modifier.weight(1f))
        }
    }
    if (list.isEmpty()) item { EmptyMatches() }
    for (r in list) item { MatchCard(r) { onOpen(r.setup.id) } }
}

@Composable
private fun EmptyMatches() = Section("Ancora nessuna partita", icon = RIcons.Watch) {
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        Icon(painterResource(R.drawable.ic_racquet_mark), contentDescription = null, tint = Tone.me, modifier = Modifier.size(42.dp, 72.dp))
    }
    Text("Le partite giocate con l'orologio arrivano qui da sole, via Bluetooth.", style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.height(10.dp))
    val steps = listOf(
        "Apri Racquet sull'orologio e tocca Partita",
        "Scegli sport, formato e chi batte",
        "Tocca a sinistra quando fai punto tu, a destra quando lo fa l'avversario",
        "A fine partita tocca Salva",
    )
    steps.forEachIndexed { i, t ->
        Row(Modifier.padding(vertical = 3.dp)) {
            Text("${i + 1}", color = Tone.me, fontWeight = FontWeight.Bold, modifier = Modifier.width(22.dp))
            Text(t, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun MatchCard(r: MatchRecord, onClick: () -> Unit) {
    val badge: String
    val bg: Color
    val fg: Color
    when {
        r.setup.kind != SessionKind.MATCH -> { badge = if (r.setup.kind == SessionKind.WARMUP) "R" else "A"; bg = MaterialTheme.colorScheme.surfaceVariant; fg = Tone.muted }
        !r.finished -> { badge = "…"; bg = MaterialTheme.colorScheme.surfaceVariant; fg = Tone.warn }
        r.winner == Side.ME -> { badge = "V"; bg = MaterialTheme.colorScheme.primaryContainer; fg = MaterialTheme.colorScheme.onPrimaryContainer }
        else -> { badge = "P"; bg = MaterialTheme.colorScheme.secondaryContainer; fg = MaterialTheme.colorScheme.onSecondaryContainer }
    }
    Card(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
                Text(badge, fontWeight = FontWeight.Black, color = fg, fontSize = 18.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title(r), style = MaterialTheme.typography.titleMedium)
                Text(dateFmt.format(Date(r.setup.startedAt)) + " · ${r.durationMs / 60000} min", style = MaterialTheme.typography.bodySmall, color = Tone.muted)
            }
            val right = if (r.setup.kind != SessionKind.MATCH) "${r.allStrokes.size} colpi" else r.scoreText.ifBlank { "—" }
            Text(right, style = MaterialTheme.typography.titleMedium, color = if (r.setup.kind == SessionKind.MATCH) MaterialTheme.colorScheme.onSurface else Tone.muted)
        }
    }
}

@Composable
private fun MatchDetail(r: MatchRecord, all: List<MatchRecord>, onBack: () -> Unit) {
    val s = remember(r, all) { Stats.summarize(r, all) }
    val fhSig = remember(r, all) { StrokeSignature.compare(r, all, StrokeType.FOREHAND) }
    val bhSig = remember(r, all) { StrokeSignature.compare(r, all, StrokeType.BACKHAND) }
    val heroLabel: String
    val heroColor: Color
    when {
        r.setup.kind != SessionKind.MATCH -> { heroLabel = r.setup.kind.label; heroColor = Tone.muted }
        !r.finished -> { heroLabel = "Partita incompleta"; heroColor = Tone.warn }
        r.winner == Side.ME -> { heroLabel = "Vittoria"; heroColor = Tone.me }
        else -> { heroLabel = "Sconfitta"; heroColor = Tone.opp }
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(RIcons.Back, contentDescription = "Indietro") }
                Text("Partite", style = MaterialTheme.typography.titleMedium)
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(Modifier.padding(20.dp)) {
                    Text(heroLabel.uppercase(), style = MaterialTheme.typography.labelSmall, color = heroColor)
                    Text(title(r), style = MaterialTheme.typography.titleLarge)
                    if (r.setup.kind == SessionKind.MATCH) Text(r.scoreText.ifBlank { "—" }, style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(vertical = 4.dp))
                    Text(dateFmt.format(Date(r.setup.startedAt)) + " · " + r.setup.format.describe(), style = MaterialTheme.typography.bodySmall, color = Tone.muted)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (r.setup.kind == SessionKind.MATCH) Stat("${s.pointsWon}-${s.pointsLost}", "punti", Tone.me, Modifier.weight(1f))
                        Stat("${s.durationMin}′", "durata", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                        Stat(s.hrAvg?.toString() ?: "—", "battito medio", Tone.bad, Modifier.weight(1f))
                    }
                    if (s.pressureTotal > 0) Box(Modifier.padding(top = 8.dp)) { KV("Punti decisivi vinti", "${s.pressureWon} su ${s.pressureTotal}") }
                    if (!r.sensorsUsed) Text("Orologio sul polso senza racchetta: colpi non registrati.", color = Tone.warn, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        if (s.howTagged > 0) item {
            Section("Come finiscono i punti", "Su ${s.howTagged} punti in cui hai indicato come sono finiti") {
                KV("Tuoi vincenti", "${s.winnersMine}", Tone.me)
                KV("Errori forzati dell'avversario", "${s.forcedErrorsOpp}")
                KV("Errori gratuiti dell'avversario", "${s.unforcedErrorsOpp}")
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                KV("Vincenti dell'avversario", "${s.winnersOpp}", Tone.opp)
                KV("Tuoi errori forzati", "${s.forcedErrorsMine}")
                KV("Tuoi errori gratuiti", "${s.unforcedErrorsMine}", Tone.bad)
            }
        }
        if (s.kinds.keys.any { it != PointKind.RALLY && it != PointKind.UNKNOWN }) item {
            Section("Servizio e risposta", "Dedotti da regole e sensori: \"probabile\" se l'orologio non può esserne certo") {
                for ((k, n) in s.kinds.entries.sortedByDescending { it.value }) if (k != PointKind.RALLY && k != PointKind.UNKNOWN) KV(k.label, "$n")
                s.firstServeInPct?.let { KV("Prime in campo (stima)", "$it%") }
            }
        }
        if (s.rallyShots.isNotEmpty()) item {
            Section("Scambi", if (r.setup.format.doubles) "Nel doppio si contano solo i tuoi colpi" else "Colpi totali stimati dai tuoi colpi e da come è finito il punto") {
                KV("Media colpi per scambio", s.avgRally?.let { "%.1f".format(it) } ?: "—")
                KV("Scambio più lungo", s.longestRally?.toString() ?: "—")
                s.avgPointDurationS?.let { KV("Durata media", "%.1f s".format(it)) }
                for ((label, wl) in s.winPctByLength) if (wl.second > 0) BarRow(label, wl.first.toFloat(), wl.second.toFloat(), "${wl.first}/${wl.second}", Tone.me)
            }
        }
        if (s.byType.isNotEmpty()) item {
            Section("Colpi", "Velocità della racchetta stimata, con il suo margine. Attacco e difesa rispetto alla tua media per quel colpo.", icon = RIcons.Bolt) {
                s.forehandShare?.let { KV("Dritti sul totale dritti + rovesci", "$it%") }
                s.attackPct?.let { KV("Colpi d'attacco / di difesa", "$it% / ${s.defensePct ?: 0}%") }
                for (st in s.byType.values.sortedByDescending { it.count }) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Text("${st.type.label} · ${st.count}", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Racchetta ${SpeedEstimator.text(st.avgSpeedLow, st.avgSpeedHigh, false)} in media, fino a ${SpeedEstimator.text(st.maxSpeedLow, st.maxSpeedHigh, false)} · " +
                            "attacco ${st.attackPct}% · difesa ${st.defensePct}% · certezza ${(st.avgConfidence * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall, color = Tone.muted,
                    )
                }
            }
        }
        if (fhSig != null || bhSig != null) item {
            Section("Firma del colpo", "Oggi rispetto alla tua partita migliore con quel colpo") {
                for (sig in listOfNotNull(fhSig, bhSig)) KV(sig.type.label, (if (sig.speedVsBestPct >= 0) "+" else "") + "${sig.speedVsBestPct}% di forza · regolarità ${sig.regularityNow ?: "—"} (migliore ${sig.regularityBest ?: "—"})")
            }
        }
        if (s.hrAvg != null) item {
            Section("Battito e recupero", icon = RIcons.Heart) {
                KV("Medio / massimo", "${s.hrAvg} / ${s.hrMax} bpm")
                s.recoveryBpm10s?.let { KV("Recupero tra i punti", "%.1f bpm ogni 10 s".format(it)) }
                val names = listOf("Sotto 60%", "60-70%", "70-80%", "80-90%", "Oltre 90%")
                s.hrZonesPct.forEachIndexed { i, p -> BarRow(names[i], p.toFloat(), 100f, "$p%", if (i >= 3) Tone.bad else Tone.warn) }
            }
        }
        item {
            Section("Movimento", icon = RIcons.Run) {
                KV("Passi", "${s.steps}")
                KV("Scatti", "${s.bursts}")
                KV("Calorie", s.calories?.let { "$it kcal" } ?: "completa il profilo in Impostazioni")
                s.resistancePct?.let { KV("Resistenza (forza a fine partita)", (if (it >= 0) "+" else "") + "$it%", if (it < -10) Tone.bad else null) }
            }
        }
        if (s.focus.score != null) item {
            Section("Focus ${s.focus.score}/100", "Indicativo: regolarità del gesto, punti decisivi, errori gratuiti e recupero", icon = RIcons.Target) {
                s.focus.consistency?.let { BarRow("Regolarità", it.toFloat(), 100f, "$it", Tone.me) }
                s.focus.clutch?.let { BarRow("Punti decisivi", it.toFloat(), 100f, "$it", Tone.me) }
                s.focus.discipline?.let { BarRow("Pochi errori gratuiti", it.toFloat(), 100f, "$it", Tone.me) }
                s.focus.recovery?.let { BarRow("Recupero", it.toFloat(), 100f, "$it", Tone.me) }
            }
        }
        if (s.momentum.diff.size >= 2) item {
            Section("Momentum", "Sopra la linea sei avanti. Serie migliore: tua ${s.momentum.longestRunMe}, avversaria ${s.momentum.longestRunOpp}. Svolte: ${s.momentum.turningPoints}", icon = RIcons.Trend) {
                MomentumChart(s.momentum.diff, Tone.me, Tone.opp)
            }
        }
        item {
            OutlinedButton(onClick = { Repo.delete(r.setup.id); onBack() }, modifier = Modifier.fillMaxWidth()) {
                Icon(RIcons.Close, contentDescription = null, tint = Tone.bad, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Elimina questa sessione", color = Tone.bad)
            }
        }
    }
}

/* ═══ Progressi ═══ */
@Composable
private fun Progress(all: List<MatchRecord>) {
    val matches = all.filter { it.setup.kind == SessionKind.MATCH }.sortedBy { it.setup.startedAt }.takeLast(20)
    val sums = remember(all) { matches.map { Stats.summarize(it, all) } }
    val load = remember(all) { Load.compute(all, System.currentTimeMillis()) }
    val model by Repo.model.collectAsState()
    val labeled = all.flatMap { it.allStrokes }.filter { it.label != null }
    val me = Tone.me; val opp = Tone.opp; val bad = Tone.bad; val warn = Tone.warn
    Page("Progressi", if (matches.isEmpty()) "Gioca qualche partita per vedere come migliori" else "Le tue ultime ${matches.size} partite") {
        item { Section("Focus", "Indicativo, da 0 a 100", icon = RIcons.Target) { LineChart(sums.map { it.focus.score?.toFloat() }, me) } }
        item {
            Section("Errori gratuiti tuoi", "Percentuale dei punti persi, quando indichi come finiscono") {
                LineChart(sums.map { s -> val lost = s.unforcedErrorsMine + s.forcedErrorsMine + s.winnersOpp; if (lost >= 3) s.unforcedErrorsMine * 100f / lost else null }, bad, unit = "%")
            }
        }
        item { Section("Forza del dritto", "Velocità media stimata della racchetta (centro dell'intervallo)", icon = RIcons.Bolt) { LineChart(sums.map { s -> s.byType[StrokeType.FOREHAND]?.let { (it.avgSpeedLow + it.avgSpeedHigh) / 2 } }, me, unit = " km/h") } }
        item { Section("Resistenza", "Variazione di forza tra inizio e fine partita") { LineChart(sums.map { it.resistancePct?.toFloat() }, opp, zeroLine = true, unit = "%") } }
        item { Section("Passi per partita", icon = RIcons.Run) { LineChart(sums.map { it.steps.toFloat() }, warn) } }
        item {
            Section("Carico sul braccio", "Colpi degli ultimi 7 giorni rispetto alla media delle 4 settimane prima") {
                KV("Ultimi 7 giorni", "${load.acuteStrokes} colpi, ${load.overheadAcute} dall'alto")
                KV("Media settimanale precedente", "${load.chronicWeekly} colpi")
                load.ratio?.let { KV("Rapporto", "%.2f".format(it), if (it > 1.5f) Tone.bad else null) }
                load.alert?.let { Text(it, color = Tone.bad) }
            }
        }
        item {
            Section("Riconoscimento dei colpi", "Cresce con la calibrazione e con le risposte di \"contribuisci\"") {
                val ok = labeled.count { it.type == it.label }
                KV("Colpi confermati da te", "${labeled.size}")
                KV("L'orologio aveva ragione", if (labeled.isEmpty()) "—" else "${ok * 100 / labeled.size}%")
                KV("Esempi nel modello personale", "${model.centroids.values.sumOf { m -> m.values.sumOf { it.count } }}")
            }
        }
    }
}

/* ═══ Obiettivi e premi ═══ */
@Composable
private fun GoalsScreen(all: List<MatchRecord>) {
    val active by Repo.goals.collectAsState()
    val now = System.currentTimeMillis()
    val awards = remember(all) { Awards.compute(all) }
    val earned = awards.count { it.earnedAt != null }
    Page("Obiettivi", "Attiva quelli che ti interessano: i premi arrivano da soli") {
        for (g in Goals.templates) item {
            val on = g.id in active
            val p = remember(all, g) { Goals.progress(g, all, now) }
            Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(g.title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Switch(checked = on, onCheckedChange = { Repo.toggleGoal(g.id) })
                    }
                    if (on) {
                        Text(p.text + if (p.done) "  ✓" else "", style = MaterialTheme.typography.bodySmall, color = if (p.done) Tone.me else Tone.muted)
                        if (p.value >= 0 && g.metric.name != "UNFORCED_MAX_PCT") LinearProgressIndicator(
                            progress = { (p.value.toFloat() / g.target).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = Tone.me, trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }
                }
            }
        }
        item {
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(RIcons.Trophy, contentDescription = null, tint = Tone.warn)
                Spacer(Modifier.width(8.dp))
                Text("Premi", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text("$earned su ${awards.size}", color = Tone.muted)
            }
        }
        for (a in awards) item {
            val got = a.earnedAt != null
            Card(
                Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = if (got) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(if (got) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                        Text(a.icon, fontSize = 24.sp, color = if (got) Color.Unspecified else Color.Gray.copy(alpha = 0.5f))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.title, fontWeight = FontWeight.SemiBold, color = if (got) MaterialTheme.colorScheme.onSurface else Tone.muted)
                        Text(a.description, style = MaterialTheme.typography.bodySmall, color = Tone.muted)
                    }
                    a.earnedAt?.let { Text(SimpleDateFormat("d/M/yy", Locale.ITALIAN).format(Date(it)), style = MaterialTheme.typography.bodySmall, color = Tone.me) }
                }
            }
        }
    }
}

/* ═══ Allenati: suggerimenti ═══ */
@Composable
private fun Train(all: List<MatchRecord>) {
    val tips = remember(all) { Coach.suggestions(all, System.currentTimeMillis()) }
    Page("Allenati", "Cosa allenare, dalle tue ultime partite") {
        for (t in tips) item {
            Section(t.title, icon = RIcons.Bulb) {
                Text(t.reason, style = MaterialTheme.typography.bodyMedium)
                val d = t.drill
                if (d != null) Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.padding(top = 10.dp)) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(RIcons.Watch, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sull'orologio: Allenamento → 50 ${d.label.lowercase()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        }
    }
}

/* ═══ Impostazioni: orologio, profilo, opzioni di partita, informazioni ═══ */
@Composable
private fun SettingsScreen() {
    val p by Repo.profile.collectAsState()
    val st by Repo.settings.collectAsState()
    var name by remember(p) { mutableStateOf(p.name) }
    var age by remember(p) { mutableStateOf(p.age?.toString() ?: "") }
    var weight by remember(p) { mutableStateOf(p.weightKg?.toString() ?: "") }
    var height by remember(p) { mutableStateOf(p.heightCm?.toString() ?: "") }
    val ctx = LocalContext.current
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "—" }
    Page("Impostazioni", "Valgono anche per l'orologio: si aggiornano da sole") {
        item {
            Section("Orologio", icon = RIcons.Watch) {
                WatchStatus()
                Text("Le partite passano dall'orologio al telefono via Bluetooth, da sole. Il Wi-Fi non serve.", style = MaterialTheme.typography.bodySmall, color = Tone.muted, modifier = Modifier.padding(top = 8.dp))
            }
        }
        item {
            Section("Come porti l'orologio", "Per leggere i colpi l'orologio va sul braccio che impugna la racchetta") {
                Text("Polso", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice("Sinistro", p.wrist == Wrist.LEFT) { Repo.saveProfile(p.copy(wrist = Wrist.LEFT)) }
                    Choice("Destro", p.wrist == Wrist.RIGHT) { Repo.saveProfile(p.copy(wrist = Wrist.RIGHT)) }
                }
                Text("Racchetta", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice("Mano destra", p.racketHandRight) { Repo.saveProfile(p.copy(racketHandRight = true)) }
                    Choice("Mano sinistra", !p.racketHandRight) { Repo.saveProfile(p.copy(racketHandRight = false)) }
                }
                if (!p.watchOnRacketArm) Text("Così l'orologio conta punti, battito e passi, ma non i colpi.", color = Tone.warn, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
            }
        }
        item {
            Section("In partita") {
                Toggle("Come è finito il punto", "Dopo il punto: vincente, errore forzato o gratuito, già scritti dal punto di vista giusto.", st.askHow) { Repo.saveSettings(st.copy(askHow = it)) }
                Toggle("Vibrazioni", "Cambio servizio, game, set e punti decisivi senza guardare il polso.", st.haptics) { Repo.saveSettings(st.copy(haptics = it)) }
                Toggle("Schermo sempre acceso", "Durante la partita. Consuma più batteria.", st.keepScreenOn) { Repo.saveSettings(st.copy(keepScreenOn = it)) }
                Toggle("Contribuisci al miglioramento", "Ogni tanto, a fine punto, una sola domanda su un colpo incerto.", st.contribute) { Repo.saveSettings(st.copy(contribute = it)) }
                Text("Sensibilità ai colpi", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Automatica", "Alta", "Massima").forEachIndexed { i, l -> Choice(l, st.sensitivity == i) { Repo.saveSettings(st.copy(sensitivity = i)) } }
                }
            }
        }
        item {
            Section("Profilo", "Età, peso, altezza e sesso servono per calorie e zone di battito") {
                OutlinedTextField(name, { name = it }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(age, { age = it }, label = { Text("Età") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(weight, { weight = it }, label = { Text("Peso kg") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(height, { height = it }, label = { Text("Altezza") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    Choice("Uomo", p.female == false) { Repo.saveProfile(p.copy(female = false)) }
                    Choice("Donna", p.female == true) { Repo.saveProfile(p.copy(female = true)) }
                    Choice("Non indicato", p.female == null) { Repo.saveProfile(p.copy(female = null)) }
                }
                val changed = name.trim() != p.name || age != (p.age?.toString() ?: "") || weight != (p.weightKg?.toString() ?: "") || height != (p.heightCm?.toString() ?: "")
                Button(
                    onClick = { Repo.saveProfile(p.copy(name = name.trim(), age = age.toIntOrNull(), weightKg = weight.replace(',', '.').toFloatOrNull(), heightCm = height.toIntOrNull())) },
                    enabled = changed,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) { Text(if (changed) "Salva" else "Salvato") }
            }
        }
        item {
            Section("Informazioni") {
                KV("Versione", version)
                KV("Guida e aggiornamenti", "github.com/Otto23x/Pingy")
            }
        }
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) = FilterChip(
    selected = selected,
    onClick = onClick,
    label = { Text(label) },
    colors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ),
    leadingIcon = if (selected) { { Icon(RIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp)) } } else null,
)

@Composable
private fun Toggle(title: String, sub: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!value) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = Tone.muted)
        }
        Switch(checked = value, onCheckedChange = onChange)
    }
}
