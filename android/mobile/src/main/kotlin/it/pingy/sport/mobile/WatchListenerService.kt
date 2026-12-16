package it.pingy.sport.mobile

import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import it.pingy.sport.core.MatchRecord
import it.pingy.sport.core.PersonalModel
import it.pingy.sport.core.PingyJson

/** Riceve dall'orologio, via Bluetooth, le sessioni salvate, il modello dei colpi e le opzioni cambiate lì. Gira su un thread in background. */
class WatchListenerService : WearableListenerService() {

    override fun onDataChanged(events: DataEventBuffer) {
        Repo.init(this)
        for (e in events) {
            if (e.type != DataEvent.TYPE_CHANGED) continue
            val item = e.dataItem
            val path = item.uri.path ?: continue
            val map = DataMapItem.fromDataItem(item).dataMap
            runCatching {
                when {
                    path.startsWith("/match/") -> {
                        val asset = map.getAsset("json") ?: return@runCatching
                        val fd = Tasks.await(Wearable.getDataClient(this).getFdForAsset(asset))
                        val text = fd.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
                        Repo.save(PingyJson.decodeFromString(MatchRecord.serializer(), text))
                    }
                    path == "/model" -> map.getString("json")?.let { Repo.saveModel(PingyJson.decodeFromString(PersonalModel.serializer(), it)) }
                    path == "/watch/settings" || path == "/watch/profile" -> map.getString("json")?.let { Repo.fromWatch(path, it, map.getLong("t")) }
                }
            }
        }
    }
}
