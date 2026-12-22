package tech.kousozo.arah.nav

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import tech.kousozo.arah.domain.Fix
import tech.kousozo.arah.domain.Route

/** Stub kosong untuk build `release` agar pemutar rute tiruan tidak pernah ikut dirilis. */
object DebugRouteSimulator {
    const val AVAILABLE: Boolean = false

    fun start(
        scope: CoroutineScope,
        route: Route,
        speedMps: Double = 10.0,
        onFix: (Fix) -> Unit,
    ): Job? = null
}
