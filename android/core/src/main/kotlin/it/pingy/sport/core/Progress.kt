package it.pingy.sport.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

/* ═══════════════════════════════════════════════════════════════
   OBIETTIVI, PREMI, SUGGERIMENTI E DOMANDA "CONTRIBUISCI"
   Tutto calcolato dallo storico delle sessioni: nessun dato in più
   da salvare, i premi restano coerenti anche se si elimina qualcosa.
   ═══════════════════════════════════════════════════════════════ */

@Serializable
enum class GoalMetric { MATCHES_WEEK, STROKE_MONTH, UNFORCED_MAX_PCT, FIRST_SERVE_MIN_PCT, WARMUPS_MONTH, DRILL_STROKES_WEEK, FOCUS_MIN }

@Serializable
data class Goal(val id: String, val title: String, val metric: GoalMetric, val target: Int, val stroke: StrokeType? = null)

data class GoalProgress(val goal: Goal, val value: Int, val done: Boolean, val text: String)

object Goals {
    val templates = listOf(
        Goal("matches3", "Gioca 3 partite a settimana", GoalMetric.MATCHES_WEEK, 3),
        Goal("bh500", "500 rovesci in un mese", GoalMetric.STROKE_MONTH, 500, StrokeType.BACKHAND),
        Goal("fh800", "800 dritti in un mese", GoalMetric.STROKE_MONTH, 800, StrokeType.FOREHAND),
        Goal("ue20", "Errori gratuiti sotto il 20% dei punti persi", GoalMetric.UNFORCED_MAX_PCT, 20),
        Goal("fs60", "Prime di servizio in campo oltre il 60%", GoalMetric.FIRST_SERVE_MIN_PCT, 60),
        Goal("wu8", "8 riscaldamenti guidati in un mese", GoalMetric.WARMUPS_MONTH, 8),
        Goal("drill300", "300 colpi di esercizio a settimana", GoalMetric.DRILL_STROKES_WEEK, 300),
        Goal("focus60", "Focus medio oltre 60", GoalMetric.FOCUS_MIN, 60),
    )

    fun progress(goal: Goal, history: List<MatchRecord>, now: Long): GoalProgress {
        val day = 86_400_000L
        val week = history.filter { it.setup.startedAt > now - 7 * day }
        val month = history.filter { it.setup.startedAt > now - 30 * day }
        val recentMatches = history.filter { it.setup.kind == SessionKind.MATCH }.sortedByDescending { it.setup.startedAt }.take(5)
        val summaries by lazy { recentMatches.map { Stats.summarize(it, history) } }
        return when (goal.metric) {
            GoalMetric.MATCHES_WEEK -> week.count { it.setup.kind == SessionKind.MATCH }.let { GoalProgress(goal, it, it >= goal.target, "$it di ${goal.target} questa settimana") }
            GoalMetric.STROKE_MONTH -> month.sumOf { r -> r.allStrokes.count { it.finalType == goal.stroke } }.let { GoalProgress(goal, it, it >= goal.target, "$it di ${goal.target} negli ultimi 30 giorni") }
            GoalMetric.WARMUPS_MONTH -> month.count { it.setup.kind == SessionKind.WARMUP }.let { GoalProgress(goal, it, it >= goal.target, "$it di ${goal.target} negli ultimi 30 giorni") }
            GoalMetric.DRILL_STROKES_WEEK -> week.filter { it.setup.kind == SessionKind.DRILL }.sumOf { it.allStrokes.size }.let { GoalProgress(goal, it, it >= goal.target, "$it di ${goal.target} questa settimana") }
            GoalMetric.UNFORCED_MAX_PCT -> {
                val lost = summaries.sumOf { it.unforcedErrorsMine + it.forcedErrorsMine + it.winnersOpp }
                val ue = summaries.sumOf { it.unforcedErrorsMine }
                val v = if (lost > 0) (ue * 100f / lost).roundToInt() else -1
                GoalProgress(goal, v, v in 0..goal.target, if (v < 0) "Segna come finiscono i punti per misurarlo" else "$v% nelle ultime ${summaries.size} partite")
            }
            GoalMetric.FIRST_SERVE_MIN_PCT -> {
                val vals = summaries.mapNotNull { it.firstServeInPct }
                val v = if (vals.isEmpty()) -1 else vals.average().roundToInt()
                GoalProgress(goal, v, v >= goal.target, if (v < 0) "Serve una partita di tennis o padel" else "$v% di media (stima)")
            }
            GoalMetric.FOCUS_MIN -> {
                val vals = summaries.mapNotNull { it.focus.score }
                val v = if (vals.isEmpty()) -1 else vals.average().roundToInt()
                GoalProgress(goal, v, v >= goal.target, if (v < 0) "Non ancora misurabile" else "$v di media (indicativo)")
            }
        }
    }
}

data class Award(val id: String, val icon: String, val title: String, val description: String, val earnedAt: Long?)

