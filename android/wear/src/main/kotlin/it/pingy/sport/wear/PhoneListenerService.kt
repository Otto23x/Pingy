package it.pingy.sport.wear

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService

/** Riceve subito, anche ad app chiusa, profilo e opzioni cambiati sul telefono. */
class PhoneListenerService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        Session.init(this)
        for (e in events) {
            if (e.type != DataEvent.TYPE_CHANGED) continue
            val path = e.dataItem.uri.path ?: continue
            if (path != "/profile" && path != "/settings") continue
            val map = DataMapItem.fromDataItem(e.dataItem).dataMap
            map.getString("json")?.let { Session.fromPhone(path, it, map.getLong("t")) }
        }
    }
}
