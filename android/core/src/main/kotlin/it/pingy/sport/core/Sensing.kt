package it.pingy.sport.core

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

/* ═══════════════════════════════════════════════════════════════
   SENSORI: dal movimento del polso ai colpi
   - StrokeDetector trova i colpi nel flusso di accelerometro e giroscopio.
   - StrokeClassifier dice che colpo è, con una certezza da 0 a 1.
   - PersonalModel impara dalle risposte dell'utente.
   Le soglie sono un punto di partenza: vanno tarate sulle registrazioni
   vere dei due orologi di prova.
   ═══════════════════════════════════════════════════════════════ */

/** Un campione: accelerazione in m/s², velocità angolare in rad/s, assi dell'orologio. */
data class ImuSample(val tMs: Long, val ax: Float, val ay: Float, val az: Float, val gx: Float, val gy: Float, val gz: Float) {
    val gyroMag: Float get() = sqrt(gx * gx + gy * gy + gz * gz)
    val accMag: Float get() = sqrt(ax * ax + ay * ay + az * az)
}

/** Colpo appena rilevato, prima della classificazione. */
data class Swing(val tMs: Long, val features: FloatArray, val peakGyro: Float, val saturated: Boolean)

object Features {
    const val PEAK_GYRO = 0
    const val PEAK_ACC = 1
    const val ROT_Z = 2
    const val ROT_X = 3
    const val ELEVATION = 4
    const val DURATION = 5
    const val BACKSWING = 6
    const val LIFT = 7
    const val GAP = 8
    const val SIZE = 9
    /** Scale tipiche, per confrontare caratteristiche diverse nel modello personale. */
    val SCALE = floatArrayOf(20f, 40f, 3f, 3f, 1f, 0.4f, 1f, 6f, 3f)
}

object SportTuning {
    /** Soglia di velocità angolare (rad/s) oltre la quale un movimento è un colpo. */
    fun threshold(sport: Sport, sensitivity: Int): Float {
        val base = when (sport) { Sport.TABLE_TENNIS -> 6f; Sport.TENNIS -> 8f; Sport.PADEL -> 7f; Sport.SQUASH -> 8f }
        val mult = when (sensitivity) { 1 -> 0.8f; 2 -> 0.65f; else -> 1f }
        return base * mult
    }
    /** Tempo minimo tra due colpi dello stesso giocatore. */
    fun refractoryMs(sport: Sport): Long = if (sport == Sport.TABLE_TENNIS) 280 else 550
    /** Ping pong: gesti più corti e veloci, servono più campioni al secondo. */
    fun samplingHz(sport: Sport): Int = if (sport == Sport.TABLE_TENNIS) 200 else 100
    /** Distanza efficace dal polso al punto d'impatto, minima e massima (m): base della stima di velocità. */
    fun leverRange(sport: Sport): Pair<Float, Float> = when (sport) {
        Sport.TABLE_TENNIS -> 0.28f to 0.45f
        Sport.TENNIS -> 0.60f to 0.90f
        Sport.PADEL -> 0.45f to 0.70f
        Sport.SQUASH -> 0.55f to 0.85f
    }
    /** Pausa oltre la quale due movimenti di chi batte sono due servizi distinti (fallo o net). */
    fun serveGapMs(sport: Sport): Long = if (sport == Sport.TABLE_TENNIS) 3500 else 4500
}

/** Velocità della racchetta stimata come intervallo. Con il giroscopio a fondo scala si conosce solo il minimo. */
object SpeedEstimator {
    fun range(peakGyro: Float, sport: Sport, saturated: Boolean): Pair<Float, Float> {
        val (lo, hi) = SportTuning.leverRange(sport)
        val low = peakGyro * lo * 3.6f
        val high = peakGyro * hi * 3.6f
        return if (saturated) high to high else low to high
    }
    fun text(low: Float, high: Float, saturated: Boolean): String =
        if (saturated) "oltre ${low.toInt()} km/h" else "${low.toInt()}–${high.toInt()} km/h"
}

