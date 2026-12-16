package it.pingy.sport.core

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/* ═══════════════════════════════════════════════════════════════
   ANALISI
   Le deduzioni usano le regole del gioco (chi batte, chi ha vinto,
   come è finito) insieme ai colpi letti dai sensori. L'orologio non
   vede la palla: ogni deduzione dice quanto è sicura.
   ═══════════════════════════════════════════════════════════════ */

enum class PointKind(val label: String) {
    ACE("Servizio vincente"),
    DOUBLE_FAULT("Doppio fallo"),
    SERVE_ERROR("Errore al servizio"),
    RETURN_WINNER("Risposta vincente"),
    RETURN_ERROR("Errore in risposta"),
    OPP_ACE("Servizio vincente avversario"),
    OPP_SERVE_FAULT("Errore al servizio avversario"),
    OPP_RETURN_WINNER("Risposta vincente avversaria"),
    RALLY("Scambio"),
    UNKNOWN("Non rilevato"),
}

data class PointReading(
    val kind: PointKind,
    /** false = deduzione probabile, da confermare con il secondo tocco. */
    val sure: Boolean,
    val serveAttempts: Int,
    val ownShots: Int,
    /** Colpi totali dello scambio, stimati; null nel doppio, dove non si vedono i colpi del compagno. */
    val rallyShots: Int?,
    val durationS: Float?,
    val lastStroke: StrokeRecord?,
)

object PointInference {
    /** Il primo colpo di chi batte è il servizio; altri movimenti dopo una lunga pausa sono servizi ripetuti (fallo o net). */
    fun assignRoles(strokes: List<StrokeRecord>, wearerServed: Boolean, sport: Sport, doubles: Boolean = false): List<StrokeRecord> {
        val sorted = strokes.sortedBy { it.tMs }
        if (sorted.isEmpty()) return sorted
        val gap = SportTuning.serveGapMs(sport)
        val out = ArrayList<StrokeRecord>(sorted.size)
        var serving = wearerServed
        for ((i, s) in sorted.withIndex()) {
            val role = when {
                wearerServed && i == 0 -> StrokeRole.SERVE
                serving && s.tMs - sorted[i - 1].tMs > gap -> StrokeRole.SERVE
                !wearerServed && !doubles && i == 0 -> StrokeRole.RETURN
                else -> { serving = false; StrokeRole.RALLY }
            }
            if (role != StrokeRole.SERVE) serving = false
            out += if (role == StrokeRole.SERVE) s.copy(role = role, type = StrokeType.SERVE, confidence = maxOf(s.confidence, 0.95f)) else s.copy(role = role)
        }
        return out
    }

