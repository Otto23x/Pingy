package it.pingy.sport.core

import kotlinx.serialization.Serializable

/* ═══════════════════════════════════════════════════════════════
   MODELLO DEI DATI
   Tutto ciò che orologio e telefono si scambiano è qui, serializzabile
   in JSON. Nessuna dipendenza Android: il modulo si prova sul computer.
   ═══════════════════════════════════════════════════════════════ */

@Serializable
enum class Sport(val label: String, val unitName: String) {
    TABLE_TENNIS("Ping pong", "set"),
    TENNIS("Tennis", "set"),
    PADEL("Padel", "set"),
    SQUASH("Squash", "game");

    /** Sport in cui il punteggio si conta a game (15-30-40). */
    val usesGames: Boolean get() = this == TENNIS || this == PADEL
}

@Serializable
enum class Side {
    ME, OPP;

    val other: Side get() = if (this == ME) OPP else ME
}

/** Come è finito il punto, sempre dal punto di vista di chi lo ha VINTO:
 *  WINNER = vincente di chi ha fatto il punto;
 *  FORCED / UNFORCED = errore (forzato o gratuito) di chi lo ha perso. */
@Serializable
enum class How(val label: String) {
    WINNER("Vincente"),
    FORCED("Errore forzato"),
    UNFORCED("Errore gratuito");
}

@Serializable
enum class StrokeType(val label: String) {
    SERVE("Servizio"),
    FOREHAND("Dritto"),
    BACKHAND("Rovescio"),
    SMASH("Smash"),
    VOLLEY("Volée"),
    HALF_VOLLEY("Controbalzo"),
    DROP("Smorzata"),
    LOB("Pallonetto"),
    BANDEJA("Bandeja"),
    PUSH("Taglio"),
    BLOCK("Blocco"),
    UNKNOWN("Colpo");

    companion object {
        /** Colpi che ha senso proporre per ciascuno sport. */
        fun forSport(sport: Sport): List<StrokeType> = when (sport) {
            Sport.TABLE_TENNIS -> listOf(SERVE, FOREHAND, BACKHAND, SMASH, PUSH, BLOCK, LOB)
            Sport.TENNIS -> listOf(SERVE, FOREHAND, BACKHAND, SMASH, VOLLEY, HALF_VOLLEY, DROP, LOB)
            Sport.PADEL -> listOf(SERVE, FOREHAND, BACKHAND, SMASH, VOLLEY, BANDEJA, DROP, LOB, HALF_VOLLEY)
            Sport.SQUASH -> listOf(SERVE, FOREHAND, BACKHAND, VOLLEY, DROP, LOB)
        }
    }
}

/** Ruolo del colpo nello scambio, dedotto dalle regole e non dal sensore. */
@Serializable
enum class StrokeRole { SERVE, RETURN, RALLY }

@Serializable
enum class Wrist { LEFT, RIGHT }

@Serializable
enum class SessionKind(val label: String) { MATCH("Partita"), WARMUP("Riscaldamento"), DRILL("Allenamento") }

/** Formato della partita. Ogni sport usa solo i campi che gli servono. */
@Serializable
data class MatchFormat(
    val sport: Sport,
    /** Set (o game nello squash) da vincere: 2 = al meglio di 3. */
    val setsToWin: Int = 2,
    /** Ping pong e squash: punti per chiudere il set/game. */
    val pointsPerGame: Int = 11,
    /** Ping pong: ogni quanti punti cambia il servizio. */
    val serveEvery: Int = 2,
    /** Tennis e padel: game per vincere il set. */
    val gamesPerSet: Int = 6,
    /** Tennis e padel: sul punteggio di game pari a questo valore si gioca il tie-break; 0 = set giocato solo come tie-break. */
    val tiebreakAt: Int = 6,
    val tiebreakPoints: Int = 7,
    /** Tennis e padel: sul 40-40 si gioca un punto secco (punto d'oro). */
    val goldenPoint: Boolean = false,
    /** Tennis e padel: il set decisivo è un tie-break lungo. */
    val finalSetTiebreak: Boolean = false,
    val superTiebreakPoints: Int = 10,
    /** Tennis e padel: doppio (2 contro 2). Il padel si gioca sempre in doppio. */
    val doubles: Boolean = false,
) {
    fun describe(): String = when (sport) {
        Sport.TABLE_TENNIS -> "al meglio di ${setsToWin * 2 - 1} set a $pointsPerGame, servizio ogni $serveEvery"
        Sport.SQUASH -> "al meglio di ${setsToWin * 2 - 1} game a $pointsPerGame"
        else -> buildString {
            append("al meglio di ${setsToWin * 2 - 1} set")
            if (tiebreakAt == 0) append(" a tie-break a $tiebreakPoints")
            else append(" a $gamesPerSet game, tie-break a $tiebreakPoints sul $tiebreakAt pari")
            if (goldenPoint) append(", punto d'oro")
            if (finalSetTiebreak) append(", set decisivo a tie-break a $superTiebreakPoints")
            if (doubles) append(", doppio")
        }
    }
}

