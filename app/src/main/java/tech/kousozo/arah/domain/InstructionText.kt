package tech.kousozo.arah.domain

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Teks instruksi Bahasa Indonesia, dibuat pendek untuk layar jam 390x450.
 * Judul memuat aksi + jarak (yang paling penting dilirik), isi memuat nama jalan.
 */
object InstructionText {

    data class Line(val title: String, val body: String)

    private val ID: Locale = Locale.forLanguageTag("id-ID")
    private const val MAX_FALLBACK_CHARS = 40

    fun action(m: Maneuver): String = when (m.kind) {
        ManeuverKind.DEPART -> "Mulai"
        ManeuverKind.CONTINUE -> "Lurus terus"
        ManeuverKind.KEEP_STRAIGHT -> "Tetap lurus"
        ManeuverKind.SLIGHT_LEFT -> "Serong kiri"
        ManeuverKind.SLIGHT_RIGHT -> "Serong kanan"
        ManeuverKind.LEFT -> "Belok kiri"
        ManeuverKind.RIGHT -> "Belok kanan"
        ManeuverKind.SHARP_LEFT -> "Belok tajam kiri"
        ManeuverKind.SHARP_RIGHT -> "Belok tajam kanan"
        ManeuverKind.UTURN -> "Putar balik"
        ManeuverKind.KEEP_LEFT -> "Ambil kiri"
        ManeuverKind.KEEP_RIGHT -> "Ambil kanan"
        ManeuverKind.RAMP_STRAIGHT -> "Ambil jalur lurus"
        ManeuverKind.RAMP_LEFT -> "Ambil jalur kiri"
        ManeuverKind.RAMP_RIGHT -> "Ambil jalur kanan"
        ManeuverKind.EXIT_LEFT -> "Keluar ke kiri"
        ManeuverKind.EXIT_RIGHT -> "Keluar ke kanan"
        ManeuverKind.MERGE -> "Gabung jalur"
        ManeuverKind.MERGE_LEFT -> "Gabung ke kiri"
        ManeuverKind.MERGE_RIGHT -> "Gabung ke kanan"
        ManeuverKind.ROUNDABOUT_ENTER ->
            m.roundaboutExit?.takeIf { it > 0 }?.let { "Bundaran, keluar ke-$it" } ?: "Masuk bundaran"
        ManeuverKind.ROUNDABOUT_EXIT -> "Keluar bundaran"
        ManeuverKind.FERRY_ENTER -> "Naik feri"
        ManeuverKind.FERRY_EXIT -> "Turun dari feri"
        ManeuverKind.ARRIVE -> "Tiba di tujuan"
        ManeuverKind.OTHER -> m.fallbackInstruction?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { if (it.length > MAX_FALLBACK_CHARS) it.take(MAX_FALLBACK_CHARS - 1) + "…" else it }
            ?: "Ikuti rute"
    }

    /** Panah dari blok Unicode Arrows dasar, umumnya ada di font jam. Bisa dimatikan di app. */
    fun arrow(kind: ManeuverKind): String? = when (kind) {
        ManeuverKind.LEFT, ManeuverKind.SHARP_LEFT, ManeuverKind.KEEP_LEFT,
        ManeuverKind.RAMP_LEFT, ManeuverKind.EXIT_LEFT, ManeuverKind.MERGE_LEFT -> "←"
        ManeuverKind.SLIGHT_LEFT -> "↖"
        ManeuverKind.RIGHT, ManeuverKind.SHARP_RIGHT, ManeuverKind.KEEP_RIGHT,
        ManeuverKind.RAMP_RIGHT, ManeuverKind.EXIT_RIGHT, ManeuverKind.MERGE_RIGHT -> "→"
        ManeuverKind.SLIGHT_RIGHT -> "↗"
        ManeuverKind.CONTINUE, ManeuverKind.KEEP_STRAIGHT,
        ManeuverKind.RAMP_STRAIGHT, ManeuverKind.MERGE -> "↑"
        else -> null
    }

    fun headline(m: Maneuver, arrows: Boolean): String {
        val a = if (arrows) arrow(m.kind) else null
        return if (a != null) "$a ${action(m)}" else action(m)
    }

    fun street(m: Maneuver): String? = m.streetName?.let(::abbreviateStreet)?.takeIf { it.isNotEmpty() }

    fun abbreviateStreet(name: String): String {
        val t = name.trim().replace(Regex("\\s+"), " ")
        return when {
            t.startsWith("Jalan ", ignoreCase = true) -> "Jl. " + t.substring(6)
            t.startsWith("Jln. ", ignoreCase = true) -> "Jl. " + t.substring(5)
            t.startsWith("Jln ", ignoreCase = true) -> "Jl. " + t.substring(4)
            else -> t
        }
    }

    fun announce(
        route: Route,
        index: Int,
        stage: AnnounceStage,
        distanceMeters: Double,
        followingIndex: Int?,
        arrows: Boolean,
    ): Line {
        val m = route.maneuvers[index]
        val head = headline(m, arrows)
        val title = when (stage) {
            AnnounceStage.EARLY -> "$head · ${formatDistance(distanceMeters)}"
            AnnounceStage.NOW -> "$head · sekarang"
        }
        val parts = ArrayList<String>(2)
        street(m)?.let { parts += it }
        followingIndex?.let { route.maneuvers.getOrNull(it) }?.let { parts += "Lalu " + lowerFirst(action(it)) }
        return Line(title, parts.joinToString(" · ").ifEmpty { "Ikuti rute" })
    }

    fun start(route: Route, nextIndex: Int?, distanceToNext: Double?, reroute: Boolean): Line {
        val title = (if (reroute) "Rute baru" else "Rute dimulai") + " · " + formatDistance(route.totalMeters)
        val next = nextIndex?.let { route.maneuvers.getOrNull(it) }
        val first = if (next != null && distanceToNext != null) {
            " · Pertama: ${lowerFirst(action(next))} ${formatDistance(distanceToNext)}"
        } else {
            ""
        }
        return Line(title, "±${formatDuration(route.totalSeconds)}$first")
    }

    fun arrival(destinationName: String): Line = Line("Sampai di tujuan", destinationName)

    fun formatDistance(meters: Double): String {
        val m = if (meters.isFinite()) meters.coerceAtLeast(0.0) else 0.0
        if (m < 100) return "${max(10, (m / 10).roundToInt() * 10)} m"
        if (m < 1000) {
            val rounded = (m / 50).roundToInt() * 50
            return if (rounded < 1000) "$rounded m" else String.format(ID, "%.1f km", rounded / 1000.0)
        }
        if (m < 10_000) return String.format(ID, "%.1f km", m / 1000)
        return "${(m / 1000).roundToInt()} km"
    }

    fun formatDuration(seconds: Double): String {
        val totalMinutes = max(1, ceil((if (seconds.isFinite()) seconds else 0.0) / 60.0).toInt())
        if (totalMinutes < 60) return "$totalMinutes mnt"
        val h = totalMinutes / 60
        val min = totalMinutes % 60
        return if (min == 0) "$h j" else "$h j $min mnt"
    }

    private fun lowerFirst(s: String): String = s.replaceFirstChar { it.lowercase(ID) }
}
