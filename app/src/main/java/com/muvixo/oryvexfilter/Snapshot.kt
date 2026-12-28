package com.muvixo.oryvexfilter

import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.provider.Settings
import java.util.TreeSet

@Suppress("DEPRECATION")
class Snapshot(val ctx: Context) {
    val cm: ConnectivityManager = ctx.getSystemService(ConnectivityManager::class.java)

    fun issue(n: Network?): String {
        if (n == null) return "Waiting for an active internet connection"
        val cap = cm.getNetworkCapabilities(n) ?: return "Waiting for network capabilities"
        if (cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ||
            !cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
        ) {
            return "Disable VPN before running a reachability test"
        }
        if (!cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) &&
            !cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        ) {
            return "Unsupported network type"
        }
        val lp = cm.getLinkProperties(n)
        if (lp == null || lp.linkAddresses.isEmpty()) return "Waiting for network IP address"
        if (lp.httpProxy != null) return "Active HTTP proxy detected — test paused"
        return ""
    }

    fun can(permission: String): Boolean =
        ctx.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    fun session(n: Network): String {
        val boot = try {
            Settings.Global.getInt(ctx.contentResolver, Settings.Global.BOOT_COUNT, -1)
        } catch (_: SecurityException) {
            -1
        }
        return "$boot-${n.networkHandle}"
    }

    fun fingerprint(n: Network?): String {
        if (n == null) return ""
        val lp = cm.getLinkProperties(n) ?: return session(n)
        val local = TreeSet<String>()
        val dns = TreeSet<String>()
        for (a in lp.linkAddresses) local.add(a.toString())
        for (a in lp.dnsServers) a.hostAddress?.let { dns.add(it) }
        return "${session(n)}|${lp.interfaceName}|$local|$dns|${lp.isPrivateDnsActive}|${lp.privateDnsServerName}"
    }
}
