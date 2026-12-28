package com.muvixo.oryvexfilter;

import java.util.*;
import org.json.*;

public class AnalysisTest {
  static int checks;

  static void check(boolean b) {
    checks++;
    if (!b) throw new AssertionError("check " + checks);
  }

  static JSONObject sample(String session, int hits) throws Exception {
    JSONObject row =
        new JSONObject()
            .put("session", session)
            .put("ip4", "192.0.2.23")
            .put("ip6", "2001:db8::52")
            .put("operator", "A")
            .put("apn", "secret")
            .put("time", 987654321)
            .put("registeredCells", "hidden");
    for (int i = 0; i < 5; i++)
      row.put(
          "p4" + i,
          new JSONObject()
              .put("http", i < 2 + hits ? 200 : 403)
              .put("remote", "hidden")
              .put("local", "hidden"));
    return row;
  }

  public static void main(String[] args) throws Exception {
    JSONObject a = sample("new", 3),
        b = sample("new", 0),
        c = sample("other", 1),
        d = sample("4", 0);
    check(Analysis.score(a, 4) == 3);
    check(Analysis.score(a, 6) == -1);
    check(Analysis.score(b, 4) == 0);
    check(Analysis.score(c, 4) == 1);
    d.getJSONObject("p40").put("http", 500);
    d.getJSONObject("p41").put("http", 403);
    check(Analysis.score(d, 4) == -1);
    check(Analysis.ok(new JSONObject().put("http", 302)));
    check(!Analysis.ok(new JSONObject().put("http", 404)));
    List<JSONObject> rows = Arrays.asList(a, b, c, d);
    List<Analysis.Group> g = Analysis.groups(rows, "prefix", 4);
    check(g.size() == 1);
    check(g.get(0).valid() == 2);
    check(g.get(0).unknown == 1);
    check(g.get(0).full == 1 && g.get(0).partial == 1 && g.get(0).none == 0);
    check(Analysis.prefix("192.0.2.23").equals("192.0.2.0/24"));
    check(Analysis.prefix("").isEmpty());
    JSONArray summary = Analysis.export(rows, false);
    for (String key :
        new String[] {
          "hidden", "secret", "192.0.2.23", "2001:db8", "987654321", "new", "registeredCells"
        }) check(!summary.toString().contains(key));
    check(summary.getJSONObject(0).getInt("session") == summary.getJSONObject(1).getInt("session"));
    check(Analysis.export(rows, true).toString().contains("secret"));
    c.getJSONObject("p44").put("error", "deadline");
    check(Analysis.score(c, 4) == -1);
    c.put("operator", "B");
    check(Analysis.groups(rows, "prefix", 4).size() == 2);
    check(Arrays.equals(Analysis.transitions(rows, 4), new int[] {1, 1, 0, 0}));
    b.put("ip4", "192.0.2.24");
    check(Arrays.equals(Analysis.transitions(rows, 4), new int[] {0, 0, 1, 1}));
    check(Arrays.equals(Analysis.transitions(rows, 6), new int[4]));
    b.put("operator", "B");
    check(Arrays.equals(Analysis.transitions(rows, 4), new int[4]));
    b.put("operator", "A").put("ip4", "");
    check(Arrays.equals(Analysis.transitions(rows, 4), new int[4]));
    System.out.println(checks + " analysis checks passed");
  }
}