data class FormatPreset(val name: String, val format: MatchFormat)

object Presets {
    fun forSport(sport: Sport): List<FormatPreset> = when (sport) {
        Sport.TABLE_TENNIS -> listOf(
            FormatPreset("3 set a 11", MatchFormat(sport, setsToWin = 2, pointsPerGame = 11, serveEvery = 2)),
            FormatPreset("5 set a 11", MatchFormat(sport, setsToWin = 3, pointsPerGame = 11, serveEvery = 2)),
            FormatPreset("1 set a 11", MatchFormat(sport, setsToWin = 1, pointsPerGame = 11, serveEvery = 2)),
            FormatPreset("3 set a 21", MatchFormat(sport, setsToWin = 2, pointsPerGame = 21, serveEvery = 5)),
        )
        Sport.TENNIS -> listOf(
            FormatPreset("2 set su 3 a 6 game", MatchFormat(sport)),
            FormatPreset("2 set su 3, terzo a tie-break", MatchFormat(sport, finalSetTiebreak = true)),
            FormatPreset("Set corti a 4 game", MatchFormat(sport, gamesPerSet = 4, tiebreakAt = 4)),
            FormatPreset("Fast4 (4 game, killer point)", MatchFormat(sport, gamesPerSet = 4, tiebreakAt = 3, goldenPoint = true)),
            FormatPreset("1 set a 6 game", MatchFormat(sport, setsToWin = 1)),
            FormatPreset("Solo tie-break a 7", MatchFormat(sport, setsToWin = 1, tiebreakAt = 0, tiebreakPoints = 7)),
            FormatPreset("Solo tie-break a 10", MatchFormat(sport, setsToWin = 1, tiebreakAt = 0, tiebreakPoints = 10)),
        )
        Sport.PADEL -> listOf(
            FormatPreset("2 set su 3 a 6 game", MatchFormat(sport, doubles = true)),
            FormatPreset("2 set su 3, punto d'oro", MatchFormat(sport, doubles = true, goldenPoint = true)),
            FormatPreset("2 set, terzo a super tie-break", MatchFormat(sport, doubles = true, goldenPoint = true, finalSetTiebreak = true)),
            FormatPreset("1 set a 6 game", MatchFormat(sport, setsToWin = 1, doubles = true)),
            FormatPreset("Set corti a 4 game", MatchFormat(sport, gamesPerSet = 4, tiebreakAt = 4, doubles = true)),
        )
        Sport.SQUASH -> listOf(
            FormatPreset("3 game su 5 a 11", MatchFormat(sport, setsToWin = 3, pointsPerGame = 11)),
            FormatPreset("2 game su 3 a 11", MatchFormat(sport, setsToWin = 2, pointsPerGame = 11)),
            FormatPreset("3 game su 5 a 15", MatchFormat(sport, setsToWin = 3, pointsPerGame = 15)),
        )
    }
}

