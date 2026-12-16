package it.pingy.sport.mobile

import it.pingy.sport.core.HrSample
import it.pingy.sport.core.How
import it.pingy.sport.core.LiveMatch
import it.pingy.sport.core.MatchFormat
import it.pingy.sport.core.MatchRecord
import it.pingy.sport.core.MatchSetup
import it.pingy.sport.core.Profile
import it.pingy.sport.core.SessionKind
import it.pingy.sport.core.Side
import it.pingy.sport.core.Sport
import it.pingy.sport.core.StrokeRecord
import it.pingy.sport.core.StrokeType
import kotlin.random.Random

/** Partite finte ma verosimili, solo per le anteprime delle schermate. */
object Samples {
    private val profile = Profile(name = "Alberto", age = 40, weightKg = 78f, heightCm = 180, female = false)

    fun live(format: MatchFormat, points: Int, seed: Int = 1, pMe: Double = 0.55): LiveMatch {
        val rnd = Random(seed)
        val lm = LiveMatch(MatchSetup("live-$seed", 1_765_900_000_000L, SessionKind.MATCH, format, profile = profile))
        var t = 0L
        repeat(points) {
            if (lm.finished) return lm
            val strokes = strokes(rnd, t, format.sport)
            t += 8_000L + rnd.nextLong(20_000L)
            lm.addPoint(if (rnd.nextDouble() < pMe) Side.ME else Side.OPP, t, strokes, 120 + rnd.nextInt(45))
            if (rnd.nextInt(3) > 0) lm.setHow(How.values()[rnd.nextInt(3)])
        }
        return lm
    }

    private fun strokes(rnd: Random, t0: Long, sport: Sport): List<StrokeRecord> {
        val n = rnd.nextInt(0, 6)
        val types = StrokeType.forSport(sport)
        return (0 until n).map { i ->
            val inten = 12f + rnd.nextFloat() * 20f
            val type = if (i == 0 && rnd.nextBoolean()) StrokeType.SERVE else types[rnd.nextInt(1, minOf(4, types.size))]
            StrokeRecord(
                tMs = t0 + 1_000L * (i + 1), type = type, confidence = 0.45f + rnd.nextFloat() * 0.5f, intensity = inten,
                speedLow = inten * 3.1f, speedHigh = inten * 3.9f, features = List(9) { rnd.nextFloat() },
            )
        }
    }

    fun match(sport: Sport, daysAgo: Int, seed: Int, pMe: Double = 0.55): MatchRecord {
        val format = it.pingy.sport.core.Presets.forSport(sport).first().format
        val lm = live(format, 400, seed, pMe)
        val start = 1_765_900_000_000L - daysAgo * 86_400_000L - seed * 3_600_000L
        val dur = lm.points.lastOrNull()?.endMs ?: 0L
        val rnd = Random(seed * 7)
        val base = MatchRecord(
            setup = MatchSetup("m$seed", start, SessionKind.MATCH, format, profile = profile),
            hr = (0..(dur / 5_000L).toInt()).map { HrSample(it * 5_000L, 115 + rnd.nextInt(55)) },
            steps = 1500 + rnd.nextInt(2500), bursts = 20 + rnd.nextInt(40),
            endedAt = start + dur, durationMs = dur,
        )
        return lm.record(base).copy(setup = base.setup)
    }

    fun history(): List<MatchRecord> = listOf(
        match(Sport.TENNIS, 0, 11, 0.6),
        match(Sport.TABLE_TENNIS, 2, 12, 0.45),
        match(Sport.PADEL, 5, 13, 0.55),
        match(Sport.TENNIS, 8, 14, 0.5),
        match(Sport.TABLE_TENNIS, 12, 15, 0.6),
        match(Sport.TENNIS, 16, 16, 0.52),
    ).sortedByDescending { it.setup.startedAt }
}