/**
 * Trova i colpi nel flusso dei sensori. Si alimenta un campione alla volta (accelerometro
 * e giroscopio già uniti) e restituisce un colpo quando il gesto è finito.
 */
class StrokeDetector(
    private val sport: Sport,
    sensitivity: Int,
    private val wrist: Wrist,
    /** Fondo scala del giroscopio (rad/s), letto dal sensore dell'orologio. */
    private val gyroMax: Float = 34.9f,
) {
    private val threshold = SportTuning.threshold(sport, sensitivity)
    private val refractory = SportTuning.refractoryMs(sport)
    private val buf = ArrayDeque<ImuSample>()
    private var grav = floatArrayOf(0f, 0f, 9.81f)
    private var gravAtStart = floatArrayOf(0f, 0f, 9.81f)
    private var inSwing = false
    private var peak: ImuSample? = null
    private var lastEmit = -100_000L
    private var lastBurst = -100_000L
    var bursts = 0; private set

    /** Ultimo colpo trovato, per misurare la pausa tra un colpo e il successivo. */
    private var prevStrokeMs: Long? = null

    fun feed(s: ImuSample): Swing? {
        buf.addLast(s)
        while (buf.isNotEmpty() && s.tMs - buf.first().tMs > 1500) buf.removeFirst()
        val m = s.gyroMag
        if (!inSwing) {
            // gravità stimata solo nei momenti tranquilli, così il colpo non la sporca
            if (m < threshold * 0.4f) {
                val a = 0.05f
                grav = floatArrayOf(grav[0] + a * (s.ax - grav[0]), grav[1] + a * (s.ay - grav[1]), grav[2] + a * (s.az - grav[2]))
            }
            val lin = abs(s.accMag - 9.81f)
            if (m < threshold * 0.5f && lin > 14f && s.tMs - lastBurst > 700) { bursts++; lastBurst = s.tMs }
            if (m > threshold && s.tMs - lastEmit > refractory) {
                inSwing = true; peak = s; gravAtStart = grav.copyOf()
            }
            return null
        }
        val p = peak!!
        if (m > p.gyroMag) peak = s
        val done = m < threshold * 0.5f || s.tMs - peak!!.tMs > 250
        if (!done) return null
        inSwing = false
        val pk = peak!!
        lastEmit = pk.tMs
        val f = features(pk)
        prevStrokeMs = pk.tMs
        return Swing(pk.tMs, f, pk.gyroMag, pk.gyroMag >= gyroMax * 0.97f)
    }

    private fun features(pk: ImuSample): FloatArray {
        val f = FloatArray(Features.SIZE)
        val win = buf.filter { it.tMs >= pk.tMs - 400 && it.tMs <= pk.tMs + 250 }
        val dtS = if (win.size > 1) (win.last().tMs - win.first().tMs) / 1000f / (win.size - 1) else 0.005f
        f[Features.PEAK_GYRO] = pk.gyroMag
        f[Features.PEAK_ACC] = win.maxOf { abs(it.accMag - 9.81f) }
        // verso della rotazione: segno che distingue dritto e rovescio, ribaltato per il polso destro
        val flip = if (wrist == Wrist.RIGHT) -1f else 1f
        f[Features.ROT_Z] = win.sumOf { (it.gz * dtS).toDouble() }.toFloat() * flip
        f[Features.ROT_X] = win.sumOf { (it.gx * dtS).toDouble() }.toFloat() * flip
        // braccio alto o basso: componente della gravità lungo l'avambraccio (asse x dell'orologio)
        val gNorm = sqrt(gravAtStart[0] * gravAtStart[0] + gravAtStart[1] * gravAtStart[1] + gravAtStart[2] * gravAtStart[2]).coerceAtLeast(1f)
        f[Features.ELEVATION] = (gravAtStart[0] / gNorm) * flip
        val strong = win.filter { it.gyroMag > pk.gyroMag * 0.3f }
        f[Features.DURATION] = if (strong.size > 1) (strong.last().tMs - strong.first().tMs) / 1000f else 0f
        val pre = win.filter { it.tMs <= pk.tMs - 80 }
        f[Features.BACKSWING] = if (pk.gyroMag > 0) (pre.sumOf { (it.gyroMag * it.gyroMag * dtS).toDouble() } / (pk.gyroMag * pk.gyroMag)).toFloat() else 0f
        val post = win.filter { it.tMs > pk.tMs }
        val gUnit = floatArrayOf(gravAtStart[0] / gNorm, gravAtStart[1] / gNorm, gravAtStart[2] / gNorm)
        f[Features.LIFT] = if (post.isEmpty()) 0f else post.map { (it.ax * gUnit[0] + it.ay * gUnit[1] + it.az * gUnit[2]) - 9.81f }.average().toFloat()
        f[Features.GAP] = prevStrokeMs?.let { ((pk.tMs - it) / 1000f).coerceAtMost(5f) } ?: 5f
        return f
    }
}

