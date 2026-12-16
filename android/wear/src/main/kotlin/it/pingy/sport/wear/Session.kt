package it.pingy.sport.wear

import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.google.android.gms.wearable.Asset
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import it.pingy.sport.core.Contribute
import it.pingy.sport.core.Drill
import it.pingy.sport.core.DrillProgress
import it.pingy.sport.core.EventType
import it.pingy.sport.core.Haptics
import it.pingy.sport.core.HrSample
import it.pingy.sport.core.How
import it.pingy.sport.core.ImuSample
import it.pingy.sport.core.LiveMatch
import it.pingy.sport.core.MatchFormat
import it.pingy.sport.core.MatchRecord
import it.pingy.sport.core.MatchSetup
import it.pingy.sport.core.PersonalModel
import it.pingy.sport.core.PingyJson
import it.pingy.sport.core.Profile
import it.pingy.sport.core.Readiness
import it.pingy.sport.core.Recap
import it.pingy.sport.core.ScoreView
import it.pingy.sport.core.SessionKind
import it.pingy.sport.core.Settings
import it.pingy.sport.core.Side
import it.pingy.sport.core.Sport
import it.pingy.sport.core.SportTuning
import it.pingy.sport.core.StrokeClassifier
import it.pingy.sport.core.StrokeDetector
import it.pingy.sport.core.StrokeQuestion
import it.pingy.sport.core.StrokeRecord
import it.pingy.sport.core.StrokeType
import it.pingy.sport.core.Swing
import it.pingy.sport.core.Warmup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.UUID

enum class Screen { WELCOME, HOME, SPORT, FORMAT, SERVE, LIVE, SUMMARY, WARMUP, DRILL_PICK, DRILL, SETTINGS, CALIBRATE }

/** Stato mostrato dall'interfaccia. "version" cambia a ogni punto, per far ripartire i timer delle domande. */
data class UiState(
    val screen: Screen = Screen.HOME,
    val sport: Sport = Sport.TABLE_TENNIS,
    val format: MatchFormat = MatchFormat(Sport.TABLE_TENNIS),
    val kind: SessionKind = SessionKind.MATCH,
    val view: ScoreView? = null,
    val version: Int = 0,
    val askHowFor: Side? = null,
    val question: StrokeQuestion? = null,
    val recap: List<String> = emptyList(),
    val hr: Int? = null,
    val strokeCount: Int = 0,
    val lastStroke: StrokeRecord? = null,
    val readiness: Readiness? = null,
    val drill: DrillProgress? = null,
    val drillStroke: StrokeType = StrokeType.FOREHAND,
    val drillTarget: Int = 50,
    val calibrationStep: Int = 0,
    val calibrationCount: Int = 0,
    val finished: Boolean = false,
    /** Partita in pausa: cronometro fermo, sensori spenti, punti bloccati. */
    val paused: Boolean = false,
    /** Chi ha vinto l'ultimo punto segnato (per il lampo di conferma) e quanti punti si sono giocati. */
    val lastWinner: Side? = null,
    val pointsPlayed: Int = 0,
    val summary: MatchRecord? = null,
    val message: String? = null,
    /** Cambia quando cambiano opzioni o profilo, per ridisegnare le impostazioni. */
    val prefs: Int = 0,
)

/**
 * Cuore dell'app sull'orologio: partita in corso, sensori, vibrazioni, salvataggio e invio al telefono.
 * Un solo oggetto per tutto il processo: l'attività lo mostra, il servizio in primo piano lo tiene vivo.
 */
object Session {
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var app: Context; private set
    var settings = Settings(); private set
    var profile = Profile(); private set
    private var model = PersonalModel()

    private var live: LiveMatch? = null
    private var setup: MatchSetup? = null
    private var startElapsed = 0L
    private var pausedTotal = 0L
    private var pausedAt = 0L
    /** Quando sono cambiati l'ultima volta opzioni e profilo: vince la modifica più recente, sull'orologio o sul telefono. */
    private var settingsT = 0L
    private var profileT = 0L
    private val lock = Any()
    private val pending = mutableListOf<StrokeRecord>()
    private val free = mutableListOf<StrokeRecord>()
    private val hr = mutableListOf<HrSample>()
    private var pointsSinceAsk = 99