object Awards {
    fun compute(history: List<MatchRecord>): List<Award> {
        val sorted = history.sortedBy { it.setup.startedAt }
        val matches = sorted.filter { it.setup.kind == SessionKind.MATCH }
        fun firstWhere(list: List<MatchRecord>, cond: (List<MatchRecord>, MatchRecord) -> Boolean): Long? {
            val seen = mutableListOf<MatchRecord>()
            for (r in list) { seen += r; if (cond(seen, r)) return r.endedAt.takeIf { it > 0 } ?: r.setup.startedAt }
            return null
        }
        fun count(seen: List<MatchRecord>, t: StrokeType) = seen.sumOf { r -> r.allStrokes.count { it.finalType == t } }
        fun kinds(r: MatchRecord) = r.points.map { PointInference.read(it, r.setup.format.sport, r.setup.format.doubles).kind }
        val day = 86_400_000L
        return listOf(
            Award("first", "🎾", "Prima partita", "Hai registrato la prima partita", firstWhere(matches) { s, _ -> s.size >= 1 }),
            Award("ten", "🔟", "Dieci partite", "10 partite registrate", firstWhere(matches) { s, _ -> s.size >= 10 }),
            Award("fifty", "🏅", "Cinquanta partite", "50 partite registrate", firstWhere(matches) { s, _ -> s.size >= 50 }),
            Award("ace", "⚡", "Primo servizio vincente", "Un punto chiuso direttamente col servizio", firstWhere(matches) { _, r -> PointKind.ACE in kinds(r) }),
            Award("ace10", "🚀", "Dieci servizi vincenti", "10 punti chiusi col servizio", firstWhere(matches) { s, _ -> s.sumOf { r -> kinds(r).count { it == PointKind.ACE } } >= 10 }),
            Award("smash100", "💥", "Cento smash", "100 smash in totale", firstWhere(sorted) { s, _ -> count(s, StrokeType.SMASH) >= 100 }),
            Award("marathon", "🏃", "Maratona", "Uno scambio da almeno 20 colpi (stima)", firstWhere(matches) { _, r -> r.points.any { (PointInference.read(it, r.setup.format.sport, r.setup.format.doubles).rallyShots ?: 0) >= 20 } }),
            Award("comeback", "🔥", "Rimonta", "Partita vinta dopo aver perso il primo set", firstWhere(matches) { _, r ->
                val tl = Scorer.timeline(r.setup, r.points.map { it.winner })
                r.winner == Side.ME && tl.last().completedSets.firstOrNull()?.let { it.first < it.second } == true
            }),
            Award("clean", "🧼", "Servizio pulito", "Partita senza doppi falli con almeno 10 punti al servizio", firstWhere(matches) { _, r ->
                r.points.count { it.wearerServed } >= 10 && PointKind.DOUBLE_FAULT !in kinds(r) && r.setup.format.sport.usesGames
            }),
            Award("steady", "📅", "Settimana costante", "3 partite in 7 giorni", firstWhere(matches) { s, r -> s.count { it.setup.startedAt > r.setup.startedAt - 7 * day } >= 3 }),
            Award("helper", "🧠", "Allenatore dell'orologio", "50 colpi confermati con \"contribuisci\"", firstWhere(sorted) { s, _ -> s.sumOf { r -> r.allStrokes.count { it.label != null } } >= 50 }),
            Award("ready", "🔆", "Sempre pronto", "5 riscaldamenti guidati", firstWhere(sorted) { s, _ -> s.count { it.setup.kind == SessionKind.WARMUP } >= 5 }),
            Award("iron", "🛡️", "Instancabile", "Partita di oltre un'ora senza calo di forza", firstWhere(matches) { _, r ->
                r.durationMs >= 3_600_000 && (Stats.summarize(r).resistancePct ?: -1) >= 0
            }),
            Award("ice", "🧊", "Sangue freddo", "Almeno il 70% dei punti decisivi vinti, su almeno 5", firstWhere(matches) { _, r ->
                val s = Stats.summarize(r); s.pressureTotal >= 5 && s.pressureWon * 100 >= s.pressureTotal * 70
            }),
        )
    }
}

data class Suggestion(val title: String, val reason: String, val drill: StrokeType? = null, val priority: Int)

