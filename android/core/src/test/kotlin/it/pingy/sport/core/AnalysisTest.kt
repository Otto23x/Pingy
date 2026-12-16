package it.pingy.sport.core

import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AnalysisTest {
    private fun st(t: Long, type: StrokeType = StrokeType.FOREHAND, conf: Float = 0.8f, i: Float = 15f, cands: List<StrokeType> = emptyList()) =
        StrokeRecord(t, type, confidence = conf, intensity = i, speedLow = 10f, speedHigh = 20f, candidates = cands)

    private fun point(winner: Side, served: Boolean, strokes: List<StrokeRecord>, how: How? = null, sport: Sport = Sport.TENNIS) =
        PointRecord(winner, how, endMs = 60_000, startMs = 0, server = if (served) Side.ME else Side.OPP, wearerServed = served,
            strokes = PointInference.assignRoles(strokes, served, sport))

    @Test fun doubleFaultWhenTwoServesAndPointLostWithoutRally() {
        val p = point(Side.OPP, true, listOf(st(0), st(12_000)))
        assertEquals(listOf(StrokeRole.SERVE, StrokeRole.SERVE), p.strokes.map { it.role })
        val r = PointInference.read(p, Sport.TENNIS, false)
        assertEquals(PointKind.DOUBLE_FAULT, r.kind); assertFalse(r.sure)
        assertTrue(PointInference.read(p.copy(how = How.UNFORCED), Sport.TENNIS, false).sure)
        assertEquals(PointKind.OPP_RETURN_WINNER, PointInference.read(p.copy(how = How.WINNER), Sport.TENNIS, false).kind)
    }

    @Test fun netLetsGiveThreeServesStillDoubleFault() {
        val p = point(Side.OPP, true, listOf(st(0), st(8_000), st(20_000)))
        assertEquals(3, PointInference.read(p, Sport.TENNIS, false).serveAttempts)
        assertEquals(PointKind.DOUBLE_FAULT, PointInference.read(p, Sport.TENNIS, false).kind)
    }

    @Test fun pingPongServeThenRallyAndServeError() {
        val rally = point(Side.ME, true, listOf(st(0), st(1500), st(3000)), How.WINNER, Sport.TABLE_TENNIS)
        assertEquals(listOf(StrokeRole.SERVE, StrokeRole.RALLY, StrokeRole.RALLY), rally.strokes.map { it.role })
        val rd = PointInference.read(rally, Sport.TABLE_TENNIS, false)
        assertEquals(PointKind.RALLY, rd.kind); assertEquals(5, rd.rallyShots)
        val err = point(Side.OPP, true, listOf(st(0)), sport = Sport.TABLE_TENNIS)
        assertEquals(PointKind.SERVE_ERROR, PointInference.read(err, Sport.TABLE_TENNIS, false).kind)
    }

    @Test fun aceReturnWinnerAndOpponentServe() {
        assertEquals(PointKind.ACE, PointInference.read(point(Side.ME, true, listOf(st(0))), Sport.TENNIS, false).kind)
        assertEquals(PointKind.RETURN_WINNER, PointInference.read(point(Side.ME, false, listOf(st(0))), Sport.TENNIS, false).kind)
        assertEquals(PointKind.RETURN_ERROR, PointInference.read(point(Side.OPP, false, listOf(st(0)), How.UNFORCED), Sport.TENNIS, false).kind)
        assertEquals(PointKind.OPP_ACE, PointInference.read(point(Side.OPP, false, emptyList()), Sport.TENNIS, false).kind)
        assertEquals(PointKind.OPP_SERVE_FAULT, PointInference.read(point(Side.ME, false, emptyList()), Sport.TENNIS, false).kind)
        val rec = point(Side.OPP, false, listOf(st(0), st(2000)), How.WINNER)
        assertEquals(5, PointInference.read(rec, Sport.TENNIS, false).rallyShots, "ricevo: mie 2 e 4, vincente avversario 5")
    }

    @Test fun detectorFindsSwingAndIgnoresWalking() {
        val det = StrokeDetector(Sport.TENNIS, 0, Wrist.RIGHT)
        val swings = mutableListOf<Swing>()
        var t = 0L
        fun feed(ms: Int, gz: (Double) -> Double, gx: Double = 0.0, ax: Float = 0f, az: Float = 9.81f) {
            val n = ms / 10
            for (i in 0 until n) { det.feed(ImuSample(t, ax, 0f, az, gx.toFloat(), 0f, gz(i.toDouble() / n).toFloat()))?.let { swings += it }; t += 10 }
        }
        feed(2000, { 2.0 * sin(it * 2 * PI * 2) })            // braccio che oscilla camminando
        assertTrue(swings.isEmpty())
        feed(300, { 25.0 * sin(it * PI) })                     // dritto
        feed(800, { 0.0 })
        assertEquals(1, swings.size)
        assertTrue(swings[0].peakGyro in 24f..25.1f)
        assertFalse(swings[0].saturated)
        feed(300, { 36.0 * sin(it * PI) }); feed(800, { 0.0 })
        assertTrue(swings[1].saturated, "oltre il fondo scala la velocità è solo un minimo")
    }

    @Test fun speedRangeAndSaturation() {
        val (lo, hi) = SpeedEstimator.range(30f, Sport.TENNIS, false)
        assertTrue(lo < hi); assertEquals(64.8f, lo, 0.1f); assertEquals(97.2f, hi, 0.1f)
        val (slo, shi) = SpeedEstimator.range(34.9f, Sport.TENNIS, true)
        assertEquals(slo, shi); assertEquals("oltre ${slo.toInt()} km/h", SpeedEstimator.text(slo, shi, true))
    }

    @Test fun personalModelLearnsForehandSignAndPredicts() {
        var m = PersonalModel()
        fun f(rot: Float, elev: Float = 0f) = FloatArray(Features.SIZE).also { it[Features.PEAK_GYRO] = 20f; it[Features.ROT_Z] = rot; it[Features.ELEVATION] = elev; it[Features.DURATION] = 0.2f }
        repeat(4) { m = m.learn(Sport.TENNIS, StrokeType.FOREHAND, f(-2f).toList()); m = m.learn(Sport.TENNIS, StrokeType.BACKHAND, f(2f).toList()) }
        assertEquals(-1f, m.forehandSign[Sport.TENNIS], "il dritto di questo utente ruota in senso negativo")
        val c = StrokeClassifier(Sport.TENNIS, m)
        assertEquals(StrokeType.FOREHAND, c.classify(f(-1.8f)).type)
        assertEquals(StrokeType.BACKHAND, c.classify(f(1.9f)).type)
    }

    @Test fun contributeAsksOneStrokeEveryFewPointsNeverOnPressure() {
        val p = point(Side.ME, true, listOf(st(0), st(1200, conf = 0.4f, cands = listOf(StrokeType.VOLLEY, StrokeType.FOREHAND)), st(2400, conf = 0.9f)))
        assertNull(Contribute.pick(listOf(p), Sport.TENNIS, pressureNow = true, pointsSinceLast = 5))
        assertNull(Contribute.pick(listOf(p), Sport.TENNIS, pressureNow = false, pointsSinceLast = 1))
        val q = assertNotNull(Contribute.pick(listOf(p), Sport.TENNIS, pressureNow = false, pointsSinceLast = 3))
        assertEquals(1200L, q.tMs); assertEquals(StrokeType.VOLLEY, q.options.first()); assertEquals(3, q.options.size)
        assertEquals("Il tuo primo colpo era?", q.prompt)
    }

    @Test fun summaryCountsErrorsFromBothPerspectives() {
        val setup = MatchSetup("m", 0, SessionKind.MATCH, MatchFormat(Sport.TABLE_TENNIS, setsToWin = 1), Side.ME)
        val pts = listOf(
            PointRecord(Side.ME, How.WINNER, 1000, 0, Side.ME, true),
            PointRecord(Side.OPP, How.UNFORCED, 2000, 1000, Side.ME, true),
            PointRecord(Side.OPP, How.WINNER, 3000, 2000, Side.OPP, false),
            PointRecord(Side.ME, How.FORCED, 4000, 3000, Side.OPP, false),
        )
        val s = Stats.summarize(MatchRecord(setup, pts))
        assertEquals(1, s.winnersMine); assertEquals(1, s.unforcedErrorsMine)
        assertEquals(1, s.winnersOpp); assertEquals(1, s.forcedErrorsOpp)
    }

    @Test fun hapticScoreAndJsonRoundTrip() {
        val sc = Scorer.create(MatchFormat(Sport.TENNIS), Side.ME); sc.add(Side.ME); sc.add(Side.ME); sc.add(Side.OPP)
        val pat = Haptics.score(sc.view(), Sport.TENNIS)
        assertEquals(listOf(0L, 80L, 150L, 80L, 150L, 0L, 700L, 80L, 150L), pat.toList())
        val r = MatchRecord(MatchSetup("x", 1, SessionKind.MATCH, MatchFormat(Sport.PADEL, doubles = true)), listOf(PointRecord(Side.ME, null, 5, 0, Side.ME, true, listOf(st(1)))))
        assertEquals(r, PingyJson.decodeFromString(MatchRecord.serializer(), PingyJson.encodeToString(MatchRecord.serializer(), r)))
    }

    @Test fun coachSuggestsBackhandWhenMostPointsAreLostThere() {
        val setup = MatchSetup("m", 1_000, SessionKind.MATCH, MatchFormat(Sport.TENNIS, setsToWin = 1), Side.ME)
        val pts = (0 until 12).map { i ->
            PointRecord(Side.OPP, How.UNFORCED, (i + 1) * 10_000L, i * 10_000L, Side.OPP, false,
                listOf(st(i * 10_000L + 500, StrokeType.FOREHAND).copy(role = StrokeRole.RETURN), st(i * 10_000L + 2500, StrokeType.BACKHAND)))
        }
        val tips = Coach.suggestions(listOf(MatchRecord(setup, pts, endedAt = 200_000)), 300_000)
        assertTrue(tips.any { it.drill == StrokeType.BACKHAND }, tips.toString())
        val aw = Awards.compute(listOf(MatchRecord(setup, pts, endedAt = 200_000)))
        assertNotNull(aw.first { it.id == "first" }.earnedAt)
        assertNull(aw.first { it.id == "ten" }.earnedAt)
    }
}
