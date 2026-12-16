package it.pingy.sport.core

import kotlin.math.abs

/* ═══════════════════════════════════════════════════════════════
   PUNTEGGIO
   Un "Scorer" per famiglia di regole. Lo stato si ottiene sempre
   rigiocando l'elenco dei punti: annullare un punto è rigiocare
   l'elenco senza l'ultimo, senza residui.
   ═══════════════════════════════════════════════════════════════ */

enum class EventType { SERVE_CHANGE, GAME, SET, MATCH, CHANGE_ENDS, TIEBREAK }

data class Event(val type: EventType, val side: Side? = null)

data class Pressure(
    val gamePointFor: Side? = null,
    val setPointFor: Side? = null,
    val matchPointFor: Side? = null,
) {
    /** Il punto in arrivo è decisivo per qualcuno. */
    val any: Boolean get() = gamePointFor != null || setPointFor != null || matchPointFor != null
    fun label(sport: Sport): String? = when {
        matchPointFor != null -> "Match point " + who(matchPointFor)
        setPointFor != null -> (if (sport == Sport.SQUASH) "Game ball " else "Set point ") + who(setPointFor)
        gamePointFor != null -> "Game point " + who(gamePointFor)
        else -> null
    }
    private fun who(s: Side) = if (s == Side.ME) "tuo" else "avversario"
}

data class ScoreView(
    val completedSets: List<Pair<Int, Int>>,
    val setsWon: Pair<Int, Int>,
    val games: Pair<Int, Int>,
    val points: Pair<String, String>,
    val inTiebreak: Boolean,
    val server: Side,
    val wearerServes: Boolean,
    val finished: Boolean,
    val winner: Side?,
    val pressure: Pressure,
    /** Nota breve sul punteggio (vantaggi, punto d'oro). */
    val note: String? = null,
) {
    fun scoreText(sport: Sport): String {
        val done = completedSets.joinToString(" ") { "${it.first}-${it.second}" }
        return if (finished) done else listOf(done, if (sport.usesGames) "${games.first}-${games.second}" else "").filter { it.isNotBlank() }.joinToString(" ")
    }
}

abstract class Scorer(val format: MatchFormat, val firstServer: Side, val wearerFirstInTeam: Boolean) {
    var finished = false; protected set
    var winner: Side? = null; protected set
    abstract val server: Side
    open val wearerServes: Boolean get() = server == Side.ME
    abstract fun add(w: Side): List<Event>
    abstract fun copy(): Scorer
    protected abstract fun baseView(): ScoreView

    fun view(): ScoreView = baseView().copy(pressure = pressure())

    /** Punto decisivo: si simula un punto per ciascun lato e si guarda cosa chiuderebbe. */
    fun pressure(): Pressure {
        if (finished) return Pressure()
        var game: Side? = null; var set: Side? = null; var match: Side? = null
        for (s in Side.values()) {
            val ev = copy().add(s).map { it.type }
            when {
                EventType.MATCH in ev -> match = s
                EventType.SET in ev -> set = s
                EventType.GAME in ev -> game = s
            }
        }
        return Pressure(game, set, match)
    }

    companion object {
        fun create(setup: MatchSetup): Scorer = create(setup.format, setup.firstServer, setup.wearerFirstInTeam)
        fun create(format: MatchFormat, firstServer: Side, wearerFirstInTeam: Boolean = true): Scorer = when (format.sport) {
            Sport.TABLE_TENNIS -> TableTennisScorer(format, firstServer)
            Sport.SQUASH -> SquashScorer(format, firstServer)
            Sport.TENNIS, Sport.PADEL -> RacketScorer(format, firstServer, wearerFirstInTeam)
        }

        /** Rigioca un elenco di vincitori e restituisce lo stato prima di ogni punto più quello finale. */
        fun timeline(setup: MatchSetup, winners: List<Side>): List<ScoreView> {
            val sc = create(setup)
            val out = ArrayList<ScoreView>(winners.size + 1)
            out += sc.view()
            for (w in winners) { sc.add(w); out += sc.view() }
            return out
        }
    }
}

