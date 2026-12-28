package com.muvixo.oryvexfilter;

import java.nio.file.*;
import java.util.*;
import org.json.*;

public class SessionTest {
  static int checks;

  static void check(boolean b) {
    if (!b) throw new AssertionError("session check " + (checks + 1));
    checks++;
  }

  public static void main(String[] args) throws Exception {
    JSONObject a = AnalysisTest.sample("current", 3).put("time", 70000);
    JSONObject b = AnalysisTest.sample("current", 0).put("time", 5000);
    JSONObject c = AnalysisTest.sample("previous", 1).put("time", 4500);
    List<JSONObject> rows = Arrays.asList(a, b, c);
    check(Analysis.spans(rows, 4).size() == 2);
    Analysis.Span span = Analysis.spans(rows, 4).get(0);
    check(span.duration() == 65000);
    check(span.changes == 1);
    check(span.cellPairs == 0);
    check(Analysis.spans(rows, 6).get(0).changes == 0);
    check(Analysis.spans(rows, 4).get(1).duration() == 0);
    a.put("registeredCells", new JSONArray().put(new JSONObject().put("ci", 42).put("dbm", -98)));
    b.put("registeredCells", new JSONArray().put(new JSONObject().put("ci", 42).put("dbm", -86)));
    check(Analysis.spans(rows, 4).get(0).cellChanges == 0);
    b.getJSONArray("registeredCells").getJSONObject(0).put("ci", 47);
    check(Analysis.spans(rows, 4).get(0).cellChanges == 1);
    b.getJSONArray("registeredCells").getJSONObject(0).put("ci", Integer.MAX_VALUE);
    check(Analysis.cells(b).isEmpty());
    JSONObject q = a.getJSONObject("p42");
    q.put("remote", "10.1.2.3").put("answers", new JSONArray().put("10.1.2.3").put("192.0.2.15"));
    check(Analysis.internal(q));
    JSONObject p =
        b.getJSONObject("p42")
            .put("remote", "192.0.2.15")
            .put("answers", new JSONArray().put("192.0.2.15").put("10.1.2.3"));
    check(!Analysis.internal(p));
    check(Analysis.dnsDiff(p, q).equals("Unchanged"));
    p.remove("answers");
    check(Analysis.dnsDiff(p, q).equals("Changed"));
    check(!Analysis.export(rows, false).toString().contains("10.1.2.3"));
    check(!Analysis.export(rows, false).toString().contains("dbm"));
    check(Analysis.export(rows, true).toString().contains("10.1.2.3"));
    check(Analysis.stages(rows, 4, 2)[0] == 2);
    check(Analysis.stages(rows, 6, 4)[5] == 3);
    if (args.length > 0) {
      JSONArray fixture = new JSONArray(Files.readString(Paths.get(args[0])));
      List<JSONObject> sample = new ArrayList<>();
      for (int i = 0; i < fixture.length(); i++) sample.add(fixture.getJSONObject(i));
      check(Analysis.spans(sample, 4).size() == 8);
      check(Analysis.spans(sample, 4).get(7).count == 3);
      check(Analysis.spans(sample, 4).get(7).duration() == 192282);
      check(Analysis.stages(sample, 4, 2)[0] == 4);
      check(Analysis.stages(sample, 4, 3)[2] == 8);
      check(Analysis.stages(sample, 6, 4)[0] == 1);
      check(sample.stream().filter(x -> Analysis.internal(x.optJSONObject("p44"))).count() == 8);
      check(Analysis.groups(sample, "prefix", 4).stream().mapToInt(g -> g.full).sum() == 2);
    }
    System.out.println(checks + " session and DNS checks passed");
  }
}
