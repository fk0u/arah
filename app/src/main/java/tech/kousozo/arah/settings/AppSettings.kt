package tech.kousozo.arah.settings

import android.content.Context
import tech.kousozo.arah.domain.TravelMode

class AppSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("arah_settings", Context.MODE_PRIVATE)

    var mode: TravelMode
        get() = prefs.getString(KEY_MODE, null)
            ?.let { name -> TravelMode.entries.firstOrNull { it.name == name } }
            ?: TravelMode.MOTORCYCLE
        set(value) = prefs.edit().putString(KEY_MODE, value.name).apply()

    /** Pakai panah Unicode di judul notifikasi. Matikan kalau font jam menampilkannya sebagai kotak. */
    var arrows: Boolean
        get() = prefs.getBoolean(KEY_ARROWS, true)
        set(value) = prefs.edit().putBoolean(KEY_ARROWS, value).apply()

    /** Kirim peringatan awal sebelum belokan, selain notifikasi "sekarang". */
    var earlyAlerts: Boolean
        get() = prefs.getBoolean(KEY_EARLY, true)
        set(value) = prefs.edit().putBoolean(KEY_EARLY, value).apply()

    /** Tambahkan visualisasi progres bar & sisa jarak/waktu di isi notifikasi jam. */
    var watchHud: Boolean
        get() = prefs.getBoolean(KEY_WATCH_HUD, true)
        set(value) = prefs.edit().putBoolean(KEY_WATCH_HUD, value).apply()

    /** Kirim update status berkala di jalan lurus panjang agar jam terasa lebih real-time. */
    var liveUpdates: Boolean
        get() = prefs.getBoolean(KEY_LIVE_UPDATES, false)
        set(value) = prefs.edit().putBoolean(KEY_LIVE_UPDATES, value).apply()

    /** Sinkronkan HUD navigasi live ke widget Musik bawaan jam (tanpa spam getar). */
    var watchMediaHud: Boolean
        get() = prefs.getBoolean(KEY_WATCH_MEDIA_HUD, true)
        set(value) = prefs.edit().putBoolean(KEY_WATCH_MEDIA_HUD, value).apply()

    private companion object {
        const val KEY_MODE = "mode"
        const val KEY_ARROWS = "arrows"
        const val KEY_EARLY = "early_alerts"
        const val KEY_WATCH_HUD = "watch_hud"
        const val KEY_LIVE_UPDATES = "live_updates"
        const val KEY_WATCH_MEDIA_HUD = "watch_media_hud"
    }
}