/* ── Ping pong: set a 11 o 21, vantaggi, servizio ogni N punti e a ogni punto dal 10-10 ── */
class TableTennisScorer(format: MatchFormat, firstServer: Side) : Scorer(format, firstServer, true) {
    private var cur = intArrayOf(0, 0)
    private val done = mutableListOf<Pair<Int, Int>>()
    private val won = intArrayOf(0, 0)
    private var srv = firstServer
    private var decidingChanged = false
    override val server: Side get() = srv

    override fun copy(): Scorer = TableTennisScorer(format, firstServer).also {
        it.cur = cur.copyOf(); it.done += done; it.won[0] = won[0]; it.won[1] = won[1]
        it.srv = srv; it.decidingChanged = decidingChanged; it.finished = finished; it.winner = winner
    }

    override fun add(w: Side): List<Event> {
        if (finished) return emptyList()
        val ev = mutableListOf<Event>()
        val i = w.ordinal; val t = format.pointsPerGame
        val before = srv
        cur[i]++
        val deuce = cur[0] >= t - 1 && cur[1] >= t - 1
        val every = if (deuce) 1 else format.serveEvery
        if ((cur[0] + cur[1]) % every == 0) srv = srv.other
        if ((cur[0] >= t || cur[1] >= t) && abs(cur[0] - cur[1]) >= 2) {
            done += cur[0] to cur[1]; won[i]++
            ev += Event(EventType.SET, w)
            if (won[i] >= format.setsToWin) { finished = true; winner = w; ev += Event(EventType.MATCH, w); return ev }
            cur = intArrayOf(0, 0)
            srv = if (done.size % 2 == 0) firstServer else firstServer.other
            ev += Event(EventType.CHANGE_ENDS)
        } else {
            val deciding = won[0] == format.setsToWin - 1 && won[1] == format.setsToWin - 1 && format.setsToWin > 1
            if (deciding && !decidingChanged && cur[i] == t / 2 && cur[1 - i] < t / 2) {
                decidingChanged = true; ev += Event(EventType.CHANGE_ENDS)
            }
        }
        if (srv != before) ev += Event(EventType.SERVE_CHANGE, srv)
        return ev
    }

    override fun baseView() = ScoreView(
        completedSets = done.toList(), setsWon = won[0] to won[1], games = 0 to 0,
        points = cur[0].toString() to cur[1].toString(), inTiebreak = false, server = srv, wearerServes = srv == Side.ME,
        finished = finished, winner = winner, pressure = Pressure(),
        note = if (!finished && cur[0] >= format.pointsPerGame - 1 && cur[0] == cur[1]) "Vantaggi" else null,
    )
}

/* ── Squash, sistema a punteggio diretto (PAR): batte chi ha vinto lo scambio ── */
class SquashScorer(format: MatchFormat, firstServer: Side) : Scorer(format, firstServer, true) {
    private var cur = intArrayOf(0, 0)
    private val done = mutableListOf<Pair<Int, Int>>()
    private val won = intArrayOf(0, 0)
    private var srv = firstServer
    override val server: Side get() = srv

    override fun copy(): Scorer = SquashScorer(format, firstServer).also {
        it.cur = cur.copyOf(); it.done += done; it.won[0] = won[0]; it.won[1] = won[1]
        it.srv = srv; it.finished = finished; it.winner = winner
    }

    override fun add(w: Side): List<Event> {
        if (finished) return emptyList()
        val ev = mutableListOf<Event>()
        val i = w.ordinal; val t = format.pointsPerGame
        val before = srv
        cur[i]++
        srv = w
        if ((cur[0] >= t || cur[1] >= t) && abs(cur[0] - cur[1]) >= 2) {
            done += cur[0] to cur[1]; won[i]++
            ev += Event(EventType.SET, w)
            if (won[i] >= format.setsToWin) { finished = true; winner = w; ev += Event(EventType.MATCH, w); return ev }
            cur = intArrayOf(0, 0)
        }
        if (srv != before) ev += Event(EventType.SERVE_CHANGE, srv)
        return ev
    }

    override fun baseView() = ScoreView(
        completedSets = done.toList(), setsWon = won[0] to won[1], games = 0 to 0,
        points = cur[0].toString() to cur[1].toString(), inTiebreak = false, server = srv, wearerServes = srv == Side.ME,
        finished = finished, winner = winner, pressure = Pressure(),
    )
}

