package com.muvixo.oryvexfilter

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.media.RingtoneManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : Activity() {
    val main = Handler(Looper.getMainLooper())
    lateinit var snap: Snapshot
    private lateinit var root: LinearLayout
    private lateinit var body: LinearLayout
    private var scroll: ScrollView? = null
    private val search = Search(this)

    internal var isScreenVisible = false
    private var air = false
    private var exportFull = false

    lateinit var regular: Typeface
    lateinit var strong: Typeface

    private var page = 0
    private var filter = 4
    private var limit = 20
    private var successOnly = false
    private var grouped = false
    private var rows: List<JSONObject> = emptyList()
    private var animateNext = true

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        fonts()
        loadTargets()
        snap = Snapshot(this)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setBackgroundColor(BG)
            setOnApplyWindowInsetsListener { v, insets ->
                @Suppress("DEPRECATION")
                v.setPadding(
                    dp(16) + insets.systemWindowInsetLeft,
                    dp(8) + insets.systemWindowInsetTop,
                    dp(16) + insets.systemWindowInsetRight,
                    insets.systemWindowInsetBottom
                )
                insets
            }
        }
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            )
        setContentView(root)
        draw(animate = true)
    }

    private fun loadTargets() {
        val p = getSharedPreferences("timing", 0)
        for (i in 2..4) {
            val saved = p.getString("target_$i", "") ?: ""
            if (saved.isNotEmpty()) Analysis.setTarget(i, saved)
        }
    }

    fun dp(n: Int): Int = (n * resources.displayMetrics.density).roundToInt()

    fun num(n: Long): String = String.format(Locale.US, "%d", n)

    fun num(n: Int): String = num(n.toLong())

    fun shape(color: Int, radius: Int): GradientDrawable = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    fun box(parent: LinearLayout, row: Boolean, color: Int, pad: Int): LinearLayout {
        val v = LinearLayout(this).apply {
            orientation = if (row) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
            if (color != 0) {
                val frame = shape(color, 18)
                if (color == CARD) frame.setStroke(maxOf(1, dp(1)), 0xff1e293b.toInt())
                background = frame
            }
        }
        val lp = LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(if (color == CARD) 12 else 4)
        }
        parent.addView(v, lp)
        return v
    }

    private fun card(): LinearLayout = box(body, false, CARD, 16)

    fun txt(p: LinearLayout, s: String, size: Int, color: Int, bold: Boolean): TextView {
        val t = TextView(this).apply {
            text = s
            textSize = size.toFloat()
            setTextColor(color)
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            textDirection = View.TEXT_DIRECTION_LTR
            setPadding(0, dp(4), 0, dp(4))
            setLineSpacing(dp(2).toFloat(), 1.05f)
            typeface = if (bold) strong else regular
        }
        p.addView(t, LinearLayout.LayoutParams(-1, -2))
        return t
    }

    fun weighted(v: View) {
        v.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
    }

    fun btn(p: LinearLayout, title: String, color: Int, run: () -> Unit): TextView {
        val t = txt(p, title, 14, if (color == MINT) BG else INK, true).apply {
            gravity = Gravity.CENTER
            minHeight = dp(48)
            background = if (color == MINT) {
                GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(0xff22d3ee.toInt(), 0xff38bdf8.toInt())
                ).apply { cornerRadius = dp(14).toFloat() }
            } else {
                shape(color, 14)
            }
            setPadding(dp(8), dp(6), dp(8), dp(6))
            isFocusable = true
        }
        tap(t, run)
        val row = p.orientation == LinearLayout.HORIZONTAL
        val lp = LinearLayout.LayoutParams(if (row) 0 else -1, -2, if (row) 1f else 0f).apply {
            if (row && p.childCount > 1) marginStart = dp(6)
            if (!row) topMargin = dp(10)
        }
        t.layoutParams = lp
        return t
    }

    private fun hint(p: LinearLayout, s: String) {
        txt(p, s, 13, DIM, false)
    }

    private fun title(p: LinearLayout, s: String) {
        txt(p, s, 17, INK, true)
    }

    fun toast(s: String) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    }

    private fun fonts() {
        regular = Typeface.DEFAULT
        strong = Typeface.DEFAULT_BOLD
        try {
            regular = Typeface.createFromAsset(assets, "fonts/NotoSans-Regular.ttf")
            strong = Typeface.createFromAsset(assets, "fonts/NotoSans-Bold.ttf")
        } catch (_: Exception) {
        }
    }

    fun tap(v: View, action: () -> Unit) {
        v.isFocusable = true
        v.setOnClickListener { action() }
        v.foreground = RippleDrawable(
            ColorStateList.valueOf(0x3322d3ee),
            null,
            shape(Color.WHITE, 14)
        )
        Anim.pressScale(v)
    }

    private fun rule(p: LinearLayout) {
        val d = View(this).apply { setBackgroundColor(0x28334155) }
        p.addView(d, -1, maxOf(1, dp(1)))
    }

    fun fixed(t: TextView) {
        t.layoutParams = LinearLayout.LayoutParams(-2, -2)
    }

    private val refresh = Runnable { draw(animate = false) }
    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(n: Network) = draw(animate = false)
        override fun onLost(n: Network) = draw(animate = false)
    }

    override fun onStart() {
        super.onStart()
        isScreenVisible = true
        Monitor.onStored = Runnable { reload() }
        reload()
        Monitor.observer = refresh
        Shizuku.addRequestPermissionResultListener(search.permission)
        try {
            snap.cm.registerDefaultNetworkCallback(callback, main)
        } catch (_: Exception) {
        }
        draw(animate = animateNext)
        animateNext = false
    }

    override fun onStop() {
        isScreenVisible = false
        if (Monitor.observer === refresh) {
            Monitor.observer = null
            Monitor.onStored = null
        }
        Shizuku.removeRequestPermissionResultListener(search.permission)
        try {
            snap.cm.unregisterNetworkCallback(callback)
        } catch (_: Exception) {
        }
        super.onStop()
    }

    private fun open(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            toast(url)
        }
    }

    private fun choose(flight: Boolean) {
        air = flight
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != 0
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 33)
            return
        }
        if (!getSystemService(NotificationManager::class.java).areNotificationsEnabled()) {
            toast("Enable notifications for Oryvex Filter.")
            startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            )
            return
        }
        search.setup(flight)
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, result: IntArray) {
        super.onRequestPermissionsResult(code, permissions, result)
        if (result.isEmpty() || result[0] != 0) {
            toast("Required permission was not granted.")
            return
        }
        if (code == 33) choose(air)
        if (code == Search.PHONE) search.setup(true)
    }

    fun launch(flight: Boolean, root: Boolean) = runTest(flight, false, root)

    private fun runTest(flight: Boolean, once: Boolean, root: Boolean) {
        val n = snap.cm.activeNetwork
        val c = snap.cm.getNetworkCapabilities(n)
        if (snap.issue(n).isNotEmpty() || (flight && (c == null || !c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)))) {
            toast(if (flight) "Disable Wi-Fi & VPN, and enable cellular data." else snap.issue(n))
            return
        }
        try {
            startForegroundService(
                Intent(this, Monitor::class.java)
                    .setAction("start")
                    .putExtra("ip", Monitor.family)
                    .putExtra("once", once)
                    .putExtra("air", flight)
                    .putExtra("root", root)
            )
        } catch (_: Exception) {
            toast("Unable to start monitoring service.")
        }
    }

    private fun reload() {
        Monitor.records.execute {
            try {
                Store(applicationContext).use { store ->
                    val loaded = store.load()
                    main.post {
                        if (isScreenVisible) {
                            rows = loaded
                            draw(animate = false)
                        }
                    }
                }
            } catch (_: Exception) {
                Monitor.storageError = true
            }
        }
    }

    private fun go(i: Int) {
        val changed = page != i
        page = i
        limit = 20
        scroll = null
        draw(animate = changed)
    }

    private fun nav() {
        rule(root)
        val bar = box(root, true, 0, 0)
        val names = arrayOf("Home", "History", "Settings", "About")
        val icons = intArrayOf(0, 1, 3, 13)
        for (i in 0 until 4) {
            val active = i == page
            val col = if (active) MINT else DIM
            val v = box(bar, false, if (active) 0xff11253a.toInt() else 0, 6)
            weighted(v)
            v.gravity = Gravity.CENTER
            v.addView(Art.Icon(this, icons[i], col), dp(22), dp(22))
            txt(v, names[i], 12, col, true).gravity = Gravity.CENTER
            tap(v) { go(i) }
        }
    }

    private fun stamp(r: JSONObject): String =
        SimpleDateFormat("yyyy-MM-dd  HH:mm:ss", Locale.US).format(Date(r.optLong("time")))

    private fun result(r: JSONObject, ip: Int): String {
        val n = Analysis.score(r, ip)
        return if (n < 0) "Inconclusive" else "${num(n)} / 3"
    }

    private fun data(ip: Int): List<JSONObject> =
        rows.filter { it.optBoolean("dual") || it.optInt("family", ip) == ip }

    private fun plot() {
        val ip = Monitor.family
        val a = data(ip)
        val c = card()
        title(c, "Reachability Trend  ·  IPv$ip")
        if (a.isEmpty()) {
            hint(c, "Results will appear here after your first probe.")
            return
        }
        val note = txt(
            c,
            "${result(a[0], ip)}   ·   ${stamp(a[0])}",
            13,
            shade(Analysis.score(a[0], ip)),
            false
        )
        c.addView(
            Art.Trace(this, a, ip) { i ->
                val r = a[i]
                note.text = "${result(r, ip)}   ·   ${stamp(r)}"
                note.setTextColor(shade(Analysis.score(r, ip)))
            },
            -1,
            dp(88)
        )
        hint(c, "Newest probe is on the right. Drag or tap any point to inspect.")
    }

    @Suppress("DEPRECATION")
    private fun startExport(full: Boolean) {
        exportFull = full
        try {
            startActivityForResult(
                Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/json")
                    .putExtra(
                        Intent.EXTRA_TITLE,
                        if (full) "OryvexFilter-Full.json" else "OryvexFilter-Redacted.json"
                    ),
                73
            )
        } catch (_: Exception) {
            toast("File picker is unavailable.")
        }
    }

    private fun history() {
        val head = box(body, true, 0, 0)
        weighted(txt(head, "History", 20, INK, true))
        val exp = txt(head, "Export JSON  ›", 14, MINT, true)
        fixed(exp)
        exp.minHeight = dp(44)
        tap(exp) {
            Ui.menu(
                this,
                "Export Probe History",
                "Choose export privacy level",
                arrayOf("Redacted Export (Safe to Share)", "Full Diagnostic Export"),
                arrayOf(
                    "Strips exact IPs, timestamps, and cell IDs; keeps /24 prefix & timings",
                    "Includes exact public IPs, DNS servers, and full session metadata"
                )
            ) { i -> startExport(i == 1) }
        }

        val spans = Analysis.spans(rows, filter)
        hint(body, "${num(rows.size)} probes recorded across ${num(spans.size)} sessions")

        val tabs = box(body, true, CARD, 4)
        for (g in booleanArrayOf(false, true)) {
            btn(tabs, if (g) "Sessions" else "Probes", if (grouped == g) SUB else 0) {
                grouped = g
                limit = 20
                draw(animate = true)
            }.setTextColor(if (grouped == g) MINT else DIM)
        }

        val f = box(body, true, CARD, 4)
        for (ip in intArrayOf(4, 6)) {
            btn(f, "IPv$ip", if (ip == filter) SUB else 0) {
                filter = ip
                draw(animate = false)
            }.setTextColor(if (ip == filter) MINT else DIM)
        }

        val a = data(filter)
        var valid = 0
        var ok = 0
        var last: JSONObject? = null
        for (r in a) {
            val n = Analysis.score(r, filter)
            if (n >= 0) valid++
            if (n == 3) {
                ok++
                if (last == null) last = r
            }
        }

        val summary = card()
        title(summary, "Summary")
        val stats = box(summary, true, 0, 0)
        val labels = arrayOf("Total Probes", "Full Match", "Success Rate")
        val vals = arrayOf(
            num(a.size),
            num(ok),
            if (valid == 0) "—" else "${num((100f * ok / valid).roundToInt())}%"
        )
        for (i in 0 until 3) {
            val v = box(stats, false, 0, 0)
            weighted(v)
            txt(v, vals[i], 22, if (i == 0) INK else MINT, true).gravity = Gravity.CENTER
            txt(v, labels[i], 12, DIM, false).gravity = Gravity.CENTER
        }
        rule(summary)
        txt(summary, "Last Unfiltered Match", 14, INK, true)
        txt(
            summary,
            if (last == null) "None recorded yet" else "${last.optString("operator")}  ·  ${stamp(last)}",
            13,
            if (last == null) DIM else MINT,
            false
        )

        val prefixes = Analysis.groups(a, "prefix", filter)
        if (prefixes.isNotEmpty()) {
            val px = card()
            title(px, "Top /24 Prefixes")
            var shown = 0
            for (g in prefixes) {
                if (g.valid() == 0) continue
                if (shown > 0) rule(px)
                val row = box(px, true, 0, 2)
                weighted(txt(row, g.name, 13, INK, true))
                val pct = (100f * g.full / g.valid()).roundToInt()
                fixed(
                    txt(
                        row,
                        "${num(g.full)}/${num(g.valid())} (${num(pct)}%)",
                        12,
                        if (pct > 0) MINT else DIM,
                        true
                    )
                )
                if (++shown >= 4) break
            }
            if (shown == 0) hint(px, "No valid prefix observations yet.")
        }

        val select = box(body, true, 0, 0)
        for (v in booleanArrayOf(false, true)) {
            btn(select, if (v) "Matches Only" else "All Probes", if (successOnly == v) SUB else 0) {
                successOnly = v
                draw(animate = false)
            }.setTextColor(if (successOnly == v) MINT else DIM)
        }

        var count = 0
        var pos = 0
        for (span in spans) {
            var group: LinearLayout? = null
            for (k in 0 until span.count) {
                val index = pos++
                val r = rows[index]
                if (successOnly && Analysis.score(r, filter) != 3) continue
                if (!grouped || group == null) {
                    if (++count > limit) {
                        btn(body, "Load More", SUB) {
                            limit += 20
                            draw(animate = false)
                        }
                        return
                    }
                    if (grouped) {
                        val shell = card()
                        val titleRow = box(shell, true, 0, 0)
                        weighted(txt(titleRow, "${network(span.newest)}  ·  ${num(span.count)} probes", 15, MINT, true))
                        val chev = txt(titleRow, "⌄", 16, MINT, true)
                        fixed(chev)
                        hint(shell, "${stamp(span.newest)}  ·  ${num(span.duration() / 1000)}s span")
                        val target = box(shell, false, 0, 0).apply { visibility = View.GONE }
                        group = target
                        val first = index - k
                        val snapshot = rows
                        val family = filter
                        val wins = successOnly
                        tap(shell) {
                            if (target.childCount == 0) {
                                for (j in first until first + span.count) {
                                    val x = snapshot[j]
                                    if (!wins || Analysis.score(x, family) == 3) {
                                        testCard(target, x, snapshot.getOrNull(j + 1))
                                    }
                                }
                            }
                            Anim.toggleExpand(target, chev)
                        }
                    }
                }
                if (!grouped) testCard(body, r, rows.getOrNull(index + 1))
            }
        }
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(req: Int, result: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(req, result, data)
        val uri = data?.data
        if (req != 73 || result != RESULT_OK || uri == null) return
        val snapshot = rows
        val full = exportFull
        Monitor.records.execute {
            try {
                contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    val payload = Analysis.export(snapshot, full)
                    out.write(payload.toString(2).toByteArray(Charsets.UTF_8))
                }
                main.post { toast("Export saved successfully.") }
            } catch (_: Exception) {
                main.post { toast("Failed to save export.") }
            }
        }
    }

    private fun network(r: JSONObject): String =
        "${r.optString("operator", "Network")}  ${r.optString("radio")}".trim()

    private fun mode(r: JSONObject): String =
        r.optString("mode", if (r.optBoolean("air")) "Airplane" else "Manual")

    private fun range(r: JSONObject): String {
        val p = Analysis.prefix(r.optString("ip4"))
        return p.ifEmpty { "Unknown /24" }
    }

    private fun testCard(parent: LinearLayout, r: JSONObject, prev: JSONObject?) {
        val c = box(parent, false, CARD, 13)
        val l = box(c, true, 0, 0)
        weighted(txt(l, network(r), 15, INK, true))
        fixed(txt(l, stamp(r), 11, DIM, false))

        val badges = box(c, true, 0, 0)
        for (f in intArrayOf(4, 6)) {
            val score = Analysis.score(r, f)
            val color = shade(score)
            val t = txt(badges, "IPv$f  ·  ${result(r, f)}", 13, color, true)
            weighted(t)
            t.gravity = Gravity.CENTER
            t.minHeight = dp(34)
            t.background = shape(0x18000000 or (color and 0xffffff), 10)
            (t.layoutParams as LinearLayout.LayoutParams).marginEnd = dp(4)
        }

        val foot = box(c, true, 0, 0)
        weighted(txt(foot, range(r), 12, DIM, false))
        fixed(txt(foot, "${mode(r)}  ·  ${r.optLong("durationMs")} ms  ›", 12, BLUE, true))
        tap(c) { details(r, prev) }
    }

    private fun reason(q: JSONObject?): String {
        if (q == null || "deadline" == q.optString("error")) return "No response"
        if (Analysis.ok(q)) return "Reachable"
        if (q.optInt("http") > 0) return "HTTP ${q.optInt("http")}"
        val err = q.optString("error")
        if (err == "no_address") return "No address for family"
        if (err.contains("Timeout")) return "${q.optString("stage")} timeout"
        return "${q.optString("stage", "Link")} error"
    }

    private fun copyText(s: String) {
        getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText("OryvexFilter", s))
        toast("Copied to clipboard")
    }

    private fun details(r: JSONObject, prev: JSONObject?) {
        Ui.sheet(this, "Probe Details", "${network(r)}  ·  ${stamp(r)}") { sheetBody, _ ->
            var info = "${mode(r)}  ·  ${r.optLong("durationMs")} ms"
            if (r.has("attempt")) info += "  ·  Attempt #${num(r.optLong("attempt"))} (IPv${r.optInt("family")})"
            if (r.optLong("recovery") > 0) info += "\nLink recovery: ${r.optLong("recovery")} ms"
            if (r.has("dbm")) info += "\nSignal: ${r.optInt("dbm")} dBm"
            hint(sheetBody, info)

            val report = StringBuilder("${network(r)}\n$info\n")
            for (f in intArrayOf(4, 6)) {
                val ip = r.optString("ip$f")
                val old = prev?.optString("ip$f") ?: ""
                val line = "IPv$f   ${ip.ifEmpty { "Not recorded" }}"
                val t = txt(sheetBody, line, 14, if (ip.isEmpty()) DIM else MINT, true)
                report.append("$line\n")
                if (ip.isNotEmpty()) {
                    tap(t) { copyText(ip) }
                    if (old.isNotEmpty()) {
                        val change = if (old == ip) "Unchanged from previous probe" else "Changed since previous probe"
                        hint(sheetBody, change)
                        report.append("$change\n")
                    }
                }
            }

            if (r.optString("ip4").isNotEmpty() || r.optString("ip6").isNotEmpty()) {
                val isp = btn(sheetBody, "Lookup ISP & ASN", SUB) {}
                val addr = r.optString("ip4").ifEmpty { r.optString("ip6") }
                tap(isp) {
                    Ui.confirm(
                        this,
                        "External ISP & ASN Lookup",
                        "This IP address will be sent to ipapi.co:\n$addr",
                        "Continue",
                        false,
                        { lookup(addr, isp, report) }
                    )
                }
            }

            val tech = StringBuilder(
                "DNS: ${r.optString("dnsText", "—")}\nPrivate DNS: ${r.optString("private", "—")}\n"
            )
            for (i in intArrayOf(2, 3, 4, 0, 1)) {
                rule(sheetBody)
                val name = if (i < 2) Analysis.HOSTS[i] else Analysis.LABEL[i]
                txt(sheetBody, name, 14, INK, true)
                report.append("$name\n")
                for (f in intArrayOf(4, 6)) {
                    val q = r.optJSONObject("p$f$i")
                    val elapsed = if (q != null && q.has("elapsed")) "  (${q.optLong("elapsed")} ms)" else ""
                    val line = "IPv$f  ·  ${reason(q)}$elapsed"
                    val col = when {
                        Analysis.ok(q) -> MINT
                        q == null || "deadline" == q.optString("error") -> DIM
                        else -> ROSE
                    }
                    txt(sheetBody, line, 13, col, false)
                    report.append("$line\n")
                    if (q == null) continue
                    tech.append("\n$name IPv$f\n")
                    for (k in arrayOf("dnsMs", "tcpMs", "tlsMs", "httpMs")) {
                        if (q.has(k)) tech.append("${k.replace("Ms", "").uppercase(Locale.US)} ${q.optLong(k)}ms  ")
                    }
                    tech.append("\n${q.optString("tls")} ${q.optString("http")} ${q.optString("error")}\n")
                }
            }

            val toggle = btn(sheetBody, "Technical Diagnostics  ⌄", SUB) {}
            val raw = txt(sheetBody, tech.toString(), 12, DIM, false).apply { visibility = View.GONE }
            tap(toggle) { Anim.toggleExpand(raw) }

            val actions = box(sheetBody, true, 0, 0)
            btn(actions, "Copy Report", SUB) { copyText(report.toString() + tech) }
            btn(actions, "Share", MINT) {
                startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, report.toString() + tech),
                        "Oryvex Filter Report"
                    )
                )
            }
        }
    }

    private fun lookup(ip: String, view: TextView, report: StringBuilder) {
        if (!ip.matches(Regex("[a-fA-F0-9.:]{3,45}"))) return
        view.isEnabled = false
        view.text = "Looking up…"
        Thread {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL("https://ipapi.co/$ip/json/").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4000
                    readTimeout = 4000
                    instanceFollowRedirects = false
                }
                BufferedReader(InputStreamReader(conn.inputStream)).use { reader ->
                    val b = StringBuilder()
                    var line: String?
                    while (reader.readLine().also { line = it } != null && b.length < 16384) {
                        b.append(line)
                    }
                    val data = JSONObject(b.toString())
                    val label = "${data.getString("org")} · ${data.getString("asn")}"
                    main.post {
                        view.text = label
                        report.append("$label\n")
                    }
                }
            } catch (_: Exception) {
                main.post {
                    view.text = "Lookup failed · Tap to retry"
                    view.isEnabled = true
                }
            } finally {
                conn?.disconnect()
            }
        }.start()
    }

    private fun choice(c: LinearLayout, key: String, name: String, def: Int, vararg opts: Int) {
        val prefs = getSharedPreferences("timing", 0)
        val v = prefs.getInt(key, def)
        val labels = Array(opts.size) { "${num(opts[it])} ms" }
        val selected = opts.indexOf(v).coerceAtLeast(0)
        val line = box(c, true, 0, 4).apply { minimumHeight = dp(50) }
        weighted(txt(line, name, 14, INK, false))
        fixed(txt(line, labels[selected], 13, MINT, true))
        tap(line) {
            Ui.picker(this, name, labels, selected) { i ->
                prefs.edit().putInt(key, opts[i]).apply()
                draw(animate = false)
            }
        }
    }

    private fun toggleRow(c: LinearLayout, key: String, label: String, def: Int) {
        val prefs = getSharedPreferences("timing", 0)
        val on = prefs.getInt(key, def) == 1
        val line = box(c, true, 0, 4).apply { minimumHeight = dp(50) }
        weighted(txt(line, label, 14, INK, false))
        val pill = txt(line, if (on) "ON" else "OFF", 12, if (on) BG else DIM, true)
        fixed(pill)
        pill.setPadding(dp(12), dp(5), dp(12), dp(5))
        pill.background = shape(if (on) MINT else SUB, 12)
        tap(line) {
            prefs.edit().putInt(key, if (on) 0 else 1).apply()
            draw(animate = false)
        }
    }

    private fun settings() {
        val prefs = getSharedPreferences("timing", 0)

        // 1. Probe Engine & Timing
        val c = card()
        title(c, "Probe Engine & Timing")
        choice(c, "timeout", "Probe Timeout", 4800, 3000, 4800, 6500, 9000)
        rule(c)
        choice(c, "pause", "Retry Interval", 1500, 1000, 1500, 2500, 5000, 10000)
        rule(c)
        choice(c, "flight", "Airplane Mode Duration", 1100, 800, 1100, 1500, 2000, 3000)
        rule(c)

        val thresh = prefs.getInt("threshold", 3)
        val tLabels = arrayOf("Any Target (1/3)", "At Least 2 Targets (2/3)", "All 3 Targets (3/3)")
        val tRow = box(c, true, 0, 4).apply { minimumHeight = dp(50) }
        weighted(txt(tRow, "Auto-Stop Match Threshold", 14, INK, false))
        fixed(txt(tRow, "$thresh / 3", 13, MINT, true))
        tap(tRow) {
            Ui.picker(this, "Auto-Stop Threshold", tLabels, (thresh - 1).coerceIn(0, 2)) { i ->
                prefs.edit().putInt("threshold", i + 1).apply()
                draw(animate = false)
            }
        }

        btn(c, "Customize Target Domains", SUB) {
            Ui.menu(
                this,
                "Target Endpoints",
                "Tap a slot to customize its HTTPS domain",
                arrayOf(
                    "Slot 1: ${Analysis.HOSTS[2]}",
                    "Slot 2: ${Analysis.HOSTS[3]}",
                    "Slot 3: ${Analysis.HOSTS[4]}",
                    "Reset Default Targets"
                ),
                arrayOf(
                    "Default: telegram.org",
                    "Default: www.youtube.com",
                    "Default: www.instagram.com",
                    "Restore original endpoints"
                )
            ) { idx ->
                if (idx == 3) {
                    Analysis.resetTargets()
                    prefs.edit().apply {
                        for (k in 2..4) remove("target_$k")
                    }.apply()
                    toast("Default targets restored.")
                    draw(animate = false)
                } else {
                    val slot = idx + 2
                    Ui.input(
                        this,
                        "Edit Target Slot ${idx + 1}",
                        "e.g. x.com or discord.com",
                        Analysis.HOSTS[slot],
                        "Save Domain"
                    ) { value ->
                        Analysis.setTarget(slot, value)
                        prefs.edit().putString("target_$slot", Analysis.HOSTS[slot]).apply()
                        toast("Updated target to ${Analysis.HOSTS[slot]}")
                        draw(animate = false)
                    }
                }
            }
        }

        // 2. Radio & Privilege Engine
        val radio = card()
        title(radio, "Radio & Privilege Engine")
        val statusBadge = when {
            RootRadio.available() -> "Built-in Root (su) Ready"
            search.shizukuAllowed() -> "Shizuku Authorized & Running"
            search.shizukuRunning() -> "Shizuku Running (Needs Approval)"
            else -> "Manual Mode Only"
        }
        txt(
            radio,
            "Status: $statusBadge",
            13,
            if (RootRadio.available() || search.shizukuAllowed()) MINT else AMBER,
            true
        )
        val backend = prefs.getInt("backend", 0)
        val bLabels = arrayOf("Auto (Root → Shizuku)", "Prefer Built-in Root (su)", "Prefer Shizuku")
        val bRow = box(radio, true, 0, 4).apply { minimumHeight = dp(50) }
        weighted(txt(bRow, "Airplane Mode Backend", 14, INK, false))
        fixed(
            txt(
                bRow,
                when (backend) {
                    0 -> "Auto"
                    1 -> "Root"
                    else -> "Shizuku"
                },
                13,
                BLUE,
                true
            )
        )
        tap(bRow) {
            Ui.picker(this, "Radio Backend", bLabels, backend) { i ->
                prefs.edit().putInt("backend", i).apply()
                draw(animate = false)
            }
        }
        rule(radio)
        toggleRow(radio, "callGuard", "Call Safety Guard (Skip During Calls)", 1)

        // 3. Alerts & Feedback
        val sound = card()
        title(sound, "Alerts & Notifications")
        toggleRow(sound, "autoCopy", "Auto-Copy Clean IP on Match", 0)
        rule(sound)
        val sActs = box(sound, true, 0, 0)
        btn(sActs, "Test Alert", SUB) {
            try {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                RingtoneManager.getRingtone(applicationContext, uri)?.play()
                val vib = getSystemService(Vibrator::class.java)
                if (vib != null && vib.hasVibrator()) {
                    vib.vibrate(VibrationEffect.createOneShot(250, VibrationEffect.DEFAULT_AMPLITUDE))
                }
                toast("Alert sound & vibration triggered.")
            } catch (_: Exception) {
                toast("Unable to play test alert.")
            }
        }
        btn(sActs, "Channel Settings", SUB) {
            val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            if (getSystemService(NotificationManager::class.java).getNotificationChannel("found") != null) {
                i.action = Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
                i.putExtra(Settings.EXTRA_CHANNEL_ID, "found")
            }
            startActivity(i)
        }

        // 4. Privacy & Data
        val db = card()
        title(db, "Privacy & Local Storage")
        toggleRow(db, "publicIp", "Public IP Recording (ipify)", 1)
        hint(db, "Up to 500 recent probes are stored locally on-device in SQLite.")
        btn(db, "Reset All Settings to Default", SUB) {
            Ui.confirm(
                this,
                "Reset Settings?",
                "All timings, custom target domains, and preferences will be restored to defaults.",
                "Reset",
                false,
                {
                    prefs.edit().clear().apply()
                    Analysis.resetTargets()
                    toast("Settings reset to defaults.")
                    draw(animate = false)
                }
            )
        }
        btn(db, "Clear All Probe History", 0xff3b1526.toInt()) {
            Ui.confirm(
                this,
                "Clear Probe History?",
                "This permanently deletes all saved local probe records from your device.",
                "Delete All",
                true,
                {
                    Monitor.records.execute {
                        try {
                            Store(applicationContext).use { st -> st.clear() }
                            main.post { reload() }
                        } catch (_: Exception) {
                            main.post { toast("Failed to clear history.") }
                        }
                    }
                }
            )
        }.setTextColor(ROSE)
    }

    private fun draw(animate: Boolean) {
        if (!::root.isInitialized) return
        val offset = scroll?.scrollY ?: 0
        root.removeAllViews()

        val header = box(root, true, 0, 0)
        header.addView(Art.Icon(this, 4, INK), dp(34), dp(34))
        weighted(txt(header, "  Oryvex Filter", 21, INK, true))
        val help = txt(header, "Guide", 14, MINT, true).apply {
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = shape(0xff11253a.toInt(), 12)
            minHeight = dp(38)
        }
        fixed(help)
        tap(help) { helpPage() }

        val curScroll = ScrollView(this).apply { overScrollMode = View.OVER_SCROLL_NEVER }
        scroll = curScroll
        root.addView(curScroll, LinearLayout.LayoutParams(-1, 0, 1f))
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        curScroll.addView(body)
        nav()
        curScroll.post { curScroll.scrollTo(0, offset) }

        if (Monitor.storageError) hint(body, "Unable to read or write local history.")

        when (page) {
            1 -> history()
            2 -> settings()
            3 -> about()
            else -> home()
        }

        if (animate) {
            Anim.staggerEnter(body, resources.displayMetrics.density)
        }
    }

    private fun home() {
        val m = Monitor.live
        val live = m != null
        val n = snap.cm.activeNetwork
        val issue = snap.issue(n)
        val same = Monitor.row != null && issue.isEmpty() && Monitor.link == snap.fingerprint(n)
        val score = if (same) Analysis.score(Monitor.row!!, Monitor.family) else -1

        val hero = box(body, true, 0, 12).apply { background = Art.Sky() }
        val words = box(hero, false, 0, 4)
        weighted(words)

        val statusMeta = box(words, true, 0, 0)
        if (live) {
            statusMeta.addView(Art.PulseDot(this, MINT), dp(16), dp(16))
        }
        txt(
            statusMeta,
            "${if (live) " " else ""}IPv${Monitor.family}  ·  ${num(Monitor.tries)} attempts",
            12,
            BLUE,
            true
        )

        val heroHeadline = when {
            live -> "Probing…"
            same -> when {
                score == 3 -> "Unfiltered"
                score < 0 -> "Inconclusive"
                else -> "${num(score)} / 3 Targets"
            }
            else -> "Ready to Probe"
        }
        txt(words, heroHeadline, 19, if (live || !same) INK else shade(score), true)

        var networkName = "No Network"
        val cap = snap.cm.getNetworkCapabilities(n)
        if (cap != null) {
            networkName = if (cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) "Wi-Fi" else "Cellular"
            if (cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                try {
                    val tm = getSystemService(TelephonyManager::class.java)
                        .createForSubscriptionId(SubscriptionManager.getDefaultDataSubscriptionId())
                    val op = tm.networkOperatorName
                    if (!op.isNullOrEmpty()) networkName = op
                    networkName += when (tm.dataNetworkType) {
                        13 -> "  ·  LTE"
                        20 -> "  ·  5G"
                        else -> ""
                    }
                } catch (_: RuntimeException) {
                }
            }
        }
        txt(words, networkName, 13, INK, true)
        if (live || !same) {
            txt(words, Monitor.status, 12, DIM, false)
        } else {
            txt(
                words,
                SimpleDateFormat("yyyy-MM-dd  HH:mm:ss", Locale.US).format(Date(Monitor.tested)),
                12,
                DIM,
                false
            )
        }

        val size = dp(if (resources.configuration.screenWidthDp < 355) 104 else 136)
        hero.addView(Art.Earth(this, live, score), size, size)

        if (issue.isNotEmpty() && !live) txt(body, issue, 13, AMBER, false)

        if (live) {
            btn(body, "Stop Monitoring", 0xff3b1526.toInt()) {
                if (Monitor.live === m && m!!.active) m.finish("Monitoring stopped", false)
            }.setTextColor(ROSE)
        } else {
            val actions = box(body, true, 0, 0)
            btn(actions, "Run Probe", MINT) { runTest(false, true, false) }
            btn(actions, "Auto Monitor", SUB) {
                Ui.menu(
                    this,
                    "Auto Monitor (IPv${Monitor.family})",
                    "Select a background monitoring mode",
                    arrayOf(
                        "Continuous Monitoring",
                        "Automated Airplane Mode",
                        "Shizuku & Root Setup Guide"
                    ),
                    arrayOf(
                        "Polls Wi-Fi or cellular without changing network state",
                        "Cycles cellular IP automatically via Built-in Root or Shizuku",
                        "Step-by-step guide for Wireless Debugging & Shizuku"
                    )
                ) { i ->
                    if (i == 2) guide(0) else choose(i == 1)
                }
            }
        }

        val head = box(body, true, 0, 0)
        weighted(txt(head, "Target Reachability", 16, INK, true))
        val detail = txt(head, "Details  ›", 13, MINT, true).apply { minHeight = dp(42) }
        fixed(detail)
        tap(detail) {
            if (!same) {
                toast("Run a probe first.")
                return@tap
            }
            val t = StringBuilder()
            for (f in intArrayOf(4, 6)) {
                t.append("IPv$f\n")
                for (i in 0 until 5) {
                    val q = Monitor.row?.optJSONObject("p$f$i")
                    val statusText = when {
                        q == null -> "No result"
                        q.optInt("http") > 0 -> "HTTP ${q.optInt("http")}"
                        else -> "Blocked"
                    }
                    t.append("${Analysis.LABEL[i]}  ·  $statusText\n")
                }
                t.append("\n")
            }
            Ui.sheet(this, "Latest Probe Snapshot", "Dual-stack HTTP response summary") { content, _ ->
                txt(content, t.toString().trim(), 13, INK, false)
            }
        }

        val list = box(body, false, CARD, 10)
        val pick = box(list, true, 0, 0)
        weighted(txt(pick, "Endpoint", 12, DIM, true))
        for (ip in intArrayOf(4, 6)) {
            btn(pick, "IPv$ip", if (ip == Monitor.family) 0xff11253a.toInt() else 0) {
                if (Monitor.live != null) {
                    toast("Wait for the current probe to finish.")
                    return@btn
                }
                Monitor.family = ip
                draw(animate = false)
            }.setTextColor(if (ip == Monitor.family) MINT else DIM)
        }

        for (i in 2..4) {
            if (i > 2) rule(list)
            val line = box(list, true, 0, 2)
            val label = box(line, true, 0, 0)
            weighted(label)
            label.addView(Art.Icon(this, i + 5, INK), dp(20), dp(20))
            weighted(txt(label, "  ${Analysis.LABEL[i]}", 13, INK, true))
            for (f in intArrayOf(4, 6)) {
                val q = if (same) Monitor.row?.optJSONObject("p$f$i") else null
                val cell = txt(
                    line,
                    when {
                        q == null -> "—"
                        Analysis.ok(q) -> "Reachable"
                        else -> "Blocked"
                    },
                    13,
                    when {
                        q == null -> DIM
                        Analysis.ok(q) -> MINT
                        else -> ROSE
                    },
                    true
                )
                weighted(cell)
                cell.gravity = Gravity.CENTER
                cell.minHeight = dp(38)
            }
        }
        plot()
    }

    private fun about() {
        val top = card()
        title(top, "Oryvex Filter  ·  1.1.0")
        txt(top, "Created by Muvixo  ·  100% Kotlin Edition", 14, MINT, true)
        hint(top, "Censorship reachability diagnostics and automated unfiltered IP monitor for Android.")

        val legal = card()
        title(legal, "License & Brand Protection")
        hint(
            legal,
            "Copyright © 2026 Muvixo. All Rights Reserved.\n\n" +
                "Oryvex Filter is proprietary source-available software. Copying, cloning, " +
                "redistributing, or using the Oryvex, Oryvex Filter, or Muvixo names, logos, or " +
                "brand assets without prior written authorization is strictly prohibited."
        )

        val third = card()
        title(third, "Third-Party Components")
        hint(
            third,
            "• Kotlin Standard Library (Apache License 2.0)\n" +
                "• Shizuku API (Apache License 2.0)\n" +
                "• Noto Sans Typography (SIL Open Font License 1.1)"
        )
    }

    private fun helpPage() {
        Ui.sheet(this, "How Oryvex Filter Works", "Created by Muvixo") { content, handle ->
            hint(
                content,
                "Oryvex Filter measures direct HTTPS reachability over both IPv4 and IPv6 and helps locate unfiltered carrier IP ranges."
            )
            txt(content, "Oryvex Filter is not a VPN or proxy. Disable VPNs before running a probe.", 13, AMBER, true)
            val items = arrayOf(
                "Run Probe" to "Instant dual-stack reachability & latency snapshot.",
                "Continuous Monitoring" to "Polls Wi-Fi or cellular in the background with no link reset.",
                "Automated Airplane Mode" to "Uses Built-in Root (su) on rooted devices or Shizuku on non-rooted devices to cycle cellular IP until your match threshold is reached.",
                "Custom Targets & Prefixes" to "Configure custom domains in Settings and track top /24 ranges in History."
            )
            for ((k, desc) in items) {
                val c = box(content, false, 0xff142038.toInt(), 12)
                txt(c, k, 14, MINT, true)
                hint(c, desc)
            }
            btn(content, "Open Shizuku & Root Setup Guide", MINT) {
                handle.dismiss { guide(0) }
            }
        }
    }

    fun guide(step: Int) {
        val names = arrayOf(
            "Built-in Root or Shizuku",
            "Enable Developer Options",
            "Start Wireless Pairing",
            "Enable Wireless Debugging",
            "Get 6-Digit Pairing Code",
            "Enter Code in Notification",
            "Start Shizuku Service",
            "Run Automated Airplane Mode"
        )
        Ui.sheet(this, names[step], "Setup Guide  ·  Step ${num(step + 1)} of 8") { c, handle ->
            val track = box(c, true, 0, 0)
            for (j in 0 until 8) {
                val v = View(this).apply { background = shape(if (j <= step) MINT else SUB, 3) }
                val lp = LinearLayout.LayoutParams(0, dp(4), 1f).apply { marginEnd = dp(4) }
                track.addView(v, lp)
            }
            val launchShizuku = {
                try {
                    val launchIntent = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                    if (launchIntent != null) startActivity(launchIntent)
                    else toast("Open Shizuku from your app launcher.")
                } catch (_: Exception) {
                    toast("Open Shizuku from your app launcher.")
                }
            }
            when (step) {
                0 -> {
                    txt(
                        c,
                        if (RootRadio.available()) "Built-in Root (su) detected — no external Shizuku app needed!"
                        else "For non-rooted devices, install Shizuku v13+ (one-time setup).",
                        14,
                        MINT,
                        true
                    )
                    hint(c, "Single probes and Continuous Monitoring work immediately with zero setup.")
                    btn(c, "Google Play Store (Shizuku)", SUB) {
                        open("https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api")
                    }
                    btn(c, "Official Shizuku Website", SUB) {
                        open("https://shizuku.rikka.app/download/")
                    }
                }
                1 -> hint(c, "Open Settings → About Phone → Software Information and tap 'Build number' 7 times to unlock Developer Options.")
                2 -> {
                    hint(c, "Connect to trusted Wi-Fi, open Shizuku, tap 'Pairing' under Wireless Debugging, and allow notifications.")
                    btn(c, "Open Shizuku", SUB, launchShizuku)
                }
                3 -> {
                    hint(c, "In Developer Options, enable 'Wireless debugging' and tap the text label itself to open its details.")
                    btn(c, "Open Developer Options", SUB) {
                        try {
                            startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
                        } catch (_: Exception) {
                            toast("Open Developer Options from system Settings.")
                        }
                    }
                }
                4 -> hint(c, "Tap 'Pair device with pairing code' and keep the 6-digit code dialog visible.")
                5 -> hint(c, "Pull down the notification shade, tap 'Enter pairing code' on the Shizuku notification, enter the 6-digit code, and submit.")
                6 -> {
                    hint(c, "Return to Shizuku and tap 'Start' under Wireless Debugging until it shows 'Shizuku is running'.")
                    btn(c, "Open Shizuku", SUB, launchShizuku)
                }
                7 -> hint(
                    c,
                    "1. Disable Wi-Fi & VPN, and enable Cellular Data.\n" +
                        "2. Return to Oryvex Filter → Auto Monitor → Automated Airplane Mode.\n" +
                        "3. Approve the permission prompts and start hunting unfiltered IPs."
                )
            }
            val navRow = box(c, true, 0, 0)
            (navRow.layoutParams as LinearLayout.LayoutParams).topMargin = dp(12)
            if (step > 0) {
                btn(navRow, "Back", SUB) { handle.dismiss { guide(step - 1) } }
            }
            btn(navRow, if (step == 7) "Done" else "Next", MINT) {
                handle.dismiss {
                    if (step < 7) guide(step + 1) else go(0)
                }
            }
        }
    }

    companion object {
        const val BG = 0xff070b14.toInt()
        const val CARD = 0xff0f172a.toInt()
        const val SUB = 0xff1a2540.toInt()
        const val INK = 0xfff1f5f9.toInt()
        const val BLUE = 0xff818cf8.toInt()
        const val DIM = 0xff94a3b8.toInt()
        const val MINT = 0xff22d3ee.toInt()
        const val AMBER = 0xfffbbf24.toInt()
        const val ROSE = 0xfffb7185.toInt()

        @JvmStatic
        fun shade(score: Int): Int = when {
            score < 0 -> DIM
            score == 3 -> MINT
            score == 0 -> ROSE
            else -> AMBER
        }
    }
}