    fun read(p: PointRecord, sport: Sport, doubles: Boolean): PointReading {
        val serves = p.strokes.filter { it.role == StrokeRole.SERVE }
        val rally = p.strokes.filter { it.role != StrokeRole.SERVE }
        val singleServe = sport == Sport.TABLE_TENNIS || sport == Sport.SQUASH
        val myError = p.winner == Side.OPP && (p.how == How.FORCED || p.how == How.UNFORCED)
        val oppWinner = p.winner == Side.OPP && p.how == How.WINNER
        val oppError = p.winner == Side.ME && (p.how == How.FORCED || p.how == How.UNFORCED)
        var sure = true
        val kind = when {
            p.wearerServed && rally.isEmpty() -> when {
                serves.isEmpty() -> PointKind.UNKNOWN
                p.winner == Side.ME -> PointKind.ACE
                oppWinner -> PointKind.OPP_RETURN_WINNER
                singleServe -> { sure = myError; PointKind.SERVE_ERROR }
                serves.size >= 2 -> { sure = myError; PointKind.DOUBLE_FAULT }
                else -> { sure = false; if (myError) PointKind.SERVE_ERROR else PointKind.OPP_RETURN_WINNER }
            }
            doubles -> if (p.strokes.isEmpty()) PointKind.UNKNOWN else PointKind.RALLY
            !p.wearerServed && p.strokes.isEmpty() -> if (p.winner == Side.OPP) PointKind.OPP_ACE else PointKind.OPP_SERVE_FAULT
            !p.wearerServed && rally.size == 1 -> when {
                p.winner == Side.ME && !oppError -> { sure = p.how == How.WINNER; PointKind.RETURN_WINNER }
                p.winner == Side.OPP && !oppWinner -> { sure = myError; PointKind.RETURN_ERROR }
                else -> PointKind.RALLY
            }
            else -> PointKind.RALLY
        }
        val own = rally.size + if (serves.isNotEmpty()) 1 else 0
        val rallyShots: Int? = if (doubles) null else when (kind) {
            PointKind.DOUBLE_FAULT, PointKind.SERVE_ERROR, PointKind.OPP_SERVE_FAULT -> 0
            PointKind.OPP_ACE -> 1
            PointKind.UNKNOWN -> null
            else -> {
                val lastMine = if (p.wearerServed) 2 * own - 1 else 2 * own
                val oppHitAfter = (p.winner == Side.ME && oppError) || oppWinner
                (lastMine + if (oppHitAfter) 1 else 0).coerceAtLeast(1)
            }
        }
        val firstLive = serves.lastOrNull() ?: rally.firstOrNull()
        val last = p.strokes.maxByOrNull { it.tMs }
        val duration = if (firstLive != null && last != null && last.tMs > firstLive.tMs) (last.tMs - firstLive.tMs) / 1000f + 1f else null
        return PointReading(kind, sure, serves.size, own, rallyShots, duration, rally.lastOrNull() ?: serves.lastOrNull())
    }
}

/* ═══ Riepilogo di una partita ═══ */

data class StrokeStat(
    val type: StrokeType,
    val count: Int,
    val avgIntensity: Float,
    val avgSpeedLow: Float,
    val avgSpeedHigh: Float,
    val maxSpeedLow: Float,
    val maxSpeedHigh: Float,
    val attackPct: Int,
    val defensePct: Int,
    val avgConfidence: Float,
)

data class FocusIndex(val score: Int?, val consistency: Int?, val clutch: Int?, val discipline: Int?, val recovery: Int?)

data class Momentum(val diff: List<Int>, val longestRunMe: Int, val longestRunOpp: Int, val turningPoints: Int, val last6Me: Int)

data class MatchSummary(
    val sport: Sport,
    val durationMin: Int,
    val pointsWon: Int,
    val pointsLost: Int,
    val strokesTotal: Int,
    val byType: Map<StrokeType, StrokeStat>,
    val forehandShare: Int?,
    val kinds: Map<PointKind, Int>,
    val servedPoints: Int,
    val firstServeInPct: Int?,
    val winnersMine: Int,
    val forcedErrorsMine: Int,
    val unforcedErrorsMine: Int,
    val winnersOpp: Int,
    val forcedErrorsOpp: Int,
    val unforcedErrorsOpp: Int,
    val howTagged: Int,
    val rallyShots: List<Int>,
    val avgRally: Float?,
    val longestRally: Int?,
    /** Percentuale di punti vinti per lunghezza dello scambio: corti (1-4), medi (5-8), lunghi (9+). */
    val winPctByLength: Map<String, Pair<Int, Int>>,
    val avgPointDurationS: Float?,
    val attackPct: Int?,
    val defensePct: Int?,
    val hrAvg: Int?,
    val hrMax: Int?,
    val hrZonesPct: List<Int>,
    val recoveryBpm10s: Float?,
    val calories: Int?,
    val steps: Int,
    val bursts: Int,
    val pressureWon: Int,
    val pressureTotal: Int,
    val resistancePct: Int?,
    val focus: FocusIndex,
    val momentum: Momentum,
    /** Punti persi per tipo del tuo ultimo colpo: dove si perde di più. */
    val lostByLastStroke: Map<StrokeType, Int>,
)

