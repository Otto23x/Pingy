package it.pingy.sport.mobile

import android.content.Context
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import it.pingy.sport.core.MatchRecord
import it.pingy.sport.core.PersonalModel
import it.pingy.sport.core.PingyJson
import it.pingy.sport.core.Profile
import it.pingy.sport.core.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/** Archivio sul telefono: una partita per file JSON, profilo e opzioni nelle preferenze. */
object Repo {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var app: Context

    private val _matches = MutableStateFlow<List<MatchRecord>>(emptyList())
    val matches: StateFlow<List<MatchRecord>> = _matches
    val profile = MutableStateFlow(Profile())
    val settings = MutableStateFlow(Settings())
    val model = MutableStateFlow(PersonalModel())
    /** Obiettivi attivati dall'utente (id dei modelli in Goals.templates). */
    val goals = MutableStateFlow(setOf("matches3", "ue20"))

    fun init(ctx: Context) {
        if (::app.isInitialized) return
        app = ctx.applicationContext
        val p = app.getSharedPreferences("pingy", Context.MODE_PRIVATE)
        runCatching { p.getString("profile", null)?.let { profile.value = PingyJson.decodeFromString(Profile.serializer(), it) } }
        runCatching { p.getString("settings", null)?.let { settings.value = PingyJson.decodeFromString(Settings.serializer(), it) } }
        runCatching { p.getString("model", null)?.let { model.value = PingyJson.decodeFromString(PersonalModel.serializer(), it) } }
        p.getStringSet("goals", null)?.let { goals.value = it.toSet() }
        reload()
    }

    private fun dir() = File(app.filesDir, "matches").also { it.mkdirs() }

    fun reload() {
        _matches.value = dir().listFiles()?.mapNotNull { f ->
            runCatching { PingyJson.decodeFromString(MatchRecord.serializer(), f.readText()) }.getOrNull()
        }?.sortedByDescending { it.setup.startedAt } ?: emptyList()
    }

    fun save(r: MatchRecord) {
        File(dir(), "${r.setup.id}.json").writeText(PingyJson.encodeToString(MatchRecord.serializer(), r))
        reload()
    }

    fun delete(id: String) {
        File(dir(), "$id.json").delete()
        reload()
    }

    fun saveModel(m: PersonalModel) {
        model.value = m
        app.getSharedPreferences("pingy", Context.MODE_PRIVATE).edit().putString("model", PingyJson.encodeToString(PersonalModel.serializer(), m)).apply()
    }

    fun saveProfile(p: Profile) {
        profile.value = p
        app.getSharedPreferences("pingy", Context.MODE_PRIVATE).edit().putString("profile", PingyJson.encodeToString(Profile.serializer(), p)).apply()
        push("/profile", PingyJson.encodeToString(Profile.serializer(), p))
    }

    fun saveSettings(s: Settings) {
        settings.value = s
        app.getSharedPreferences("pingy", Context.MODE_PRIVATE).edit().putString("settings", PingyJson.encodeToString(Settings.serializer(), s)).apply()
        push("/settings", PingyJson.encodeToString(Settings.serializer(), s))
    }

    fun toggleGoal(id: String) {
        val g = goals.value.let { if (id in it) it - id else it + id }
        goals.value = g
        app.getSharedPreferences("pingy", Context.MODE_PRIVATE).edit().putStringSet("goals", g).apply()
    }

    /** Stato della sincronizzazione manuale, mostrato sotto il pulsante. */
    val syncing = MutableStateFlow(false)
    val syncStatus = MutableStateFlow<String?>(null)

    /**
     * Sincronizzazione manuale con l'orologio, via Bluetooth tramite i servizi Google.
     * Legge tutte le sessioni che l'orologio ha messo in coda (anche quelle perse se l'app era chiusa)
     * e reinvia profilo e opzioni.
     */
    fun syncNow() {
        if (syncing.value) return
        syncing.value = true
        syncStatus.value = null
        scope.launch {
            val msg = runCatching {
                val watches = Wearable.getNodeClient(app).connectedNodes.await()
                val before = _matches.value.map { it.setup.id }.toSet()
                val client = Wearable.getDataClient(app)
                val items = client.dataItems.await()
                var failed = 0
                try {
                    for (item in items) {
                        val path = item.uri.path ?: continue
                        val map = DataMapItem.fromDataItem(item).dataMap
                        when {
                            path.startsWith("/match/") -> {
                                val asset = map.getAsset("json") ?: continue
                                val text = withTimeoutOrNull(15_000) {
                                    client.getFdForAsset(asset).await().inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
                                }
                                val r = text?.let { t -> runCatching { PingyJson.decodeFromString(MatchRecord.serializer(), t) }.getOrNull() }
                                if (r != null) save(r) else failed++
                            }
                            path == "/model" -> map.getString("json")?.let { j ->
                                runCatching { saveModel(PingyJson.decodeFromString(PersonalModel.serializer(), j)) }
                            }
                        }
                    }
                } finally { items.release() }
                push("/profile", PingyJson.encodeToString(Profile.serializer(), profile.value))
                push("/settings", PingyJson.encodeToString(Settings.serializer(), settings.value))
                val added = _matches.value.count { it.setup.id !in before }
                buildString {
                    append(if (watches.isEmpty()) "Orologio non collegato. " else "Orologio collegato. ")
                    append(if (added == 0) "Nessuna sessione nuova" else "$added sessioni nuove")
                    if (failed > 0) append(" · $failed non ancora arrivate, riprova tra poco")
                    if (watches.isEmpty()) append(". Controlla il Bluetooth e l'app dell'orologio (OHealth o Galaxy Wearable)")
                }
            }.getOrElse { "Sincronizzazione non riuscita: servizi Google Play non disponibili" }
            syncStatus.value = msg
            syncing.value = false
        }
    }

    /** Invia all'orologio profilo e opzioni: l'orologio li legge all'avvio della sessione successiva. */
    private fun push(path: String, json: String) {
        scope.launch {
            runCatching {
                val req = PutDataMapRequest.create(path).apply {
                    dataMap.putString("json", json)
                    dataMap.putLong("t", System.currentTimeMillis())
                }.asPutDataRequest().setUrgent()
                Wearable.getDataClient(app).putDataItem(req).await()
            }
        }
    }
}
