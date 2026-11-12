package com.group12.vela.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build

/**
 * Permissions the wireless probe link needs. Android only lets an app read the name of the
 * Wi-Fi network it is on (which is how the SDK recognises the probe's hotspot) when the app
 * holds the location permission, and from Android 13 the "nearby Wi-Fi devices" permission.
 */
object ProbePermissions {
    fun required(): List<String> {
        val list = ArrayList<String>()
        list += Manifest.permission.ACCESS_FINE_LOCATION
        list += Manifest.permission.ACCESS_COARSE_LOCATION
        if (Build.VERSION.SDK_INT >= 33) list += "android.permission.NEARBY_WIFI_DEVICES"
        return list
    }

    fun missing(context: Context): List<String> =
        required().filter { context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }

    /** "ACCESS_FINE_LOCATION" instead of "android.permission.ACCESS_FINE_LOCATION". */
    fun shortName(permission: String): String = permission.substringAfterLast('.')

    /**
     * Name of the Wi-Fi network the tablet is on, for the diagnostics in Developer options, or
     * null when Android will not say (no permission, Location switched off, or not on Wi-Fi).
     */
    fun currentWifiName(context: Context): String? = try {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        @Suppress("DEPRECATION")
        val name = wifi?.connectionInfo?.ssid?.trim('"').orEmpty()
        if (name.isEmpty() || name == "<unknown ssid>") null else name
    } catch (t: Throwable) {
        null
    }
}
