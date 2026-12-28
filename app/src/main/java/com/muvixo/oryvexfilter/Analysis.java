package com.muvixo.oryvexfilter;

import java.util.*;
import org.json.*;

final class Analysis {
  static final String[] DEFAULT_HOSTS = {
    "example.com", "www.wikipedia.org", "telegram.org", "www.youtube.com", "www.instagram.com"
  };
  static final String[] HOSTS = DEFAULT_HOSTS.clone();
  static final String[] LABEL = {"Control 1", "Control 2", "Telegram", "YouTube", "Instagram"};

  static void setTarget(int idx, String host) {
    if (idx < 2 || idx > 4) return;
    String clean = host == null ? "" : host.trim().toLowerCase(Locale.US);
    clean = clean.replaceFirst("^https?://", "").replaceFirst("/.*$", "");
    if (clean.matches("[a-z0-9.-]{3,120}")) {
      HOSTS[idx] = clean;
      LABEL[idx] =
          clean.equals("telegram.org")
              ? "Telegram"
              : clean.equals("www.youtube.com")
                  ? "YouTube"
                  : clean.equals("www.instagram.com") ? "Instagram" : clean;
    }
  }

  static void resetTargets() {
    System.arraycopy(DEFAULT_HOSTS, 0, HOSTS, 0, DEFAULT_HOSTS.length);
    LABEL[2] = "Telegram";
    LABEL[3] = "YouTube";
    LABEL[4] = "Instagram";
  }

  static boolean ok(JSONObject p) {
    int c = p == null ? 0 : p.optInt("http");
    return c >= 200 && c < 400;
  }

  static int score(JSONObject r, int f) {
    if (!ok(r.optJSONObject("p" + f + 0)) && !ok(r.optJSONObject("p" + f + 1))) return -1;
    int n = 0;
    for (int i = 2; i < 5; i++) {
      JSONObject p = r.optJSONObject("p" + f + i);
      if (p == null || "deadline".equals(p.optString("error"))) return -1;
      if (ok(p)) n++;
    }
    return n;
  }

  static String prefix(String ip) {
    if (!ip.matches("(?:[0-9]{1,3}\\.){3}[0-9]{1,3}")) return "";
    return ip.substring(0, ip.lastIndexOf('.')) + ".0/24";
  }

  static final class Group {
    final String name;
    int full, partial, none, unknown;

    Group(String n) {
      name = n;
    }

    int valid() {
      return full + partial + none;
    }

    void add(int v) {
      if (v < 0) unknown++;
      else if (v == 3) full++;
      else if (v == 0) none++;
      else partial++;
    }
  }

  static List<Group> groups(List<JSONObject> rows, String key, int f) {
    Map<String, Group> m = new LinkedHashMap<>();
    Set<String> seen = new HashSet<>();
    for (JSONObject r : rows) {
      if (!seen.add(r.optString("session"))) continue;
      String k = r.optString(key);
      if (key.equals("prefix")) k = prefix(r.optString("ip4"));
      if (k.isEmpty()) k = "Unknown";
      String label = r.optString("operator", "?") + "  ·  " + k;
      m.computeIfAbsent(label, Group::new).add(score(r, f));
    }
    List<Group> out = new ArrayList<>(m.values());
    out.sort((a, b) -> Integer.compare(b.valid(), a.valid()));
    return out;
  }

  static int[] transitions(List<JSONObject> rows, int f) {
    int[] count = new int[4];
    for (int i = 1; i < rows.size(); i++) {
      JSONObject a = rows.get(i - 1), b = rows.get(i);
      String op = a.optString("operator"), ip = a.optString("ip" + f), prev = b.optString("ip" + f);
      if (op.isEmpty()
          || op.equals("Unknown")
          || !op.equals(b.optString("operator"))
          || ip.isEmpty()
          || prev.isEmpty()) continue;
      int x = score(a, f), y = score(b, f);
      if ((x != 0 && x != 3) || (y != 0 && y != 3)) continue;
      int slot = ip.equals(prev) ? 0 : 2;
      count[slot]++;
      if (x != y) count[slot + 1]++;
    }
    return count;
  }

  static String cells(JSONObject x) {
    JSONArray list = x.optJSONArray("registeredCells");
    SortedSet<String> ids = new TreeSet<>();
    if (list != null)
      for (int i = 0; i < list.length(); i++) {
        JSONObject c = list.optJSONObject(i);
        if (c == null) continue;
        long id = c.optLong("nci", c.optLong("ci", -1));
        if (id >= 0 && id != Integer.MAX_VALUE && id != Long.MAX_VALUE)
          ids.add(c.optString("type") + id);
      }
    return String.join(",", ids);
  }