@Serializable
data class Centroid(val count: Int, val mean: List<Float>)

/** Modello personale: per ogni sport e colpo, la media delle caratteristiche dei colpi confermati dall'utente. */
@Serializable
data class PersonalModel(
    val centroids: Map<Sport, Map<StrokeType, Centroid>> = emptyMap(),
    /** Verso di rotazione del dritto imparato con la calibrazione: +1 o -1. */
    val forehandSign: Map<Sport, Float> = emptyMap(),
) {
    fun labels(sport: Sport): Int = centroids[sport]?.values?.sumOf { it.count } ?: 0

    fun learn(sport: Sport, type: StrokeType, features: List<Float>): PersonalModel {
        if (features.size != Features.SIZE || type == StrokeType.UNKNOWN) return this
        val bySport = centroids[sport].orEmpty().toMutableMap()
        val c = bySport[type]
        val mean = if (c == null) features else c.mean.mapIndexed { i, v -> v + (features[i] - v) / (c.count + 1) }
        bySport[type] = Centroid((c?.count ?: 0) + 1, mean)
        var signs = forehandSign
        val fh = bySport[StrokeType.FOREHAND]; val bh = bySport[StrokeType.BACKHAND]
        if (fh != null && bh != null && fh.count >= 3 && bh.count >= 3) {
            val diff = fh.mean[Features.ROT_Z] - bh.mean[Features.ROT_Z]
            if (diff != 0f) signs = signs + (sport to if (diff > 0) 1f else -1f)
        }
        return copy(centroids = centroids + (sport to bySport), forehandSign = signs)
    }

    /** Probabilità per colpo dal modello, solo con almeno due colpi conosciuti con 3 esempi ciascuno. */
    fun predict(sport: Sport, f: FloatArray): Map<StrokeType, Float>? {
        val known = centroids[sport].orEmpty().filterValues { it.count >= 3 }
        if (known.size < 2) return null
        val d = known.mapValues { (_, c) ->
            var s = 0f
            for (i in 0 until Features.SIZE) { val x = (f[i] - c.mean[i]) / Features.SCALE[i]; s += x * x }
            s
        }
        val w = d.mapValues { exp(-it.value / 2.0).toFloat() }
        val tot = w.values.sum().takeIf { it > 0f } ?: return null
        return w.mapValues { it.value / tot }
    }
}

/** Colpo classificato: tipo, certezza e alternative. */
data class Classified(val type: StrokeType, val confidence: Float, val candidates: List<StrokeType>)

class StrokeClassifier(private val sport: Sport, var model: PersonalModel = PersonalModel()) {
    /** Intensità media per lato nella sessione, per riconoscere colpi molto piano o molto forti. */
    private var fhAvg = 0f; private var fhN = 0
    private var bhAvg = 0f; private var bhN = 0

