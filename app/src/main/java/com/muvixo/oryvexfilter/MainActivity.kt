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
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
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
    private lateinit var stage: FrameLayout
    private lateinit var contentColumn: LinearLayout
    private lateinit var body: LinearLayout
    private var dock: LinearLayout? = null
    private var bannerView: TextView? = null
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
    private var insetTop = 0
    private var insetBottom = 0
    private var insetLeft = 0
    private var insetRight = 0

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        fonts()
        loadTargets()
        snap = Snapshot(this)

        stage = FrameLayout(this).apply {
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xff050811.toInt(), 0xff091326.toInt(), 0xff050811.toInt())
            )
            setOnApplyWindowInsetsListener { _, insets ->
                @Suppress("DEPRECATION")
                insetLeft = insets.systemWindowInsetLeft
                @Suppress("DEPRECATION")
                insetTop = insets.systemWindowInsetTop
                @Suppress("DEPRECATION")
                insetRight = insets.systemWindowInsetRight
                @Suppress("DEPRECATION")
                insetBottom = insets.systemWindowInsetBottom
                applyInsets()
                insets
            }
        }

        contentColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        stage.addView(
            contentColumn,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            )
        setContentView(stage)
        draw(animate = true)
    }

    private fun applyInsets() {
        contentColumn.setPadding(
            dp(16) + insetLeft,
            dp(10) + insetTop,
            dp(16) + insetRight,
            0
        )
        dock?.let { d ->
            val lp = d.layoutParams as FrameLayout.LayoutParams
            lp.setMargins(dp(16) + insetLeft, 0, dp(16) + insetRight, dp(12) + insetBottom)
            d.layoutParams = lp
        }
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

    private fun glassCard(radius: Int = 22, accentStroke: Int = 0x2638bdf8): GradientDrawable =
        GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xff111c33.toInt(), 0xff0c1426.toInt())
        ).apply {
            cornerRadius = dp(radius).toFloat()
            setStroke(maxOf(1, dp(1)), accentStroke)
        }

    fun box(parent: LinearLayout, row: Boolean, color: Int, pad: Int): LinearLayout {
        val v = LinearLayout(this).apply {
            orientation = if (row) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
            if (color != 0) {
                background = if (color == CARD) glassCard(22) else shape(color, 16)
            }
        }
        val lp = LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(if (color == CARD) 12 else 4)
        }
        parent.addView(v, lp)
        return v
    }

    private fun card(stroke: Int = 0x2638bdf8): LinearLayout =
        box(body, false, CARD, 16).apply {
            background = glassCard(22, stroke)
        }

    private fun sectionLabel(parent: LinearLayout, text: String) {
        val t = txt(parent, text.uppercase(Locale.US), 11, BLUE, true).apply {
            letterSpacing = 0.12f
            setPadding(dp(4), dp(14), 0, dp(2))
        }
        (t.layoutParams as LinearLayout.LayoutParams).topMargin = dp(4)
    }

    fun txt(p: LinearLayout, s: String, size: Int, color: Int, bold: Boolean): TextView {
        val t = TextView(this).apply {
            text = s
            textSize = size.toFloat()
            setTextColor(color)
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            textDirection = View.TEXT_DIRECTION_LTR
            setPadding(0, dp(3), 0, dp(3))
            setLineSpacing(dp(2).toFloat(), 1.06f)
            typeface = if (bold) strong else regular
        }
        p.addView(t, LinearLayout.LayoutParams(-1, -2))
        return t
    }

    fun weighted(v: View) {
        v.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
    }

    fun btn(p: LinearLayout, title: String, color: Int, run: () -> Unit): TextView {
        val isPrimary = color == MINT
        val t = txt(p, title, 14, if (isPrimary) 0xff04101f.toInt() else INK, true).apply {
            gravity = Gravity.CENTER
            minHeight = dp(48)
            background = when {
                isPrimary -> GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(0xff22d3ee.toInt(), 0xff38bdf8.toInt(), 0xff6366f1.toInt())
                ).apply { cornerRadius = dp(16).toFloat() }
                color == 0 -> shape(0, 14)
                else -> shape(color, 16).apply {
                    setStroke(maxOf(1, dp(1)), 0x2a94a3b8)
                }
            }
            setPadding(dp(10), dp(6), dp(10), dp(6))
            isFocusable = true
        }
        tap(t, run)
        val row = p.orientation == LinearLayout.HORIZONTAL
        val lp = LinearLayout.LayoutParams(if (row) 0 else -1, -2, if (row) 1f else 0f).apply {
            if (row && p.childCount > 1) marginStart = dp(8)
            if (!row) topMargin = dp(10)
        }
        t.layoutParams = lp
        return t
    }

    private fun hint(p: LinearLayout, s: String) {
        txt(p, s, 13, DIM, false)
    }

    private fun title(p: LinearLayout, s: String) {
        txt(p, s, 16, INK, true)
    }

    /** Sleek in-app floating glass toast pill at top of screen. */
    fun toast(s: String) {
        main.post {
            bannerView?.let { stage.removeView(it) }
            val tv = TextView(this).apply {
                text = s
                textSize = 13f
                setTextColor(INK)
                typeface = strong
                gravity = Gravity.CENTER
                setPadding(dp(18), dp(11), dp(18), dp(11))
                elevation = dp(24).toFloat()
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(0xf0132240.toInt(), 0xf0111d36.toInt())
                ).apply {
                    cornerRadius = dp(24).toFloat()
                    setStroke(maxOf(1, dp(1)), 0x6622d3ee)
                }
            }
            val lp = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL
            ).apply {
                setMargins(dp(20), dp(16) + insetTop, dp(20), 0)
            }
            bannerView = tv
            stage.addView(tv, lp)
            Anim.bannerShow(tv, resources.displayMetrics.density) {
                if (bannerView === tv) {
                    stage.removeView(tv)
                    bannerView = null
                }
            }
        }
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
            shape(Color.WHITE, 16)
        )
        Anim.pressScale(v)
    }

    private fun rule(p: LinearLayout) {
        val d = View(this).apply { setBackgroundColor(0x1f94a3b8) }
        val lp = LinearLayout.LayoutParams(-1, maxOf(1, dp(1))).apply {
            topMargin = dp(4)
            bottomMargin = dp(4)
        }
        p.addView(d, lp)
    }

    fun fixed(t: TextView) {
        t.layoutParams = LinearLayout.LayoutParams(-2, -2)
    }

    private fun pill(parent: LinearLayout, text: String, fg: Int, bg: Int, stroke: Int = 0): TextView {
        val t = txt(parent, text, 11, fg, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = shape(bg, 14).apply {
                if (stroke != 0) setStroke(maxOf(1, dp(1)), stroke)
            }
        }
        fixed(t)
        return t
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

    /** Floating Neo-Glassmorphic bottom dock navigation bar. */
    private fun buildFloatingDock(animateActive: Boolean) {
        dock?.let { stage.removeView(it) }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            elevation = dp(20).toFloat()
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xeb121e38.toInt(), 0xf2091124.toInt())
            ).apply {
                cornerRadius = dp(28).toFloat()
                setStroke(maxOf(1, dp(1)), 0x4438bdf8)
            }
        }

        val names = arrayOf("Home", "History", "Settings", "About")
        val icons = intArrayOf(0, 1, 3, 13)
        for (i in 0 until 4) {
            val active = i == page
            val col = if (active) MINT else DIM
            val tab = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(6), dp(7), dp(6), dp(7))
                if (active) {
                    background = GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(0x2822d3ee, 0x226366f1)
                    ).apply {
                        cornerRadius = dp(22).toFloat()
                        setStroke(maxOf(1, dp(1)), 0x5522d3ee)
                    }
                }
            }
            tab.addView(Art.Icon(this, icons[i], col), dp(21), dp(21))
            val lbl = txt(tab, names[i], 11, col, active).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(2), 0, 0)
            }
            fixed(lbl)
            bar.addView(tab, LinearLayout.LayoutParams(0, -2, 1f))
            if (active && animateActive) Anim.popIn(tab)
            tap(tab) { go(i) }
        }

        val lp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM
        ).apply {
            setMargins(dp(16) + insetLeft, 0, dp(16) + insetRight, dp(12) + insetBottom)
        }
        dock = bar
        stage.addView(bar, lp)
    }

    private fun stamp(r: JSONObject): String =
        SimpleDateFormat("yyyy-MM-dd  HH:mm:ss", Locale.US).format(Date(r.optLong("time")))

    private fun result(r: JSONObject, ip: Int): String {
        val n = Analysis.score(r, ip)
        return if (n < 0) "Inconclusive" else "${num(n)} / 3"
    }

    private fun data(ip: Int): List<JSONObject> =
        rows.filter { it.optBoolean("dual") || it.optInt("family", ip) == ip }

    private fun engineTag(): Pair<String, Int> = when {
        RootRadio.available() -> "Root su" to MINT
        search.shizukuAllowed() -> "Shizuku" to MINT
        search.shizukuRunning() -> "Shizuku ?" to AMBER
        else -> "Manual" to DIM
    }

    private fun plot() {
        val ip = Monitor.family
        val a = data(ip)
        val c = card()
        val head = box(c, true, 0, 0)
        weighted(titleView(head, "Reachability Trend"))
        pill(head, "IPv$ip", BLUE, 0x226366f1, 0x44818cf8)
        if (a.isEmpty()) {
            hint(c, "Trend waveform appears after your first probe.")
            return
        }
        val note = txt(
            c,
            "${result(a[0], ip)}   ·   ${stamp(a[0])}",
            13,
            shade(Analysis.score(a[0], ip)),
            true
        )
        c.addView(
            Art.Trace(this, a, ip) { i ->
                val r = a[i]
                note.text = "${result(r, ip)}   ·   ${stamp(r)}"
                note.setTextColor(shade(Analysis.score(r, ip)))
            },
            -1,
            dp(92)
        )
        hint(c, "Drag or tap along the timeline to inspect any probe.")
    }

    private fun titleView(parent: LinearLayout, s: String): TextView = txt(parent, s, 16, INK, true)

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

    private fun segmented(parent: LinearLayout, options: Array<String>, activeIndex: Int, onPick: (Int) -> Unit) {
        val track = box(parent, true, 0xff080f1f.toInt(), 4).apply {
            background = shape(0xff080f1f.toInt(), 16).apply {
                setStroke(maxOf(1, dp(1)), 0x2238bdf8)
            }
        }
        for (i in options.indices) {
            val active = i == activeIndex
            val item = txt(track, options[i], 13, if (active) MINT else DIM, true).apply {
                gravity = Gravity.CENTER
                minHeight = dp(38)
                background = if (active) {
                    GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(0x3022d3ee, 0x246366f1)
                    ).apply {
                        cornerRadius = dp(12).toFloat()
                        setStroke(maxOf(1, dp(1)), 0x5522d3ee)
                    }
                } else {
                    null
                }
            }
            weighted(item)
            tap(item) { onPick(i) }
        }
    }

    private fun history() {
        val head = box(body, true, 0, 0)
        val left = box(head, false, 0, 0)
        weighted(left)
        txt(left, "Probe History", 21, INK, true)
        val spans = Analysis.spans(rows, filter)
        hint(left, "${num(rows.size)} probes · ${num(spans.size)} sessions")

        val exp = pill(head, "Export JSON  ›", MINT, 0x2022d3ee, 0x5522d3ee).apply {
            minHeight = dp(36)
        }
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

        segmented(body, arrayOf("Probes", "Sessions"), if (grouped) 1 else 0) { idx ->
            grouped = idx == 1
            limit = 20
            draw(animate = true)
        }

        segmented(body, arrayOf("IPv4", "IPv6"), if (filter == 6) 1 else 0) { idx ->
            filter = if (idx == 1) 6 else 4
            draw(animate = false)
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

        // Bento KPI Summary Card
        val summary = card()
        title(summary, "Performance Overview")
        val stats = box(summary, true, 0, 0)
        val labels = arrayOf("Total Probes", "Full Match", "Success Rate")
        val vals = arrayOf(
            num(a.size),
            num(ok),
            if (valid == 0) "—" else "${num((100f * ok / valid).roundToInt())}%"
        )
        for (i in 0 until 3) {
            val tile = box(stats, false, 0xff0a1326.toInt(), 10).apply {
                background = shape(0xff0a1326.toInt(), 14).apply {
                    setStroke(maxOf(1, dp(1)), 0x1f38bdf8)
                }
            }
            val lp = LinearLayout.LayoutParams(0, -2, 1f).apply {
                if (i > 0) marginStart = dp(6)
                topMargin = dp(6)
            }
            tile.layoutParams = lp
            txt(tile, vals[i], 20, if (i == 0) INK else MINT, true).gravity = Gravity.CENTER
            txt(tile, labels[i], 11, DIM, false).gravity = Gravity.CENTER
        }
        rule(summary)
        val lastRow = box(summary, true, 0, 0)
        weighted(txt(lastRow, "Last Unfiltered Match", 13, DIM, false))
        fixed(
            txt(
                lastRow,
                if (last == null) "None yet" else "${last.optString("operator")} · ${stamp(last).substring(11)}",
                12,
                if (last == null) DIM else MINT,
                true
            )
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
                pill(
                    row,
                    "${num(g.full)}/${num(g.valid())} · ${num(pct)}%",
                    if (pct > 0) MINT else DIM,
                    if (pct > 0) 0x2022d3ee else 0x1894a3b8
                )
                if (++shown >= 4) break
            }
            if (shown == 0) hint(px, "No valid prefix observations yet.")
        }

        segmented(body, arrayOf("All Probes", "Matches Only"), if (successOnly) 1 else 0) { idx ->
            successOnly = idx == 1
            draw(animate = false)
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
        val c = box(parent, false, CARD, 14)
        val l = box(c, true, 0, 0)
        weighted(txt(l, network(r), 15, INK, true))
        fixed(txt(l, stamp(r), 11, DIM, false))

        val badges = box(c, true, 0, 0)
        for (f in intArrayOf(4, 6)) {
            val score = Analysis.score(r, f)
            val color = shade(score)
            val t = txt(badges, "IPv$f  ·  ${result(r, f)}", 12, color, true)
            weighted(t)
            t.gravity = Gravity.CENTER
            t.minHeight = dp(34)
            t.background = shape(0x1a000000 or (color and 0xffffff), 12).apply {
                setStroke(maxOf(1, dp(1)), 0x33000000 or (color and 0xffffff))
            }
            (t.layoutParams as LinearLayout.LayoutParams).marginEnd = if (f == 4) dp(6) else 0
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
        pill(line, labels[selected], MINT, 0x1e22d3ee, 0x4422d3ee)
        tap(line) {
            Ui.picker(this, name, labels, selected) { i ->
                prefs.edit().putInt(key, opts[i]).apply()
                draw(animate = false)
            }
        }
    }

    /** Modern native pill toggle switch with sliding glowing thumb knob. */
    private fun toggleRow(c: LinearLayout, key: String, label: String, def: Int) {
        val prefs = getSharedPreferences("timing", 0)
        val on = prefs.getInt(key, def) == 1
        val line = box(c, true, 0, 4).apply { minimumHeight = dp(50) }
        weighted(txt(line, label, 14, INK, false))

        val track = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                if (on) intArrayOf(0xff22d3ee.toInt(), 0xff6366f1.toInt())
                else intArrayOf(0xff1b2742.toInt(), 0xff1b2742.toInt())
            ).apply {
                cornerRadius = dp(15).toFloat()
                setStroke(maxOf(1, dp(1)), if (on) 0x6622d3ee else 0x3394a3b8)
            }
        }
        val thumb = View(this).apply {
            background = shape(if (on) 0xffffffff.toInt() else 0xff94a3b8.toInt(), 11)
            elevation = dp(4).toFloat()
        }
        val thumbLp = FrameLayout.LayoutParams(
            dp(20),
            dp(20),
            (if (on) Gravity.END else Gravity.START) or Gravity.CENTER_VERTICAL
        ).apply {
            setMargins(dp(4), 0, dp(4), 0)
        }
        track.addView(thumb, thumbLp)
        line.addView(track, LinearLayout.LayoutParams(dp(48), dp(28)))

        tap(line) {
            prefs.edit().putInt(key, if (on) 0 else 1).apply()
            draw(animate = false)
        }
    }

    private fun settings() {
        val prefs = getSharedPreferences("timing", 0)

        sectionLabel(body, "Probe Engine & Targets")
        val c = card()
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
        pill(tRow, "$thresh / 3", MINT, 0x1e22d3ee, 0x4422d3ee)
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

        sectionLabel(body, "Radio & Privilege Engine")
        val radio = card()
        val statusBadge = when {
            RootRadio.available() -> "Built-in Root (su) Ready"
            search.shizukuAllowed() -> "Shizuku Authorized & Running"
            search.shizukuRunning() -> "Shizuku Running (Needs Approval)"
            else -> "Manual Mode Only"
        }
        val ready = RootRadio.available() || search.shizukuAllowed()
        val stRow = box(radio, true, 0, 2)
        weighted(txt(stRow, "Privilege Status", 13, DIM, false))
        pill(stRow, statusBadge, if (ready) MINT else AMBER, if (ready) 0x1e22d3ee else 0x22fbbf24)
        rule(radio)

        val backend = prefs.getInt("backend", 0)
        val bLabels = arrayOf("Auto (Root → Shizuku)", "Prefer Built-in Root (su)", "Prefer Shizuku")
        val bRow = box(radio, true, 0, 4).apply { minimumHeight = dp(50) }
        weighted(txt(bRow, "Airplane Mode Backend", 14, INK, false))
        pill(
            bRow,
            when (backend) {
                0 -> "Auto"
                1 -> "Root"
                else -> "Shizuku"
            },
            BLUE,
            0x226366f1,
            0x44818cf8
        )
        tap(bRow) {
            Ui.picker(this, "Radio Backend", bLabels, backend) { i ->
                prefs.edit().putInt("backend", i).apply()
                draw(animate = false)
            }
        }
        rule(radio)
        toggleRow(radio, "callGuard", "Call Safety Guard (Skip During Calls)", 1)

        sectionLabel(body, "Alerts & Automation")
        val sound = card()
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

        sectionLabel(body, "Privacy & Local Storage")
        val db = card()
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
        if (!::contentColumn.isInitialized) return
        val offset = scroll?.scrollY ?: 0
        contentColumn.removeAllViews()

        // Modern Top App Bar
        val header = box(contentColumn, true, 0, 0).apply {
            setPadding(0, dp(2), 0, dp(10))
        }
        val logoBox = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0x3022d3ee, 0x266366f1)
            ).apply {
                cornerRadius = dp(14).toFloat()
                setStroke(maxOf(1, dp(1)), 0x5522d3ee)
            }
            setPadding(dp(7), dp(7), dp(7), dp(7))
        }
        logoBox.addView(Art.Icon(this, 4, MINT), dp(22), dp(22))
        header.addView(logoBox, LinearLayout.LayoutParams(dp(38), dp(38)))

        val brandCol = box(header, false, 0, 0).apply {
            setPadding(dp(10), 0, 0, 0)
        }
        weighted(brandCol)
        txt(brandCol, "Oryvex Filter", 18, INK, true).setPadding(0, 0, 0, 0)
        txt(brandCol, "by Muvixo  ·  v1.2", 11, DIM, false).setPadding(0, 0, 0, 0)

        val (engLabel, engCol) = engineTag()
        val engPill = pill(header, "● $engLabel", engCol, 0x1a000000 or (engCol and 0xffffff), 0x44000000 or (engCol and 0xffffff))
        (engPill.layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8)

        val help = txt(header, "?", 15, MINT, true).apply {
            gravity = Gravity.CENTER
            minWidth = dp(36)
            minHeight = dp(36)
            background = shape(0xff13203b.toInt(), 18).apply {
                setStroke(maxOf(1, dp(1)), 0x4438bdf8)
            }
        }
        fixed(help)
        tap(help) { helpPage() }

        val curScroll = ScrollView(this).apply {
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
        }
        scroll = curScroll
        contentColumn.addView(curScroll, LinearLayout.LayoutParams(-1, 0, 1f))

        body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // Generous bottom clearance so content glides smoothly behind the floating dock
            setPadding(0, dp(2), 0, dp(104) + insetBottom)
        }
        curScroll.addView(body)
        buildFloatingDock(animateActive = animate)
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

        // 1. Hero Glassmorphic Telemetry Card
        val heroStroke = when {
            live -> 0x7722d3ee
            same && score == 3 -> 0x8822d3ee.toInt()
            same && score == 0 -> 0x66fb7185
            else -> 0x386366f1
        }
        val hero = box(body, true, 0, 16).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xff142544.toInt(), 0xff0d172d.toInt(), 0xff091124.toInt())
            ).apply {
                cornerRadius = dp(26).toFloat()
                setStroke(maxOf(1, dp(1)), heroStroke)
            }
            elevation = dp(10).toFloat()
        }
        val words = box(hero, false, 0, 2)
        weighted(words)

        val statusMeta = box(words, true, 0, 0)
        if (live) {
            statusMeta.addView(Art.PulseDot(this, MINT), dp(16), dp(16))
        }
        pill(
            statusMeta,
            if (live) "LIVE  ·  IPv${Monitor.family}  ·  #${num(Monitor.tries)}"
            else "IPv${Monitor.family}  ·  ${num(Monitor.tries)} attempts",
            if (live) MINT else BLUE,
            if (live) 0x2622d3ee else 0x226366f1,
            if (live) 0x5522d3ee else 0x33818cf8
        )

        val heroHeadline = when {
            live -> "Probing…"
            same -> when {
                score == 3 -> "Unfiltered"
                score < 0 -> "Inconclusive"
                else -> "${num(score)} / 3 Targets"
            }
            else -> "Ready"
        }
        txt(words, heroHeadline, 24, if (live || !same) INK else shade(score), true).apply {
            setPadding(0, dp(6), 0, dp(2))
        }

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
                SimpleDateFormat("HH:mm:ss  ·  yyyy-MM-dd", Locale.US).format(Date(Monitor.tested)),
                12,
                DIM,
                false
            )
        }

        val size = dp(if (resources.configuration.screenWidthDp < 355) 108 else 138)
        hero.addView(Art.Earth(this, live, score), size, size)

        if (issue.isNotEmpty() && !live) {
            val warn = box(body, true, 0xff2b1f0d.toInt(), 12).apply {
                background = shape(0x28fbbf24, 16).apply {
                    setStroke(maxOf(1, dp(1)), 0x55fbbf24)
                }
            }
            txt(warn, "⚠  $issue", 12, AMBER, true)
        }

        // 2. Quick-Stat Bento Telemetry Row
        val latestIp = if (same) Monitor.row?.optString("ip${Monitor.family}").orEmpty() else ""
        val aData = data(Monitor.family)
        var validCnt = 0
        var matchCnt = 0
        for (r in aData) {
            val sc = Analysis.score(r, Monitor.family)
            if (sc >= 0) validCnt++
            if (sc == 3) matchCnt++
        }
        val rateText = if (validCnt == 0) "—" else "${num((100f * matchCnt / validCnt).roundToInt())}%"
        val (engName, engColor) = engineTag()

        val bento = box(body, true, 0, 0)
        (bento.layoutParams as LinearLayout.LayoutParams).topMargin = dp(10)

        fun bentoTile(label: String, value: String, valueColor: Int, first: Boolean, onClick: (() -> Unit)? = null) {
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = glassCard(18, 0x2238bdf8)
            }
            val lp = LinearLayout.LayoutParams(0, -2, 1f).apply {
                if (!first) marginStart = dp(8)
            }
            bento.addView(tile, lp)
            txt(tile, label.uppercase(Locale.US), 10, DIM, true).apply {
                letterSpacing = 0.08f
                setPadding(0, 0, 0, dp(2))
            }
            txt(tile, value, 13, valueColor, true).apply {
                isSingleLine = true
                setPadding(0, 0, 0, 0)
            }
            if (onClick != null) tap(tile, onClick)
        }

        bentoTile(
            "Active IP",
            latestIp.ifEmpty { "Tap Probe" },
            if (latestIp.isNotEmpty()) MINT else DIM,
            true,
            if (latestIp.isNotEmpty()) ({ copyText(latestIp) }) else null
        )
        bentoTile("Engine", engName, engColor, false) { go(2) }
        bentoTile("Match Rate", rateText, if (matchCnt > 0) MINT else INK, false) { go(1) }

        // 3. Primary Action Controls
        if (live) {
            btn(body, "Stop Monitoring", 0xff3b1526.toInt()) {
                if (Monitor.live === m && m!!.active) m.finish("Monitoring stopped", false)
            }.apply {
                setTextColor(ROSE)
                background = shape(0xff3b1526.toInt(), 18).apply {
                    setStroke(maxOf(1, dp(1)), 0x66fb7185)
                }
            }
        } else {
            val actions = box(body, true, 0, 0)
            (actions.layoutParams as LinearLayout.LayoutParams).topMargin = dp(10)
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

        // 4. Target Reachability Matrix Card
        val head = box(body, true, 0, 0)
        (head.layoutParams as LinearLayout.LayoutParams).topMargin = dp(12)
        weighted(txt(head, "Target Reachability", 16, INK, true))
        val detail = pill(head, "Snapshot  ›", MINT, 0x1e22d3ee, 0x4422d3ee)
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

        val list = card()
        segmented(list, arrayOf("IPv4 Priority", "IPv6 Priority"), if (Monitor.family == 6) 1 else 0) { idx ->
            if (Monitor.live != null) {
                toast("Wait for the current probe to finish.")
                return@segmented
            }
            Monitor.family = if (idx == 1) 6 else 4
            draw(animate = false)
        }

        for (i in 2..4) {
            rule(list)
            val line = box(list, true, 0, 4)
            val iconWrap = FrameLayout(this).apply {
                background = shape(0xff15223e.toInt(), 12).apply {
                    setStroke(maxOf(1, dp(1)), 0x2238bdf8)
                }
                setPadding(dp(7), dp(7), dp(7), dp(7))
            }
            iconWrap.addView(Art.Icon(this, i + 5, INK), dp(18), dp(18))
            line.addView(iconWrap, LinearLayout.LayoutParams(dp(34), dp(34)))

            val nameCol = box(line, false, 0, 0).apply {
                setPadding(dp(10), 0, dp(6), 0)
            }
            weighted(nameCol)
            txt(nameCol, Analysis.LABEL[i], 14, INK, true).setPadding(0, 0, 0, 0)
            txt(nameCol, Analysis.HOSTS[i], 11, DIM, false).setPadding(0, 0, 0, 0)

            for (f in intArrayOf(4, 6)) {
                val q = if (same) Monitor.row?.optJSONObject("p$f$i") else null
                val ok = Analysis.ok(q)
                val col = when {
                    q == null -> DIM
                    ok -> MINT
                    else -> ROSE
                }
                val msStr = if (ok && q != null && q.has("elapsed")) "${q.optLong("elapsed")}ms" else ""
                val textLabel = when {
                    q == null -> "v$f —"
                    ok -> "v$f ✓${if (msStr.isNotEmpty()) " $msStr" else ""}"
                    else -> "v$f ✕"
                }
                val chip = pill(
                    line,
                    textLabel,
                    col,
                    0x1c000000 or (col and 0xffffff),
                    0x38000000 or (col and 0xffffff)
                )
                (chip.layoutParams as LinearLayout.LayoutParams).marginStart = dp(5)
            }
        }
        plot()
    }

    private fun about() {
        val top = card(0x5522d3ee)
        val topHead = box(top, true, 0, 0)
        val badge = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0x3822d3ee, 0x306366f1)
            ).apply {
                cornerRadius = dp(18).toFloat()
                setStroke(maxOf(1, dp(1)), 0x6622d3ee)
            }
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        badge.addView(Art.Icon(this, 4, MINT), dp(32), dp(32))
        topHead.addView(badge, LinearLayout.LayoutParams(dp(54), dp(54)))

        val meta = box(topHead, false, 0, 0).apply { setPadding(dp(12), 0, 0, 0) }
        weighted(meta)
        txt(meta, "Oryvex Filter", 20, INK, true)
        txt(meta, "v1.2.0  ·  Created by Muvixo", 13, MINT, true)

        hint(top, "100% Kotlin Neo-Glassmorphic censorship reachability diagnostics & automated unfiltered IP monitor for Android.")

        sectionLabel(body, "License & Brand Protection")
        val legal = card()
        hint(
            legal,
            "Copyright © 2026 Muvixo. All Rights Reserved.\n\n" +
                "Oryvex Filter is proprietary source-available software. Copying, cloning, " +
                "redistributing, or using the Oryvex, Oryvex Filter, or Muvixo names, logos, or " +
                "brand assets without prior written authorization is strictly prohibited."
        )

        sectionLabel(body, "Third-Party Components")
        val third = card()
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
                val c = box(content, false, 0xff14213d.toInt(), 12).apply {
                    background = shape(0xff14213d.toInt(), 16).apply {
                        setStroke(maxOf(1, dp(1)), 0x2638bdf8)
                    }
                }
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
        const val BG = 0xff050811.toInt()
        const val CARD = 0xff0f172a.toInt()
        const val SUB = 0xff16223d.toInt()
        const val INK = 0xfff8fafc.toInt()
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
