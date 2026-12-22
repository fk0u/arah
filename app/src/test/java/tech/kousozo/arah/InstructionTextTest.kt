package tech.kousozo.arah

import org.junit.Assert.assertEquals
import org.junit.Test
import tech.kousozo.arah.core.LatLon
import tech.kousozo.arah.domain.AnnounceStage
import tech.kousozo.arah.domain.InstructionText
import tech.kousozo.arah.domain.Maneuver
import tech.kousozo.arah.domain.ManeuverKind
import tech.kousozo.arah.domain.Route
import tech.kousozo.arah.domain.TravelMode

class InstructionTextTest {
    @Test
    fun formatsDistancesForSmallScreens() {
        assertEquals("10 m", InstructionText.formatDistance(4.0))
        assertEquals("40 m", InstructionText.formatDistance(37.0))
        assertEquals("200 m", InstructionText.formatDistance(220.0))
        assertEquals("1,0 km", InstructionText.formatDistance(990.0))
        assertEquals("1,2 km", InstructionText.formatDistance(1234.0))
        assertEquals("15 km", InstructionText.formatDistance(15_400.0))
    }

    @Test
    fun formatsDurations() {
        assertEquals("1 mnt", InstructionText.formatDuration(10.0))
        assertEquals("12 mnt", InstructionText.formatDuration(700.0))
        assertEquals("1 j 5 mnt", InstructionText.formatDuration(3900.0))
        assertEquals("2 j", InstructionText.formatDuration(7200.0))
    }

    @Test
    fun abbreviatesStreetNames() {
        assertEquals("Jl. Juanda", InstructionText.abbreviateStreet("Jalan  Juanda"))
        assertEquals("Jl. Pahlawan", InstructionText.abbreviateStreet("Jln. Pahlawan"))
        assertEquals("Gang Mawar", InstructionText.abbreviateStreet("Gang Mawar"))
    }

    @Test
    fun buildsWatchLines() {
        val route = Route(
            points = listOf(LatLon(0.0, 0.0), LatLon(0.0, 0.001), LatLon(0.001, 0.001), LatLon(0.001, 0.002)),
            maneuvers = listOf(
                Maneuver(ManeuverKind.DEPART, "Jalan Juanda", 0),
                Maneuver(ManeuverKind.LEFT, "Jalan Pahlawan", 1),
                Maneuver(ManeuverKind.RIGHT, null, 2),
                Maneuver(ManeuverKind.ARRIVE, null, 3),
            ),
            totalSeconds = 60.0,
            mode = TravelMode.MOTORCYCLE,
        )
        val early = InstructionText.announce(route, 1, AnnounceStage.EARLY, 230.0, followingIndex = 2, arrows = true)
        assertEquals("← Belok kiri · 250 m", early.title)
        assertEquals("Jl. Pahlawan · Lalu belok kanan", early.body)

        val now = InstructionText.announce(route, 2, AnnounceStage.NOW, 20.0, followingIndex = null, arrows = false)
        assertEquals("Belok kanan · sekarang", now.title)
        assertEquals("Ikuti rute", now.body)

        val roundabout = Maneuver(ManeuverKind.ROUNDABOUT_ENTER, null, 0, roundaboutExit = 2)
        assertEquals("Bundaran, keluar ke-2", InstructionText.action(roundabout))
    }
}