object Stats {
    private fun cv(xs: List<Float>): Float? {
        if (xs.size < 4) return null
        val m = xs.average().toFloat(); if (m <= 0f) return null
        val sd = sqrt(xs.map { (it - m) * (it - m) }.average()).toFloat()
        return sd / m
    }
    private fun median(xs: List<Float>): Float? = if (xs.isEmpty()) null else xs.sorted()[xs.size / 2]
    private fun pct(a: Int, b: Int): Int? = if (b > 0) (a * 100f / b).roundToInt() else null

    /** Mediana dell'intensità per colpo: la media del giocatore, base per attacco e difesa. */
    fun baseline(records: List<MatchRecord>): Map<StrokeType, Float> =
        records.flatMap { it.allStrokes }.groupBy { it.finalType }.mapValues { (_, v) -> median(v.map { it.intensity }) ?: 0f }

    fun isAttack(s: StrokeRecord, base: Map<StrokeType, Float>): Boolean {
        val m = base[s.finalType] ?: return false
        return s.intensity > m * 1.15f
    }
    fun isDefense(s: StrokeRecord, base: Map<StrokeType, Float>): Boolean {
        val m = base[s.finalType] ?: return false
        val quick = s.features.getOrNull(Features.GAP)?.let { it < 0.8f } ?: false
        return s.intensity < m * 0.85f || (quick && s.intensity < m)
    }

