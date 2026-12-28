package com.muvixo.oryvexfilter

import org.json.JSONArray
import org.json.JSONObject

object AnalysisTest {
    private var checks = 0

    private fun check(b: Boolean) {
        checks++
        if (!b) throw AssertionError("check $checks")
    }

    fun sample(session: String, hits: Int): JSONObject {
        val row = JSONObject()
            .put("session", session)
            .put("ip4", "192.0.2.23")
            .put("ip6", "2001:db8::52")
            .put("operator", "A")
            .put("apn", "secret")
            .put("time", 987654321)
            .put("registeredCells", "hidden")
        for (i in 0 until 5) {
            row.put(
                "p4$i",
                JSONObject()
                    .put("http", if (i < 2 + hits) 200 else 403)
                    .put("remote", "hidden")
                    .put("local", "hidden")
            )
        }
        return row
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val a = sample("new", 3)
        val b = sample("new", 0)
        val c = sample("other", 1)
        val d = sample("4", 0)
        check(Analysis.score(a, 4) == 3)
        check(Analysis.score(a, 6) == -1)
        check(Analysis.score(b, 4) == 0)
        check(Analysis.score(c, 4) == 1)
        d.getJSONObject("p40").put("http", 500)
        d.getJSONObject("p41").put("http", 403)
        check(Analysis.score(d, 4) == -1)
        check(Analysis.ok(JSONObject().put("http", 302)))
        check(!Analysis.ok(JSONObject().put("http", 404)))
        val rows = listOf(a, b, c, d)
        val g = Analysis.groups(rows, "prefix", 4)
        check(g.size == 1)
        check(g[0].valid() == 2)
        check(g[0].unknown == 1)
        check(g[0].full == 1 && g[0].partial == 1 && g[0].none == 0)
        check(Analysis.prefix("192.0.2.23") == "192.0.2.0/24")
        check(Analysis.prefix("").isEmpty())
        val summary: JSONArray = Analysis.export(rows, false)
        for (key in arrayOf("hidden", "secret", "192.0.2.23", "2001:db8", "987654321", "new", "registeredCells")) {
            check(!summary.toString().contains(key))
        }
        check(summary.getJSONObject(0).getInt("session") == summary.getJSONObject(1).getInt("session"))
        check(Analysis.export(rows, true).toString().contains("secret"))
        c.getJSONObject("p44").put("error", "deadline")
        check(Analysis.score(c, 4) == -1)
        c.put("operator", "B")
        check(Analysis.groups(rows, "prefix", 4).size == 2)
        check(Analysis.transitions(rows, 4).contentEquals(intArrayOf(1, 1, 0, 0)))
        b.put("ip4", "192.0.2.24")
        check(Analysis.transitions(rows, 4).contentEquals(intArrayOf(0, 0, 1, 1)))
        check(Analysis.transitions(rows, 6).contentEquals(IntArray(4)))
        b.put("operator", "B")
        check(Analysis.transitions(rows, 4).contentEquals(IntArray(4)))
        b.put("operator", "A").put("ip4", "")
        check(Analysis.transitions(rows, 4).contentEquals(IntArray(4)))
        println("$checks analysis checks passed")
    }
}
