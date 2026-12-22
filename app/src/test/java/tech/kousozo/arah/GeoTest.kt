package tech.kousozo.arah

import org.junit.Assert.assertEquals
import org.junit.Test
import tech.kousozo.arah.core.Geo
import tech.kousozo.arah.core.LatLon

class GeoTest {
    @Test
    fun distanceOfOneHundredthDegreeAtEquator() {
        val d = Geo.distanceMeters(LatLon(0.0, 0.0), LatLon(0.0, 0.01))
        assertEquals(1111.95, d, 0.5)
    }

    @Test
    fun projectionClampsToSegmentEnds() {
        val a = LatLon(0.0, 0.0)
        val b = LatLon(0.0, 0.01)
        val before = Geo.projectOntoSegment(LatLon(0.0, -0.001), a, b)
        assertEquals(0.0, before.fraction, 1e-9)
        assertEquals(111.2, before.distanceMeters, 0.5)
        val mid = Geo.projectOntoSegment(LatLon(0.001, 0.005), a, b)
        assertEquals(0.5, mid.fraction, 1e-6)
        assertEquals(111.2, mid.distanceMeters, 0.5)
    }
}
