package tech.kousozo.arah.domain

import tech.kousozo.arah.core.Geo
import tech.kousozo.arah.core.LatLon
import kotlin.math.max
import kotlin.math.min

/** Satu bacaan GPS. */
data class Fix(
    val position: LatLon,
    val accuracyMeters: Double,
    val speedMps: Double?,
    val timeMillis: Long,
)

enum class AnnounceStage {
    /** Peringatan awal, misal "Belok kiri · 250 m". */
    EARLY,

    /** Saatnya belok. */
    NOW,
}

sealed interface NavEvent {
    /** Bacaan GPS pertama untuk rute ini sudah diproses. */
    data class Started(val nextManeuverIndex: Int?, val distanceToNextMeters: Double?) : NavEvent

    data class Announce(
        val maneuverIndex: Int,
        val stage: AnnounceStage,
        val distanceMeters: Double,
        /** Manuver berikutnya kalau jaraknya dekat, untuk teks "lalu belok kanan". */
        val followingIndex: Int?,
    ) : NavEvent

    /** Pengguna keluar rute. Dikirim ulang berkala selama masih di luar rute. */
    data object OffRoute : NavEvent

    data object Arrived : NavEvent
}

data class NavSnapshot(
    val progressMeters: Double,
    val remainingMeters: Double,
    val remainingSeconds: Double,
    val nextManeuverIndex: Int?,
    val distanceToNextMeters: Double?,
    val offRouteMeters: Double,
    val isOffRoute: Boolean,
    val arrived: Boolean,
)

/**
 * Ambang jarak per mode. Ambang "early" dan "now" juga diskalakan dengan kecepatan
 * (detik x m/s) supaya di kecepatan tinggi peringatan datang cukup awal.
 */
data class NavThresholds(
    val earlyMeters: Double,
    val earlySeconds: Double,
    val nowMeters: Double,
    val nowSeconds: Double,
    val offRouteMeters: Double,
    val arrivalMeters: Double,
    val earlyEnabled: Boolean = true,
) {
    companion object {
        fun forMode(mode: TravelMode, earlyEnabled: Boolean = true): NavThresholds = when (mode) {
            TravelMode.MOTORCYCLE -> NavThresholds(250.0, 18.0, 45.0, 4.0, 45.0, 25.0, earlyEnabled)
            TravelMode.AUTO -> NavThresholds(350.0, 20.0, 60.0, 5.0, 55.0, 30.0, earlyEnabled)
            TravelMode.BICYCLE -> NavThresholds(120.0, 20.0, 25.0, 5.0, 35.0, 20.0, earlyEnabled)
            TravelMode.PEDESTRIAN -> NavThresholds(60.0, 30.0, 15.0, 8.0, 30.0, 15.0, earlyEnabled)
        }
    }
}

/**
 * Mesin navigasi murni (tanpa Android API), jadi bisa di-unit-test.
 * Tidak thread-safe: panggil [update] dari satu thread.
 */