object Coach {
    /** Suggerimenti di allenamento dalle ultime partite, i più importanti per primi. */
    fun suggestions(history: List<MatchRecord>, now: Long): List<Suggestion> {
        val matches = history.filter { it.setup.kind == SessionKind.MATCH }.sortedByDescending { it.setup.startedAt }.take(5)
        if (matches.isEmpty()) return listOf(Suggestion("Gioca la prima partita con l'orologio", "I suggerimenti arrivano dalle tue statistiche", null, 1))
        val s = matches.map { Stats.summarize(it, history) }
        val out = mutableListOf<Suggestion>()
        val lostTagged = s.sumOf { it.unforcedErrorsMine + it.forcedErrorsMine + it.winnersOpp }
        val ue = s.sumOf { it.unforcedErrorsMine }
        if (lostTagged >= 10 && ue * 100 / lostTagged > 30)
            out += Suggestion("Regolarità prima della potenza", "Il ${ue * 100 / lostTagged}% dei punti persi viene da tuoi errori gratuiti", StrokeType.FOREHAND, 90)
        val lostBy = s.flatMap { it.lostByLastStroke.entries }.groupBy({ it.key }, { it.value }).mapValues { it.value.sum() }
        val totalLost = lostBy.values.sum()
        val bhLost = lostBy[StrokeType.BACKHAND] ?: 0
        if (totalLost >= 10 && bhLost * 100 / totalLost >= 45)
            out += Suggestion("Allena il rovescio", "Nel ${bhLost * 100 / totalLost}% dei punti persi il tuo ultimo colpo era un rovescio", StrokeType.BACKHAND, 85)
        val long = s.mapNotNull { it.winPctByLength["Lunghi (9+)"] }.fold(0 to 0) { a, b -> (a.first + b.first) to (a.second + b.second) }
        if (long.second >= 6 && long.first * 100 / long.second < 40)
            out += Suggestion("Resistenza negli scambi lunghi", "Vinci ${long.first} scambi lunghi su ${long.second}", null, 75)
        val df = s.sumOf { it.kinds[PointKind.DOUBLE_FAULT] ?: 0 }
        if (df >= 2 * s.size && matches.first().setup.format.sport.usesGames)
            out += Suggestion("Seconda di servizio", "In media ${df / s.size} doppi falli a partita", StrokeType.SERVE, 80)
        val res = s.mapNotNull { it.resistancePct }
        if (res.size >= 2 && res.average() <= -10)
            out += Suggestion("Forza nel finale di partita", "I tuoi colpi calano in media del ${-res.average().roundToInt()}% nell'ultimo terzo", null, 70)
        val clutch = s.mapNotNull { it.focus.clutch }
        if (clutch.size >= 2 && clutch.average() < 40)
            out += Suggestion("Routine nei punti decisivi", "Nei punti decisivi rendi meno che nel resto della partita", StrokeType.SERVE, 65)
        val fhShare = s.mapNotNull { it.forehandShare }
        if (fhShare.isNotEmpty() && fhShare.average() > 80)
            out += Suggestion("Usa di più il rovescio", "Il ${fhShare.average().roundToInt()}% dei tuoi colpi laterali è di dritto: sei prevedibile", StrokeType.BACKHAND, 50)
        val recov = s.mapNotNull { it.recoveryBpm10s }
        if (recov.size >= 2 && recov.average() < 4)
            out += Suggestion("Recupera tra i punti", "Il battito scende poco tra un punto e l'altro: respira lento prima di servire", null, 55)
        val load = Load.compute(history, now)
        if (load.alert != null) out += Suggestion("Attenzione al carico", load.alert, null, 95)
        val warm = history.count { it.setup.kind == SessionKind.WARMUP && it.setup.startedAt > now - 30 * 86_400_000L }
        val recent = history.count { it.setup.kind == SessionKind.MATCH && it.setup.startedAt > now - 30 * 86_400_000L }
        if (recent >= 3 && warm * 2 < recent)
            out += Suggestion("Fai il riscaldamento guidato", "Solo $warm riscaldamenti per $recent partite nell'ultimo mese", null, 40)
        if (out.isEmpty()) out += Suggestion("Continua così", "Nessun punto debole evidente nelle ultime ${s.size} partite", null, 1)
        return out.sortedByDescending { it.priority }
    }
}

/** Una sola domanda, su un solo colpo, a fine punto: per migliorare il riconoscimento senza stancare. */
data class StrokeQuestion(val pointIndex: Int, val tMs: Long, val prompt: String, val options: List<StrokeType>)

object Contribute {
    const val MIN_POINTS_BETWEEN = 3
    const val UNCERTAIN = 0.6f

    fun pick(points: List<PointRecord>, sport: Sport, pressureNow: Boolean, pointsSinceLast: Int): StrokeQuestion? {
        if (pressureNow || pointsSinceLast < MIN_POINTS_BETWEEN) return null
        val idx = points.lastIndex.takeIf { it >= 0 } ?: return null
        val p = points[idx]
        val cand = p.strokes.withIndex().filter { it.value.role != StrokeRole.SERVE && it.value.label == null && it.value.confidence < UNCERTAIN }
        val worst = cand.minByOrNull { it.value.confidence } ?: return null
        val allowed = StrokeType.forSport(sport).filter { it != StrokeType.SERVE }
        val opts = (worst.value.candidates.filter { it in allowed } + allowed).distinct().take(3)
        val rally = p.strokes.filter { it.role != StrokeRole.SERVE }
        val pos = rally.indexOfFirst { it.tMs == worst.value.tMs }
        val prompt = when {
            pos == rally.lastIndex -> "Il tuo ultimo colpo era?"
            pos == 0 -> "Il tuo primo colpo era?"
            else -> "Il tuo colpo n. ${pos + 1} era?"
        }
        return StrokeQuestion(idx, worst.value.tMs, prompt, opts)
    }
}

/** JSON condiviso tra orologio e telefono. */
val PingyJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }
