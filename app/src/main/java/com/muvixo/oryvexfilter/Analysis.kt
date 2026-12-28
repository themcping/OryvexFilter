package com.muvixo.oryvexfilter

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.Locale
import java.util.SortedSet
import java.util.TreeSet

object Analysis {
    @JvmField
    val DEFAULT_HOSTS = arrayOf(
        "example.com", "www.wikipedia.org", "telegram.org", "www.youtube.com", "www.instagram.com"
    )

    @JvmField
    val HOSTS = DEFAULT_HOSTS.clone()

    @JvmField
    val LABEL = arrayOf("Control 1", "Control 2", "Telegram", "YouTube", "Instagram")

    @JvmStatic
    fun setTarget(idx: Int, host: String?) {
        if (idx !in 2..4) return
        val clean = (host ?: "")
            .trim()
            .lowercase(Locale.US)
            .replaceFirst(Regex("^https?://"), "")
            .replaceFirst(Regex("/.*$"), "")
        if (clean.matches(Regex("[a-z0-9.-]{3,120}"))) {
            HOSTS[idx] = clean
            LABEL[idx] = when (clean) {
                "telegram.org" -> "Telegram"
                "www.youtube.com" -> "YouTube"
                "www.instagram.com" -> "Instagram"
                else -> clean
            }
        }
    }

    @JvmStatic
    fun resetTargets() {
        DEFAULT_HOSTS.copyInto(HOSTS)
        LABEL[2] = "Telegram"
        LABEL[3] = "YouTube"
        LABEL[4] = "Instagram"
    }

    @JvmStatic
    fun ok(p: JSONObject?): Boolean {
        val c = p?.optInt("http") ?: 0
        return c in 200..399
    }

    @JvmStatic
    fun score(r: JSONObject, f: Int): Int {
        if (!ok(r.optJSONObject("p${f}0")) && !ok(r.optJSONObject("p${f}1"))) return -1
        var n = 0
        for (i in 2..4) {
            val p = r.optJSONObject("p$f$i")
            if (p == null || "deadline" == p.optString("error")) return -1
            if (ok(p)) n++
        }
        return n
    }

    @JvmStatic
    fun prefix(ip: String): String {
        if (!ip.matches(Regex("(?:[0-9]{1,3}\\.){3}[0-9]{1,3}"))) return ""
        return ip.substring(0, ip.lastIndexOf('.')) + ".0/24"
    }

    class Group(@JvmField val name: String) {
        @JvmField var full = 0
        @JvmField var partial = 0
        @JvmField var none = 0
        @JvmField var unknown = 0

        fun valid(): Int = full + partial + none

        fun add(v: Int) {
            when {
                v < 0 -> unknown++
                v == 3 -> full++
                v == 0 -> none++
                else -> partial++
            }
        }
    }

    @JvmStatic
    fun groups(rows: List<JSONObject>, key: String, f: Int): List<Group> {
        val m = LinkedHashMap<String, Group>()
        val seen = HashSet<String>()
        for (r in rows) {
            if (!seen.add(r.optString("session"))) continue
            var k = if (key == "prefix") prefix(r.optString("ip4")) else r.optString(key)
            if (k.isEmpty()) k = "Unknown"
            val label = "${r.optString("operator", "?")}  ·  $k"
            m.getOrPut(label) { Group(label) }.add(score(r, f))
        }
        return m.values.sortedByDescending { it.valid() }
    }

    @JvmStatic
    fun transitions(rows: List<JSONObject>, f: Int): IntArray {
        val count = IntArray(4)
        for (i in 1 until rows.size) {
            val a = rows[i - 1]
            val b = rows[i]
            val op = a.optString("operator")
            val ip = a.optString("ip$f")
            val prev = b.optString("ip$f")
            if (op.isEmpty() || op == "Unknown" || op != b.optString("operator") || ip.isEmpty() || prev.isEmpty()) {
                continue
            }
            val x = score(a, f)
            val y = score(b, f)
            if ((x != 0 && x != 3) || (y != 0 && y != 3)) continue
            val slot = if (ip == prev) 0 else 2
            count[slot]++
            if (x != y) count[slot + 1]++
        }
        return count
    }

    @JvmStatic
    fun cells(x: JSONObject): String {
        val list = x.optJSONArray("registeredCells")
        val ids: SortedSet<String> = TreeSet()
        if (list != null) {
            for (i in 0 until list.length()) {
                val c = list.optJSONObject(i) ?: continue
                val id = c.optLong("nci", c.optLong("ci", -1))
                if (id >= 0 && id != Int.MAX_VALUE.toLong() && id != Long.MAX_VALUE) {
                    ids.add(c.optString("type") + id)
                }
            }
        }
        return ids.joinToString(",")
    }