    // sensori
    private var sm: SensorManager? = null
    private var thread: HandlerThread? = null
    private var detector: StrokeDetector? = null
    private var classifier: StrokeClassifier? = null
    private var lastAcc = FloatArray(3)
    private var stepBase = -1f
    private var steps = 0
    private val listener = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) {
            val tMs = e.timestamp / 1_000_000L
            when (e.sensor.type) {
                Sensor.TYPE_ACCELEROMETER -> { lastAcc[0] = e.values[0]; lastAcc[1] = e.values[1]; lastAcc[2] = e.values[2] }
                Sensor.TYPE_GYROSCOPE -> {
                    val sw = detector?.feed(ImuSample(tMs, lastAcc[0], lastAcc[1], lastAcc[2], e.values[0], e.values[1], e.values[2]))
                    if (sw != null) onSwing(sw)
                }
                Sensor.TYPE_HEART_RATE -> if (e.values[0] > 30f) onHr(tMs, e.values[0].toInt())
                Sensor.TYPE_STEP_COUNTER -> { if (stepBase < 0) stepBase = e.values[0]; steps = (e.values[0] - stepBase).toInt() }
            }
        }
        override fun onAccuracyChanged(s: Sensor?, a: Int) {}
    }

    fun init(ctx: Context) {
        if (::app.isInitialized) return
        app = ctx.applicationContext
        val prefs = app.getSharedPreferences("pingy", Context.MODE_PRIVATE)
        runCatching { prefs.getString("settings", null)?.let { settings = PingyJson.decodeFromString(Settings.serializer(), it) } }
        runCatching { prefs.getString("profile", null)?.let { profile = PingyJson.decodeFromString(Profile.serializer(), it) } }
        runCatching { prefs.getString("model", null)?.let { model = PingyJson.decodeFromString(PersonalModel.serializer(), it) } }
        settingsT = prefs.getLong("settingsT", 0L)
        profileT = prefs.getLong("profileT", 0L)
        // primo avvio: si chiede polso e mano, a meno che il profilo non sia già arrivato dal telefono
        if (!prefs.getBoolean("welcomed", false) && profileT == 0L) _state.update { it.copy(screen = Screen.WELCOME) }
        restoreLive()
        scope.launch { pullFromPhone() }
    }

    private fun persistPrefs() {
        app.getSharedPreferences("pingy", Context.MODE_PRIVATE).edit()
            .putString("settings", PingyJson.encodeToString(Settings.serializer(), settings))
            .putString("profile", PingyJson.encodeToString(Profile.serializer(), profile))
            .putString("model", PingyJson.encodeToString(PersonalModel.serializer(), model))
            .putLong("settingsT", settingsT)
            .putLong("profileT", profileT)
            .apply()
    }

    fun updateSettings(f: (Settings) -> Settings) {
        settings = f(settings); settingsT = System.currentTimeMillis(); persistPrefs()
        _state.update { it.copy(prefs = it.prefs + 1) }
        publish("/watch/settings", PingyJson.encodeToString(Settings.serializer(), settings), settingsT)
    }

    fun updateProfile(f: (Profile) -> Profile) {
        profile = f(profile); profileT = System.currentTimeMillis(); persistPrefs()
        _state.update { it.copy(prefs = it.prefs + 1) }
        publish("/watch/profile", PingyJson.encodeToString(Profile.serializer(), profile), profileT)
    }

    /** Opzioni o profilo cambiati sul telefono: si applicano solo se più recenti di quelli dell'orologio. */
    fun fromPhone(path: String, json: String, t: Long) {
        runCatching {
            when (path) {
                "/settings" -> if (t > settingsT) { settings = PingyJson.decodeFromString(Settings.serializer(), json); settingsT = t } else return
                "/profile" -> if (t > profileT) { profile = PingyJson.decodeFromString(Profile.serializer(), json); profileT = t } else return
                else -> return
            }
            persistPrefs()
            _state.update { it.copy(prefs = it.prefs + 1) }
        }
    }

    private fun publish(path: String, json: String, t: Long) {
        scope.launch {
            runCatching {
                val req = PutDataMapRequest.create(path).apply {
                    dataMap.putString("json", json)
                    dataMap.putLong("t", t)
                }.asPutDataRequest().setUrgent()
                Wearable.getDataClient(app).putDataItem(req).await()
            }
        }
    }
    fun finishWelcome() {
        app.getSharedPreferences("pingy", Context.MODE_PRIVATE).edit().putBoolean("welcomed", true).apply()
        if (profileT == 0L) updateProfile { it }
        go(Screen.HOME)
    }

    fun go(s: Screen) = _state.update { it.copy(screen = s, message = null) }
    fun chooseSport(s: Sport) = _state.update { it.copy(sport = s, screen = Screen.FORMAT) }
    fun chooseFormat(f: MatchFormat) = _state.update { it.copy(format = f, screen = Screen.SERVE) }
    fun chooseKind(k: SessionKind) = _state.update { it.copy(kind = k) }

    /* ═══ Avvio delle sessioni ═══ */

    fun startMatch(first: Side, wearerFirstInTeam: Boolean) {
        val s = _state.value
        begin(MatchSetup(UUID.randomUUID().toString(), System.currentTimeMillis(), SessionKind.MATCH, s.format, first, wearerFirstInTeam, profile = profile))
        _state.update { it.copy(screen = Screen.LIVE, view = live?.view(), finished = false, summary = null, lastWinner = null, pointsPlayed = 0) }
    }

    fun startWarmup(sport: Sport) {
        begin(MatchSetup(UUID.randomUUID().toString(), System.currentTimeMillis(), SessionKind.WARMUP, MatchFormat(sport), profile = profile))
        _state.update { it.copy(screen = Screen.WARMUP, sport = sport) }
    }

    fun startDrill(sport: Sport, type: StrokeType, target: Int) {
        begin(MatchSetup(UUID.randomUUID().toString(), System.currentTimeMillis(), SessionKind.DRILL, MatchFormat(sport), profile = profile, drillStroke = type, drillTarget = target))
        _state.update { it.copy(screen = Screen.DRILL, sport = sport, drillStroke = type, drillTarget = target, drill = Drill.progress(emptyList(), type, target)) }
    }

    fun startCalibration(sport: Sport) {
        begin(MatchSetup("calibrazione", System.currentTimeMillis(), SessionKind.DRILL, MatchFormat(sport), profile = profile))
        _state.update { it.copy(screen = Screen.CALIBRATE, sport = sport, calibrationStep = 0, calibrationCount = 0) }
    }

    private fun begin(s: MatchSetup) {
        stopSensors()
        setup = s
        live = if (s.kind == SessionKind.MATCH) LiveMatch(s) else null
        synchronized(lock) { pending.clear(); free.clear(); hr.clear() }
        pointsSinceAsk = 99; steps = 0; stepBase = -1f
        startElapsed = SystemClock.elapsedRealtime()
        pausedTotal = 0L
        _state.update { it.copy(paused = false, strokeCount = 0, lastStroke = null, hr = null, askHowFor = null, question = null, recap = emptyList(), version = 0) }
        startService()
        persistLive()
    }

    private fun startService() {
        val i = Intent(app, SessionService::class.java)
        if (Build.VERSION.SDK_INT >= 26) app.startForegroundService(i) else app.startService(i)
    }

    /* ═══ Sensori (chiamati dal servizio in primo piano) ═══ */

    fun startSensors() {
        val s = setup ?: return
        if (sm != null) return
        val mgr = app.getSystemService(SensorManager::class.java) ?: return
        sm = mgr
        val gyro = mgr.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        val acc = mgr.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val sport = s.format.sport
        detector = StrokeDetector(sport, settings.sensitivity, profile.wrist, gyro?.maximumRange ?: 34.9f)
        classifier = StrokeClassifier(sport, model)
        val t = HandlerThread("pingy-sensori").also { it.start() }
        thread = t
        val h = Handler(t.looper)
        val periodUs = 1_000_000 / SportTuning.samplingHz(sport)
        // anche sul polso senza racchetta servono per gli scatti; i colpi poi vengono ignorati
        acc?.let { mgr.registerListener(listener, it, periodUs, 0, h) }
        gyro?.let { mgr.registerListener(listener, it, periodUs, 0, h) }
        mgr.getDefaultSensor(Sensor.TYPE_HEART_RATE)?.let { mgr.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL, h) }
        mgr.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)?.let { mgr.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL, h) }
    }

    fun stopSensors() {
        sm?.unregisterListener(listener)
        sm = null
        thread?.quitSafely(); thread = null
    }

    private fun bootToSession(tMs: Long): Long = tMs - startElapsed

    private fun onSwing(sw: Swing) {
        val c = classifier ?: return
        val rec = c.toRecord(sw, startElapsed)
        val s = setup ?: return
        when {
            _state.value.screen == Screen.CALIBRATE -> calibrationSwing(rec)
            s.kind == SessionKind.MATCH -> synchronized(lock) { pending += rec }
            else -> synchronized(lock) { free += rec }
        }
        val all = synchronized(lock) { free.toList() }
        val drillStroke = s.drillStroke
        _state.update {
            it.copy(
                strokeCount = it.strokeCount + 1, lastStroke = rec,
                readiness = if (s.kind == SessionKind.WARMUP) Warmup.readiness(all, hrSnapshot(), SystemClock.elapsedRealtime() - startElapsed, profile) else it.readiness,
                drill = if (s.kind == SessionKind.DRILL && drillStroke != null) Drill.progress(all, drillStroke, s.drillTarget) else it.drill,
            )
        }
        val d = _state.value.drill
        if (s.kind == SessionKind.DRILL && d != null && d.count == d.target) vibrate(longArrayOf(0, 400, 120, 400))
    }

    private fun hrSnapshot(): List<HrSample> = synchronized(lock) { hr.toList() }

    private fun onHr(tBootMs: Long, bpm: Int) {
        val t = bootToSession(tBootMs)
        synchronized(lock) { if (hr.isEmpty() || t - hr.last().tMs >= 1000) hr += HrSample(t, bpm) }
        _state.update { it.copy(hr = bpm) }
    }

    /* ═══ Punti: due tocchi al massimo, "a chi" e "come" ═══ */

    fun point(winner: Side) {
        val lm = live ?: return
        if (lm.finished || _state.value.paused) return
        val now = SystemClock.elapsedRealtime() - startElapsed
        val strokes = synchronized(lock) { pending.toList().also { pending.clear() } }
        val events = lm.addPoint(winner, now, if (profile.watchOnRacketArm) strokes else emptyList(), _state.value.hr)
        val view = lm.view()
        if (settings.haptics) Haptics.forEvents(events, view.pressure)?.let { vibrate(it) }
        pointsSinceAsk++
        val q = if (settings.contribute && profile.watchOnRacketArm) Contribute.pick(lm.points, lm.setup.format.sport, view.pressure.any, pointsSinceAsk) else null
        if (q != null) pointsSinceAsk = 0
        val recap = if (events.any { it.type == EventType.CHANGE_ENDS } && !view.finished) Recap.changeover(record()) else emptyList()
        _state.update {
            it.copy(
                view = view, version = it.version + 1, finished = view.finished,
                lastWinner = winner, pointsPlayed = lm.points.size,
                askHowFor = if (settings.askHow) winner else null, question = q, recap = recap,
            )
        }
        persistLive()
    }

    fun how(h: How?) {
        live?.setHow(h)
        _state.update { it.copy(askHowFor = null) }
        persistLive()
    }

    fun answer(type: StrokeType?) {
        val q = _state.value.question
        val lm = live
        if (q != null && lm != null && type != null) {
            lm.labelStroke(q.pointIndex, q.tMs, type)
            lm.points.getOrNull(q.pointIndex)?.strokes?.firstOrNull { it.tMs == q.tMs }?.let { learn(lm.setup.format.sport, type, it.features) }
        }
        _state.update { it.copy(question = null) }
        persistLive()
    }

    fun closeRecap() = _state.update { it.copy(recap = emptyList()) }

    /* ═══ Pausa: cronometro fermo e sensori spenti, la partita resta in memoria ═══ */

    fun pause() {
        if (_state.value.paused || setup == null) return
        pausedAt = SystemClock.elapsedRealtime()
        stopSensors()
        synchronized(lock) { pending.clear() }
        _state.update { it.copy(paused = true, askHowFor = null, question = null, recap = emptyList()) }
        persistLive()
    }

    fun resume() {
        if (!_state.value.paused) return
        pausedTotal += SystemClock.elapsedRealtime() - pausedAt
        startSensors()
        _state.update { it.copy(paused = false) }
    }

    /** Tempo di gioco, pause escluse. */
    fun elapsedMs(): Long {
        if (setup == null) return 0L
        val now = SystemClock.elapsedRealtime()
        val pausing = if (_state.value.paused) now - pausedAt else 0L
        return (now - startElapsed - pausedTotal - pausing).coerceAtLeast(0L)
    }

    fun undo() {
        val lm = live ?: return
        val removed = lm.undo() ?: return
        // i colpi del punto annullato tornano in attesa: appartengono al punto che verrà assegnato
        synchronized(lock) { pending.addAll(0, removed.strokes) }
        if (settings.haptics) vibrate(longArrayOf(0, 40, 80, 40, 80, 40))
        _state.update { it.copy(view = lm.view(), version = it.version + 1, finished = false, askHowFor = null, question = null, recap = emptyList(), lastWinner = null, pointsPlayed = lm.points.size) }
        persistLive()
    }

    fun buzzScore() {
        val v = live?.view() ?: return
        vibrate(Haptics.score(v, live!!.setup.format.sport))
    }

    /* ═══ Calibrazione: 5 dritti e 5 rovesci a vuoto ═══ */

    private fun calibrationSwing(rec: StrokeRecord) {
        val st = _state.value
        val type = if (st.calibrationStep == 0) StrokeType.FOREHAND else StrokeType.BACKHAND
        learn(st.sport, type, rec.features)
        val n = st.calibrationCount + 1
        if (n >= 5) {
            vibrate(longArrayOf(0, 300))
            if (st.calibrationStep == 0) _state.update { it.copy(calibrationStep = 1, calibrationCount = 0) }
            else { stop(save = false); _state.update { it.copy(screen = Screen.SETTINGS, message = "Calibrazione completata") } }
        } else _state.update { it.copy(calibrationCount = n) }
    }

    private fun learn(sport: Sport, type: StrokeType, features: List<Float>) {
        model = model.learn(sport, type, features)
        classifier?.model = model
        persistPrefs()
    }

    /* ═══ Fine sessione, salvataggio, invio al telefono ═══ */

    fun record(): MatchRecord {
        val s = setup!!
        val dur = elapsedMs()
        val base = MatchRecord(
            setup = s, freeStrokes = synchronized(lock) { free.toList() }, hr = hrSnapshot(), steps = steps,
            bursts = detector?.bursts ?: 0, endedAt = System.currentTimeMillis(), durationMs = dur,
            sensorsUsed = profile.watchOnRacketArm,
        )
        return live?.record(base) ?: base.copy(finished = true)
    }

    fun finishToSummary() {
        val r = record()
        _state.update { it.copy(screen = Screen.SUMMARY, summary = r) }
    }

    fun stop(save: Boolean) {
        val r = if (setup != null) record() else null
        stopSensors()
        app.stopService(Intent(app, SessionService::class.java))
        if (save && r != null && (r.points.isNotEmpty() || r.freeStrokes.isNotEmpty())) {
            saveFile(r)
            scope.launch { send(r) }
        }
        live = null; setup = null
        clearLive()
        _state.update { it.copy(paused = false, screen = Screen.HOME, view = null, summary = null, finished = false, message = if (save) "Sessione salvata" else null) }
    }

    private fun matchesDir() = File(app.filesDir, "matches").also { it.mkdirs() }

    private fun saveFile(r: MatchRecord) {
        File(matchesDir(), "${r.setup.id}.json").writeText(PingyJson.encodeToString(MatchRecord.serializer(), r))
    }

    private suspend fun send(r: MatchRecord) {
        runCatching {
            val bytes = PingyJson.encodeToString(MatchRecord.serializer(), r).toByteArray()
            val req = PutDataMapRequest.create("/match/${r.setup.id}").apply {
                dataMap.putAsset("json", Asset.createFromBytes(bytes))
                dataMap.putLong("t", System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()
            Wearable.getDataClient(app).putDataItem(req).await()
        }
    }

    /**
     * Sincronizzazione manuale, via Bluetooth tramite il telefono associato: reinvia tutte le sessioni
     * salvate e il modello dei colpi, poi legge profilo e opzioni scelti sul telefono.
     * Se il telefono non è raggiungibile, i dati restano in coda e partono appena si ricollega.
     */
    fun syncNow() {
        scope.launch {
            _state.update { it.copy(message = "Sincronizzo…") }
            val phones = runCatching { Wearable.getNodeClient(app).connectedNodes.await() }.getOrNull()
            var sent = 0
            matchesDir().listFiles()?.forEach { f ->
                runCatching { send(PingyJson.decodeFromString(MatchRecord.serializer(), f.readText())); sent++ }
            }
            runCatching {
                val req = PutDataMapRequest.create("/model").apply {
                    dataMap.putString("json", PingyJson.encodeToString(PersonalModel.serializer(), model))
                    dataMap.putLong("t", System.currentTimeMillis())
                }.asPutDataRequest()
                Wearable.getDataClient(app).putDataItem(req).await()
            }
            pullFromPhone()
            val msg = when {
                phones == null -> "Servizi Google non disponibili sull'orologio"
                phones.isEmpty() -> "Telefono non raggiungibile: $sent sessioni in coda, partono appena si collega"
                else -> "Sincronizzato: $sent sessioni inviate"
            }
            _state.update { it.copy(prefs = it.prefs + 1, message = msg) }
        }
    }

    /** Profilo e opzioni scelti sul telefono, se più recenti di quelli dell'orologio. */
    suspend fun pullFromPhone() {
        runCatching {
            val items = Wearable.getDataClient(app).dataItems.await()
            try {
                for (item in items) {
                    val path = item.uri.path ?: continue
                    if (path != "/profile" && path != "/settings") continue
                    val map = DataMapItem.fromDataItem(item).dataMap
                    map.getString("json")?.let { fromPhone(path, it, map.getLong("t")) }
                }
            } finally { items.release() }
        }
    }

    /* ═══ Partita in corso salvata a ogni punto: sopravvive a un riavvio dell'app ═══ */

    private fun persistLive() {
        val s = setup ?: return
        if (s.kind != SessionKind.MATCH) return
        runCatching { File(app.filesDir, "live.json").writeText(PingyJson.encodeToString(MatchRecord.serializer(), record())) }
    }

    private fun clearLive() { File(app.filesDir, "live.json").delete() }

    private fun restoreLive() {
        val f = File(app.filesDir, "live.json")
        if (!f.exists()) return
        runCatching {
            val r = PingyJson.decodeFromString(MatchRecord.serializer(), f.readText())
            setup = r.setup
            live = LiveMatch(r.setup, r.points)
            startElapsed = SystemClock.elapsedRealtime() - r.durationMs
            pausedTotal = 0L
            _state.update { it.copy(screen = Screen.LIVE, sport = r.setup.format.sport, format = r.setup.format, view = live?.view(), finished = live?.finished == true, pointsPlayed = r.points.size, message = "Partita ripresa") }
        }.onFailure { f.delete() }
    }

    /** Riaccende sensori e servizio di una partita ripresa: va chiamato dall'attività, in primo piano. */
    fun resumeServiceIfLive() {
        if (setup != null && !_state.value.paused) runCatching { startService() }
    }

    fun hasLive(): Boolean = live != null

    /* ═══ Vibrazioni ═══ */

    fun vibrate(pattern: LongArray) {
        if (!settings.haptics) return
        val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) app.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else @Suppress("DEPRECATION") app.getSystemService(Vibrator::class.java)
        runCatching { v?.vibrate(VibrationEffect.createWaveform(pattern, -1)) }
    }
}