/* ── Tennis e padel: 15-30-40, vantaggi o punto d'oro, tie-break, doppio ──
   Il servizio avanza per "turni": un game normale è un turno; nel tie-break il primo
   punto è un turno e poi uno ogni due punti. Nel doppio i quattro giocatori ruotano
   sui turni, quindi si sa sempre se batte proprio chi porta l'orologio. */
class RacketScorer(format: MatchFormat, firstServer: Side, wearerFirstInTeam: Boolean) : Scorer(format, firstServer, wearerFirstInTeam) {
    private val done = mutableListOf<Pair<Int, Int>>()
    private val won = intArrayOf(0, 0)
    private var games = intArrayOf(0, 0)
    private var pts = intArrayOf(0, 0)
    private var tb = false
    private var superTb = false
    private var tbPts = intArrayOf(0, 0)
    private var tbStartTurn = 0
    private var turn = 0

    init { startSet() }

    private fun teamOfTurn(t: Int): Side = if (t % 2 == 0) firstServer else firstServer.other
    private fun currentTurn(): Int = if (tb) tbStartTurn + (tbPts[0] + tbPts[1] + 1) / 2 else turn
    override val server: Side get() = teamOfTurn(currentTurn())
    override val wearerServes: Boolean
        get() {
            val t = currentTurn()
            if (teamOfTurn(t) != Side.ME) return false
            if (!format.doubles) return true
            return ((t / 2) % 2 == 0) == wearerFirstInTeam
        }

    private fun startSet() {
        games = intArrayOf(0, 0); pts = intArrayOf(0, 0); tbPts = intArrayOf(0, 0); tb = false; superTb = false
        val decider = won[0] == format.setsToWin - 1 && won[1] == format.setsToWin - 1 && format.setsToWin > 1
        if (format.finalSetTiebreak && decider) { tb = true; superTb = true; tbStartTurn = turn }
        else if (format.tiebreakAt == 0) { tb = true; tbStartTurn = turn }
    }

    override fun copy(): Scorer = RacketScorer(format, firstServer, wearerFirstInTeam).also {
        it.done.clear(); it.done += done; it.won[0] = won[0]; it.won[1] = won[1]
        it.games = games.copyOf(); it.pts = pts.copyOf(); it.tb = tb; it.superTb = superTb
        it.tbPts = tbPts.copyOf(); it.tbStartTurn = tbStartTurn; it.turn = turn
        it.finished = finished; it.winner = winner
    }

    override fun add(w: Side): List<Event> {
        if (finished) return emptyList()
        val ev = mutableListOf<Event>()
        val i = w.ordinal
        val srvBefore = server
        if (tb) {
            tbPts[i]++
            val target = if (superTb) format.superTiebreakPoints else format.tiebreakPoints
            val total = tbPts[0] + tbPts[1]
            if (tbPts[i] >= target && tbPts[i] - tbPts[1 - i] >= 2) {
                val onlyTb = superTb || format.tiebreakAt == 0
                val setScore = if (onlyTb) tbPts[0] to tbPts[1] else (games[0] + if (i == 0) 1 else 0) to (games[1] + if (i == 1) 1 else 0)
                turn = tbStartTurn + 1
                ev += Event(EventType.GAME, w)
                finishSet(w, setScore, ev, oddGames = if (onlyTb) false else (setScore.first + setScore.second) % 2 == 1)
            } else if (total % 6 == 0) ev += Event(EventType.CHANGE_ENDS)
        } else {
            pts[i]++
            val gameWon = if (format.goldenPoint) pts[i] >= 4 else pts[i] >= 4 && pts[i] - pts[1 - i] >= 2
            if (gameWon) {
                games[i]++; pts = intArrayOf(0, 0); turn++
                ev += Event(EventType.GAME, w)
                val g = format.gamesPerSet
                if (games[i] >= g && games[i] - games[1 - i] >= 2) {
                    finishSet(w, games[0] to games[1], ev, oddGames = (games[0] + games[1]) % 2 == 1)
                } else {
                    if ((games[0] + games[1]) % 2 == 1) ev += Event(EventType.CHANGE_ENDS)
                    if (format.tiebreakAt > 0 && games[0] == format.tiebreakAt && games[1] == format.tiebreakAt) {
                        tb = true; tbStartTurn = turn; ev += Event(EventType.TIEBREAK)
                    }
                }
            }
        }
        if (!finished && server != srvBefore) ev += Event(EventType.SERVE_CHANGE, server)
        return ev
    }

