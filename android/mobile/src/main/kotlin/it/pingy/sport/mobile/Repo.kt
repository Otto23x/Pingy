package it.pingy.sport.mobile

import android.content.Context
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
