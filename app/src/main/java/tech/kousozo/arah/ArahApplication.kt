package tech.kousozo.arah

import android.app.Application
import org.maplibre.android.MapLibre
import org.maplibre.android.WellKnownTileServer
import tech.kousozo.arah.notify.Notifier

class ArahApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.createChannels(this)
        val mapboxToken = BuildConfig.MAPBOX_TOKEN
        if (mapboxToken.isNotBlank()) {
            MapLibre.getInstance(this, mapboxToken, WellKnownTileServer.Mapbox)
        } else {
            // Fallback ke OpenFreeMap kalau token Mapbox tidak diisi.
            MapLibre.getInstance(this)
        }
    }
}