    fun classify(f: FloatArray): Classified {
        val rules = rules(f)
        val learned = model.predict(sport, f)
        val labels = model.labels(sport)
        val probs: Map<StrokeType, Float> = if (learned == null) rules else {
            val w = (labels / 50f).coerceIn(0.3f, 0.8f)
            val keys = rules.keys + learned.keys
            keys.associateWith { (1 - w) * (rules[it] ?: 0f) + w * (learned[it] ?: 0f) }
        }
        val sorted = probs.entries.sortedByDescending { it.value }
        val best = sorted.first()
        track(best.key, f[Features.PEAK_GYRO])
        return Classified(best.key, best.value.coerceIn(0f, 0.97f), sorted.take(3).map { it.key })
    }

    private fun track(t: StrokeType, i: Float) {
        if (t == StrokeType.FOREHAND) { fhN++; fhAvg += (i - fhAvg) / fhN }
        if (t == StrokeType.BACKHAND) { bhN++; bhAvg += (i - bhAvg) / bhN }
    }

    /** Regole di partenza, prima che il modello personale abbia abbastanza esempi. */
    fun rules(f: FloatArray): Map<StrokeType, Float> {
        val sign = model.forehandSign[sport] ?: 1f
        val rot = f[Features.ROT_Z] * sign
        val side = if (rot >= 0) StrokeType.FOREHAND else StrokeType.BACKHAND
        val other = if (side == StrokeType.FOREHAND) StrokeType.BACKHAND else StrokeType.FOREHAND
        val sideConf = (0.55f + abs(rot) / 4f).coerceIn(0.55f, 0.9f)
        val peak = f[Features.PEAK_GYRO]
        val avg = (if (side == StrokeType.FOREHAND) fhAvg else bhAvg).takeIf { it > 0f } ?: peak
        val rel = if (avg > 0f) peak / avg else 1f
        val overhead = f[Features.ELEVATION] > 0.45f
        val low = f[Features.ELEVATION] < -0.6f
        val short = f[Features.DURATION] < 0.12f && f[Features.BACKSWING] < 0.15f
        val s = mutableMapOf(side to sideConf, other to (1f - sideConf) * 0.6f)
        fun put(t: StrokeType, p: Float) { if (t in StrokeType.forSport(sport)) s[t] = maxOf(s[t] ?: 0f, p) }
        when (sport) {
            Sport.TABLE_TENNIS -> {
                if (rel > 1.5f && side == StrokeType.FOREHAND && !short) put(StrokeType.SMASH, 0.6f)
                if (short && rel < 0.8f) put(StrokeType.BLOCK, 0.5f)
                if (rel < 0.55f && !short) put(StrokeType.PUSH, 0.45f)
                if (f[Features.LIFT] > 3f && rel < 0.7f) put(StrokeType.LOB, 0.4f)
            }
            else -> {
                if (overhead && rel > 0.8f) put(StrokeType.SMASH, 0.7f)
                if (overhead && rel <= 0.8f) put(if (sport == Sport.PADEL) StrokeType.BANDEJA else StrokeType.SMASH, 0.5f)
                if (short && !overhead) put(StrokeType.VOLLEY, 0.5f)
                if (short && low) put(StrokeType.HALF_VOLLEY, 0.45f)
                if (rel < 0.55f && !overhead) put(StrokeType.DROP, 0.45f)
                if (f[Features.LIFT] > 3f && rel < 0.7f && !overhead) put(StrokeType.LOB, 0.45f)
            }
        }
        val tot = s.values.sum()
        return s.mapValues { it.value / tot }
    }

    fun toRecord(sw: Swing, sessionStart: Long = 0L): StrokeRecord {
        val c = classify(sw.features)
        val (lo, hi) = SpeedEstimator.range(sw.peakGyro, sport, sw.saturated)
        return StrokeRecord(
            tMs = sw.tMs - sessionStart, type = c.type, confidence = c.confidence, intensity = sw.peakGyro,
            speedLow = lo, speedHigh = hi, saturated = sw.saturated, features = sw.features.toList(), candidates = c.candidates,
        )
    }
}
