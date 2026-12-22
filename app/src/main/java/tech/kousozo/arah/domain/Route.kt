package tech.kousozo.arah.domain

import tech.kousozo.arah.core.Geo
import tech.kousozo.arah.core.LatLon

/** Mode perjalanan. [costing] = nama costing di Valhalla. */
enum class TravelMode(val costing: String, val label: String) {
    MOTORCYCLE("motorcycle", "Motor"),
    AUTO("auto", "Mobil"),
    BICYCLE("bicycle", "Sepeda"),
    PEDESTRIAN("pedestrian", "Jalan kaki"),
}

enum class ManeuverKind(val announced: Boolean) {
    DEPART(false),
    CONTINUE(false),
    KEEP_STRAIGHT(true),
    SLIGHT_LEFT(true),
    SLIGHT_RIGHT(true),
    LEFT(true),
    RIGHT(true),
    SHARP_LEFT(true),
    SHARP_RIGHT(true),
    UTURN(true),
    KEEP_LEFT(true),
    KEEP_RIGHT(true),
    RAMP_STRAIGHT(true),
    RAMP_LEFT(true),
    RAMP_RIGHT(true),
    EXIT_LEFT(true),
    EXIT_RIGHT(true),
    MERGE(true),
    MERGE_LEFT(true),
    MERGE_RIGHT(true),
    ROUNDABOUT_ENTER(true),

    /** Sudah tercakup di ROUNDABOUT_ENTER ("keluar ke-2"), jadi tidak diumumkan lagi. */
    ROUNDABOUT_EXIT(false),
    FERRY_ENTER(true),
    FERRY_EXIT(true),

    /** Kedatangan ditangani deteksi jarak ke tujuan, bukan pengumuman belokan. */
    ARRIVE(false),
    OTHER(true),
}

/**
 * Satu manuver di rute.
 * @property shapeIndex indeks titik di [Route.points] tempat manuver dimulai.
 * @property streetName nama jalan tujuan setelah manuver (kalau ada).
 * @property fallbackInstruction teks asli dari router, dipakai untuk [ManeuverKind.OTHER].
 */
data class Maneuver(
    val kind: ManeuverKind,
    val streetName: String?,
    val shapeIndex: Int,
    val roundaboutExit: Int? = null,
    val fallbackInstruction: String? = null,
)

/** Rute siap navigasi: geometri, manuver, dan jarak kumulatif yang sudah dihitung. */
class Route(
    val points: List<LatLon>,
    val maneuvers: List<Maneuver>,
    val totalSeconds: Double,
    val mode: TravelMode,
) {
    /** cumulative[i] = jarak (meter) dari titik awal ke points[i]. */
    val cumulative: DoubleArray
    private val maneuverDistances: DoubleArray

    init {
        require(points.size >= 2) { "Rute butuh minimal 2 titik" }
        require(totalSeconds.isFinite() && totalSeconds >= 0) { "Durasi rute tidak valid" }
        cumulative = DoubleArray(points.size)
        for (i in 1 until points.size) {
            cumulative[i] = cumulative[i - 1] + Geo.distanceMeters(points[i - 1], points[i])
        }
        maneuverDistances = DoubleArray(maneuvers.size) { i ->
            cumulative[maneuvers[i].shapeIndex.coerceIn(0, points.size - 1)]
        }
    }

    val totalMeters: Double get() = cumulative[cumulative.size - 1]
    val destination: LatLon get() = points[points.size - 1]

    /** Jarak dari awal rute ke manuver ke-[index]. */
    fun maneuverDistance(index: Int): Double = maneuverDistances[index]
}

/** Hasil pencarian tempat. */
data class Place(
    val name: String,
    val subtitle: String,
    val position: LatLon,
)
