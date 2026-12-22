package tech.kousozo.arah.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import tech.kousozo.arah.core.ApiResult
import tech.kousozo.arah.core.LatLon
import tech.kousozo.arah.core.Polyline
import tech.kousozo.arah.domain.Maneuver
import tech.kousozo.arah.domain.ManeuverKind
import tech.kousozo.arah.domain.Route
import tech.kousozo.arah.domain.TravelMode

/**
 * Routing lewat server Valhalla publik FOSSGIS (data OpenStreetMap).
 * Dipilih karena gratis tanpa key, punya costing `motorcycle` (penting di Indonesia),
 * dan memberi manuver terstruktur. Server ini untuk pemakaian wajar: app hanya minta
 * rute saat pengguna memilih tujuan dan saat keluar rute (dibatasi di service).
 */
class ValhallaRouter(
    private val client: OkHttpClient = Network.client,
    private val baseUrl: String = BASE_URL,
) {
    suspend fun route(from: LatLon, to: LatLon, mode: TravelMode): ApiResult<Route> {
        val request = ValhallaRequest(
            locations = listOf(ValhallaLocation(from.lat, from.lon), ValhallaLocation(to.lat, to.lon)),
            costing = mode.costing,
        )
        val body = ArahJson.json.encodeToString(ValhallaRequest.serializer(), request)
            .toRequestBody(JSON_MEDIA)
        val httpRequest = Request.Builder().url(baseUrl.trimEnd('/') + "/route").post(body).build()
        return execute(client, httpRequest) { code, text -> parse(code, text, mode) }
    }

    internal fun parse(code: Int, body: String, mode: TravelMode): ApiResult<Route> {
        val response = if (body.isBlank()) ValhallaResponse() else ArahJson.json.decodeFromString(ValhallaResponse.serializer(), body)
        if (code !in 200..299 || response.trip == null) {
            return ApiResult.Err(errorMessage(code, response.errorCode, response.error))
        }
        return response.trip.toRoute(mode)
    }

    private fun errorMessage(code: Int, errorCode: Int?, error: String?): String = when (errorCode) {
        442 -> "Rute tidak ditemukan untuk mode ini"
        170, 171 -> "Titik terlalu jauh dari jalan, pilih titik lain"
        154 -> "Jarak terlalu jauh untuk server rute publik"
        else -> "Gagal menghitung rute" + (error?.let { " ($it)" } ?: " (HTTP $code)")
    }

    companion object {
        const val BASE_URL = "https://valhalla1.openstreetmap.de"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}

internal fun ValhallaTrip.toRoute(mode: TravelMode): ApiResult<Route> {
    if (legs.isEmpty()) return ApiResult.Err("Server tidak mengirim rute")
    val points = ArrayList<LatLon>()
    val maneuvers = ArrayList<Maneuver>()
    legs.forEachIndexed { legIndex, leg ->
        val legPoints = Polyline.decode(leg.shape, precision = 6)
        if (legPoints.isEmpty()) return@forEachIndexed
        // Leg berikutnya mulai dari titik akhir leg sebelumnya: buang duplikatnya.
        val offset = if (points.isEmpty()) 0 else points.size - 1
        if (points.isEmpty()) points.addAll(legPoints) else points.addAll(legPoints.subList(1, legPoints.size))
        val isLastLeg = legIndex == legs.size - 1
        leg.maneuvers.forEachIndexed { i, vm ->
            val kind = ValhallaManeuverTypes.toKind(vm.type)
            if (kind == ManeuverKind.ARRIVE && !isLastLeg) return@forEachIndexed
            val street = if (kind == ManeuverKind.ROUNDABOUT_ENTER) {
                leg.maneuvers.getOrNull(i + 1)?.streetNames?.firstOrNull() ?: vm.streetNames?.firstOrNull()
            } else {
                vm.streetNames?.firstOrNull() ?: vm.beginStreetNames?.firstOrNull()
            }
            maneuvers += Maneuver(
                kind = kind,
                streetName = street?.trim()?.takeIf { it.isNotEmpty() },
                shapeIndex = (vm.beginShapeIndex + offset).coerceAtLeast(0),
                roundaboutExit = vm.roundaboutExitCount,
                fallbackInstruction = vm.instruction,
            )
        }
    }
    if (points.size < 2) return ApiResult.Err("Rute terlalu pendek")
    val seconds = summary?.time ?: legs.sumOf { it.summary?.time ?: 0.0 }
    return ApiResult.Ok(Route(points, maneuvers, seconds.coerceAtLeast(0.0), mode))
}

/** Kode tipe manuver Valhalla (lihat dokumentasi Turn-by-Turn API). */
internal object ValhallaManeuverTypes {
    fun toKind(type: Int): ManeuverKind = when (type) {
        1, 2, 3 -> ManeuverKind.DEPART
        4, 5, 6 -> ManeuverKind.ARRIVE
        7, 8 -> ManeuverKind.CONTINUE
        9 -> ManeuverKind.SLIGHT_RIGHT
        10 -> ManeuverKind.RIGHT
        11 -> ManeuverKind.SHARP_RIGHT
        12, 13 -> ManeuverKind.UTURN
        14 -> ManeuverKind.SHARP_LEFT
        15 -> ManeuverKind.LEFT
        16 -> ManeuverKind.SLIGHT_LEFT
        17 -> ManeuverKind.RAMP_STRAIGHT
        18 -> ManeuverKind.RAMP_RIGHT
        19 -> ManeuverKind.RAMP_LEFT
        20 -> ManeuverKind.EXIT_RIGHT
        21 -> ManeuverKind.EXIT_LEFT
        22 -> ManeuverKind.KEEP_STRAIGHT
        23 -> ManeuverKind.KEEP_RIGHT
        24 -> ManeuverKind.KEEP_LEFT
        25 -> ManeuverKind.MERGE
        26 -> ManeuverKind.ROUNDABOUT_ENTER
        27 -> ManeuverKind.ROUNDABOUT_EXIT
        28 -> ManeuverKind.FERRY_ENTER
        29 -> ManeuverKind.FERRY_EXIT
        37 -> ManeuverKind.MERGE_RIGHT
        38 -> ManeuverKind.MERGE_LEFT
        else -> ManeuverKind.OTHER
    }
}

@Serializable
internal data class ValhallaRequest(
    val locations: List<ValhallaLocation>,
    val costing: String,
    @SerialName("directions_options") val directionsOptions: DirectionsOptions = DirectionsOptions(),
)

@Serializable
internal data class ValhallaLocation(val lat: Double, val lon: Double, val type: String = "break")

@Serializable
internal data class DirectionsOptions(val units: String = "kilometers", val language: String = "en-US")

@Serializable
internal data class ValhallaResponse(
    val trip: ValhallaTrip? = null,
    val error: String? = null,
    @SerialName("error_code") val errorCode: Int? = null,
)

@Serializable
internal data class ValhallaTrip(
    val legs: List<ValhallaLeg> = emptyList(),
    val summary: ValhallaSummary? = null,
)

@Serializable
internal data class ValhallaLeg(
    val maneuvers: List<ValhallaManeuver> = emptyList(),
    val shape: String = "",
    val summary: ValhallaSummary? = null,
)

@Serializable
internal data class ValhallaSummary(val time: Double = 0.0, val length: Double = 0.0)

@Serializable
internal data class ValhallaManeuver(
    val type: Int = 0,
    val instruction: String? = null,
    @SerialName("street_names") val streetNames: List<String>? = null,
    @SerialName("begin_street_names") val beginStreetNames: List<String>? = null,
    val length: Double = 0.0,
    val time: Double = 0.0,
    @SerialName("begin_shape_index") val beginShapeIndex: Int = 0,
    @SerialName("end_shape_index") val endShapeIndex: Int = 0,
    @SerialName("roundabout_exit_count") val roundaboutExitCount: Int? = null,
)
