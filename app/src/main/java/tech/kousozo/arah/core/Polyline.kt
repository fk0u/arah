package tech.kousozo.arah.core

import kotlin.math.pow
import kotlin.math.roundToLong

/** Encoded polyline (format Google). Valhalla pakai presisi 6. */
object Polyline {

    fun decode(encoded: String, precision: Int = 6): List<LatLon> {
        require(precision in 1..10) { "Presisi polyline tidak valid: $precision" }
        val factor = 10.0.pow(precision)
        val out = ArrayList<LatLon>(encoded.length / 4 + 1)
        var index = 0
        var lat = 0L
        var lon = 0L
        while (index < encoded.length) {
            val dLat = readValue(encoded, index)
            index = dLat.next
            val dLon = readValue(encoded, index)
            index = dLon.next
            lat += dLat.value
            lon += dLon.value
            out += LatLon(lat / factor, lon / factor)
        }
        return out
    }

    fun encode(points: List<LatLon>, precision: Int = 6): String {
        require(precision in 1..10) { "Presisi polyline tidak valid: $precision" }
        val factor = 10.0.pow(precision)
        val sb = StringBuilder(points.size * 8)
        var prevLat = 0L
        var prevLon = 0L
        for (p in points) {
            val lat = (p.lat * factor).roundToLong()
            val lon = (p.lon * factor).roundToLong()
            writeValue(lat - prevLat, sb)
            writeValue(lon - prevLon, sb)
            prevLat = lat
            prevLon = lon
        }
        return sb.toString()
    }

    private class Read(val value: Long, val next: Int)

    private fun readValue(s: String, start: Int): Read {
        var result = 0L
        var shift = 0
        var i = start
        while (true) {
            require(i < s.length) { "Polyline terpotong di posisi $i" }
            val b = s[i++].code - 63
            require(b in 0..63) { "Karakter polyline tidak valid di posisi ${i - 1}" }
            result = result or ((b and 0x1f).toLong() shl shift)
            shift += 5
            if (b < 0x20) break
            require(shift < 64) { "Nilai polyline terlalu panjang" }
        }
        val value = if ((result and 1L) != 0L) (result shr 1).inv() else (result shr 1)
        return Read(value, i)
    }

    private fun writeValue(value: Long, sb: StringBuilder) {
        var v = if (value < 0) (value shl 1).inv() else (value shl 1)
        while (v >= 0x20) {
            sb.append(((0x20 or (v and 0x1f).toInt()) + 63).toChar())
            v = v shr 5
        }
        sb.append((v.toInt() + 63).toChar())
    }
}