/** Profilo dell'utente: serve per calorie, battito massimo e verso dei colpi. */
@Serializable
data class Profile(
    val name: String = "",
    val age: Int? = null,
    val weightKg: Float? = null,
    val heightCm: Int? = null,
    val female: Boolean? = null,
    val wrist: Wrist = Wrist.LEFT,
    val racketHandRight: Boolean = true,
) {
    /** I colpi si leggono solo se l'orologio sta sul braccio che impugna la racchetta. */
    val watchOnRacketArm: Boolean get() = (wrist == Wrist.RIGHT) == racketHandRight
    val maxHr: Int get() = if (age != null) 208 - (0.7f * age).toInt() else 190
}

/** Opzioni dell'utente, condivise tra orologio e telefono. */
@Serializable
data class Settings(
    /** Secondo tocco "come è finito il punto". */
    val askHow: Boolean = true,
    /** Una domanda su un colpo incerto, ogni tanto, per migliorare il riconoscimento. */
    val contribute: Boolean = false,
    val haptics: Boolean = true,
    /** 0 = automatica per sport, 1 = alta, 2 = massima. */
    val sensitivity: Int = 0,
    val keepScreenOn: Boolean = true,
)

@Serializable
data class MatchSetup(
    val id: String,
    val startedAt: Long,
    val kind: SessionKind,
    val format: MatchFormat,
    val firstServer: Side = Side.ME,
    /** Doppio: nella coppia dell'utente batte per primo lui. */
    val wearerFirstInTeam: Boolean = true,
    val opponent: String = "",
    val profile: Profile = Profile(),
    /** Esercizio: colpo e numero di ripetizioni da raggiungere. */
    val drillStroke: StrokeType? = null,
    val drillTarget: Int = 0,
)

@Serializable
data class StrokeRecord(
    /** Millisecondi dall'inizio della sessione, al picco del colpo. */
    val tMs: Long,
    val type: StrokeType,
    val role: StrokeRole = StrokeRole.RALLY,
    /** Certezza del riconoscimento, da 0 a 1. */
    val confidence: Float,
    /** Velocità angolare di picco del polso, in rad/s: base per forza e velocità. */
    val intensity: Float,
    /** Velocità stimata della racchetta in km/h: intervallo, non un valore preciso. */
    val speedLow: Float,
    val speedHigh: Float,
    /** Il giroscopio ha raggiunto il fondo scala: la velocità reale è almeno speedLow. */
    val saturated: Boolean = false,
    /** Caratteristiche del gesto, per il modello personale. */
    val features: List<Float> = emptyList(),
    /** Alternative più probabili, dalla più alla meno probabile. */
    val candidates: List<StrokeType> = emptyList(),
    /** Colpo confermato dall'utente ("contribuisci" o calibrazione). */
    val label: StrokeType? = null,
) {
    val finalType: StrokeType get() = label ?: type
}

@Serializable
data class PointRecord(
    val winner: Side,
    val how: How? = null,
    /** Fine del punto: il momento in cui è stato assegnato. */
    val endMs: Long,
    /** Inizio dello scambio: primo colpo del punto, o fine del punto precedente. */
    val startMs: Long,
    val server: Side,
    val wearerServed: Boolean,
    val strokes: List<StrokeRecord> = emptyList(),
    val hrAtEnd: Int? = null,
)

@Serializable
data class HrSample(val tMs: Long, val bpm: Int)

@Serializable
data class MatchRecord(
    val setup: MatchSetup,
    val points: List<PointRecord> = emptyList(),
    /** Colpi fuori dai punti: riscaldamento ed esercizi. */
    val freeStrokes: List<StrokeRecord> = emptyList(),
    val hr: List<HrSample> = emptyList(),
    val steps: Int = 0,
    /** Scatti: accelerazioni forti senza colpo, indice di mobilità. */
    val bursts: Int = 0,
    val endedAt: Long = 0,
    val durationMs: Long = 0,
    val finished: Boolean = false,
    val winner: Side? = null,
    /** Punteggio finale come si legge, per esempio "6-4 3-6 7-6". */
    val scoreText: String = "",
    val sensorsUsed: Boolean = true,
) {
    val allStrokes: List<StrokeRecord> get() = points.flatMap { it.strokes } + freeStrokes
}
