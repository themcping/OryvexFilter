package com.muvixo.oryvexfilter;

import android.content.*;
import android.content.pm.PackageManager;
import android.net.*;
import android.os.*;
import android.provider.Settings;
import android.telephony.*;
import java.net.InetAddress;
import java.util.*;
import org.json.*;

@SuppressWarnings("deprecation")
final class Snapshot {
  final ConnectivityManager cm;
  final Context ctx;

  Snapshot(Context c) {
    ctx = c;
    cm = c.getSystemService(ConnectivityManager.class);
  }

  String issue(Network n) {
    if (n == null) return "Waiting for an active internet connection";
    NetworkCapabilities cap = cm.getNetworkCapabilities(n);
    if (cap == null) return "Waiting for network capabilities";
    if (cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        || !cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN))
      return "Disable VPN before running a reachability test";
    if (!cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        && !cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "Unsupported network type";
    LinkProperties lp = cm.getLinkProperties(n);
    if (lp == null || lp.getLinkAddresses().isEmpty()) return "Waiting for network IP address";
    if (lp.getHttpProxy() != null) return "Active HTTP proxy detected — test paused";
    return "";
  }

  boolean can(String p) {
    return ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
  }

  String session(Network n) {
    int boot = -1;
    try {
      boot = Settings.Global.getInt(ctx.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
    } catch (SecurityException ignored) {
    }
    return boot + "-" + n.getNetworkHandle();
  }

  String fingerprint(Network n) {
    if (n == null) return "";
    LinkProperties lp = cm.getLinkProperties(n);
    if (lp == null) return session(n);
    SortedSet<String> local = new TreeSet<>(), dns = new TreeSet<>();
    for (LinkAddress a : lp.getLinkAddresses()) local.add(a.toString());
    for (InetAddress a : lp.getDnsServers()) dns.add(a.getHostAddress());
    return session(n)
        + "|"
        + lp.getInterfaceName()
        + "|"
        + local
        + "|"
        + dns
        + "|"
        + lp.isPrivateDnsActive()
        + "|"
        + lp.getPrivateDnsServerName();
  }
}
