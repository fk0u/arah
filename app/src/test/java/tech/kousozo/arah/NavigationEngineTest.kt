package tech.kousozo.arah

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tech.kousozo.arah.core.LatLon
import tech.kousozo.arah.domain.AnnounceStage
import tech.kousozo.arah.domain.Fix
import tech.kousozo.arah.domain.Maneuver
import tech.kousozo.arah.domain.ManeuverKind
import tech.kousozo.arah.domain.NavEvent
import tech.kousozo.arah.domain.NavigationEngine
import tech.kousozo.arah.domain.Route
import tech.kousozo.arah.domain.TravelMode

/**
 * Rute uji: ke timur ~1112 m di ekuator, belok kiri (utara) ~1112 m.
 * Ambang motor: early 250 m, now 45 m, keluar rute 45 m, tiba 25 m.
 */
class NavigationEngineTest {

    private fun route() = Route(
        points = listOf(LatLon(0.0, 0.0), LatLon(0.0, 0.01), LatLon(0.01, 0.01)),
        maneuvers = listOf(
            Maneuver(ManeuverKind.DEPART, "Jalan A", 0),
            Maneuver(ManeuverKind.LEFT, "Jalan B", 1),
            Maneuver(ManeuverKind.ARRIVE, null, 2),
        ),
        totalSeconds = 300.0,
        mode = TravelMode.MOTORCYCLE,
    )

    private var t = 0L
    private fun fix(lat: Double, lon: Double, accuracy: Double = 5.0) =
        Fix(LatLon(lat, lon), accuracy, speedMps = null, timeMillis = t++)

    @Test
    fun announcesEarlyThenNowOnceThenArrives() {
        val engine = NavigationEngine(route())

        val first = engine.update(fix(0.0, 0.0))
        assertEquals(listOf<NavEvent>(NavEvent.Started(1, first.snapshot.distanceToNextMeters)), first.events)
        assertEquals(1111.95, first.snapshot.distanceToNextMeters!!, 1.0)

        assertTrue(engine.update(fix(0.0, 0.004)).events.isEmpty())
        assertTrue(engine.update(fix(0.0, 0.0075)).events.isEmpty()) // sisa ~278 m

        val early = engine.update(fix(0.0, 0.008)).events.single() as NavEvent.Announce // sisa ~222 m
        assertEquals(1, early.maneuverIndex)
        assertEquals(AnnounceStage.EARLY, early.stage)

        assertTrue(engine.update(fix(0.0, 0.0085)).events.isEmpty()) // early tidak diulang

        val now = engine.update(fix(0.0, 0.0097)).events.single() as NavEvent.Announce // sisa ~33 m
        assertEquals(AnnounceStage.NOW, now.stage)
        assertTrue(engine.update(fix(0.0, 0.0099)).events.isEmpty()) // now tidak diulang

        val afterTurn = engine.update(fix(0.005, 0.01))
        assertTrue(afterTurn.events.isEmpty())
        assertEquals(null, afterTurn.snapshot.nextManeuverIndex)
        assertEquals(556.0, afterTurn.snapshot.remainingMeters, 2.0)

        assertEquals(listOf<NavEvent>(NavEvent.Arrived), engine.update(fix(0.0099, 0.01)).events)
        assertTrue(engine.update(fix(0.01, 0.01)).events.isEmpty())
    }

    @Test
    fun skipsEarlyWhenFirstFixIsAlreadyClose() {
        val engine = NavigationEngine(route())
        val events = engine.update(fix(0.0, 0.0097)).events
        assertEquals(2, events.size)
        assertTrue(events[0] is NavEvent.Started)
        assertEquals(AnnounceStage.NOW, (events[1] as NavEvent.Announce).stage)
    }

    @Test
    fun reportsOffRouteAfterThreeReliableFixes() {
        val engine = NavigationEngine(route())
        engine.update(fix(0.0, 0.001))
        assertTrue(engine.update(fix(0.001, 0.003)).events.none { it is NavEvent.OffRoute })
        assertTrue(engine.update(fix(0.001, 0.0031)).events.none { it is NavEvent.OffRoute })
        val third = engine.update(fix(0.001, 0.0032))
        assertTrue(third.events.contains(NavEvent.OffRoute))
        assertTrue(third.snapshot.isOffRoute)
        // Kembali ke rute: status keluar rute hilang.
        assertTrue(!engine.update(fix(0.0, 0.0035)).snapshot.isOffRoute)
    }

    @Test
    fun ignoresInaccurateFixesForOffRoute() {
        val engine = NavigationEngine(route())
        engine.update(fix(0.0, 0.001))
        repeat(5) { assertTrue(engine.update(fix(0.001, 0.003, accuracy = 80.0)).events.none { it is NavEvent.OffRoute }) }
    }
}