    fun summarize(r: MatchRecord, history: List<MatchRecord> = emptyList()): MatchSummary {
        val sport = r.setup.format.sport
        val doubles = r.setup.format.doubles
        val readings = r.points.map { PointInference.read(it, sport, doubles) }
        val strokes = r.allStrokes
        val rallyStrokes = strokes.filter { it.role != StrokeRole.SERVE }
        val base = baseline(history + r)

        val byType = strokes.groupBy { it.finalType }.mapValues { (t, v) ->
            StrokeStat(
                type = t, count = v.size, avgIntensity = v.map { it.intensity }.average().toFloat(),
                avgSpeedLow = v.map { it.speedLow }.average().toFloat(), avgSpeedHigh = v.map { it.speedHigh }.average().toFloat(),
                maxSpeedLow = v.maxOf { it.speedLow }, maxSpeedHigh = v.maxOf { it.speedHigh },
                attackPct = pct(v.count { isAttack(it, base) }, v.size) ?: 0,
                defensePct = pct(v.count { isDefense(it, base) }, v.size) ?: 0,
                avgConfidence = v.map { it.confidence }.average().toFloat(),
            )
        }
        val fh = byType[StrokeType.FOREHAND]?.count ?: 0
        val bh = byType[StrokeType.BACKHAND]?.count ?: 0

        val won = r.points.count { it.winner == Side.ME }
        val lost = r.points.size - won
        val tagged = r.points.filter { it.how != null }
        val served = r.points.withIndex().filter { it.value.wearerServed }
        val firstIn = if (sport == Sport.TENNIS || sport == Sport.PADEL) {
            val withServe = served.filter { readings[it.index].serveAttempts > 0 && readings[it.index].kind != PointKind.DOUBLE_FAULT }
            pct(withServe.count { readings[it.index].serveAttempts == 1 }, served.count { readings[it.index].serveAttempts > 0 })
        } else null

        val shots = readings.mapNotNull { it.rallyShots }.filter { it > 0 }
        val lengthBuckets = linkedMapOf("Corti (1-4)" to (1..4), "Medi (5-8)" to (5..8), "Lunghi (9+)" to (9..999))
        val winByLen = lengthBuckets.mapValues { (_, range) ->
            val idx = readings.indices.filter { readings[it].rallyShots?.let { n -> n in range } == true }
            idx.count { r.points[it].winner == Side.ME } to idx.size
        }

        // battito
        val bpm = r.hr.map { it.bpm }
        val maxHr = r.setup.profile.maxHr
        val zones = if (bpm.isEmpty()) emptyList() else {
            val edges = listOf(0.6f, 0.7f, 0.8f, 0.9f).map { it * maxHr }
            val counts = IntArray(5)
            bpm.forEach { b -> counts[edges.count { b >= it }]++ }
            counts.map { (it * 100f / bpm.size).roundToInt() }
        }
        fun hrAt(t: Long): Int? = r.hr.lastOrNull { it.tMs <= t }?.bpm
        val recov = r.points.zipWithNext().mapNotNull { (a, b) ->
            val gapMs = b.startMs - a.endMs
            if (gapMs < 5000) return@mapNotNull null
            val h1 = hrAt(a.endMs) ?: return@mapNotNull null
            val h2 = hrAt(b.startMs) ?: return@mapNotNull null
            (h1 - h2) / (gapMs / 10000f)
        }
        val calories = calories(r)

        // punti decisivi
        val timeline = Scorer.timeline(r.setup, r.points.map { it.winner })
        val pressureIdx = r.points.indices.filter { timeline[it].pressure.any }
        val pressureWon = pressureIdx.count { r.points[it].winner == Side.ME }

        // resistenza: forza dei colpi nell'ultimo terzo rispetto al primo
        val resistance = if (rallyStrokes.size >= 15) {
            val n = rallyStrokes.size / 3
            val first = rallyStrokes.take(n).map { it.intensity }.average()
            val last = rallyStrokes.takeLast(n).map { it.intensity }.average()
            if (first > 0) ((last / first - 1) * 100).roundToInt() else null
        } else null

        val momentum = momentum(r.points)
        val focus = focus(r, readings, pressureWon, pressureIdx.size, recov)

        val lostByLast = r.points.indices.filter { r.points[it].winner == Side.OPP }
            .mapNotNull { readings[it].lastStroke?.finalType }.groupingBy { it }.eachCount()

        return MatchSummary(
            sport = sport,
            durationMin = (r.durationMs / 60000).toInt(),
            pointsWon = won, pointsLost = lost,
            strokesTotal = strokes.size, byType = byType,
            forehandShare = pct(fh, fh + bh),
            kinds = readings.groupingBy { it.kind }.eachCount(),
            servedPoints = served.size,
            firstServeInPct = firstIn,
            winnersMine = tagged.count { it.winner == Side.ME && it.how == How.WINNER },
            forcedErrorsMine = tagged.count { it.winner == Side.OPP && it.how == How.FORCED },
            unforcedErrorsMine = tagged.count { it.winner == Side.OPP && it.how == How.UNFORCED },
            winnersOpp = tagged.count { it.winner == Side.OPP && it.how == How.WINNER },
            forcedErrorsOpp = tagged.count { it.winner == Side.ME && it.how == How.FORCED },
            unforcedErrorsOpp = tagged.count { it.winner == Side.ME && it.how == How.UNFORCED },
            howTagged = tagged.size,
            rallyShots = shots,
            avgRally = if (shots.isEmpty()) null else shots.average().toFloat(),
            longestRally = shots.maxOrNull(),
            winPctByLength = winByLen,
            avgPointDurationS = readings.mapNotNull { it.durationS }.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
            attackPct = pct(rallyStrokes.count { isAttack(it, base) }, rallyStrokes.size),
            defensePct = pct(rallyStrokes.count { isDefense(it, base) }, rallyStrokes.size),
            hrAvg = if (bpm.isEmpty()) null else bpm.average().roundToInt(),
            hrMax = bpm.maxOrNull(),
            hrZonesPct = zones,
            recoveryBpm10s = recov.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
            calories = calories,
            steps = r.steps, bursts = r.bursts,
            pressureWon = pressureWon, pressureTotal = pressureIdx.size,
            resistancePct = resistance,
            focus = focus, momentum = momentum,
            lostByLastStroke = lostByLast,
        )
    }

