package tech.kousozo.arah.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import tech.kousozo.arah.core.ApiResult
import tech.kousozo.arah.core.Geo
import tech.kousozo.arah.core.LatLon
import tech.kousozo.arah.domain.Place
import java.util.Locale
import kotlin.math.cos

/**
 * Pencarian tempat lewat Photon (komoot), berbasis data OpenStreetMap.
 * Memprioritaskan hasil di sekitar posisi pengguna dulu (radius ~40 km via `bbox`),
 * baru melebar ke wilayah Indonesia jika hasil lokal sedikit, agar tidak melompat ke luar negeri.
 */
class PhotonGeocoder(
    private val client: OkHttpClient = Network.client,
    private val baseUrl: String = BASE_URL,
) {
    suspend fun search(query: String, bias: LatLon?, limit: Int = 8): ApiResult<List<Place>> {
        val q = query.trim()
        if (q.length < MIN_QUERY) return ApiResult.Ok(emptyList())
        val capped = limit.coerceIn(1, 20)

        if (bias == null) {
            return queryBbox(q, bias = null, bbox = INDONESIA_BBOX, limit = capped)
        }

        // 1. Cari dulu di lingkup sekitar (~40 km dari posisi HP)
        val localBbox = localBoundingBox(bias, LOCAL_RADIUS_KM)
        val localResult = queryBbox(q, bias = bias, bbox = localBbox, limit = capped)
        val localPlaces = when (localResult) {
            is ApiResult.Ok -> localResult.value.sortedBy { Geo.distanceMeters(bias, it.position) }
            is ApiResult.Err -> return localResult
        }
        if (localPlaces.size >= MIN_LOCAL_RESULTS) {
            return ApiResult.Ok(localPlaces.take(capped))
        }

        // 2. Jika hasil lokal < 3 (misal cari kota lain), perluas ke cakupan Indonesia lalu gabungkan
        val regionalResult = queryBbox(q, bias = bias, bbox = INDONESIA_BBOX, limit = capped)
        val regionalPlaces = when (regionalResult) {
            is ApiResult.Ok -> regionalResult.value.sortedBy { Geo.distanceMeters(bias, it.position) }
            is ApiResult.Err -> return if (localPlaces.isNotEmpty()) ApiResult.Ok(localPlaces) else regionalResult
        }

        val merged = ArrayList<Place>(capped)
        val seen = HashSet<String>()
        for (place in localPlaces + regionalPlaces) {
            val key = place.name.lowercase(Locale.ROOT) + "|" + place.subtitle.lowercase(Locale.ROOT)
            if (seen.add(key)) {
                merged += place
                if (merged.size >= capped) break
            }
        }
        return ApiResult.Ok(merged)
    }

    private suspend fun queryBbox(
        query: String,
        bias: LatLon?,
        bbox: String,
        limit: Int,
    ): ApiResult<List<Place>> {
        val url = baseUrl.toHttpUrl().newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("limit", limit.toString())
            .addQueryParameter("bbox", bbox)
            .apply {
                if (bias != null) {
                    addQueryParameter("lat", String.format(Locale.US, "%.5f", bias.lat))
                    addQueryParameter("lon", String.format(Locale.US, "%.5f", bias.lon))
                    addQueryParameter("location_bias_scale", "0.8")
                }
            }
            .build()
        return execute(client, Request.Builder().url(url).get().build(), ::parse)
    }

    private fun localBoundingBox(center: LatLon, radiusKm: Double): String {
        val dLat = radiusKm / 111.0
        val cosLat = cos(Math.toRadians(center.lat)).coerceAtLeast(0.2)
        val dLon = radiusKm / (111.0 * cosLat)
        val minLon = (center.lon - dLon).coerceIn(-180.0, 180.0)
        val minLat = (center.lat - dLat).coerceIn(-89.9, 89.9)
        val maxLon = (center.lon + dLon).coerceIn(-180.0, 180.0)
        val maxLat = (center.lat + dLat).coerceIn(-89.9, 89.9)
        return String.format(Locale.US, "%.5f,%.5f,%.5f,%.5f", minLon, minLat, maxLon, maxLat)
    }

    internal fun parse(code: Int, body: String): ApiResult<List<Place>> {
        if (code !in 200..299) return ApiResult.Err("Pencarian gagal (HTTP $code)")
        val response = ArahJson.json.decodeFromString(PhotonResponse.serializer(), body)
        val seen = HashSet<String>()
        val places = response.features.mapNotNull { it.toPlace() }
            .filter { seen.add(it.name.lowercase(Locale.ROOT) + "|" + it.subtitle.lowercase(Locale.ROOT)) }
        return ApiResult.Ok(places)
    }

    private fun PhotonFeature.toPlace(): Place? {
        val coords = geometry.coordinates
        if (coords.size < 2) return null
        val lon = coords[0]
        val lat = coords[1]
        if (!lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        val p = properties
        val streetLine = listOfNotNull(p.street, p.housenumber).joinToString(" ").trim()
        val name = p.name?.trim()?.takeIf { it.isNotEmpty() } ?: streetLine.takeIf { it.isNotEmpty() } ?: return null
        val subtitle = listOfNotNull(
            streetLine.takeIf { it.isNotEmpty() && !it.equals(name, ignoreCase = true) },
            p.district,
            p.city,
            p.state,
        ).map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(", ")
        return Place(name = name, subtitle = subtitle, position = LatLon(lat, lon))
    }

    companion object {
        const val BASE_URL = "https://photon.komoot.io/api/"
        const val MIN_QUERY = 3
        private const val LOCAL_RADIUS_KM = 40.0
        private const val MIN_LOCAL_RESULTS = 3
        private const val INDONESIA_BBOX = "95.0,-11.0,141.0,6.5"
    }
}

@Serializable
internal data class PhotonResponse(val features: List<PhotonFeature> = emptyList())

@Serializable
internal data class PhotonFeature(
    val geometry: PhotonGeometry = PhotonGeometry(),
    val properties: PhotonProperties = PhotonProperties(),
)

@Serializable
internal data class PhotonGeometry(val coordinates: List<Double> = emptyList())

@Serializable
internal data class PhotonProperties(
    val name: String? = null,
    val street: String? = null,
    val housenumber: String? = null,
    val district: String? = null,
    val city: String? = null,
    val state: String? = null,
    val country: String? = null,
    @SerialName("osm_value") val osmValue: String? = null,
)
