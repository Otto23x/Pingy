package it.pingy.sport.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScoringTest {
    private val ME = Side.ME
    private val OPP = Side.OPP
    private fun Scorer.play(vararg w: Side): List<Event> = w.flatMap { add(it) }
    private fun Scorer.times(n: Int, w: Side): List<Event> = (1..n).flatMap { add(w) }

    @Test fun pingPongServeEveryTwoAndEveryPointFromTenAll() {
        val sc = Scorer.create(MatchFormat(Sport.TABLE_TENNIS, setsToWin = 2), ME)
        assertEquals(ME, sc.server)
        sc.add(ME); assertEquals(ME, sc.server)
        sc.add(OPP); assertEquals(OPP, sc.server)
        sc.add(OPP); sc.add(ME); assertEquals(ME, sc.server)
        // fino a 10-10
        repeat(8) { sc.add(ME) }; repeat(8) { sc.add(OPP) }
        assertEquals("10" to "10", sc.view().points)
        assertEquals("Vantaggi", sc.view().note)
        val s0 = sc.server; sc.add(ME); assertEquals(s0.other, sc.server)
        val s1 = sc.server; sc.add(OPP); assertEquals(s1.other, sc.server)
    }

    @Test fun pingPongSetsAlternateFirstServerAndDeciderChangesEndsAtFive() {
        val sc = Scorer.create(MatchFormat(Sport.TABLE_TENNIS, setsToWin = 2), ME)
        val ev = sc.times(11, ME)
        assertTrue(ev.any { it.type == EventType.SET && it.side == ME })
        assertEquals(OPP, sc.server, "il secondo set lo apre l'altro")
        sc.times(11, OPP)
        assertEquals(ME, sc.server)
        sc.times(4, ME)
        val e5 = sc.add(ME)
        assertTrue(e5.any { it.type == EventType.CHANGE_ENDS }, "set decisivo: cambio campo a 5")
        assertFalse(sc.add(ME).any { it.type == EventType.CHANGE_ENDS })
        sc.times(5, ME)
        assertTrue(sc.finished); assertEquals(ME, sc.winner)
    }

    @Test fun tennisGameDeuceAndAdvantage() {
        val sc = Scorer.create(MatchFormat(Sport.TENNIS), ME)
        sc.play(ME, OPP, ME); assertEquals("30" to "15", sc.view().points)
        sc.play(OPP, ME, OPP); assertEquals("40" to "40", sc.view().points)
        sc.add(ME); assertEquals("AD" to "40", sc.view().points)
        sc.add(OPP); assertEquals("Parità", sc.view().note)
        sc.add(OPP); sc.add(OPP)
        assertEquals(0 to 1, sc.view().games)
        assertEquals(OPP, sc.server, "il servizio passa a ogni game")
    }

    @Test fun goldenPointDecidesAtFortyAll() {
        val sc = Scorer.create(MatchFormat(Sport.PADEL, goldenPoint = true, doubles = true), ME)
        sc.play(ME, ME, ME, OPP, OPP, OPP)
        assertEquals("Punto d'oro", sc.view().note)
        assertEquals(EventType.GAME, sc.add(OPP).first { it.type == EventType.GAME }.type)
        assertEquals(0 to 1, sc.view().games)
    }

    @Test fun tiebreakServeRotationAndSetScore() {
        val sc = Scorer.create(MatchFormat(Sport.TENNIS, setsToWin = 2), ME)
        // 6-6 alternando i game
        repeat(6) { sc.times(4, ME); sc.times(4, OPP) }
        assertTrue(sc.view().inTiebreak)
        val first = sc.server
        val seq = mutableListOf(sc.server)
        repeat(5) { sc.add(if (it % 2 == 0) ME else OPP); seq += sc.server }
        assertEquals(listOf(first, first.other, first.other, first, first, first.other), seq)
        while (!sc.view().completedSets.isNotEmpty()) sc.add(ME)
        assertEquals(7 to 6, sc.view().completedSets.first())
        assertEquals(first.other, sc.server, "dopo il tie-break apre il set chi ha ricevuto per primo")
    }

    @Test fun finalSetSuperTiebreakAndTiebreakOnlyFormat() {
        val sc = Scorer.create(MatchFormat(Sport.TENNIS, finalSetTiebreak = true), ME)
        sc.times(24, ME); sc.times(24, OPP)
        assertTrue(sc.view().inTiebreak); assertEquals("Super tie-break", sc.view().note)
        sc.times(9, ME); assertNotNull(sc.view().pressure.matchPointFor)
        sc.add(ME); assertTrue(sc.finished); assertEquals(10 to 0, sc.view().completedSets.last())

        val kid = Scorer.create(MatchFormat(Sport.TENNIS, setsToWin = 1, tiebreakAt = 0, tiebreakPoints = 7), OPP)
        assertTrue(kid.view().inTiebreak)
        kid.times(6, ME); kid.times(6, OPP); kid.times(2, ME)
        assertTrue(kid.finished); assertEquals(8 to 6, kid.view().completedSets.last())
    }

    @Test fun fast4TiebreakAtThreeAll() {
        val sc = Scorer.create(MatchFormat(Sport.TENNIS, gamesPerSet = 4, tiebreakAt = 3, goldenPoint = true), ME)
        repeat(3) { sc.times(4, ME); sc.times(4, OPP) }
        assertTrue(sc.view().inTiebreak)
    }

    @Test fun changeEndsAfterOddGames() {
        val sc = Scorer.create(MatchFormat(Sport.TENNIS), ME)
        assertTrue(sc.times(4, ME).any { it.type == EventType.CHANGE_ENDS })
        assertFalse(sc.times(4, ME).any { it.type == EventType.CHANGE_ENDS })
        assertTrue(sc.times(4, ME).any { it.type == EventType.CHANGE_ENDS })
    }

    @Test fun doublesRotationTellsWhenTheWearerServes() {
        val sc = Scorer.create(MatchFormat(Sport.PADEL, doubles = true), ME, wearerFirstInTeam = true)
        val who = mutableListOf<Boolean>()
        repeat(5) { who += sc.wearerServes; sc.times(4, if (it % 2 == 0) ME else OPP) }
        assertEquals(listOf(true, false, false, false, true), who)
        val partner = Scorer.create(MatchFormat(Sport.PADEL, doubles = true), OPP, wearerFirstInTeam = false)
        val w2 = mutableListOf<Boolean>()
        repeat(4) { w2 += partner.wearerServes; partner.times(4, OPP) }
        assertEquals(listOf(false, false, false, true), w2)
    }

    @Test fun squashWinnerServesAndPressure() {
        val sc = Scorer.create(MatchFormat(Sport.SQUASH, setsToWin = 3), OPP)
        sc.add(ME); assertEquals(ME, sc.server)
        sc.add(OPP); assertEquals(OPP, sc.server)
        sc.times(9, ME)
        assertEquals(ME, sc.view().pressure.setPointFor)
        sc.add(ME); assertEquals(1 to 0, sc.view().setsWon); assertEquals(ME, sc.server)
    }

    @Test fun pressureGamePointAndNoneAtStart() {
        val sc = Scorer.create(MatchFormat(Sport.TENNIS), ME)
        assertFalse(sc.view().pressure.any)
        sc.times(3, ME)
        assertEquals(ME, sc.view().pressure.gamePointFor)
        assertNull(sc.view().pressure.setPointFor)
    }

    @Test fun liveMatchUndoRestoresExactly() {
        val setup = MatchSetup("m", 0, SessionKind.MATCH, MatchFormat(Sport.TENNIS), ME)
        val lm = LiveMatch(setup)
        repeat(4) { lm.addPoint(ME, it * 1000L, emptyList()) }
        assertEquals(1 to 0, lm.view().games)
        lm.undo()
        assertEquals(0 to 0, lm.view().games); assertEquals("40" to "0", lm.view().points); assertEquals(ME, lm.server)
        lm.addPoint(OPP, 9000, emptyList()); lm.setHow(How.UNFORCED)
        assertEquals(How.UNFORCED, lm.points.last().how)
    }
}