    /** Calorie dal battito (formula di Keytel), solo con età, peso e sesso nel profilo. */
    fun calories(r: MatchRecord): Int? {
        val p = r.setup.profile
        val age = p.age ?: return null; val w = p.weightKg ?: return null; val female = p.female ?: return null
        if (r.hr.size < 2) return null
        var kcal = 0.0
        r.hr.zipWithNext().forEach { (a, b) ->
            val min = (b.tMs - a.tMs) / 60000.0
            if (min <= 0 || min > 2) return@forEach
            val hr = a.bpm.toDouble()
            val perMin = if (female) (-20.4022 + 0.4472 * hr - 0.1263 * w + 0.074 * age) / 4.184
            else (-55.0969 + 0.6309 * hr + 0.1988 * w + 0.2017 * age) / 4.184
            kcal += perMin.coerceAtLeast(0.0) * min
        }
        return kcal.roundToInt()
    }

    fun momentum(points: List<PointRecord>): Momentum {
        var d = 0; val diff = ArrayList<Int>()
        var run = 0; var runSide: Side? = null; var bestMe = 0; var bestOpp = 0
        var turning = 0; var lastBigRun: Side? = null
        for (p in points) {
            d += if (p.winner == Side.ME) 1 else -1; diff += d
            if (p.winner == runSide) run++ else { runSide = p.winner; run = 1 }
            if (p.winner == Side.ME) bestMe = maxOf(bestMe, run) else bestOpp = maxOf(bestOpp, run)
            if (run == 3) { if (lastBigRun != null && lastBigRun != p.winner) turning++; lastBigRun = p.winner }
        }
        return Momentum(diff, bestMe, bestOpp, turning, points.takeLast(6).count { it.winner == Side.ME })
    }

    /** Indice di focus: media di regolarità del gesto, rendimento nei punti decisivi, errori gratuiti e recupero. Indicativo. */
    fun focus(r: MatchRecord, readings: List<PointReading>, pressureWon: Int, pressureTotal: Int, recov: List<Float>): FocusIndex {
        val rally = r.allStrokes.filter { it.role == StrokeRole.RALLY }
        val main = rally.groupBy { it.finalType }.values.sortedByDescending { it.size }.take(2)
        val cvs = main.mapNotNull { g -> if (g.size >= 8) cv(g.map { it.intensity }) else null }
        val consistency = cvs.takeIf { it.isNotEmpty() }?.average()?.let { (100 * (1 - it / 0.6)).roundToInt().coerceIn(0, 100) }
        val total = r.points.size
        val winPct = if (total > 0) r.points.count { it.winner == Side.ME }.toFloat() / total else 0f
        val clutch = if (pressureTotal >= 3) (50 + ((pressureWon.toFloat() / pressureTotal - winPct) * 150)).roundToInt().coerceIn(0, 100) else null
        val lostTagged = r.points.filter { it.winner == Side.OPP && it.how != null }
        val discipline = if (lostTagged.size >= 4) (100 * (1 - lostTagged.count { it.how == How.UNFORCED }.toFloat() / lostTagged.size)).roundToInt() else null
        val recovery = recov.takeIf { it.size >= 3 }?.average()?.let { (it / 15.0 * 100).roundToInt().coerceIn(0, 100) }
        val parts = listOfNotNull(consistency, clutch, discipline, recovery)
        return FocusIndex(if (parts.size >= 2) parts.average().roundToInt() else null, consistency, clutch, discipline, recovery)
    }
}

