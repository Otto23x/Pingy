package it.pingy.sport.mobile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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

private enum class Tab(val label: String, val icon: String) { MATCHES("Partite", "🏓"), PROGRESS("Progressi", "📈"), GOALS("Obiettivi", "🏆"), TRAIN("Allenati", "💡"), PROFILE("Profilo", "👤") }

private val dateFmt = SimpleDateFormat("EEE d MMM yyyy, HH:mm", Locale.ITALIAN)

@Composable
fun PingyPhoneApp() {
    var tab by rememberSaveable { mutableStateOf(Tab.MATCHES) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val matches by Repo.matches.collectAsState()
    BackHandler(enabled = open != null) { open = null }
    Scaffold(
        bottomBar = {
            NavigationBar {
                for (t in Tab.values()) NavigationBarItem(
                    selected = tab == t,
                    onClick = { tab = t; open = null },
                    icon = { Text(t.icon, fontSize = 20.sp) },
                    label = { Text(t.label) },
                )
            }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            val sel = matches.firstOrNull { it.setup.id == open }
            when {
                sel != null -> MatchDetail(sel, matches) { open = null }
                tab == Tab.MATCHES -> MatchList(matches) { open = it }
                tab == Tab.PROGRESS -> Progress(matches)
                tab == Tab.GOALS -> GoalsScreen(matches)
                tab == Tab.TRAIN -> Train(matches)
                tab == Tab.PROFILE -> ProfileScreen()
            }
        }
    }
}

/* ═══ Elementi comuni ═══ */
@Composable
private fun Page(title: String, sub: String? = null, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(Modifier.padding(top = 20.dp, bottom = 4.dp)) {
                Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                if (sub != null) Text(sub, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        content()
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun Section(title: String, note: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun KV(k: String, v: String, color: Color? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(k, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(v, fontWeight = FontWeight.SemiBold, color = color ?: MaterialTheme.colorScheme.onSurface)
    }
}

private fun title(r: MatchRecord): String = r.setup.format.sport.label + if (r.setup.kind != SessionKind.MATCH) " · " + r.setup.kind.label else ""

/* ═══ Partite ═══ */
@Composable
private fun MatchList(list: List<MatchRecord>, onOpen: (String) -> Unit) {
    val syncing by Repo.syncing.collectAsState()
    val syncStatus by Repo.syncStatus.collectAsState()
    MatchListPage(list, syncing, syncStatus, onOpen)
}

@Composable
private fun MatchListPage(list: List<MatchRecord>, syncing: Boolean, syncStatus: String?, onOpen: (String) -> Unit) = Page("Partite", "Le sessioni arrivano dall'orologio via Bluetooth, da sole o con il pulsante") {
    item {
        Column {
            Button(onClick = { Repo.syncNow() }, enabled = !syncing, modifier = Modifier.fillMaxWidth()) {
                Text(if (syncing) "Sincronizzo…" else "Sincronizza con l'orologio")
            }
            if (syncStatus != null) Text(syncStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        }
    }
    if (list.isEmpty()) item { Section("Nessuna sessione") { Text("Gioca una partita con l'orologio: il riepilogo comparirà qui.") } }
    for (r in list) item {
        Card(Modifier.fillMaxWidth().clickable { onOpen(r.setup.id) }) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title(r), fontWeight = FontWeight.Bold)
                    Text(dateFmt.format(Date(r.setup.startedAt)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (r.scoreText.isNotBlank()) Text(r.scoreText)
                }
                val (txt, col) = when {
                    r.setup.kind != SessionKind.MATCH -> "${r.allStrokes.size} colpi" to MaterialTheme.colorScheme.onSurfaceVariant
                    !r.finished -> "INC" to Gold
                    r.winner == Side.ME -> "V" to Opp
                    else -> "P" to Danger
                }
                Text(txt, fontWeight = FontWeight.Bold, color = col, fontSize = 18.sp)
            }
        }
    }
}

@Composable
private fun MatchDetail(r: MatchRecord, all: List<MatchRecord>, onBack: () -> Unit) {
    val s = remember(r, all) { Stats.summarize(r, all) }
    val fhSig = remember(r, all) { StrokeSignature.compare(r, all, StrokeType.FOREHAND) }
    val bhSig = remember(r, all) { StrokeSignature.compare(r, all, StrokeType.BACKHAND) }
    Page(title(r), dateFmt.format(Date(r.setup.startedAt)) + " · " + r.setup.format.describe()) {
        item { TextButton(onClick = onBack) { Text("← Tutte le partite") } }
        if (r.setup.kind == SessionKind.MATCH) item {
            Section(if (!r.finished) "Partita incompleta" else if (r.winner == Side.ME) "Vittoria" else "Sconfitta") {
                Text(r.scoreText.ifBlank { "—" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                KV("Punti vinti", "${s.pointsWon} su ${s.pointsWon + s.pointsLost}")
                KV("Punti decisivi vinti", if (s.pressureTotal > 0) "${s.pressureWon} su ${s.pressureTotal}" else "—")
                KV("Durata", "${s.durationMin} min")
                if (!r.sensorsUsed) Text("Orologio sul polso senza racchetta: colpi non registrati.", color = Gold, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (s.howTagged > 0) item {
            Section("Come finiscono i punti", "Su ${s.howTagged} punti in cui hai indicato come sono finiti") {
                KV("Tuoi vincenti", "${s.winnersMine}", Opp)
                KV("Errori forzati dell'avversario", "${s.forcedErrorsOpp}")
                KV("Errori gratuiti dell'avversario", "${s.unforcedErrorsOpp}")
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                KV("Vincenti dell'avversario", "${s.winnersOpp}", Danger)
                KV("Tuoi errori forzati", "${s.forcedErrorsMine}")
                KV("Tuoi errori gratuiti", "${s.unforcedErrorsMine}")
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
                for ((label, wl) in s.winPctByLength) if (wl.second > 0) BarRow(label, wl.first.toFloat(), wl.second.toFloat(), "${wl.first}/${wl.second}", Opp)
            }
        }
        if (s.byType.isNotEmpty()) item {
            Section("Colpi", "Velocità della racchetta stimata, con il suo margine. Attacco e difesa rispetto alla tua media per quel colpo.") {
                s.forehandShare?.let { KV("Dritti sul totale dritti + rovesci", "$it%") }
                s.attackPct?.let { KV("Colpi d'attacco / di difesa", "$it% / ${s.defensePct ?: 0}%") }
                for (st in s.byType.values.sortedByDescending { it.count }) {
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    Text("${st.type.label} · ${st.count}", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Racchetta ${SpeedEstimator.text(st.avgSpeedLow, st.avgSpeedHigh, false)} in media, fino a ${SpeedEstimator.text(st.maxSpeedLow, st.maxSpeedHigh, false)} · " +
                            "attacco ${st.attackPct}% · difesa ${st.defensePct}% · certezza ${(st.avgConfidence * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            Section("Battito e recupero") {
                KV("Medio / massimo", "${s.hrAvg} / ${s.hrMax} bpm")
                s.recoveryBpm10s?.let { KV("Recupero tra i punti", "%.1f bpm ogni 10 s".format(it)) }
                val names = listOf("Sotto 60%", "60-70%", "70-80%", "80-90%", "Oltre 90%")
                s.hrZonesPct.forEachIndexed { i, p -> BarRow(names[i], p.toFloat(), 100f, "$p%", if (i >= 3) Danger else Accent) }
            }
        }
        item {
            Section("Movimento") {
                KV("Passi", "${s.steps}")
                KV("Scatti", "${s.bursts}")
                KV("Calorie", s.calories?.let { "$it kcal" } ?: "completa il profilo per calcolarle")
                s.resistancePct?.let { KV("Resistenza (forza a fine partita)", (if (it >= 0) "+" else "") + "$it%", if (it < -10) Danger else null) }
            }
        }
        if (s.focus.score != null) item {
            Section("Focus: ${s.focus.score}/100", "Indicativo: media di regolarità del gesto, punti decisivi, errori gratuiti e recupero") {
                s.focus.consistency?.let { BarRow("Regolarità", it.toFloat(), 100f, "$it", Accent) }
                s.focus.clutch?.let { BarRow("Punti decisivi", it.toFloat(), 100f, "$it", Accent) }
                s.focus.discipline?.let { BarRow("Pochi errori gratuiti", it.toFloat(), 100f, "$it", Accent) }
                s.focus.recovery?.let { BarRow("Recupero", it.toFloat(), 100f, "$it", Accent) }
            }
        }
        if (s.momentum.diff.size >= 2) item {
            Section("Momentum", "Sopra la linea sei avanti. Serie migliore: tua ${s.momentum.longestRunMe}, avversaria ${s.momentum.longestRunOpp}. Svolte: ${s.momentum.turningPoints}") {
                MomentumChart(s.momentum.diff, Opp, Danger)
            }
        }
        item { OutlinedButton(onClick = { Repo.delete(r.setup.id); onBack() }, modifier = Modifier.fillMaxWidth()) { Text("Elimina questa sessione", color = Danger) } }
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
    Page("Progressi", "Ultime ${matches.size} partite") {
        item { Section("Focus (indicativo)") { LineChart(sums.map { it.focus.score?.toFloat() }, Accent) } }
        item {
            Section("Errori gratuiti tuoi", "Percentuale dei punti persi, quando indichi come finiscono") {
                LineChart(sums.map { s -> val lost = s.unforcedErrorsMine + s.forcedErrorsMine + s.winnersOpp; if (lost >= 3) s.unforcedErrorsMine * 100f / lost else null }, Danger, unit = "%")
            }
        }
        item { Section("Forza del dritto", "Velocità media stimata della racchetta (centro dell'intervallo)") { LineChart(sums.map { s -> s.byType[StrokeType.FOREHAND]?.let { (it.avgSpeedLow + it.avgSpeedHigh) / 2 } }, Accent, unit = " km/h") } }
        item { Section("Resistenza", "Variazione di forza tra inizio e fine partita") { LineChart(sums.map { it.resistancePct?.toFloat() }, Opp, zeroLine = true, unit = "%") } }
        item { Section("Passi per partita") { LineChart(sums.map { it.steps.toFloat() }, Gold) } }
        item {
            Section("Carico sul braccio", "Colpi degli ultimi 7 giorni rispetto alla media delle 4 settimane prima") {
                KV("Ultimi 7 giorni", "${load.acuteStrokes} colpi, ${load.overheadAcute} dall'alto")
                KV("Media settimanale precedente", "${load.chronicWeekly} colpi")
                load.ratio?.let { KV("Rapporto", "%.2f".format(it), if (it > 1.5f) Danger else null) }
                load.alert?.let { Text(it, color = Danger) }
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
    Page("Obiettivi", "Scegli i tuoi obiettivi: i premi arrivano da soli") {
        for (g in Goals.templates) item {
            val on = g.id in active
            val p = remember(all, g) { Goals.progress(g, all, now) }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(g.title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Switch(checked = on, onCheckedChange = { Repo.toggleGoal(g.id) })
                    }
                    if (on) {
                        Text(p.text + if (p.done) " ✓" else "", style = MaterialTheme.typography.bodySmall, color = if (p.done) Opp else MaterialTheme.colorScheme.onSurfaceVariant)
                        if (p.value >= 0 && g.metric.name.let { it != "UNFORCED_MAX_PCT" }) LinearProgressIndicator(progress = { (p.value.toFloat() / g.target).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                    }
                }
            }
        }
        item { Text("Premi · ${awards.count { it.earnedAt != null }} su ${awards.size}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }
        for (a in awards) item {
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(a.icon, fontSize = 28.sp, color = if (a.earnedAt != null) Color.Unspecified else Color.Gray)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.title, fontWeight = FontWeight.SemiBold, color = if (a.earnedAt != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(a.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    a.earnedAt?.let { Text(SimpleDateFormat("d/M/yy", Locale.ITALIAN).format(Date(it)), style = MaterialTheme.typography.bodySmall, color = Opp) }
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
            Section(t.title) {
                Text(t.reason)
                t.drill?.let { Text("Sull'orologio: Allenamento → 50 ${it.label.lowercase()}", style = MaterialTheme.typography.bodySmall, color = Accent, modifier = Modifier.padding(top = 6.dp)) }
            }
        }
    }
}

/* ═══ Profilo e opzioni ═══ */
@Composable
private fun ProfileScreen() {
    val p by Repo.profile.collectAsState()
    val st by Repo.settings.collectAsState()
    var name by remember(p) { mutableStateOf(p.name) }
    var age by remember(p) { mutableStateOf(p.age?.toString() ?: "") }
    var weight by remember(p) { mutableStateOf(p.weightKg?.toString() ?: "") }
    var height by remember(p) { mutableStateOf(p.heightCm?.toString() ?: "") }
    Page("Profilo", "Età, peso e sesso servono per calorie e zone di battito") {
        item {
            Section("Dati") {
                OutlinedTextField(name, { name = it }, label = { Text("Nome") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(age, { age = it }, label = { Text("Età") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(weight, { weight = it }, label = { Text("Peso kg") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(height, { height = it }, label = { Text("Altezza cm") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice("Uomo", p.female == false) { Repo.saveProfile(p.copy(female = false)) }
                    Choice("Donna", p.female == true) { Repo.saveProfile(p.copy(female = true)) }
                    Choice("Non indicato", p.female == null) { Repo.saveProfile(p.copy(female = null)) }
                }
                Button(onClick = {
                    Repo.saveProfile(p.copy(name = name.trim(), age = age.toIntOrNull(), weightKg = weight.replace(',', '.').toFloatOrNull(), heightCm = height.toIntOrNull()))
                }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Salva e invia all'orologio") }
            }
        }
        item {
            Section("Come porti l'orologio", "Per leggere i colpi l'orologio va sul braccio che impugna la racchetta. Si può cambiare anche dall'orologio.") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice("Polso sinistro", p.wrist == Wrist.LEFT) { Repo.saveProfile(p.copy(wrist = Wrist.LEFT)) }
                    Choice("Polso destro", p.wrist == Wrist.RIGHT) { Repo.saveProfile(p.copy(wrist = Wrist.RIGHT)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice("Destrorso", p.racketHandRight) { Repo.saveProfile(p.copy(racketHandRight = true)) }
                    Choice("Mancino", !p.racketHandRight) { Repo.saveProfile(p.copy(racketHandRight = false)) }
                }
                if (!p.watchOnRacketArm) Text("Così l'orologio conta punti, battito e passi, ma non i colpi.", color = Gold)
            }
        }
        item {
            Section("Opzioni") {
                Toggle("Come è finito il punto", "Dopo il punto compaiono: vincente, errore forzato, errore gratuito. Se il punto è tuo, gli errori sono dell'avversario; se è suo, gli errori sono tuoi e il vincente è suo.", st.askHow) { Repo.saveSettings(st.copy(askHow = it)) }
                Toggle("Contribuisci al miglioramento", "Ogni tanto, a fine punto, una sola domanda su un solo colpo incerto.", st.contribute) { Repo.saveSettings(st.copy(contribute = it)) }
                Toggle("Vibrazioni", "Cambio servizio, game, set e punti decisivi senza guardare il polso.", st.haptics) { Repo.saveSettings(st.copy(haptics = it)) }
                Toggle("Schermo acceso in partita", "Consuma più batteria.", st.keepScreenOn) { Repo.saveSettings(st.copy(keepScreenOn = it)) }
            }
        }
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) Button(onClick = onClick) { Text(label) } else OutlinedButton(onClick = onClick) { Text(label) }
}

@Composable
private fun Toggle(title: String, sub: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = value, onCheckedChange = onChange)
    }
}
