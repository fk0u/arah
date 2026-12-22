package tech.kousozo.arah.nav

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import tech.kousozo.arah.BuildConfig
import tech.kousozo.arah.core.ApiResult
import tech.kousozo.arah.core.LatLon
import tech.kousozo.arah.core.SimpleLocationListener
import tech.kousozo.arah.data.ValhallaRouter
import tech.kousozo.arah.domain.AnnounceStage
import tech.kousozo.arah.domain.Fix
import tech.kousozo.arah.domain.InstructionText
import tech.kousozo.arah.domain.ManeuverKind
import tech.kousozo.arah.domain.NavEvent
import tech.kousozo.arah.domain.NavSnapshot
import tech.kousozo.arah.domain.NavThresholds
import tech.kousozo.arah.domain.NavigationEngine
import tech.kousozo.arah.notify.Notifier
import tech.kousozo.arah.settings.AppSettings

/**
 * Foreground service (tipe location) yang membaca GPS, menjalankan [NavigationEngine],
 * dan mengirim instruksi belokan lewat [Notifier] supaya diteruskan Mi Fitness ke jam.
 */
class NavigationService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val router = ValhallaRouter()
    private lateinit var notifier: Notifier
    private lateinit var settings: AppSettings
    private lateinit var mediaHud: WatchMediaHud
    private val locationListener = SimpleLocationListener(::onLocation)

    private var planned: PlannedRoute? = null
    private var engine: NavigationEngine? = null
    private var engineIsReroute = false
    private var lastFix: Fix? = null
    private var lastSnapshot: NavSnapshot? = null
    private var currentLine: InstructionText.Line? = null
    private var listening = false
    private var rerouteJob: Job? = null
    private var simulationJob: Job? = null
    private var lastRerouteAt = 0L
    private var lastOngoingAt = 0L
    private var lastOngoingTitle: String? = null
    private var lastTurnPostAt = 0L
    private var lastLiveDistMeters = -1.0
    private var status: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        notifier = Notifier(this)
        settings = AppSettings(this)
        mediaHud = WatchMediaHud(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                notifier.cancelTurns()
                finish(null)
            }
            ACTION_START -> start()
            ACTION_TOGGLE_SIMULATION -> toggleSimulation()
            ACTION_MEDIA_KEY -> {
                val code = intent.getIntExtra(EXTRA_MEDIA_KEY, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                mediaHud.forwardMediaKey(code)
            }
            else -> finish(null) // Dimulai ulang sistem tanpa intent: tidak ada rute, berhenti saja.
        }
        return START_NOT_STICKY
    }

    private fun start() {
        val plan = NavSession.planned
        // startForeground wajib dipanggil dulu: service ini dimulai lewat startForegroundService,
        // dan berhenti sebelum startForeground bikin app crash di Android 8+.
        try {
            ServiceCompat.startForeground(
                this,
                Notifier.ONGOING_ID,
                ongoing("Menunggu GPS…", plan?.destination?.name ?: "Arah"),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0,
            )
        } catch (e: RuntimeException) {
            // SecurityException (izin lokasi belum ada) / ForegroundServiceStartNotAllowedException (Android 12+).
            finish("Navigasi tidak bisa dimulai: ${e.message ?: "foreground service ditolak"}")
            return
        }
        if (plan == null) {
            finish("Tidak ada rute untuk dinavigasikan")
            return
        }
        if (!hasLocationPermission()) {
            finish("Izin lokasi dibutuhkan untuk navigasi")
            return
        }
        rerouteJob?.cancel()
        simulationJob?.cancel()
        simulationJob = null
        planned = plan
        engine = newEngine(plan, reroute = false)
        lastSnapshot = null
        currentLine = null
        lastTurnPostAt = 0L
        lastLiveDistMeters = -1.0
        status = null
        if (settings.watchMediaHud) {
            mediaHud.start()
            mediaHud.update(
                title = "Menunggu GPS…",
                subtitle = plan.destination.name,
                album = plan.destination.name,
                progressFraction = 0f,
            )
        } else {
            mediaHud.stop()
        }
        publishActive(waitingForGps = true)
        startLocationUpdates()
    }

    private fun newEngine(plan: PlannedRoute, reroute: Boolean): NavigationEngine {
        engineIsReroute = reroute
        return NavigationEngine(plan.route, NavThresholds.forMode(plan.route.mode, settings.earlyAlerts))
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        if (listening) return
        val lm = getSystemService(LocationManager::class.java)
        if (lm == null) {
            finish("Layanan lokasi tidak tersedia")
            return
        }
        val provider = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                lm.allProviders.contains(LocationManager.FUSED_PROVIDER) &&
                lm.isProviderEnabled(LocationManager.FUSED_PROVIDER) -> LocationManager.FUSED_PROVIDER
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            else -> null
        }
        if (provider == null) {
            finish("GPS mati. Nyalakan lokasi di HP lalu mulai lagi")
            return
        }
        try {
            lm.requestLocationUpdates(provider, LOCATION_INTERVAL_MS, 0f, locationListener, Looper.getMainLooper())
            listening = true
            if (BuildConfig.DEBUG) Log.d(LOG_TAG, "location updates started provider=$provider interval=${LOCATION_INTERVAL_MS}ms")
        } catch (e: SecurityException) {
            finish("Izin lokasi dicabut")
        } catch (e: IllegalArgumentException) {
            finish("Provider lokasi tidak tersedia")
        }
    }

    private fun stopLocationUpdates() {
        if (!listening) return
        getSystemService(LocationManager::class.java)?.removeUpdates(locationListener)
        listening = false
    }

    private fun onLocation(location: Location) {
        if (simulationJob?.isActive == true) return
        val accuracy = if (location.hasAccuracy()) location.accuracy.toDouble() else UNKNOWN_ACCURACY_M
        val position = try {
            LatLon(location.latitude, location.longitude)
        } catch (e: IllegalArgumentException) {
            return
        }
        val fix = Fix(
            position = position,
            accuracyMeters = accuracy,
            speedMps = if (location.hasSpeed()) location.speed.toDouble() else null,
            timeMillis = location.time,
        )
        processFix(fix, fromMock = false)
    }

    private fun processFix(fix: Fix, fromMock: Boolean) {
        val eng = engine ?: return
        if (BuildConfig.DEBUG) {
            Log.d(
                LOG_TAG,
                "fix lat=${"%.5f".format(fix.position.lat)} lon=${"%.5f".format(fix.position.lon)} " +
                    "acc=${fix.accuracyMeters.toInt()}m spd=${fix.speedMps?.let { "%.1f".format(it) } ?: "-"} mock=$fromMock",
            )
        }
        lastFix = fix
        if (fix.accuracyMeters > MAX_USABLE_ACCURACY_M) {
            status = "Sinyal GPS lemah (±${fix.accuracyMeters.toInt()} m)"
            publishActive(waitingForGps = true)
            return
        }
        status = null
        val update = eng.update(fix)
        lastSnapshot = update.snapshot
        currentLine = liveLine(eng, update.snapshot, fix.speedMps)
        for (event in update.events) handle(eng, event)
        if (engine === eng) {
            maybePostLivePulse(eng, update.snapshot)
            refreshMediaHud(eng, update.snapshot)
            publishActive(waitingForGps = false)
            refreshOngoing()
        }
    }

    private fun toggleSimulation() {
        if (!DebugRouteSimulator.AVAILABLE) return
        val plan = planned ?: return
        if (simulationJob?.isActive == true) {
            simulationJob?.cancel()
            simulationJob = null
            if (BuildConfig.DEBUG) Log.d(LOG_TAG, "mock simulation stopped")
            startLocationUpdates()
            publishActive(waitingForGps = false)
        } else {
            stopLocationUpdates()
            engine = newEngine(plan, reroute = false)
            lastSnapshot = null
            currentLine = null
            status = null
            if (BuildConfig.DEBUG) Log.d(LOG_TAG, "mock simulation started (${plan.route.totalMeters.toInt()}m @ 10 m/s)")
            simulationJob = DebugRouteSimulator.start(scope, plan.route, speedMps = 10.0) { fix ->
                processFix(fix, fromMock = true)
            }
            publishActive(waitingForGps = false)
        }
    }

    private fun handle(eng: NavigationEngine, event: NavEvent) {
        val plan = planned ?: return
        when (event) {
            is NavEvent.Started -> {
                val line = InstructionText.start(eng.route, event.nextManeuverIndex, event.distanceToNextMeters, engineIsReroute)
                val kind = event.nextManeuverIndex?.let { eng.route.maneuvers.getOrNull(it)?.kind }
                postToWatch(line.title, enrichBody(eng.route, line.body, lastSnapshot), kind)
            }
            is NavEvent.Announce -> {
                val line = InstructionText.announce(
                    eng.route, event.maneuverIndex, event.stage, event.distanceMeters, event.followingIndex, settings.arrows,
                )
                val kind = eng.route.maneuvers.getOrNull(event.maneuverIndex)?.kind
                postToWatch(line.title, enrichBody(eng.route, line.body, lastSnapshot), kind)
            }
            NavEvent.OffRoute -> lastFix?.let { reroute(plan, it.position) }
            NavEvent.Arrived -> {
                val line = InstructionText.arrival(plan.destination.name)
                postToWatch(line.title, line.body, ManeuverKind.ARRIVE)
                finish("Sampai di ${plan.destination.name}")
            }
        }
    }

    private fun postToWatch(title: String, body: String, kind: ManeuverKind? = null) {
        if (notifier.postTurn(title, body, kind)) {
            lastTurnPostAt = SystemClock.elapsedRealtime()
            lastSnapshot?.let { lastLiveDistMeters = it.remainingMeters }
        }
    }

    /**
     * Mode opsional "Update Berkala" di jalan lurus panjang (> 400 m ke belokan berikutnya):
     * kirim status singkat tiap >= 400 m dan minimal jeda 30 detik agar jam terasa lebih real-time.
     */
    private fun maybePostLivePulse(eng: NavigationEngine, snapshot: NavSnapshot) {
        if (!settings.liveUpdates || snapshot.isOffRoute) return
        val distToNext = snapshot.distanceToNextMeters ?: return
        if (distToNext < LIVE_MIN_NEXT_TURN_M) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastTurnPostAt < LIVE_MIN_INTERVAL_MS) return
        if (lastLiveDistMeters >= 0.0 && lastLiveDistMeters - snapshot.remainingMeters < LIVE_STEP_M) return
        val line = currentLine ?: return
        val title = if (settings.arrows) "↑ Lurus · ${InstructionText.formatDistance(distToNext)}" else "Lurus · ${InstructionText.formatDistance(distToNext)}"
        postToWatch(title, enrichBody(eng.route, "Lalu: ${line.title}", snapshot), ManeuverKind.KEEP_STRAIGHT)
    }

    private fun enrichBody(route: tech.kousozo.arah.domain.Route, baseBody: String, snapshot: NavSnapshot?): String {
        if (!settings.watchHud || snapshot == null || route.totalMeters <= 0.0) return baseBody
        val pct = (((route.totalMeters - snapshot.remainingMeters) / route.totalMeters) * 100.0)
            .toInt()
            .coerceIn(0, 100)
        val filled = ((pct / 100.0) * 8).toInt().coerceIn(0, 8)
        val bar = "=".repeat(filled) + "-".repeat(8 - filled)
        val rem = InstructionText.formatDistance(snapshot.remainingMeters)
        val eta = InstructionText.formatDuration(snapshot.remainingSeconds)
        return "$baseBody\n[$bar] $pct% · $rem · $eta"
    }

    private fun reroute(plan: PlannedRoute, from: LatLon) {
        if (rerouteJob?.isActive == true) return
        val now = SystemClock.elapsedRealtime()
        if (lastRerouteAt != 0L && now - lastRerouteAt < REROUTE_MIN_INTERVAL_MS) return
        lastRerouteAt = now
        rerouteJob = scope.launch {
            publishActive(waitingForGps = false, rerouting = true)
            when (val result = router.route(from, plan.destination.position, plan.route.mode)) {
                is ApiResult.Ok -> {
                    val updated = plan.copy(route = result.value)
                    planned = updated
                    NavSession.planned = updated
                    engine = newEngine(updated, reroute = true)
                    lastSnapshot = null
                    status = null
                    // Fix terakhir langsung diproses supaya notifikasi "Rute baru" tidak menunggu GPS berikutnya.
                    lastFix?.let { fix ->
                        val eng = engine ?: return@let
                        val update = eng.update(fix)
                        lastSnapshot = update.snapshot
                        currentLine = liveLine(eng, update.snapshot, fix.speedMps)
                        for (event in update.events) handle(eng, event)
                    }
                }
                is ApiResult.Err -> status = "Gagal hitung ulang rute: ${result.message}"
            }
            if (planned != null) publishActive(waitingForGps = false)
        }
    }

    private fun liveLine(eng: NavigationEngine, snapshot: NavSnapshot, speedMps: Double?): InstructionText.Line? {
        val index = snapshot.nextManeuverIndex ?: return null
        val distance = snapshot.distanceToNextMeters ?: return null
        val stage = if (distance <= eng.nowThresholdMeters(speedMps)) AnnounceStage.NOW else AnnounceStage.EARLY
        return InstructionText.announce(eng.route, index, stage, distance, null, settings.arrows)
    }

    private fun publishActive(waitingForGps: Boolean, rerouting: Boolean = rerouteJob?.isActive == true) {
        val plan = planned ?: return
        NavSession.publish(
            NavUiState.Active(
                route = plan.route,
                destination = plan.destination,
                position = lastFix?.position,
                snapshot = lastSnapshot,
                currentLine = currentLine,
                waitingForGps = waitingForGps,
                rerouting = rerouting,
                status = status,
                simulating = simulationJob?.isActive == true,
            ),
        )
    }

    private fun refreshMediaHud(eng: NavigationEngine, snapshot: NavSnapshot) {
        if (!settings.watchMediaHud) {
            mediaHud.stop()
            return
        }
        val plan = planned ?: return
        mediaHud.start()
        val line = currentLine
        val title = line?.title ?: "Ikuti rute"
        val rem = InstructionText.formatDistance(snapshot.remainingMeters)
        val eta = InstructionText.formatDuration(snapshot.remainingSeconds)
        val road = line?.body?.takeIf { it != "Ikuti rute" }
        val subtitle = listOfNotNull(road, "$rem · $eta").joinToString(" · ")
        val progress = if (eng.route.totalMeters > 0.0) {
            ((eng.route.totalMeters - snapshot.remainingMeters) / eng.route.totalMeters).toFloat()
        } else {
            0f
        }
        mediaHud.update(title = title, subtitle = subtitle, album = plan.destination.name, progressFraction = progress)
    }

    private fun refreshOngoing() {
        val plan = planned ?: return
        val line = currentLine
        val title = line?.title ?: "Ikuti rute ke ${plan.destination.name}"
        val now = SystemClock.elapsedRealtime()
        if (title == lastOngoingTitle && now - lastOngoingAt < ONGOING_REFRESH_MS) return
        lastOngoingAt = now
        lastOngoingTitle = title
        val remaining = lastSnapshot?.let {
            "Sisa ${InstructionText.formatDistance(it.remainingMeters)} · ${InstructionText.formatDuration(it.remainingSeconds)}"
        }
        val text = listOfNotNull(line?.body?.takeIf { it != "Ikuti rute" }, remaining).joinToString(" · ")
        notifier.updateOngoing(ongoing(title, text.ifEmpty { plan.destination.name }))
    }

    private fun ongoing(title: String, text: String): Notification {
        val stop = PendingIntent.getService(
            this,
            REQUEST_STOP,
            Intent(this, NavigationService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return notifier.buildOngoing(title, text, stop)
    }

    private fun finish(message: String?) {
        stopLocationUpdates()
        mediaHud.stop()
        simulationJob?.cancel()
        simulationJob = null
        rerouteJob?.cancel()
        rerouteJob = null
        engine = null
        planned = null
        NavSession.planned = null
        NavSession.publish(if (message != null) NavUiState.Finished(message) else NavUiState.Idle)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    override fun onDestroy() {
        stopLocationUpdates()
        mediaHud.stop()
        scope.cancel()
        if (NavSession.state.value is NavUiState.Active) NavSession.publish(NavUiState.Idle)
        super.onDestroy()
    }

    companion object {
        private const val LOG_TAG = "Arah"
        const val ACTION_START = "tech.kousozo.arah.action.START"
        const val ACTION_STOP = "tech.kousozo.arah.action.STOP"
        const val ACTION_TOGGLE_SIMULATION = "tech.kousozo.arah.action.TOGGLE_SIMULATION"
        const val ACTION_MEDIA_KEY = "tech.kousozo.arah.action.MEDIA_KEY"
        private const val EXTRA_MEDIA_KEY = "media_key"
        private const val REQUEST_STOP = 10
        private const val LOCATION_INTERVAL_MS = 1_000L
        private const val REROUTE_MIN_INTERVAL_MS = 20_000L
        private const val ONGOING_REFRESH_MS = 5_000L
        private const val MAX_USABLE_ACCURACY_M = 100.0
        private const val UNKNOWN_ACCURACY_M = 999.0
        private const val LIVE_MIN_INTERVAL_MS = 30_000L
        private const val LIVE_STEP_M = 400.0
        private const val LIVE_MIN_NEXT_TURN_M = 400.0

        fun start(context: Context, plan: PlannedRoute) {
            NavSession.planned = plan
            ContextCompat.startForegroundService(
                context,
                Intent(context, NavigationService::class.java).setAction(ACTION_START),
            )
        }

        fun stop(context: Context) {
            context.startService(Intent(context, NavigationService::class.java).setAction(ACTION_STOP))
        }

        fun toggleSimulation(context: Context) {
            if (!DebugRouteSimulator.AVAILABLE) return
            context.startService(Intent(context, NavigationService::class.java).setAction(ACTION_TOGGLE_SIMULATION))
        }

        fun sendMediaKey(context: Context, keyCode: Int) {
            context.startService(
                Intent(context, NavigationService::class.java)
                    .setAction(ACTION_MEDIA_KEY)
                    .putExtra(EXTRA_MEDIA_KEY, keyCode),
            )
        }
    }
}