  static String diff(String before, String after) {
    return before.isEmpty() || after.isEmpty()
        ? "Unknown"
        : before.equals(after) ? "Unchanged" : "Changed";
  }

  static SortedSet<String> answers(JSONObject p) {
    SortedSet<String> set = new TreeSet<>();
    if (p == null) return set;
    JSONArray a = p.optJSONArray("answers");
    if (a != null) for (int i = 0; i < a.length(); i++) set.add(a.optString(i));
    set.add(p.optString("remote"));
    set.remove("");
    return set;
  }

  static String dnsDiff(JSONObject before, JSONObject after) {
    if (before == null || after == null) return "Unknown";
    if (before.has("answers") && after.has("answers"))
      return diff(String.join(",", answers(before)), String.join(",", answers(after)));
    return diff(before.optString("remote"), after.optString("remote"));
  }

  static boolean internal(JSONObject p) {
    if (p == null) return false;
    String s = p.optString("remote").toLowerCase(Locale.ROOT);
    return s.startsWith("10.")
        || s.startsWith("192.168.")
        || s.matches("172[.](1[6-9]|2[0-9]|3[01])[.].*")
        || (s.contains(":") && (s.startsWith("fc") || s.startsWith("fd")));
  }

  static String stage(JSONObject p) {
    if (p == null) return "—";
    if (p.has("http")) return "HTTP " + p.optInt("http");
    if (p.optString("error").equals("deadline")) return "Timed out";
    return p.optString("stage", "—");
  }

  static class Span {
    final JSONObject newest;
    JSONObject oldest;
    int count, changes, cellChanges, cellPairs, validPairs;

    long duration() {
      String key = newest.has("elapsedMs") && oldest.has("elapsedMs") ? "elapsedMs" : "time";
      return Math.max(0, newest.optLong(key) - oldest.optLong(key));
    }

    Span(JSONObject r) {
      newest = oldest = r;
      count = 1;
    }

    void add(JSONObject r, int f) {
      int a = score(oldest, f), b = score(r, f);
      if (a >= 0 && b >= 0) {
        validPairs++;
        if (a != b) changes++;
      }
      String x = cells(oldest), y = cells(r);
      if (!x.isEmpty() && !y.isEmpty()) {
        cellPairs++;
        if (!x.equals(y)) cellChanges++;
      }
      oldest = r;
      count++;
    }
  }

  static List<Span> spans(List<JSONObject> rows, int f) {
    List<Span> result = new ArrayList<>();
    Span s = null;
    for (JSONObject r : rows) {
      if (s == null
          || r.optString("session").isEmpty()
          || !s.newest.optString("session").equals(r.optString("session"))) {
        s = new Span(r);
        result.add(s);
      } else s.add(r, f);
    }
    return result;
  }

  static int[] stages(List<JSONObject> rows, int f, int site) {
    int[] n = new int[6];
    for (JSONObject r : rows) {
      JSONObject p = r.optJSONObject("p" + f + site);
      if (ok(p)) n[0]++;
      else if (p == null) n[5]++;
      else
        switch (p.optString("stage")) {
          case "DNS":
            n[1]++;
            break;
          case "TCP":
            n[2]++;
            break;
          case "TLS":
            n[3]++;
            break;
          case "HTTPS":
            n[4]++;
            break;
          default:
            n[5]++;
        }
    }
    return n;
  }

  static JSONArray export(List<JSONObject> rows, boolean full) throws JSONException {
    JSONArray array = new JSONArray();
    Map<String, Integer> ids = new HashMap<>();
    for (JSONObject r : rows) {
      if (full) {
        array.put(r);
        continue;
      }
      JSONObject x = new JSONObject();
      String session = r.optString("session");
      if (!ids.containsKey(session)) ids.put(session, ids.size() + 1);
      x.put("session", ids.get(session)).put("prefix", prefix(r.optString("ip4")));
      for (String k : new String[] {"operator", "radio", "trigger", "durationMs", "v4", "v6"})
        if (r.has(k)) x.put(k, r.get(k));
      for (int f : new int[] {4, 6})
        for (int i = 0; i < 5; i++) {
          String key = "p" + f + i;
          JSONObject p = r.optJSONObject(key);
          if (p == null) continue;
          JSONObject safe = new JSONObject();
          for (String k :
              new String[] {
                "host", "stage", "http", "error", "dnsMs", "tcpMs", "tlsMs", "httpMs", "tls"
              }) if (p.has(k)) safe.put(k, p.get(k));
          safe.put("privateDestination", internal(p)).put("answerCount", answers(p).size());
          x.put(key, safe);
        }
      array.put(x);
    }
    return array;
  }
}