/* ═══ Riepilogo al cambio campo: tre righe sul polso ═══ */
object Recap {
    fun changeover(r: MatchRecord): List<String> {
        if (r.points.size < 4) return emptyList()
        val s = Stats.summarize(r)
        val lines = mutableListOf<Pair<Int, String>>()
        val long = s.winPctByLength["Lunghi (9+)"]
        if (long != null && long.second >= 3) lines += 90 - (long.first * 100 / long.second) / 2 to "Scambi lunghi: ${long.first} su ${long.second}"
        if (s.unforcedErrorsMine >= 3) lines += 80 + s.unforcedErrorsMine to "Errori gratuiti tuoi: ${s.unforcedErrorsMine}"
        val df = s.kinds[PointKind.DOUBLE_FAULT] ?: 0
        if (df >= 2) lines += 85 + df to "Doppi falli: $df, seconda più sicura"
        s.firstServeInPct?.let { if (s.servedPoints >= 4) lines += (if (it < 55) 75 else 40) to "Prime in campo: $it% (stima)" }
        val worst = s.lostByLastStroke.maxByOrNull { it.value }
        if (worst != null && worst.value >= 3) lines += 70 + worst.value to "Punti persi col ${worst.key.label.lowercase()}: ${worst.value}"
        s.resistancePct?.let { if (it <= -10) lines += 72 to "Colpi meno forti: $it%" }
        if (s.momentum.last6Me >= 5) lines += 65 to "Hai vinto ${s.momentum.last6Me} degli ultimi 6 punti"
        if (s.momentum.last6Me <= 1 && r.points.size >= 6) lines += 78 to "Ultimi 6 punti: ${s.momentum.last6Me} vinti, rallenta"
        s.hrAvg?.let { lines += 30 to "Battito medio $it, massimo ${s.hrMax}" }
        return lines.sortedByDescending { it.first }.take(3).map { it.second }
    }
}

/* ═══ Riscaldamento guidato ═══ */
data class Readiness(val score: Float, val hrOk: Boolean, val rhythmOk: Boolean, val timeOk: Boolean, val message: String)

object Warmup {
    fun readiness(strokes: List<StrokeRecord>, hr: List<HrSample>, elapsedMs: Long, profile: Profile): Readiness {
        val last = hr.lastOrNull()?.bpm
        val hrOk = last != null && last >= profile.maxHr * 0.6f
        val recent = strokes.takeLast(12).map { it.intensity }
        val cv = if (recent.size >= 12) {
            val m = recent.average(); sqrt(recent.map { (it - m) * (it - m) }.average()) / m
        } else null
        val rhythmOk = strokes.size >= 25 && cv != null && cv < 0.3
        val timeOk = elapsedMs >= 4 * 60_000
        val parts = listOf(
            if (last == null) 0f else (last / (profile.maxHr * 0.6f)).coerceAtMost(1f),
            if (rhythmOk) 1f else (strokes.size / 25f).coerceAtMost(0.9f),
            (elapsedMs / 240_000f).coerceAtMost(1f),
        )
        val msg = when {
            hrOk && rhythmOk && timeOk -> "Sei pronto"
            !timeOk && elapsedMs < 120_000 -> "Inizia piano, allunga gli scambi"
            !rhythmOk -> "Colpi ancora irregolari"
            !hrOk -> "Alza un po' il ritmo"
            else -> "Quasi pronto"
        }
        return Readiness(parts.average().toFloat(), hrOk, rhythmOk, timeOk, msg)
    }
}

/* ═══ Esercizi ═══ */
data class DrillProgress(val count: Int, val target: Int, val regularity: Int?, val avgSpeed: Pair<Float, Float>?)

object Drill {
    fun progress(strokes: List<StrokeRecord>, type: StrokeType, target: Int): DrillProgress {
        val ok = strokes.filter { it.finalType == type && it.confidence >= 0.5f }
        val i = ok.map { it.intensity }
        val reg = if (i.size >= 6) {
            val m = i.average(); val cv = sqrt(i.map { (it - m) * (it - m) }.average()) / m
            (100 * (1 - cv / 0.5)).roundToInt().coerceIn(0, 100)
        } else null
        val speed = if (ok.isEmpty()) null else ok.map { it.speedLow }.average().toFloat() to ok.map { it.speedHigh }.average().toFloat()
        return DrillProgress(ok.size, target, reg, speed)
    }
}

/* ═══ Firma del colpo: il dritto di oggi rispetto al tuo dritto migliore ═══ */
data class Signature(val type: StrokeType, val speedVsBestPct: Int, val regularityNow: Int?, val regularityBest: Int?)

