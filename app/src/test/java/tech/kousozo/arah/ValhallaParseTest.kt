package tech.kousozo.arah

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tech.kousozo.arah.core.ApiResult
import tech.kousozo.arah.data.ValhallaRouter
import tech.kousozo.arah.domain.ManeuverKind
import tech.kousozo.arah.domain.TravelMode

class ValhallaParseTest {
    private val router = ValhallaRouter()

    @Test
    fun parsesTripIntoRoute() {
        val body = """
            {"trip":{"legs":[{"maneuvers":[
              {"type":1,"instruction":"Drive east on Jalan Juanda.","street_names":["Jalan Juanda"],"begin_shape_index":0,"end_shape_index":1,"length":0.33,"time":40},
              {"type":15,"instruction":"Turn left onto Jalan Pahlawan.","street_names":["Jalan Pahlawan"],"begin_shape_index":1,"end_shape_index":2,"length":0.22,"time":30},
              {"type":4,"instruction":"You have arrived.","begin_shape_index":2,"end_shape_index":2}
            ],"shape":"~po]_rgm~E?ozD_|B?","summary":{"time":70,"length":0.55}}],
            "summary":{"time":70,"length":0.55},"status":0,"units":"kilometers","extra_field":true}}
        """.trimIndent()
        val result = router.parse(200, body, TravelMode.MOTORCYCLE)
        assertTrue(result is ApiResult.Ok)
        val route = (result as ApiResult.Ok).value
        assertEquals(3, route.points.size)
        assertEquals(listOf(ManeuverKind.DEPART, ManeuverKind.LEFT, ManeuverKind.ARRIVE), route.maneuvers.map { it.kind })
        assertEquals("Jalan Pahlawan", route.maneuvers[1].streetName)
        assertEquals(333.6, route.maneuverDistance(1), 1.0)
        assertEquals(556.0, route.totalMeters, 1.5)
        assertEquals(70.0, route.totalSeconds, 0.0)
    }

    @Test
    fun mapsNoRouteError() {
        val body = """{"error_code":442,"error":"No path could be found for input","status_code":400,"status":"Bad Request"}"""
        val result = router.parse(400, body, TravelMode.AUTO)
        assertEquals(ApiResult.Err("Rute tidak ditemukan untuk mode ini"), result)
    }
}
