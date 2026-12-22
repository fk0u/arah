package tech.kousozo.arah.core

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Koordinat WGS84. Validasi di konstruktor supaya data rusak dari API langsung ketahuan. */
data class LatLon(val lat: Double, val lon: Double) {
    init {
        require(lat.isFinite() && lat in -90.0..90.0) { "Latitude tidak valid: $lat" }
        require(lon.isFinite() && lon in -180.0..180.0) { "Longitude tidak valid: $lon" }
    }
}

object Geo {
    const val EARTH_RADIUS_M = 6_371_008.8

    /** Jarak great-circle (haversine) dalam meter. */
    fun distanceMeters(a: LatLon, b: LatLon): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)
        val h = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_M * asin(min(1.0, sqrt(h)))
    }

    /**
     * Hasil proyeksi titik ke segmen.
     * @property distanceMeters jarak tegak lurus titik ke segmen.
     * @property fraction posisi proyeksi di segmen, 0 = titik a, 1 = titik b.
     */
    data class Projection(val distanceMeters: Double, val fraction: Double)

    /**
     * Proyeksi [p] ke segmen [a]-[b] pakai pendekatan equirectangular lokal.
     * Akurat untuk segmen pendek (jalan), jauh lebih murah dari geodesik penuh.
     */
    fun projectOntoSegment(p: LatLon, a: LatLon, b: LatLon): Projection {
        val refLat = Math.toRadians((a.lat + b.lat) / 2)
        val ky = EARTH_RADIUS_M * PI / 180
        val kx = ky * cos(refLat)
        val bx = (b.lon - a.lon) * kx
        val by = (b.lat - a.lat) * ky
        val px = (p.lon - a.lon) * kx
        val py = (p.lat - a.lat) * ky
        val len2 = bx * bx + by * by
        val t = if (len2 <= 1e-9) 0.0 else ((px * bx + py * by) / len2).coerceIn(0.0, 1.0)
        val dx = px - t * bx
        val dy = py - t * by
        return Projection(sqrt(dx * dx + dy * dy), t)
    }
}