    private fun finishSet(w: Side, score: Pair<Int, Int>, ev: MutableList<Event>, oddGames: Boolean) {
        done += score; won[w.ordinal]++
        ev += Event(EventType.SET, w)
        if (won[w.ordinal] >= format.setsToWin) { finished = true; winner = w; ev += Event(EventType.MATCH, w); return }
        if (oddGames) ev += Event(EventType.CHANGE_ENDS)
        startSet()
        if (tb) ev += Event(EventType.TIEBREAK)
    }

    private fun label(p: Int): String = when (p) { 0 -> "0"; 1 -> "15"; 2 -> "30"; else -> "40" }

    override fun baseView(): ScoreView {
        var note: String? = null
        val shown: Pair<String, String> = when {
            finished -> "" to ""
            tb -> tbPts[0].toString() to tbPts[1].toString()
            pts[0] >= 3 && pts[1] >= 3 && !format.goldenPoint -> when {
                pts[0] == pts[1] -> { note = "Parità"; "40" to "40" }
                pts[0] > pts[1] -> { note = "Vantaggio tuo"; "AD" to "40" }
                else -> { note = "Vantaggio avversario"; "40" to "AD" }
            }
            else -> {
                if (format.goldenPoint && pts[0] == 3 && pts[1] == 3) note = "Punto d'oro"
                label(pts[0]) to label(pts[1])
            }
        }
        if (tb) note = if (superTb) "Super tie-break" else "Tie-break"
        return ScoreView(
            completedSets = done.toList(), setsWon = won[0] to won[1], games = games[0] to games[1],
            points = shown, inTiebreak = tb, server = server, wearerServes = wearerServes,
            finished = finished, winner = winner, pressure = Pressure(), note = note,
        )
    }
}

/* ═══ Partita in corso: punti, annulla, "come" e colpi assegnati al punto ═══ */
class LiveMatch(val setup: MatchSetup, points: List<PointRecord> = emptyList()) {
    private val list = points.toMutableList()
    private var scorer = Scorer.create(setup).also { sc -> list.forEach { sc.add(it.winner) } }

    val points: List<PointRecord> get() = list
    val finished: Boolean get() = scorer.finished
    fun view(): ScoreView = scorer.view()
    val wearerServes: Boolean get() = scorer.wearerServes
    val server: Side get() = scorer.server

    /** Assegna il punto. I colpi ricevono qui il loro ruolo: il primo colpo di chi batte è il servizio. */
    fun addPoint(winner: Side, endMs: Long, strokes: List<StrokeRecord>, hrAtEnd: Int? = null): List<Event> {
        if (scorer.finished) return emptyList()
        val prevEnd = list.lastOrNull()?.endMs ?: 0L
        val served = scorer.wearerServes
        val roles = PointInference.assignRoles(strokes, served, setup.format.sport, setup.format.doubles)
        val start = roles.firstOrNull()?.tMs ?: prevEnd
        list += PointRecord(winner, null, endMs, start, scorer.server, served, roles, hrAtEnd)
        return scorer.add(winner)
    }

    fun undo(): PointRecord? {
        val last = list.removeLastOrNull() ?: return null
        scorer = Scorer.create(setup).also { sc -> list.forEach { sc.add(it.winner) } }
        return last
    }

    fun setHow(how: How?) {
        val last = list.removeLastOrNull() ?: return
        list += last.copy(how = how)
    }

    /** Etichetta confermata dall'utente per un colpo dell'ultimo punto. */
    fun labelStroke(pointIndex: Int, tMs: Long, label: StrokeType) {
        val p = list.getOrNull(pointIndex) ?: return
        list[pointIndex] = p.copy(strokes = p.strokes.map { if (it.tMs == tMs) it.copy(label = label) else it })
    }

    fun record(base: MatchRecord): MatchRecord {
        val v = view()
        return base.copy(setup = setup, points = list.toList(), finished = v.finished, winner = v.winner, scoreText = v.scoreText(setup.format.sport))
    }
}
