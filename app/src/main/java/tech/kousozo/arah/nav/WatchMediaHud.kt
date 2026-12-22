package tech.kousozo.arah.nav

import android.content.Context
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import tech.kousozo.arah.BuildConfig

/**
 * Menampilkan instruksi navigasi secara live di widget Musik bawaan REDMI Watch 6 Active
 * menggunakan Android [MediaSession] — update tiap ~1,5 detik tanpa spam getar.
 *
 * Kontrol musik tetap jalan: tombol Play/Pause/Next/Prev dari jam diteruskan ke pemutar musik
 * (Spotify, YouTube Music, dll.) lewat [AudioManager.dispatchMediaKeyEvent] dengan jeda singkat
 * agar sesi musik asli menerima tombolnya lalu HUD navigasi aktif kembali.
 */
class WatchMediaHud(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var session: MediaSession? = null
    private var lastUpdateAt = 0L
    private var lastTitle: String? = null
    private var lastSubtitle: String? = null
    private var reattachRunnable: Runnable? = null

    fun start() {
        if (session != null) return
        val ms = MediaSession(appContext, SESSION_TAG)
        ms.setCallback(
            object : MediaSession.Callback() {
                override fun onPlay() = forwardMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                override fun onPause() = forwardMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                override fun onSkipToNext() = forwardMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
                override fun onSkipToPrevious() = forwardMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            },
            mainHandler,
        )
        ms.setPlaybackState(buildState(positionMs = 0L))
        ms.isActive = true
        session = ms
        if (BuildConfig.DEBUG) Log.d(LOG_TAG, "WatchMediaHud started")
    }

    fun update(title: String, subtitle: String, album: String, progressFraction: Float) {
        val ms = session ?: return
        val now = SystemClock.elapsedRealtime()
        val sameText = title == lastTitle && subtitle == lastSubtitle
        if (sameText && now - lastUpdateAt < MIN_UPDATE_MS) return
        lastUpdateAt = now
        lastTitle = title
        lastSubtitle = subtitle

        val clamped = progressFraction.coerceIn(0f, 1f)
        val posMs = (clamped * PROGRESS_SCALE_MS).toLong()
        val metadata = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, subtitle)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, album)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, PROGRESS_SCALE_MS)
            .build()
        ms.setMetadata(metadata)
        ms.setPlaybackState(buildState(posMs))
    }

    /** Teruskan tombol kontrol musik ke pemutar musik yang sedang berjalan di HP. */
    fun forwardMediaKey(keyCode: Int) {
        val am = audioManager ?: return
        val ms = session
        reattachRunnable?.let { mainHandler.removeCallbacks(it) }
        // Nonaktifkan sementara agar sistem mengarahkan key event ke pemutar musik (Spotify/YT Music), bukan ke Arah sendiri.
        if (ms != null) ms.isActive = false
        val now = SystemClock.uptimeMillis()
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        if (BuildConfig.DEBUG) Log.d(LOG_TAG, "WatchMediaHud forwarded keyCode=$keyCode")
        if (ms != null) {
            val restore = Runnable {
                if (session === ms) {
                    ms.isActive = true
                    lastUpdateAt = 0L
                }
            }
            reattachRunnable = restore
            mainHandler.postDelayed(restore, REATTACH_DELAY_MS)
        }
    }

    fun stop() {
        reattachRunnable?.let { mainHandler.removeCallbacks(it) }
        reattachRunnable = null
        val ms = session ?: return
        session = null
        lastTitle = null
        lastSubtitle = null
        lastUpdateAt = 0L
        ms.isActive = false
        ms.release()
        if (BuildConfig.DEBUG) Log.d(LOG_TAG, "WatchMediaHud stopped")
    }

    private fun buildState(positionMs: Long): PlaybackState =
        PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY or
                    PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_PLAY_PAUSE or
                    PlaybackState.ACTION_SKIP_TO_NEXT or
                    PlaybackState.ACTION_SKIP_TO_PREVIOUS,
            )
            .setState(PlaybackState.STATE_PLAYING, positionMs, 0f, SystemClock.elapsedRealtime())
            .build()

    private companion object {
        const val LOG_TAG = "Arah"
        const val SESSION_TAG = "ArahWatchHud"
        const val MIN_UPDATE_MS = 1_500L
        const val PROGRESS_SCALE_MS = 100_000L
        const val REATTACH_DELAY_MS = 650L
    }
}