class NavigationEngine(
    val route: Route,
    val thresholds: NavThresholds = NavThresholds.forMode(route.mode),
) {
    data class Update(val snapshot: NavSnapshot, val events: List<NavEvent>)

    private data class Match(val segment: Int, val along: Double, val offset: Double)

    private val lastSegment = route.points.size - 2
    private val announceable: IntArray =
        route.maneuvers.indices.filter { route.maneuvers[it].kind.announced }.toIntArray()
    private val announcedStage = HashMap<Int, AnnounceStage>()

    private var segmentIndex = 0
    private var progressMeters = 0.0
    private var offRouteStreak = 0
    private var started = false
    private var arrived = false

    fun update(fix: Fix): Update {
        val events = ArrayList<NavEvent>(2)
        if (arrived) return Update(snapshot(null, null, 0.0, offRoute = false), events)

        val match = snap(fix.position)
        segmentIndex = match.segment
        progressMeters = match.along

        val offLimit = max(thresholds.offRouteMeters, fix.accuracyMeters * 1.5)
        val reliable = fix.accuracyMeters <= MAX_RELIABLE_ACCURACY_M
        if (match.offset <= offLimit) {
            offRouteStreak = 0
        } else if (reliable) {
            offRouteStreak++
        }
        val offRoute = offRouteStreak >= OFF_ROUTE_FIXES
        if (offRoute && (offRouteStreak - OFF_ROUTE_FIXES) % OFF_ROUTE_REPEAT_FIXES == 0) {
            events += NavEvent.OffRoute
        }

        val remaining = (route.totalMeters - progressMeters).coerceAtLeast(0.0)
        val toDestination = Geo.distanceMeters(fix.position, route.destination)
        val nearEnd = !offRoute && remaining <= thresholds.arrivalMeters &&
            match.offset <= thresholds.offRouteMeters
        if (toDestination <= thresholds.arrivalMeters || nearEnd) {
            arrived = true
            events += NavEvent.Arrived
            return Update(snapshot(null, null, match.offset, offRoute = false), events)
        }

        val nextIndex = nextManeuverIndex()
        val distanceToNext = nextIndex?.let { route.maneuverDistance(it) - progressMeters }
        if (!started) {
            started = true
            events += NavEvent.Started(nextIndex, distanceToNext)
        }
        if (!offRoute && nextIndex != null && distanceToNext != null) {
            announce(nextIndex, distanceToNext, fix.speedMps)?.let { events += it }
        }
        return Update(snapshot(nextIndex, distanceToNext, match.offset, offRoute), events)
    }

    /** Ambang "sekarang" yang dipakai untuk kecepatan [speedMps]. */
    fun nowThresholdMeters(speedMps: Double?): Double =
        max(thresholds.nowMeters, safeSpeed(speedMps) * thresholds.nowSeconds)

    private fun announce(index: Int, distance: Double, speedMps: Double?): NavEvent.Announce? {
        val v = safeSpeed(speedMps)
        val nowAt = max(thresholds.nowMeters, v * thresholds.nowSeconds)
        val earlyAt = max(thresholds.earlyMeters, v * thresholds.earlySeconds)
        val done = announcedStage[index]
        val stage = when {
            distance <= nowAt -> if (done == AnnounceStage.NOW) null else AnnounceStage.NOW
            thresholds.earlyEnabled && done == null && distance <= earlyAt &&
                distance - nowAt >= MIN_EARLY_GAP_M -> AnnounceStage.EARLY
            else -> null
        } ?: return null
        announcedStage[index] = stage
        return NavEvent.Announce(index, stage, distance, followingIndex(index, earlyAt))
    }

    private fun followingIndex(index: Int, window: Double): Int? {
        val pos = announceable.indexOf(index)
        if (pos < 0 || pos + 1 >= announceable.size) return null
        val next = announceable[pos + 1]
        val gap = route.maneuverDistance(next) - route.maneuverDistance(index)
        return if (gap <= max(window, FOLLOW_MIN_M)) next else null
    }

    private fun nextManeuverIndex(): Int? {
        for (i in announceable) {
            if (route.maneuverDistance(i) > progressMeters + PASSED_TOLERANCE_M) return i
        }
        return null
    }

    private fun snap(p: LatLon): Match {
        val from = max(0, segmentIndex - BACK_WINDOW)
        val to = min(lastSegment, segmentIndex + FORWARD_WINDOW)
        val local = bestIn(p, from, to)
        if (local.offset <= GLOBAL_SEARCH_OFFSET_M || (from == 0 && to == lastSegment)) return local
        val global = bestIn(p, 0, lastSegment)
        return if (global.offset < local.offset) global else local
    }

    private fun bestIn(p: LatLon, from: Int, to: Int): Match {
        var best = Match(from, route.cumulative[from], Double.MAX_VALUE)
        for (i in from..to) {
            val proj = Geo.projectOntoSegment(p, route.points[i], route.points[i + 1])
            if (proj.distanceMeters < best.offset) {
                val segLen = route.cumulative[i + 1] - route.cumulative[i]
                best = Match(i, route.cumulative[i] + proj.fraction * segLen, proj.distanceMeters)
            }
        }
        return best
    }

    private fun snapshot(
        nextIndex: Int?,
        distanceToNext: Double?,
        offset: Double,
        offRoute: Boolean,
    ): NavSnapshot {
        val remaining = if (arrived) 0.0 else (route.totalMeters - progressMeters).coerceAtLeast(0.0)
        val remainingSeconds = if (route.totalMeters > 0) route.totalSeconds * remaining / route.totalMeters else 0.0
        return NavSnapshot(
            progressMeters = progressMeters,
            remainingMeters = remaining,
            remainingSeconds = remainingSeconds,
            nextManeuverIndex = nextIndex,
            distanceToNextMeters = distanceToNext,
            offRouteMeters = offset,
            isOffRoute = offRoute,
            arrived = arrived,
        )
    }

    private fun safeSpeed(speedMps: Double?): Double =
        speedMps?.takeIf { it.isFinite() && it > 0 } ?: 0.0

    private companion object {
        const val MAX_RELIABLE_ACCURACY_M = 50.0
        const val OFF_ROUTE_FIXES = 3
        const val OFF_ROUTE_REPEAT_FIXES = 10
        const val PASSED_TOLERANCE_M = 5.0
        const val MIN_EARLY_GAP_M = 40.0
        const val FOLLOW_MIN_M = 150.0
        const val BACK_WINDOW = 3
        const val FORWARD_WINDOW = 120
        const val GLOBAL_SEARCH_OFFSET_M = 120.0
    }
}
