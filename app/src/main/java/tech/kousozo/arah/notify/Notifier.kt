package tech.kousozo.arah.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.util.Log
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import tech.kousozo.arah.BuildConfig
import tech.kousozo.arah.R
import tech.kousozo.arah.domain.ManeuverKind
import tech.kousozo.arah.ui.MainActivity

/**
 * Semua notifikasi app.
 *
 * Kunci supaya instruksi sampai ke REDMI Watch: Mi Fitness meneruskan notifikasi biasa,
 * tapi sering mengabaikan notifikasi ongoing/foreground (seperti navigasi Google Maps).
 * Jadi tiap instruksi diposting sebagai notifikasi BARU (ID baru, tidak ongoing,
 * tidak local-only, prioritas tinggi + getar), lalu notifikasi instruksi sebelumnya dihapus.
 * Notifikasi foreground service dipisah di channel senyap.
 */
class Notifier(context: Context) {
    private val appContext = context.applicationContext
    private val manager = NotificationManagerCompat.from(appContext)

    fun canPost(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return manager.areNotificationsEnabled()
    }

    /** Posting instruksi sebagai notifikasi baru dengan smallIcon + largeIcon sesuai arah manuver. */
    fun postTurn(title: String, text: String, kind: ManeuverKind? = null): Boolean {
        if (!canPost()) return false
        val id = TURN_ID_BASE + (nextTurnSlot++ % TURN_ID_SLOTS)
        val iconRes = smallIconFor(kind)
        val largeBadge = renderTurnBadge(iconRes, isArrival = kind == ManeuverKind.ARRIVE)
        val notification = NotificationCompat.Builder(appContext, CHANNEL_TURNS)
            .setSmallIcon(iconRes)
            .apply { if (largeBadge != null) setLargeIcon(largeBadge) }
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVibrate(VIBRATION)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setLocalOnly(false)
            .setShowWhen(true)
            .setWhen(System.currentTimeMillis())
            .setTimeoutAfter(TURN_TIMEOUT_MS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppIntent())
            .build()
        return try {
            manager.notify(id, notification)
            val previous = lastTurnId
            if (previous != null && previous != id) manager.cancel(previous)
            lastTurnId = id
            if (BuildConfig.DEBUG) Log.d(LOG_TAG, "postTurn id=$id kind=$kind title=\"$title\" body=\"$text\"")
            true
        } catch (e: SecurityException) {
            if (BuildConfig.DEBUG) Log.w(LOG_TAG, "postTurn SecurityException: ${e.message}")
            false
        }
    }

    @DrawableRes
    private fun smallIconFor(kind: ManeuverKind?): Int = when (kind) {
        ManeuverKind.LEFT, ManeuverKind.SHARP_LEFT, ManeuverKind.EXIT_LEFT, ManeuverKind.RAMP_LEFT ->
            R.drawable.ic_turn_left
        ManeuverKind.RIGHT, ManeuverKind.SHARP_RIGHT, ManeuverKind.EXIT_RIGHT, ManeuverKind.RAMP_RIGHT ->
            R.drawable.ic_turn_right
        ManeuverKind.SLIGHT_LEFT, ManeuverKind.KEEP_LEFT, ManeuverKind.MERGE_LEFT ->
            R.drawable.ic_turn_slight_left
        ManeuverKind.SLIGHT_RIGHT, ManeuverKind.KEEP_RIGHT, ManeuverKind.MERGE_RIGHT ->
            R.drawable.ic_turn_slight_right
        ManeuverKind.UTURN -> R.drawable.ic_turn_uturn
        ManeuverKind.ROUNDABOUT_ENTER -> R.drawable.ic_turn_roundabout
        ManeuverKind.ARRIVE -> R.drawable.ic_turn_arrive
        ManeuverKind.KEEP_STRAIGHT, ManeuverKind.RAMP_STRAIGHT, ManeuverKind.MERGE ->
            R.drawable.ic_turn_straight
        else -> R.drawable.ic_stat_arah
    }

    private fun renderTurnBadge(@DrawableRes iconRes: Int, isArrival: Boolean): Bitmap? {
        val drawable = ContextCompat.getDrawable(appContext, iconRes) ?: return null
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isArrival) 0xFF28A745.toInt() else 0xFF2E8BFF.toInt()
        }
        canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), 34f, 34f, bgPaint)
        val pad = 26
        drawable.setBounds(pad, pad, size - pad, size - pad)
        drawable.draw(canvas)
        return bmp
    }

    fun cancelTurns() {
        lastTurnId?.let { manager.cancel(it) }
        lastTurnId = null
    }

    fun buildOngoing(title: String, text: String, stopIntent: PendingIntent): Notification =
        NotificationCompat.Builder(appContext, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_stat_arah)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setLocalOnly(true)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent())
            .addAction(0, "Hentikan", stopIntent)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

    fun updateOngoing(notification: Notification) {
        if (!canPost()) return
        try {
            manager.notify(ONGOING_ID, notification)
        } catch (_: SecurityException) {
            // Izin dicabut saat navigasi jalan: abaikan, notifikasi foreground tetap ada.
        }
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        appContext,
        0,
        Intent(appContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        private const val LOG_TAG = "Arah"
        const val CHANNEL_TURNS = "arah_turns_v1"
        const val CHANNEL_ONGOING = "arah_ongoing_v1"
        const val ONGOING_ID = 1
        private const val TURN_ID_BASE = 1000
        private const val TURN_ID_SLOTS = 500
        private const val TURN_TIMEOUT_MS = 120_000L
        private val VIBRATION = longArrayOf(0, 300, 150, 300)

        // Disimpan di level proses supaya instance Notifier berbeda (service, layar setup) tidak bentrok ID.
        @Volatile private var nextTurnSlot = 0
        @Volatile private var lastTurnId: Int? = null

        fun createChannels(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val turns = NotificationChannel(CHANNEL_TURNS, "Instruksi belokan", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Tiap belokan dikirim sebagai notifikasi baru supaya diteruskan ke jam"
                enableVibration(true)
                vibrationPattern = VIBRATION
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            val ongoing = NotificationChannel(CHANNEL_ONGOING, "Navigasi berjalan", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Notifikasi tetap selama navigasi aktif"
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            nm.createNotificationChannels(listOf(turns, ongoing))
        }
    }
}
