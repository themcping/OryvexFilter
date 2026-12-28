package com.muvixo.oryvexfilter

import org.json.JSONArray
import org.json.JSONObject
import java.nio.file.Files
import java.nio.file.Paths

object SessionTest {
    private var checks = 0

    private fun check(b: Boolean) {
        if (!b) throw AssertionError("session check ${checks + 1}")
        checks++
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val a = AnalysisTest.sample("current", 3).put("time", 70000)
        val b = AnalysisTest.sample("current", 0).put("time", 5000)
        val c = AnalysisTest.sample("previous", 1).put("time", 4500)
        val rows = listOf(a, b, c)
        check(Analysis.spans(rows, 4).size == 2)
        val span = Analysis.spans(rows, 4)[0]
        check(span.duration() == 65000L)
        check(span.changes == 1)
        check(span.cellPairs == 0)
        check(Analysis.spans(rows, 6)[0].changes == 0)
        check(Analysis.spans(rows, 4)[1].duration() == 0L)
        a.put("registeredCells", JSONArray().put(JSONObject().put("ci", 42).put("dbm", -98)))
        b.put("registeredCells", JSONArray().put(JSONObject().put("ci", 42).put("dbm", -86)))
        check(Analysis.spans(rows, 4)[0].cellChanges == 0)
        b.getJSONArray("registeredCells").getJSONObject(0).put("ci", 47)
        check(Analysis.spans(rows, 4)[0].cellChanges == 1)
        b.getJSONArray("registeredCells").getJSONObject(0).put("ci", Int.MAX_VALUE)
        check(Analysis.cells(b).isEmpty())
        val q = a.getJSONObject("p42")
        q.put("remote", "10.1.2.3").put("answers", JSONArray().put("10.1.2.3").put("192.0.2.15"))
        check(Analysis.internal(q))
        val p = b.getJSONObject("p42")
            .put("remote", "192.0.2.15")
            .put("answers", JSONArray().put("192.0.2.15").put("10.1.2.3"))
        check(!Analysis.internal(p))
        check(Analysis.dnsDiff(p, q) == "Unchanged")
        p.remove("answers")
        check(Analysis.dnsDiff(p, q) == "Changed")
        check(!Analysis.export(rows, false).toString().contains("10.1.2.3"))
        check(!Analysis.export(rows, false).toString().contains("dbm"))
        check(Analysis.export(rows, true).toString().contains("10.1.2.3"))
        check(Analysis.stages(rows, 4, 2)[0] == 2)
        check(Analysis.stages(rows, 6, 4)[5] == 3)
        if (args.isNotEmpty()) {
            val fixture = JSONArray(Files.readString(Paths.get(args[0])))
            val sample = (0 until fixture.length()).map { fixture.getJSONObject(it) }
            check(Analysis.spans(sample, 4).size == 8)
            check(Analysis.spans(sample, 4)[7].count == 3)
            check(Analysis.spans(sample, 4)[7].duration() == 192282L)
            check(Analysis.stages(sample, 4, 2)[0] == 4)
            check(Analysis.stages(sample, 4, 3)[2] == 8)
            check(Analysis.stages(sample, 6, 4)[0] == 1)
            check(sample.count { Analysis.internal(it.optJSONObject("p44")) } == 8)
            check(Analysis.groups(sample, "prefix", 4).sumOf { it.full } == 2)
        }
        println("$checks session and DNS checks passed")
    }
}
