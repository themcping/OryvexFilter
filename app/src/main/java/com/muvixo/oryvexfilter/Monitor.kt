package com.muvixo.oryvexfilter

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.media.AudioAttributes
import android.media.AudioManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.os.SystemClock
import android.provider.Settings
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import org.json.JSONException
import org.json.JSONObject
import rikka.shizuku.Shizuku
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class Monitor : Service() {
    var once = false
    var useRoot = false
    private var restoredAt = 0L

    private val main = Handler(Looper.getMainLooper())
    private val work: ExecutorService = Executors.newSingleThreadExecutor()
    private lateinit var snap: Snapshot
    private lateinit var nm: NotificationManager
    @Volatile var active = false
    private var flight = false
    private var pulsing = false
    private var job: Probe? = null
    private var previous = ""
    private val recovery = Recovery()
    private var remote: IBinder? = null
    private var connection: ServiceConnection? = null
    private var args: Shizuku.UserServiceArgs? = null

    private fun pref(k: String, def: Int): Int = getSharedPreferences("timing", 0).getInt(k, def)

    @Throws(JSONException::class)
    private fun copy(q: JSONObject): JSONObject {
        val o = JSONObject()
        for (key in arrayOf("http", "error", "stage", "elapsed", "dnsMs", "tcpMs", "tlsMs", "httpMs", "tls")) {
            if (q.has(key)) o.put(key, q.get(key))
        }
        return o
    }

    private fun metadata(r: JSONObject, n: Network) {
        try {
            r.put("session", snap.session(n))
            val l = snap.cm.getLinkProperties(n)
            if (l != null) {
                val dns = l.dnsServers.mapNotNull { it.hostAddress }.joinToString(" · ")
                r.put("dnsText", dns)
                    .put(
                        "private",
                        if (l.isPrivateDnsActive) l.privateDnsServerName ?: "Enabled" else "Disabled"
                    )
            }
            if (!mobile(n)) return
            val tm = getSystemService(TelephonyManager::class.java)
                .createForSubscriptionId(SubscriptionManager.getDefaultDataSubscriptionId())
            val op = tm.networkOperatorName
            if (!op.isNullOrEmpty()) r.put("operator", op)
            try {
                tm.signalStrength?.cellSignalStrengths?.firstOrNull { it.dbm in -159..-1 }?.let {
                    r.put("dbm", it.dbm)
                }
            } catch (_: Exception) {
            }
            val radio = when (tm.dataNetworkType) {
                13 -> "LTE"
                20 -> "5G"
                3, 8, 9, 10, 15 -> "3G"
                1, 2 -> "2G"
                else -> ""
            }
            r.put("radio", radio)
        } catch (_: Exception) {
        }
    }

    private fun record(r: JSONObject?, ip: Int, n: Network, duration: Long) {
        val stamp = System.currentTimeMillis()
        val network = if (mobile(n)) "Cellular" else "Wi-Fi"
        val attempt = tries
        val mode = when {
            once -> "Manual"
            flight -> if (useRoot) "Root Air" else "Shizuku Air"
            else -> "Continuous"
        }
        val rec = if (restoredAt == 0L) 0L else Probe.ms() - duration - restoredAt
        restoredAt = 0L
        records.execute {
            try {
                Store(applicationContext).use { db ->
                    val item = JSONObject()
                        .put("time", stamp)
                        .put("family", ip)
                        .put("dual", true)
                        .put("operator", network)
                        .put("mode", mode)
                        .put("attempt", attempt)
                        .put("recovery", rec)
                        .put("ip4", r?.optString("ip4") ?: "")
                        .put("ip6", r?.optString("ip6") ?: "")
                        .put("durationMs", duration)
                        .put("air", flight)
                    for (i in 0 until 5) {
                        for (fam in intArrayOf(4, 6)) {
                            val key = "p$fam$i"
                            val q = r?.optJSONObject(key)
                            item.put(key, if (q == null) JSONObject().put("error", "deadline") else copy(q))
                        }
                    }
                    metadata(item, n)
                    db.add(item)
                    storageError = false
                }
            } catch (_: Exception) {
                storageError = true
            }
            main.post { onStored?.run() }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        snap = Snapshot(this)
        nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("run", "Active Monitoring", NotificationManager.IMPORTANCE_LOW))
        val c = NotificationChannel("found", "Unfiltered Match Alert", NotificationManager.IMPORTANCE_HIGH).apply {
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 450, 150, 550)
            setSound(
                Settings.System.DEFAULT_ALARM_ALERT_URI,
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
            )
        }
        nm.createNotificationChannel(c)
    }

    private fun note(success: Boolean, ongoing: Boolean): Notification {
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val b = Notification.Builder(this, if (success) "found" else "run")
            .setSmallIcon(applicationInfo.icon)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(ongoing)
            .setContentTitle(if (success) "Unfiltered Link Found • Oryvex Filter" else "Oryvex Filter  ·  #$tries")
            .setContentText(status)
            .setStyle(Notification.BigTextStyle().bigText(status))
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    flags
                )
            )
        if (ongoing) {
            b.addAction(
                Notification.Action.Builder(
                    null,
                    "Stop",
                    PendingIntent.getService(
                        this,
                        1,
                        Intent(this, Monitor::class.java).setAction("stop"),
                        flags
                    )
                ).build()
            )
        }
        return b.build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action != "start") {
            if (active) finish("Monitoring stopped", false)
            else if (!pulsing) stopSelf()
            return START_NOT_STICKY
        }
        if (live != null) return START_NOT_STICKY
        live = this
        active = true
        won = false
        row = null
        tries = 0
        family = intent.getIntExtra("ip", 4)
        once = intent.getBooleanExtra("once", false)
        flight = intent.getBooleanExtra("air", false)
        useRoot = intent.getBooleanExtra("root", false)
        status = "Preparing probe…"
        if (!once) nm.cancel(2)
        startForeground(1, note(false, true))
        test()
        return START_NOT_STICKY
    }

    private fun show(s: String) {
        status = s
        nm.notify(1, note(false, true))
        refresh()
    }

    private fun net(): Network? = snap.cm.activeNetwork

    private fun mobile(n: Network?): Boolean {
        val c = snap.cm.getNetworkCapabilities(n)
        return c != null &&
            c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) &&
            !c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    private fun valid(n: Network?): Boolean =
        n != null && snap.issue(n).isEmpty() && (!flight || mobile(n))

    private fun test() {
        if (!active) return
        val n = net()
        if (!valid(n)) {
            if (once) {
                finish("No eligible connection available", false)
                return
            }
            if (flight && n != null && !mobile(n)) {
                finish("Airplane mode stopped after network switch", false)
                return
            }
            show("Waiting for direct internet without VPN")
            main.postDelayed({ test() }, 1500)
            return
        }
        val activeNet = n!!
        val key = snap.fingerprint(activeNet)
        tries++
        val started = Probe.ms()
        val p = Probe(activeNet).also { job = it }
        show("Probing ${if (mobile(activeNet)) "Cellular" else "Wi-Fi"} • IPv$family")
        work.execute {
            val result = try {
                p.measure(family, pref("timeout", 4800), once, pref("publicIp", 1) == 1)
            } catch (_: Exception) {
                null
            }
            main.post {
                if (!active || p !== job) return@post
                job = null
                val cur = net()
                if (!valid(cur) || activeNet != cur || key != snap.fingerprint(activeNet)) {
                    if (once) {
                        finish("Network changed during probe", false)
                        return@post
                    }
                    main.postDelayed({ test() }, 800)
                    return@post
                }
                record(result, family, activeNet, Probe.ms() - started)
                tested = System.currentTimeMillis()
                row = result
                link = key
                val score = if (result == null) -1 else Analysis.score(result, family)
                val threshold = pref("threshold", 3).coerceIn(1, 3)
                if (once) {
                    finish("Probe complete", false)
                    return@post
                }
                if (score >= threshold) {
                    if (pref("autoCopy", 0) == 1 && result != null) {
                        val ip = result.optString("ip$family")
                        if (ip.isNotEmpty()) {
                            try {
                                getSystemService(ClipboardManager::class.java)
                                    .setPrimaryClip(ClipData.newPlainText("OryvexFilter", ip))
                            } catch (_: Exception) {
                            }
                        }
                    }
                    finish("$score/3 targets responded on IPv$family. Monitoring stopped.", true)
                    return@post
                }
                if (flight && recovery.retry(score, key)) {
                    show("Inconclusive result • retrying once on same link")
                    main.postDelayed({ test() }, 600)
                    return@post
                }
                if (flight) {
                    previous = key
                    show("Cycling cellular link (${if (useRoot) "Root" else "Shizuku"})")
                    main.postDelayed({ prepare() }, pref("pause", 1500).toLong())
                } else {
                    show(if (score < 0) "Inconclusive result • retrying without reset" else "Retrying on current network")
                    val waitMs = if (score < 0) maxOf(2500, pref("pause", 1500)) else pref("pause", 1500)
                    main.postDelayed({ test() }, waitMs.toLong())
                }
            }
        }
    }

    private fun safe(): Boolean = try {
        val callGuard = pref("callGuard", 1) == 1
        val callOk = !callGuard ||
            (!getSystemService(TelecomManager::class.java).isInCall &&
                getSystemService(AudioManager::class.java).mode == AudioManager.MODE_NORMAL)
        val airOff = Settings.Global.getInt(contentResolver, Settings.Global.AIRPLANE_MODE_ON, -1) == 0
        if (useRoot) airOff && callOk
        else airOff && callOk && Shizuku.pingBinder() && Shizuku.checkSelfPermission() == 0
    } catch (_: Exception) {
        false
    }

    private fun check(): Boolean {
        if (!active || pulsing) return false
        if (!valid(net()) || previous != snap.fingerprint(net())) {
            test()
            return false
        }
        if (!safe()) {
            finish("Monitoring paused. Check active calls and privilege engine.", false)
            return false
        }
        return true
    }

    private fun prepare() {
        if (!check()) return
        if (useRoot) {
            pulseRoot()
            return
        }
        if (remote != null) {
            pulse()
            return
        }
        val serviceArgs = Shizuku.UserServiceArgs(ComponentName(this, AirService::class.java))
            .daemon(false)
            .processNameSuffix("air")
            .version(6)
            .debuggable(false)
        args = serviceArgs
        val conn = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                if (!active || remote != null) return
                main.removeCallbacksAndMessages(null)
                remote = binder
                pulse()
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                if (active && !pulsing) finish("Shizuku service disconnected", false)
            }
        }
        connection = conn
        main.postDelayed({ finish("Shizuku did not respond in time", false) }, 10000)
        try {
            Shizuku.bindUserService(serviceArgs, conn)
        } catch (_: Exception) {
            finish("Failed to bind Shizuku service", false)
        }
    }

    private fun pulseRoot() {
        if (!check()) return
        pulsing = true
        row = null
        show("Cycling cellular link • Built-in Root")
        work.execute {
            val out = RadioCycle.run(RootRadio(), pref("flight", 1100))
            main.post {
                pulsing = false
                if (!active || out != RadioCycle.OK) {
                    finish(
                        when {
                            out < 0 -> WARN
                            active -> "Root airplane mode cycle failed"
                            else -> "Monitoring stopped"
                        },
                        false
                    )
                    return@post
                }
                restoredAt = Probe.ms()
                show("Waiting for cellular data to return")
                waitData(SystemClock.elapsedRealtime() + Recovery.WINDOW)
            }
        }
    }

    private fun pulse() {
        if (!check()) return
        pulsing = true
        row = null
        show("Cycling cellular link • Shizuku")
        work.execute {
            val d = Parcel.obtain()
            val r = Parcel.obtain()
            var code = -1
            try {
                d.writeInterfaceToken(AirService.TOKEN)
                d.writeInt(pref("flight", 1100))
                val binder = remote
                if (active && binder != null && binder.transact(1, d, r, 0)) {
                    r.readException()
                    code = r.readInt()
                } else {
                    code = 0
                }
            } catch (_: Exception) {
            } finally {
                d.recycle()
                r.recycle()
            }
            main.post {
                pulsing = false
                if (!active || code != RadioCycle.OK) {
                    finish(
                        when {
                            code < 0 -> WARN
                            active -> "Airplane mode cycle could not be verified"
                            else -> "Monitoring stopped"
                        },
                        false
                    )
                    return@post
                }
                restoredAt = Probe.ms()
                show("Waiting for cellular data to return")
                waitData(SystemClock.elapsedRealtime() + Recovery.WINDOW)
            }
        }
    }

    private fun waitData(until: Long) {
        if (!active) return
        val n = net()
        val caps = if (n == null) null else snap.cm.getNetworkCapabilities(n)
        if (caps != null &&
            (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))
        ) {
            finish("Airplane mode stopped after network switch", false)
            return
        }
        val remaining = until - SystemClock.elapsedRealtime()
        val usable = valid(n) && caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val ready = usable && caps!!.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val delay = Recovery.delay(remaining, usable, ready)
        if (delay == 0L) {
            test()
            return
        }
        if (remaining <= 0 && until != 0L) show("Cellular data not back yet; waiting for network")
        val next = if (remaining <= 0) 0L else until
        main.postDelayed({ waitData(next) }, delay)
    }

    fun finish(s: String, success: Boolean) {
        active = false
        main.removeCallbacksAndMessages(null)
        job?.let { p ->
            job = null
            work.execute { p.cancel() }
        }
        if (pulsing) {
            show("Stopping once airplane mode turns off")
            return
        }
        won = success
        status = s
        release()
        live = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        if (!once) nm.notify(2, note(success, false))
        refresh()
    }

    private fun release() {
        val c = connection
        val a = args
        if (c != null && a != null) {
            try {
                Shizuku.unbindUserService(a, c, true)
            } catch (_: Exception) {
            }
        }
        connection = null
    }

    override fun onDestroy() {
        active = false
        if (live === this) live = null
        if (!pulsing) {
            main.removeCallbacksAndMessages(null)
            release()
        }
        job?.cancel()
        work.shutdown()
        super.onDestroy()
    }

    companion object {
        @JvmField var live: Monitor? = null
        @JvmField var observer: Runnable? = null
        @JvmField var onStored: Runnable? = null
        @JvmField var status: String = "Tap Run Probe to check unfiltered reachability"
        @JvmField var link: String = ""
        @JvmField var tested: Long = 0L
        @JvmField var family: Int = 4
        @JvmField var row: JSONObject? = null
        @JvmField var tries: Long = 0L
        @JvmField var won: Boolean = false
        @JvmField val records: ExecutorService = Executors.newSingleThreadExecutor()
        @Volatile @JvmField var storageError: Boolean = false
        const val WARN = "Check airplane mode state in Quick Settings."

        @JvmStatic
        fun refresh() {
            observer?.run()
        }
    }
}
