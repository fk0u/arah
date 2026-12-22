package tech.kousozo.arah

import org.junit.Assert.assertEquals
import org.junit.Test
import tech.kousozo.arah.core.LatLon
import tech.kousozo.arah.core.Polyline

class PolylineTest {
    @Test
    fun decodesGoogleReferenceExample() {
        val points = Polyline.decode("_p~iF~ps|U_ulLnnqC_mqNvxq`@", precision = 5)
        assertEquals(listOf(LatLon(38.5, -120.2), LatLon(40.7, -120.95), LatLon(43.252, -126.453)), points)
    }

    @Test
    fun roundTripsPrecisionSix() {
        val original = listOf(LatLon(-0.5, 117.15), LatLon(-0.5, 117.153), LatLon(-0.498, 117.153))
        val encoded = Polyline.encode(original)
        assertEquals("~po]_rgm~E?ozD_|B?", encoded)
        assertEquals(original, Polyline.decode(encoded))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsTruncatedInput() {
        Polyline.decode("_p~iF~ps|U_")
    }
}
