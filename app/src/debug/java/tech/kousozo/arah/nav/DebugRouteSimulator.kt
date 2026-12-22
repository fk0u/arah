package tech.kousozo.arah.nav

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import tech.kousozo.arah.core.LatLon
import tech.kousozo.arah.domain.Fix
import tech.kousozo.arah.domain.Route

/**
 * Pemutar rute tiruan khusus build `debug` untuk menguji notifikasi EARLY/NOW/Arrived
 * ke jam tanpa harus berkendara. Tidak ikut terkompilasi di build `release`.
 */
object DebugRouteSimulator {
    const val AVAILABLE: Boolean = true
    private const val TICK_MS = 1_000L
    private const val SIM_ACCURACY_M = 5.0

    fun start(
        scope: CoroutineScope,
        route: Route,
        speedMps: Double = 10.0,
        onFix: (Fix) -> Unit,
    ): Job = scope.launch {
        val total = route.totalMeters
        var traveled = 0.0
        while (isActive) {
            val pos = pointAtDistance(route, traveled)
            onFix(
                Fix(
                    position = pos,
                    accuracyMeters = SIM_ACCURACY_M,
                    speedMps = speedMps,
                    timeMillis = System.currentTimeMillis(),
                ),
            )
            if (traveled >= total) break
            delay(TICK_MS)
            traveled = (traveled + speedMps * (TICK_MS / 1_000.0)).coerceAtMost(total)
        }
    }

    private fun pointAtDistance(route: Route, distanceMeters: Double): LatLon {
        val cum = route.cumulative
        val pts = route.points
        if (distanceMeters <= 0.0) return pts.first()
        if (distanceMeters >= cum.last()) return pts.last()
        var seg = 0
        while (seg < cum.size - 2 && cum[seg + 1] < distanceMeters) {
            seg++
        }
        val segLen = cum[seg + 1] - cum[seg]
        if (segLen <= 0.0) return pts[seg + 1]
        val t = ((distanceMeters - cum[seg]) / segLen).coerceIn(0.0, 1.0)
        val a = pts[seg]
        val b = pts[seg + 1]
        return LatLon(
            lat = a.lat + (b.lat - a.lat) * t,
            lon = a.lon + (b.lon - a.lon) * t,
        )
    }
}