object StrokeSignature {
    private fun reg(xs: List<Float>): Int? {
        if (xs.size < 8) return null
        val m = xs.average(); val cv = sqrt(xs.map { (it - m) * (it - m) }.average()) / m
        return (100 * (1 - cv / 0.6)).roundToInt().coerceIn(0, 100)
    }
    fun compare(now: MatchRecord, history: List<MatchRecord>, type: StrokeType): Signature? {
        val cur = now.allStrokes.filter { it.finalType == type }.map { it.intensity }
        if (cur.size < 8) return null
        val best = history.filter { it.setup.id != now.setup.id && it.setup.format.sport == now.setup.format.sport }
            .map { m -> m.allStrokes.filter { it.finalType == type }.map { it.intensity } }
            .filter { it.size >= 8 }.maxByOrNull { it.average() } ?: return null
        return Signature(type, ((cur.average() / best.average() - 1) * 100).roundToInt(), reg(cur), reg(best))
    }
}

/* ═══ Carico sul braccio: settimana in corso rispetto alle quattro precedenti ═══ */
data class Workload(val acuteStrokes: Int, val chronicWeekly: Int, val ratio: Float?, val overheadAcute: Int, val alert: String?)

object Load {
    fun compute(history: List<MatchRecord>, now: Long): Workload {
        val day = 86_400_000L
        fun inRange(r: MatchRecord, from: Long, to: Long) = r.setup.startedAt in from until to
        val acute = history.filter { inRange(it, now - 7 * day, now + 1) }
        val chronic = history.filter { inRange(it, now - 35 * day, now - 7 * day) }
        val a = acute.sumOf { it.allStrokes.size }
        val c = chronic.sumOf { it.allStrokes.size } / 4
        val over = setOf(StrokeType.SMASH, StrokeType.SERVE, StrokeType.BANDEJA)
        val oa = acute.sumOf { r -> r.allStrokes.count { it.finalType in over } }
        val ratio = if (c > 0) a.toFloat() / c else null
        val alert = when {
            ratio != null && ratio > 1.5f -> "Carico in aumento rapido (×${"%.1f".format(ratio)}): rischio per gomito e spalla, alterna giorni leggeri"
            ratio != null && ratio < 0.5f && c > 200 -> "Carico in calo: riprendi gradualmente"
            else -> null
        }
        return Workload(a, c, ratio, oa, alert)
    }
}

/* ═══ Vibrazioni: il punteggio senza guardare il polso ═══ */
object Haptics {
    fun forEvents(events: List<Event>, pressure: Pressure): LongArray? {
        val types = events.map { it.type }
        return when {
            EventType.MATCH in types -> longArrayOf(0, 600, 150, 600)
            EventType.SET in types -> longArrayOf(0, 400, 120, 400)
            EventType.GAME in types -> longArrayOf(0, 250)
            EventType.CHANGE_ENDS in types -> longArrayOf(0, 150, 100, 350)
            pressure.matchPointFor != null || pressure.setPointFor != null -> longArrayOf(0, 50, 60, 50, 60, 50)
            EventType.SERVE_CHANGE in types -> longArrayOf(0, 60, 90, 60)
            else -> longArrayOf(0, 30)
        }
    }

    /** Punteggio su richiesta: impulsi lunghi da 5 e corti da 1 per i tuoi punti, pausa, poi quelli dell'avversario. */
    fun score(view: ScoreView, sport: Sport): LongArray {
        fun units(s: String): Int = if (sport.usesGames && !view.inTiebreak) when (s) { "15" -> 1; "30" -> 2; "40" -> 3; "AD" -> 4; else -> 0 } else s.toIntOrNull() ?: 0
        val out = mutableListOf(0L)
        fun pulses(n: Int) {
            repeat(n / 5) { out += 350L; out += 150L }
            repeat(n % 5) { out += 80L; out += 150L }
            if (n == 0) { out += 20L; out += 150L }
        }
        pulses(units(view.points.first)); out += 0L; out += 700L
        pulses(units(view.points.second))
        return out.toLongArray()
    }
}