    @JvmStatic
    fun diff(before: String, after: String): String = when {
        before.isEmpty() || after.isEmpty() -> "Unknown"
        before == after -> "Unchanged"
        else -> "Changed"
    }

    @JvmStatic
    fun answers(p: JSONObject?): SortedSet<String> {
        val set: SortedSet<String> = TreeSet()
        if (p == null) return set
        val a = p.optJSONArray("answers")
        if (a != null) {
            for (i in 0 until a.length()) set.add(a.optString(i))
        }
        set.add(p.optString("remote"))
        set.remove("")
        return set
    }

    @JvmStatic
    fun dnsDiff(before: JSONObject?, after: JSONObject?): String {
        if (before == null || after == null) return "Unknown"
        return if (before.has("answers") && after.has("answers")) {
            diff(answers(before).joinToString(","), answers(after).joinToString(","))
        } else {
            diff(before.optString("remote"), after.optString("remote"))
        }
    }

    @JvmStatic
    fun internal(p: JSONObject?): Boolean {
        if (p == null) return false
        val s = p.optString("remote").lowercase(Locale.ROOT)
        return s.startsWith("10.") ||
            s.startsWith("192.168.") ||
            s.matches(Regex("172[.](1[6-9]|2[0-9]|3[01])[.].*")) ||
            (s.contains(":") && (s.startsWith("fc") || s.startsWith("fd")))
    }

    @JvmStatic
    fun stage(p: JSONObject?): String = when {
        p == null -> "—"
        p.has("http") -> "HTTP ${p.optInt("http")}"
        p.optString("error") == "deadline" -> "Timed out"
        else -> p.optString("stage", "—")
    }

    open class Span(@JvmField val newest: JSONObject) {
        @JvmField var oldest: JSONObject = newest
        @JvmField var count = 1
        @JvmField var changes = 0
        @JvmField var cellChanges = 0
        @JvmField var cellPairs = 0
        @JvmField var validPairs = 0

        fun duration(): Long {
            val key = if (newest.has("elapsedMs") && oldest.has("elapsedMs")) "elapsedMs" else "time"
            return maxOf(0L, newest.optLong(key) - oldest.optLong(key))
        }

        fun add(r: JSONObject, f: Int) {
            val a = score(oldest, f)
            val b = score(r, f)
            if (a >= 0 && b >= 0) {
                validPairs++
                if (a != b) changes++
            }
            val x = cells(oldest)
            val y = cells(r)
            if (x.isNotEmpty() && y.isNotEmpty()) {
                cellPairs++
                if (x != y) cellChanges++
            }
            oldest = r
            count++
        }
    }

    @JvmStatic
    fun spans(rows: List<JSONObject>, f: Int): List<Span> {
        val result = ArrayList<Span>()
        var s: Span? = null
        for (r in rows) {
            val session = r.optString("session")
            if (s == null || session.isEmpty() || s.newest.optString("session") != session) {
                s = Span(r)
                result.add(s)
            } else {
                s.add(r, f)
            }
        }
        return result
    }

    @JvmStatic
    fun stages(rows: List<JSONObject>, f: Int, site: Int): IntArray {
        val n = IntArray(6)
        for (r in rows) {
            val p = r.optJSONObject("p$f$site")
            when {
                ok(p) -> n[0]++
                p == null -> n[5]++
                else -> when (p.optString("stage")) {
                    "DNS" -> n[1]++
                    "TCP" -> n[2]++
                    "TLS" -> n[3]++
                    "HTTPS" -> n[4]++
                    else -> n[5]++
                }
            }
        }
        return n
    }

    @JvmStatic
    @Throws(JSONException::class)
    fun export(rows: List<JSONObject>, full: Boolean): JSONArray {
        val array = JSONArray()
        val ids = HashMap<String, Int>()
        val topKeys = arrayOf("operator", "radio", "trigger", "durationMs", "v4", "v6")
        val probeKeys = arrayOf("host", "stage", "http", "error", "dnsMs", "tcpMs", "tlsMs", "httpMs", "tls")
        for (r in rows) {
            if (full) {
                array.put(r)
                continue
            }
            val x = JSONObject()
            val session = r.optString("session")
            val sid = ids.getOrPut(session) { ids.size + 1 }
            x.put("session", sid).put("prefix", prefix(r.optString("ip4")))
            for (k in topKeys) if (r.has(k)) x.put(k, r.get(k))
            for (f in intArrayOf(4, 6)) {
                for (i in 0 until 5) {
                    val key = "p$f$i"
                    val p = r.optJSONObject(key) ?: continue
                    val safe = JSONObject()
                    for (k in probeKeys) if (p.has(k)) safe.put(k, p.get(k))
                    safe.put("privateDestination", internal(p)).put("answerCount", answers(p).size)
                    x.put(key, safe)
                }
            }
            array.put(x)
        }
        return array
    }
}
