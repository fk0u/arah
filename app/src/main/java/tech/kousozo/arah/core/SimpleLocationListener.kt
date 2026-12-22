package tech.kousozo.arah.core

import android.location.Location
import android.location.LocationListener
import android.os.Bundle

/**
 * LocationListener dengan semua method di-override. Lambda SAM aman di SDK baru,
 * tapi di Android 8-10 framework masih memanggil onStatusChanged/onProviderX yang
 * di sana abstract, jadi lambda bisa crash dengan AbstractMethodError.
 */
class SimpleLocationListener(private val onLocation: (Location) -> Unit) : LocationListener {
    override fun onLocationChanged(location: Location) = onLocation(location)
    override fun onProviderEnabled(provider: String) = Unit
    override fun onProviderDisabled(provider: String) = Unit

    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
}
