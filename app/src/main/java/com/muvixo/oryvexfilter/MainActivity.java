package com.muvixo.oryvexfilter;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.RingtoneManager;
import android.net.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

public final class MainActivity extends Activity {
  static final int BG = 0xff070b14,
      CARD = 0xff0f172a,
      SUB = 0xff1a2540,
      INK = 0xfff1f5f9,
      BLUE = 0xff818cf8,
      DIM = 0xff94a3b8,
      MINT = 0xff22d3ee,
      AMBER = 0xfffbbf24,
      ROSE = 0xfffb7185;
  final Handler main = new Handler(Looper.getMainLooper());

  Snapshot snap;
  LinearLayout root, body;
  ScrollView scroll;
  final Search search = new Search(this);
  boolean visible, air, exportFull;

  public void onCreate(Bundle state) {
    super.onCreate(state);
    fonts();
    loadTargets();
    snap = new Snapshot(this);
    root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
    root.setBackgroundColor(BG);
    root.setOnApplyWindowInsetsListener(
        (v, i) -> {
          v.setPadding(
              dp(16) + i.getSystemWindowInsetLeft(),
              dp(8) + i.getSystemWindowInsetTop(),
              dp(16) + i.getSystemWindowInsetRight(),
              i.getSystemWindowInsetBottom());
          return i;
        });
    getWindow()
        .getDecorView()
        .setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    setContentView(root);
    draw();
  }

  void loadTargets() {
    SharedPreferences p = getSharedPreferences("timing", 0);
    for (int i = 2; i < 5; i++) {
      String saved = p.getString("target_" + i, "");
      if (!saved.isEmpty()) Analysis.setTarget(i, saved);
    }
  }

  int dp(int n) {
    return Math.round(n * getResources().getDisplayMetrics().density);
  }

  String num(long n) {
    return String.format(Locale.US, "%d", n);
  }

  GradientDrawable shape(int color, int radius) {
    GradientDrawable d = new GradientDrawable();
    d.setColor(color);
    d.setCornerRadius(dp(radius));
    return d;
  }

  LinearLayout box(LinearLayout parent, boolean row, int color, int pad) {
    LinearLayout v = new LinearLayout(this);
    v.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
    v.setGravity(Gravity.CENTER_VERTICAL);
    v.setPadding(dp(pad), dp(pad), dp(pad), dp(pad));
    if (color != 0) {
      GradientDrawable frame = shape(color, 18);
      if (color == CARD) frame.setStroke(Math.max(1, dp(1)), 0xff1e293b);
      v.setBackground(frame);
    }
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.topMargin = dp(color == CARD ? 12 : 4);
    parent.addView(v, lp);
    return v;
  }

  LinearLayout card() {
    return box(body, false, CARD, 16);
  }

  TextView txt(LinearLayout p, String s, int size, int color, boolean bold) {
    TextView t = new TextView(this);
    t.setText(s);
    t.setTextSize(size);
    t.setTextColor(color);
    t.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    t.setTextDirection(View.TEXT_DIRECTION_LTR);
    t.setPadding(0, dp(4), 0, dp(4));
    t.setLineSpacing(dp(2), 1.05f);
    t.setTypeface(bold ? strong : regular);
    p.addView(t, new LinearLayout.LayoutParams(-1, -2));
    return t;
  }

  void weighted(View v) {
    v.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
  }

  TextView btn(LinearLayout p, String title, int color, Runnable run) {
    TextView t = txt(p, title, 14, color == MINT ? BG : INK, true);
    t.setGravity(Gravity.CENTER);
    t.setMinHeight(dp(48));
    t.setBackground(shape(color, 14));
    t.setPadding(dp(8), dp(6), dp(8), dp(6));
    t.setFocusable(true);
    tap(t, run);
    if (color == MINT) {
      GradientDrawable bg =
          new GradientDrawable(
              GradientDrawable.Orientation.LEFT_RIGHT, new int[] {0xff22d3ee, 0xff38bdf8});
      bg.setCornerRadius(dp(14));
      t.setBackground(bg);
    }
    boolean row = p.getOrientation() == LinearLayout.HORIZONTAL;
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(row ? 0 : -1, -2, row ? 1 : 0);
    if (row && p.getChildCount() > 1) lp.setMarginStart(dp(6));
    if (!row) lp.topMargin = dp(10);
    t.setLayoutParams(lp);
    return t;
  }

  void hint(LinearLayout p, String s) {
    txt(p, s, 13, DIM, false);
  }

  void title(LinearLayout p, String s) {
    txt(p, s, 17, INK, true);
  }

  void toast(String s) {
    Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
  }

  Typeface regular, strong;

  void fonts() {
    regular = Typeface.DEFAULT;
    strong = Typeface.DEFAULT_BOLD;
    try {
      regular = Typeface.createFromAsset(getAssets(), "fonts/NotoSans-Regular.ttf");
      strong = Typeface.createFromAsset(getAssets(), "fonts/NotoSans-Bold.ttf");
    } catch (Exception ignored) {
    }
  }

  void tap(View v, Runnable action) {
    v.setFocusable(true);
    v.setOnClickListener(z -> action.run());
    v.setForeground(
        new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x3322d3ee), null, shape(Color.WHITE, 14)));
  }

  void rule(LinearLayout p) {
    View d = new View(this);
    d.setBackgroundColor(0x28334155);
    p.addView(d, -1, Math.max(1, dp(1)));
  }

  void fixed(TextView t) {
    t.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
  }

  final Runnable refresh = this::draw;
  final ConnectivityManager.NetworkCallback callback =
      new ConnectivityManager.NetworkCallback() {
        public void onAvailable(Network n) {
          draw();
        }

        public void onLost(Network n) {
          draw();
        }
      };

  protected void onStart() {
    super.onStart();
    visible = true;
    Monitor.onStored = this::reload;
    reload();
    Monitor.observer = refresh;
    rikka.shizuku.Shizuku.addRequestPermissionResultListener(search.permission);
    try {
      snap.cm.registerDefaultNetworkCallback(callback, main);
    } catch (Exception ignored) {
    }
    draw();
  }

  protected void onStop() {
    visible = false;
    if (Monitor.observer == refresh) {
      Monitor.observer = null;
      Monitor.onStored = null;
    }
    rikka.shizuku.Shizuku.removeRequestPermissionResultListener(search.permission);
    try {
      snap.cm.unregisterNetworkCallback(callback);
    } catch (Exception ignored) {
    }
    super.onStop();
  }

  void open(String url) {
    try {
      startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
    } catch (Exception e) {
      toast(url);
    }
  }

  void choose(boolean flight) {
    air = flight;
    if (Build.VERSION.SDK_INT >= 33
        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != 0) {
      requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 33);
      return;
    }
    if (!getSystemService(NotificationManager.class).areNotificationsEnabled()) {
      toast("Enable notifications for Oryvex Filter.");
      startActivity(
          new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
              .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName()));
      return;
    }
    search.setup(flight);
  }

  public void onRequestPermissionsResult(int code, String[] p, int[] result) {
    super.onRequestPermissionsResult(code, p, result);
    if (result.length == 0 || result[0] != 0) {
      toast("Required permission was not granted.");
      return;
    }
    if (code == 33) choose(air);
    if (code == 41) search.setup(true);
  }

  void launch(boolean flight, boolean root) {
    runTest(flight, false, root);
  }

  void runTest(boolean flight, boolean once, boolean root) {
    Network n = snap.cm.getActiveNetwork();
    NetworkCapabilities c = snap.cm.getNetworkCapabilities(n);
    if (!snap.issue(n).isEmpty() || flight && (c == null || !c.hasTransport(0))) {
      toast(flight ? "Disable Wi-Fi & VPN, and enable cellular data." : snap.issue(n));
      return;
    }
    try {
      startForegroundService(
          new Intent(this, Monitor.class)
              .setAction("start")
              .putExtra("ip", Monitor.family)
              .putExtra("once", once)
              .putExtra("air", flight)
              .putExtra("root", root));
    } catch (Exception e) {
      toast("Unable to start monitoring service.");
    }
  }

  int page = 0, filter = 4, limit = 20;
  boolean successOnly, grouped;
  List<JSONObject> rows = new ArrayList<>();

  static int shade(int score) {
    return score < 0 ? DIM : score == 3 ? MINT : score == 0 ? ROSE : AMBER;
  }

  void reload() {
    Monitor.records.execute(
        () -> {
          try (Store store = new Store(getApplicationContext())) {
            List<JSONObject> loaded = store.load();
            main.post(
                () -> {
                  if (visible) {
                    rows = loaded;
                    draw();
                  }
                });
          } catch (Exception e) {
            Monitor.storageError = true;
          }
        });
  }

  void go(int i) {
    page = i;
    limit = 20;
    scroll = null;
    draw();
  }

  void nav() {
    rule(root);
    LinearLayout bar = box(root, true, 0, 0);
    String[] names = {"Home", "History", "Settings", "About"};
    for (int i = 0; i < 4; i++) {
      int which = i, col = i == page ? MINT : DIM;
      LinearLayout v = box(bar, false, i == page ? 0xff11253a : 0, 6);
      weighted(v);
      v.setGravity(Gravity.CENTER);
      v.addView(new Art.Icon(this, new int[] {0, 1, 3, 13}[i], col), dp(22), dp(22));
      txt(v, names[i], 12, col, true).setGravity(Gravity.CENTER);
      tap(v, () -> go(which));
    }
  }

  String stamp(JSONObject r) {
    return new SimpleDateFormat("yyyy-MM-dd  HH:mm:ss", Locale.US)
        .format(new Date(r.optLong("time")));
  }

  String result(JSONObject r, int ip) {
    int n = Analysis.score(r, ip);
    return n < 0 ? "Inconclusive" : num(n) + " / 3";
  }

  List<JSONObject> data(int ip) {
    List<JSONObject> out = new ArrayList<>();
    for (JSONObject r : rows) if (r.optBoolean("dual") || r.optInt("family", ip) == ip) out.add(r);
    return out;
  }

  void plot() {
    int ip = Monitor.family;
    List<JSONObject> a = data(ip);
    LinearLayout c = card();
    title(c, "Reachability Trend  ·  IPv" + ip);
    if (a.isEmpty()) {
      hint(c, "Results will appear here after your first probe.");
      return;
    }
    TextView note =
        txt(
            c,
            result(a.get(0), ip) + "   ·   " + stamp(a.get(0)),
            13,
            shade(Analysis.score(a.get(0), ip)),
            false);
    c.addView(
        new Art.Trace(
            this,
            a,
            ip,
            i -> {
              JSONObject r = a.get(i);
              note.setText(result(r, ip) + "   ·   " + stamp(r));
              note.setTextColor(shade(Analysis.score(r, ip)));
            }),
        -1,
        dp(88));
    hint(c, "Newest probe is on the right. Tap any point to inspect.");
  }

  void startExport(boolean full) {
    exportFull = full;
    try {
      startActivityForResult(
          new Intent(Intent.ACTION_CREATE_DOCUMENT)
              .addCategory(Intent.CATEGORY_OPENABLE)
              .setType("application/json")
              .putExtra(
                  Intent.EXTRA_TITLE,
                  full ? "OryvexFilter-Full.json" : "OryvexFilter-Redacted.json"),
          73);
    } catch (Exception e) {
      toast("File picker is unavailable.");
    }
  }

  void history() {
    LinearLayout head = box(body, true, 0, 0);
    weighted(txt(head, "History", 20, INK, true));
    TextView exp = txt(head, "Export JSON  ›", 14, MINT, true);
    fixed(exp);
    exp.setMinHeight(dp(44));
    tap(
        exp,
        () ->
            Ui.menu(
                this,
                "Export Probe History",
                "Choose export privacy level",
                new String[] {"Redacted Export (Safe to Share)", "Full Diagnostic Export"},
                new String[] {
                  "Strips exact IPs, timestamps, and cell IDs; keeps /24 prefix & timings",
                  "Includes exact public IPs, DNS servers, and full session metadata"
                },
                i -> startExport(i == 1)));

    List<Analysis.Span> spans = Analysis.spans(rows, filter);
    hint(body, num(rows.size()) + " probes recorded across " + num(spans.size()) + " sessions");
    LinearLayout tabs = box(body, true, CARD, 4);
    for (boolean g : new boolean[] {false, true})
      btn(
              tabs,
              g ? "Sessions" : "Probes",
              grouped == g ? SUB : 0,
              () -> {
                grouped = g;
                limit = 20;
                go(1);
              })
          .setTextColor(grouped == g ? MINT : DIM);

    LinearLayout f = box(body, true, CARD, 4);
    for (int ip : new int[] {4, 6})
      btn(
              f,
              "IPv" + ip,
              ip == filter ? SUB : 0,
              () -> {
                filter = ip;
                go(1);
              })
          .setTextColor(ip == filter ? MINT : DIM);

    List<JSONObject> a = data(filter);
    int valid = 0, ok = 0;
    JSONObject last = null;
    for (JSONObject r : a) {
      int n = Analysis.score(r, filter);
      if (n >= 0) valid++;
      if (n == 3) {
        ok++;
        if (last == null) last = r;
      }
    }
    LinearLayout summary = card();
    title(summary, "Summary");
    LinearLayout stats = box(summary, true, 0, 0);
    String[] labels = {"Total Probes", "Full Match", "Success Rate"};
    String[] vals = {
      num(a.size()), num(ok), valid == 0 ? "—" : num(Math.round(100f * ok / valid)) + "%"
    };
    for (int i = 0; i < 3; i++) {
      LinearLayout v = box(stats, false, 0, 0);
      weighted(v);
      txt(v, vals[i], 22, i == 0 ? INK : MINT, true).setGravity(Gravity.CENTER);
      txt(v, labels[i], 12, DIM, false).setGravity(Gravity.CENTER);
    }
    rule(summary);
    txt(summary, "Last Unfiltered Match", 14, INK, true);
    txt(
        summary,
        last == null ? "None recorded yet" : last.optString("operator") + "  ·  " + stamp(last),
        13,
        last == null ? DIM : MINT,
        false);

    // Top /24 Prefix Analytics Card
    List<Analysis.Group> prefixes = Analysis.groups(a, "prefix", filter);
    if (!prefixes.isEmpty()) {
      LinearLayout px = card();
      title(px, "Top /24 Prefixes");
      int shown = 0;
      for (Analysis.Group g : prefixes) {
        if (g.valid() == 0) continue;
        if (shown > 0) rule(px);
        LinearLayout row = box(px, true, 0, 2);
        weighted(txt(row, g.name, 13, INK, true));
        int pct = Math.round(100f * g.full / g.valid());
        fixed(
            txt(
                row,
                num(g.full) + "/" + num(g.valid()) + " (" + num(pct) + "%)",
                12,
                pct > 0 ? MINT : DIM,
                true));
        if (++shown >= 4) break;
      }
      if (shown == 0) hint(px, "No valid prefix observations yet.");
    }

    LinearLayout select = box(body, true, 0, 0);
    for (boolean v : new boolean[] {false, true})
      btn(
              select,
              v ? "Matches Only" : "All Probes",
              successOnly == v ? SUB : 0,
              () -> {
                successOnly = v;
                go(1);
              })
          .setTextColor(successOnly == v ? MINT : DIM);

    int count = 0, pos = 0;
    for (Analysis.Span span : spans) {
      LinearLayout group = null;
      for (int k = 0; k < span.count; k++) {
        int index = pos++;
        JSONObject r = rows.get(index);
        if (successOnly && Analysis.score(r, filter) != 3) continue;
        if (!grouped || group == null) {
          if (++count > limit) {
            btn(
                body,
                "Load More",
                SUB,
                () -> {
                  limit += 20;
                  draw();
                });
            return;
          }
          if (grouped) {
            LinearLayout shell = card();
            txt(
                shell,
                network(span.newest) + "  ·  " + num(span.count) + " probes  ⌄",
                15,
                MINT,
                true);
            hint(shell, stamp(span.newest) + "  ·  " + num(span.duration() / 1000) + "s span");
            group = box(shell, false, 0, 0);
            LinearLayout target = group;
            group.setVisibility(View.GONE);
            int first = index - k;
            List<JSONObject> snapshot = rows;
            int family = filter;
            boolean wins = successOnly;
            tap(
                shell,
                () -> {
                  if (target.getChildCount() == 0)
                    for (int j = first; j < first + span.count; j++) {
                      JSONObject x = snapshot.get(j);
                      if (!wins || Analysis.score(x, family) == 3)
                        testCard(target, x, j + 1 < snapshot.size() ? snapshot.get(j + 1) : null);
                    }
                  target.setVisibility(
                      target.getVisibility() == View.GONE ? View.VISIBLE : View.GONE);
                });
          }
        }
        if (!grouped) testCard(body, r, index + 1 < rows.size() ? rows.get(index + 1) : null);
      }
    }
  }

  protected void onActivityResult(int req, int result, Intent data) {
    super.onActivityResult(req, result, data);
    if (req != 73 || result != RESULT_OK || data == null || data.getData() == null) return;
    List<JSONObject> snapshot = rows;
    boolean full = exportFull;
    Monitor.records.execute(
        () -> {
          try (OutputStream out = getContentResolver().openOutputStream(data.getData(), "wt")) {
            JSONArray payload = Analysis.export(snapshot, full);
            out.write(payload.toString(2).getBytes("UTF-8"));
            main.post(() -> toast("Export saved successfully."));
          } catch (Exception e) {
            main.post(() -> toast("Failed to save export."));
          }
        });
  }

  String network(JSONObject r) {
    return (r.optString("operator", "Network") + "  " + r.optString("radio")).trim();
  }

  String mode(JSONObject r) {
    return r.optString("mode", r.optBoolean("air") ? "Airplane" : "Manual");
  }

  String range(JSONObject r) {
    String p = Analysis.prefix(r.optString("ip4"));
    return p.isEmpty() ? "Unknown /24" : p;
  }

  void testCard(LinearLayout parent, JSONObject r, JSONObject prev) {
    LinearLayout c = box(parent, false, CARD, 13);
    LinearLayout l = box(c, true, 0, 0);
    weighted(txt(l, network(r), 15, INK, true));
    fixed(txt(l, stamp(r), 11, DIM, false));
    LinearLayout badges = box(c, true, 0, 0);
    for (int f : new int[] {4, 6}) {
      int score = Analysis.score(r, f);
      int color = shade(score);
      TextView t = txt(badges, "IPv" + f + "  ·  " + result(r, f), 13, color, true);
      weighted(t);
      t.setGravity(Gravity.CENTER);
      t.setMinHeight(dp(34));
      t.setBackground(shape(0x18000000 | (color & 0xffffff), 10));
      ((LinearLayout.LayoutParams) t.getLayoutParams()).setMarginEnd(dp(4));
    }
    LinearLayout foot = box(c, true, 0, 0);
    weighted(txt(foot, range(r), 12, DIM, false));
    fixed(txt(foot, mode(r) + "  ·  " + r.optLong("durationMs") + " ms  ›", 12, BLUE, true));
    tap(c, () -> details(r, prev));
  }

  String reason(JSONObject q) {
    if (q == null || "deadline".equals(q.optString("error"))) return "No response";
    if (Analysis.ok(q)) return "Reachable";
    if (q.optInt("http") > 0) return "HTTP " + q.optInt("http");
    String err = q.optString("error");
    if (err.equals("no_address")) return "No address for family";
    if (err.contains("Timeout")) return q.optString("stage") + " timeout";
    return q.optString("stage", "Link") + " error";
  }

  void copyText(String s) {
    getSystemService(android.content.ClipboardManager.class)
        .setPrimaryClip(ClipData.newPlainText("OryvexFilter", s));
    toast("Copied to clipboard");
  }

  void details(JSONObject r, JSONObject prev) {
    Ui.sheet(
        this,
        "Probe Details",
        network(r) + "  ·  " + stamp(r),
        page -> {
          String info = mode(r) + "  ·  " + r.optLong("durationMs") + " ms";
          if (r.has("attempt"))
            info += "  ·  Attempt #" + num(r.optLong("attempt")) + " (IPv" + r.optInt("family") + ")";
          if (r.optLong("recovery") > 0)
            info += "\nLink recovery: " + r.optLong("recovery") + " ms";
          if (r.has("dbm")) info += "\nSignal: " + r.optInt("dbm") + " dBm";
          hint(page, info);
          StringBuilder report = new StringBuilder(network(r) + "\n" + info + "\n");
          for (int f : new int[] {4, 6}) {
            String ip = r.optString("ip" + f), old = prev == null ? "" : prev.optString("ip" + f);
            String line = "IPv" + f + "   " + (ip.isEmpty() ? "Not recorded" : ip);
            TextView t = txt(page, line, 14, ip.isEmpty() ? DIM : MINT, true);
            report.append(line + "\n");
            if (!ip.isEmpty()) {
              tap(t, () -> copyText(ip));
              if (!old.isEmpty()) {
                String change =
                    old.equals(ip) ? "Unchanged from previous probe" : "Changed since previous probe";
                hint(page, change);
                report.append(change + "\n");
              }
            }
          }
          if (!r.optString("ip4").isEmpty() || !r.optString("ip6").isEmpty()) {
            TextView isp = btn(page, "Lookup ISP & ASN", SUB, () -> {});
            String addr = r.optString("ip4").isEmpty() ? r.optString("ip6") : r.optString("ip4");
            tap(
                isp,
                () ->
                    Ui.confirm(
                        this,
                        "External ISP & ASN Lookup",
                        "This IP address will be sent to ipapi.co:\n" + addr,
                        "Continue",
                        false,
                        () -> lookup(addr, isp, report)));
          }
          StringBuilder tech =
              new StringBuilder(
                  "DNS: "
                      + r.optString("dnsText", "—")
                      + "\nPrivate DNS: "
                      + r.optString("private", "—")
                      + "\n");
          for (int i : new int[] {2, 3, 4, 0, 1}) {
            rule(page);
            String name = i < 2 ? Analysis.HOSTS[i] : Analysis.LABEL[i];
            txt(page, name, 14, INK, true);
            report.append(name + "\n");
            for (int f : new int[] {4, 6}) {
              JSONObject q = r.optJSONObject("p" + f + i);
              String line =
                  "IPv"
                      + f
                      + "  ·  "
                      + reason(q)
                      + (q != null && q.has("elapsed") ? "  (" + q.optLong("elapsed") + " ms)" : "");
              txt(
                  page,
                  line,
                  13,
                  Analysis.ok(q)
                      ? MINT
                      : q == null || "deadline".equals(q.optString("error")) ? DIM : ROSE,
                  false);
              report.append(line + "\n");
              if (q == null) continue;
              tech.append("\n" + name + " IPv" + f + "\n");
              for (String k : new String[] {"dnsMs", "tcpMs", "tlsMs", "httpMs"})
                if (q.has(k))
                  tech.append(
                      k.replace("Ms", "").toUpperCase(Locale.US) + " " + q.optLong(k) + "ms  ");
              tech.append(
                  "\n" + q.optString("tls") + " " + q.optString("http") + " " + q.optString("error") + "\n");
            }
          }
          TextView toggle = btn(page, "Technical Diagnostics  ⌄", SUB, () -> {});
          TextView raw = txt(page, tech.toString(), 12, DIM, false);
          raw.setVisibility(View.GONE);
          tap(
              toggle,
              () -> raw.setVisibility(raw.getVisibility() == View.GONE ? View.VISIBLE : View.GONE));
          LinearLayout actions = box(page, true, 0, 0);
          btn(actions, "Copy Report", SUB, () -> copyText(report.toString() + tech));
          btn(
              actions,
              "Share",
              MINT,
              () ->
                  startActivity(
                      Intent.createChooser(
                          new Intent(Intent.ACTION_SEND)
                              .setType("text/plain")
                              .putExtra(Intent.EXTRA_TEXT, report.toString() + tech),
                          "Oryvex Filter Report")));
        });
  }

  void lookup(String ip, TextView view, StringBuilder report) {
    if (!ip.matches("[a-fA-F0-9.:]{3,45}")) return;
    view.setEnabled(false);
    view.setText("Looking up…");
    new Thread(
            () -> {
              java.net.HttpURLConnection conn = null;
              try {
                conn =
                    (java.net.HttpURLConnection)
                        new java.net.URL("https://ipapi.co/" + ip + "/json/").openConnection();
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4000);
                conn.setInstanceFollowRedirects(false);
                try (BufferedReader in =
                    new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                  StringBuilder b = new StringBuilder();
                  String line;
                  while ((line = in.readLine()) != null && b.length() < 16384) b.append(line);
                  JSONObject data = new JSONObject(b.toString());
                  String label = data.getString("org") + " · " + data.getString("asn");
                  main.post(
                      () -> {
                        view.setText(label);
                        report.append(label + "\n");
                      });
                }
              } catch (Exception e) {
                main.post(
                    () -> {
                      view.setText("Lookup failed · Tap to retry");
                      view.setEnabled(true);
                    });
              } finally {
                if (conn != null) conn.disconnect();
              }
            })
        .start();
  }

  void choice(LinearLayout c, String key, String name, int def, int... opts) {
    SharedPreferences prefs = getSharedPreferences("timing", 0);
    int v = prefs.getInt(key, def);
    String[] labels = new String[opts.length];
    int selected = 0;
    for (int i = 0; i < opts.length; i++) {
      labels[i] = num(opts[i]) + " ms";
      if (opts[i] == v) selected = i;
    }
    int index = selected;
    LinearLayout line = box(c, true, 0, 4);
    line.setMinimumHeight(dp(50));
    weighted(txt(line, name, 14, INK, false));
    fixed(txt(line, labels[index], 13, MINT, true));
    tap(
        line,
        () ->
            Ui.picker(
                this,
                name,
                labels,
                index,
                i -> {
                  prefs.edit().putInt(key, opts[i]).apply();
                  draw();
                }));
  }

  void toggleRow(LinearLayout c, String key, String label, int def) {
    SharedPreferences prefs = getSharedPreferences("timing", 0);
    boolean on = prefs.getInt(key, def) == 1;
    LinearLayout line = box(c, true, 0, 4);
    line.setMinimumHeight(dp(50));
    weighted(txt(line, label, 14, INK, false));
    TextView pill = txt(line, on ? "ON" : "OFF", 12, on ? BG : DIM, true);
    fixed(pill);
    pill.setPadding(dp(12), dp(5), dp(12), dp(5));
    pill.setBackground(shape(on ? MINT : SUB, 12));
    tap(
        line,
        () -> {
          prefs.edit().putInt(key, on ? 0 : 1).apply();
          draw();
        });
  }

  void settings() {
    SharedPreferences prefs = getSharedPreferences("timing", 0);

    // 1. Probe Engine & Timing
    LinearLayout c = card();
    title(c, "Probe Engine & Timing");
    choice(c, "timeout", "Probe Timeout", 4800, 3000, 4800, 6500, 9000);
    rule(c);
    choice(c, "pause", "Retry Interval", 1500, 1000, 1500, 2500, 5000, 10000);
    rule(c);
    choice(c, "flight", "Airplane Mode Duration", 1100, 800, 1100, 1500, 2000, 3000);
    rule(c);

    // Auto-stop threshold
    int thresh = prefs.getInt("threshold", 3);
    String[] tLabels = {"Any Target (1/3)", "At Least 2 Targets (2/3)", "All 3 Targets (3/3)"};
    LinearLayout tRow = box(c, true, 0, 4);
    tRow.setMinimumHeight(dp(50));
    weighted(txt(tRow, "Auto-Stop Match Threshold", 14, INK, false));
    fixed(txt(tRow, thresh + " / 3", 13, MINT, true));
    tap(
        tRow,
        () ->
            Ui.picker(
                this,
                "Auto-Stop Threshold",
                tLabels,
                Math.max(0, Math.min(2, thresh - 1)),
                i -> {
                  prefs.edit().putInt("threshold", i + 1).apply();
                  draw();
                }));

    btn(
        c,
        "Customize Target Domains",
        SUB,
        () ->
            Ui.menu(
                this,
                "Target Endpoints",
                "Tap a slot to customize its HTTPS domain",
                new String[] {
                  "Slot 1: " + Analysis.HOSTS[2],
                  "Slot 2: " + Analysis.HOSTS[3],
                  "Slot 3: " + Analysis.HOSTS[4],
                  "Reset Default Targets"
                },
                new String[] {"Default: telegram.org", "Default: www.youtube.com", "Default: www.instagram.com", "Restore original endpoints"},
                idx -> {
                  if (idx == 3) {
                    Analysis.resetTargets();
                    SharedPreferences.Editor e = prefs.edit();
                    for (int k = 2; k < 5; k++) e.remove("target_" + k);
                    e.apply();
                    toast("Default targets restored.");
                    draw();
                  } else {
                    int slot = idx + 2;
                    Ui.input(
                        this,
                        "Edit Target Slot " + (idx + 1),
                        "e.g. x.com or discord.com",
                        Analysis.HOSTS[slot],
                        "Save Domain",
                        val -> {
                          Analysis.setTarget(slot, val);
                          prefs.edit().putString("target_" + slot, Analysis.HOSTS[slot]).apply();
                          toast("Updated target to " + Analysis.HOSTS[slot]);
                          draw();
                        });
                  }
                }));

    // 2. Radio & Privilege Engine
    LinearLayout radio = card();
    title(radio, "Radio & Privilege Engine");
    String statusBadge =
        RootRadio.available()
            ? "Built-in Root (su) Ready"
            : search.shizukuAllowed()
                ? "Shizuku Authorized & Running"
                : search.shizukuRunning() ? "Shizuku Running (Needs Approval)" : "Manual Mode Only";
    txt(radio, "Status: " + statusBadge, 13, RootRadio.available() || search.shizukuAllowed() ? MINT : AMBER, true);
    int backend = prefs.getInt("backend", 0);
    String[] bLabels = {"Auto (Root → Shizuku)", "Prefer Built-in Root (su)", "Prefer Shizuku"};
    LinearLayout bRow = box(radio, true, 0, 4);
    bRow.setMinimumHeight(dp(50));
    weighted(txt(bRow, "Airplane Mode Backend", 14, INK, false));
    fixed(txt(bRow, backend == 0 ? "Auto" : backend == 1 ? "Root" : "Shizuku", 13, BLUE, true));
    tap(
        bRow,
        () ->
            Ui.picker(
                this,
                "Radio Backend",
                bLabels,
                backend,
                i -> {
                  prefs.edit().putInt("backend", i).apply();
                  draw();
                }));
    rule(radio);
    toggleRow(radio, "callGuard", "Call Safety Guard (Skip During Calls)", 1);

    // 3. Alerts & Feedback
    LinearLayout sound = card();
    title(sound, "Alerts & Notifications");
    toggleRow(sound, "autoCopy", "Auto-Copy Clean IP on Match", 0);
    rule(sound);
    LinearLayout sActs = box(sound, true, 0, 0);
    btn(
        sActs,
        "Test Alert",
        SUB,
        () -> {
          try {
            Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            RingtoneManager.getRingtone(getApplicationContext(), uri).play();
            Vibrator vib = getSystemService(Vibrator.class);
            if (vib != null && vib.hasVibrator())
              vib.vibrate(VibrationEffect.createOneShot(250, VibrationEffect.DEFAULT_AMPLITUDE));
            toast("Alert sound & vibration triggered.");
          } catch (Exception e) {
            toast("Unable to play test alert.");
          }
        });
    btn(
        sActs,
        "Channel Settings",
        SUB,
        () -> {
          Intent i =
              new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                  .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName());
          if (getSystemService(NotificationManager.class).getNotificationChannel("found") != null)
            i.setAction(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, "found");
          startActivity(i);
        });

    // 4. Privacy & Data
    LinearLayout db = card();
    title(db, "Privacy & Local Storage");
    toggleRow(db, "publicIp", "Public IP Recording (ipify)", 1);
    hint(db, "Up to 500 recent probes are stored locally on-device in SQLite.");
    btn(
        db,
        "Reset All Settings to Default",
        SUB,
        () ->
            Ui.confirm(
                this,
                "Reset Settings?",
                "All timings, custom target domains, and preferences will be restored to defaults.",
                "Reset",
                false,
                () -> {
                  prefs.edit().clear().apply();
                  Analysis.resetTargets();
                  toast("Settings reset to defaults.");
                  draw();
                }));
    btn(
            db,
            "Clear All Probe History",
            0xff3b1526,
            () ->
                Ui.confirm(
                    this,
                    "Clear Probe History?",
                    "This permanently deletes all saved local probe records from your device.",
                    "Delete All",
                    true,
                    () ->
                        Monitor.records.execute(
                            () -> {
                              try (Store st = new Store(getApplicationContext())) {
                                st.clear();
                                main.post(this::reload);
                              } catch (Exception ex) {
                                main.post(() -> toast("Failed to clear history."));
                              }
                            })))
        .setTextColor(ROSE);
  }

  void draw() {
    if (root == null) return;
    int offset = scroll == null ? 0 : scroll.getScrollY();
    root.removeAllViews();
    LinearLayout header = box(root, true, 0, 0);
    header.addView(new Art.Icon(this, 4, INK), dp(34), dp(34));
    TextView name = txt(header, "  Oryvex Filter", 21, INK, true);
    weighted(name);
    TextView help = txt(header, "Guide", 14, MINT, true);
    fixed(help);
    help.setPadding(dp(12), dp(6), dp(12), dp(6));
    help.setBackground(shape(0xff11253a, 12));
    help.setMinHeight(dp(38));
    tap(help, this::helpPage);
    scroll = new ScrollView(this);
    root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    body = new LinearLayout(this);
    body.setOrientation(LinearLayout.VERTICAL);
    scroll.addView(body);
    nav();
    ScrollView cur = scroll;
    cur.post(() -> cur.scrollTo(0, offset));
    if (Monitor.storageError) hint(body, "Unable to read or write local history.");
    if (page == 1) {
      history();
      return;
    }
    if (page == 2) {
      settings();
      return;
    }
    if (page == 3) {
      about();
      return;
    }
    Monitor m = Monitor.live;
    boolean live = m != null;
    Network n = snap.cm.getActiveNetwork();
    String issue = snap.issue(n);
    boolean same =
        Monitor.row != null && issue.isEmpty() && Monitor.link.equals(snap.fingerprint(n));
    int score = same ? Analysis.score(Monitor.row, Monitor.family) : -1;
    LinearLayout hero = box(body, true, 0, 12);
    hero.setBackground(new Art.Sky());
    LinearLayout words = box(hero, false, 0, 4);
    weighted(words);
    txt(words, "IPv" + Monitor.family + "  ·  " + num(Monitor.tries) + " attempts", 12, BLUE, true);
    txt(
        words,
        live
            ? "Probing…"
            : same
                ? (score == 3
                    ? "Unfiltered"
                    : score < 0 ? "Inconclusive" : num(score) + " / 3 Targets")
                : "Ready to Probe",
        19,
        live || !same ? INK : shade(score),
        true);
    String network = "No Network";
    NetworkCapabilities cap = snap.cm.getNetworkCapabilities(n);
    if (cap != null) {
      network = cap.hasTransport(1) ? "Wi-Fi" : "Cellular";
      if (cap.hasTransport(0))
        try {
          android.telephony.TelephonyManager tm =
              getSystemService(android.telephony.TelephonyManager.class)
                  .createForSubscriptionId(
                      android.telephony.SubscriptionManager.getDefaultDataSubscriptionId());
          String op = tm.getNetworkOperatorName();
          if (!op.isEmpty()) network = op;
          int t = tm.getDataNetworkType();
          network += t == 13 ? "  ·  LTE" : t == 20 ? "  ·  5G" : "";
        } catch (RuntimeException ignored) {
        }
    }
    txt(words, network, 13, INK, true);
    if (live || !same) txt(words, Monitor.status, 12, DIM, false);
    else
      txt(
          words,
          new SimpleDateFormat("yyyy-MM-dd  HH:mm:ss", Locale.US).format(new Date(Monitor.tested)),
          12,
          DIM,
          false);
    int size = dp(getResources().getConfiguration().screenWidthDp < 355 ? 104 : 136);
    hero.addView(new Art.Earth(this, live, score), size, size);
    if (!issue.isEmpty() && !live) txt(body, issue, 13, AMBER, false);
    if (live) {
      btn(
              body,
              "Stop Monitoring",
              0xff3b1526,
              () -> {
                if (Monitor.live == m && m.active) m.finish("Monitoring stopped", false);
              })
          .setTextColor(ROSE);
    } else {
      LinearLayout actions = box(body, true, 0, 0);
      btn(actions, "Run Probe", MINT, () -> runTest(false, true, false));
      btn(
          actions,
          "Auto Monitor",
          SUB,
          () ->
              Ui.menu(
                  this,
                  "Auto Monitor (IPv" + Monitor.family + ")",
                  "Select a background monitoring mode",
                  new String[] {
                    "Continuous Monitoring",
                    "Automated Airplane Mode",
                    "Shizuku & Root Setup Guide"
                  },
                  new String[] {
                    "Polls Wi-Fi or cellular without changing network state",
                    "Cycles cellular IP automatically via Built-in Root or Shizuku",
                    "Step-by-step guide for Wireless Debugging & Shizuku"
                  },
                  i -> {
                    if (i == 2) guide(0);
                    else choose(i == 1);
                  }));
    }
    LinearLayout head = box(body, true, 0, 0);
    weighted(txt(head, "Target Reachability", 16, INK, true));
    TextView detail = txt(head, "Details  ›", 13, MINT, true);
    fixed(detail);
    detail.setMinHeight(dp(42));
    tap(
        detail,
        () -> {
          if (!same) {
            toast("Run a probe first.");
            return;
          }
          StringBuilder t = new StringBuilder();
          for (int f : new int[] {4, 6}) {
            t.append("IPv" + f + "\n");
            for (int i = 0; i < 5; i++) {
              JSONObject q = Monitor.row.optJSONObject("p" + f + i);
              t.append(
                  Analysis.LABEL[i]
                      + "  ·  "
                      + (q == null
                          ? "No result"
                          : q.optInt("http") > 0 ? "HTTP " + q.optInt("http") : "Blocked")
                      + "\n");
            }
            t.append("\n");
          }
          Ui.sheet(
              this,
              "Latest Probe Snapshot",
              "Dual-stack HTTP response summary",
              content -> txt(content, t.toString().trim(), 13, INK, false));
        });
    LinearLayout list = box(body, false, CARD, 10);
    LinearLayout pick = box(list, true, 0, 0);
    weighted(txt(pick, "Endpoint", 12, DIM, true));
    for (int ip : new int[] {4, 6})
      btn(
              pick,
              "IPv" + ip,
              ip == Monitor.family ? 0xff11253a : 0,
              () -> {
                if (Monitor.live != null) {
                  toast("Wait for the current probe to finish.");
                  return;
                }
                Monitor.family = ip;
                draw();
              })
          .setTextColor(ip == Monitor.family ? MINT : DIM);
    for (int i = 2; i < 5; i++) {
      if (i > 2) rule(list);
      LinearLayout line = box(list, true, 0, 2);
      LinearLayout label = box(line, true, 0, 0);
      weighted(label);
      label.addView(new Art.Icon(this, i + 5, INK), dp(20), dp(20));
      weighted(txt(label, "  " + Analysis.LABEL[i], 13, INK, true));
      for (int f : new int[] {4, 6}) {
        JSONObject q = same ? Monitor.row.optJSONObject("p" + f + i) : null;
        TextView cell =
            txt(
                line,
                q == null ? "—" : Analysis.ok(q) ? "Reachable" : "Blocked",
                13,
                q == null ? DIM : Analysis.ok(q) ? MINT : ROSE,
                true);
        weighted(cell);
        cell.setGravity(Gravity.CENTER);
        cell.setMinHeight(dp(38));
      }
    }
    plot();
  }

  void about() {
    LinearLayout top = card();
    title(top, "Oryvex Filter  ·  1.0.0");
    txt(top, "Created by Muvixo", 14, MINT, true);
    hint(
        top,
        "Censorship reachability diagnostics and automated unfiltered IP monitor for Android.");
    LinearLayout legal = card();
    title(legal, "License & Brand Protection");
    hint(
        legal,
        "Copyright © 2026 Muvixo. All Rights Reserved.\n\n"
            + "Oryvex Filter is proprietary source-available software. Copying, cloning,"
            + " redistributing, or using the Oryvex, Oryvex Filter, or Muvixo names, logos, or"
            + " brand assets without prior written authorization is strictly prohibited.");
    LinearLayout third = card();
    title(third, "Third-Party Components");
    hint(
        third,
        "• Shizuku API (Apache License 2.0)\n"
            + "• Noto Sans Typography (SIL Open Font License 1.1)");
  }

  void helpPage() {
    Ui.sheet(
        this,
        "How Oryvex Filter Works",
        "Created by Muvixo",
        content -> {
          hint(
              content,
              "Oryvex Filter measures direct HTTPS reachability over both IPv4 and IPv6 and helps"
                  + " locate unfiltered carrier IP ranges.");
          txt(
              content,
              "Oryvex Filter is not a VPN or proxy. Disable VPNs before running a probe.",
              13,
              AMBER,
              true);
          String[][] items = {
            {"Run Probe", "Instant dual-stack reachability & latency snapshot."},
            {"Continuous Monitoring", "Polls Wi-Fi or cellular in the background with no link reset."},
            {
              "Automated Airplane Mode",
              "Uses Built-in Root (su) on rooted devices or Shizuku on non-rooted devices to cycle"
                  + " cellular IP until your match threshold is reached."
            },
            {"Custom Targets & Prefixes", "Configure custom domains in Settings and track top /24 ranges in History."}
          };
          for (String[] item : items) {
            LinearLayout c = box(content, false, 0xff142038, 12);
            txt(c, item[0], 14, MINT, true);
            hint(c, item[1]);
          }
          btn(content, "Open Shizuku & Root Setup Guide", MINT, () -> guide(0));
        });
  }

  void guide(int step) {
    String[] names = {
      "Built-in Root or Shizuku",
      "Enable Developer Options",
      "Start Wireless Pairing",
      "Enable Wireless Debugging",
      "Get 6-Digit Pairing Code",
      "Enter Code in Notification",
      "Start Shizuku Service",
      "Run Automated Airplane Mode"
    };
    final Dialog[] holder = new Dialog[1];
    holder[0] =
        Ui.sheet(
            this,
            names[step],
            "Setup Guide  ·  Step " + num(step + 1) + " of 8",
            c -> {
              LinearLayout track = box(c, true, 0, 0);
              for (int j = 0; j < 8; j++) {
                View v = new View(this);
                v.setBackground(shape(j <= step ? MINT : SUB, 3));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(4), 1);
                lp.setMarginEnd(dp(4));
                track.addView(v, lp);
              }
              Runnable launch =
                  () -> {
                    try {
                      startActivity(
                          getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api"));
                    } catch (Exception e) {
                      toast("Open Shizuku from your app launcher.");
                    }
                  };
              switch (step) {
                case 0:
                  txt(
                      c,
                      RootRadio.available()
                          ? "Built-in Root (su) detected — no external Shizuku app needed!"
                          : "For non-rooted devices, install Shizuku v13+ (one-time setup).",
                      14,
                      MINT,
                      true);
                  hint(
                      c,
                      "Single probes and Continuous Monitoring work immediately with zero setup.");
                  btn(
                      c,
                      "Google Play Store (Shizuku)",
                      SUB,
                      () ->
                          open(
                              "https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api"));
                  btn(
                      c,
                      "Official Shizuku Website",
                      SUB,
                      () -> open("https://shizuku.rikka.app/download/"));
                  break;
                case 1:
                  hint(
                      c,
                      "Open Settings → About Phone → Software Information and tap 'Build number'"
                          + " 7 times to unlock Developer Options.");
                  break;
                case 2:
                  hint(
                      c,
                      "Connect to trusted Wi-Fi, open Shizuku, tap 'Pairing' under Wireless"
                          + " Debugging, and allow notifications.");
                  btn(c, "Open Shizuku", SUB, launch);
                  break;
                case 3:
                  hint(
                      c,
                      "In Developer Options, enable 'Wireless debugging' and tap the text label"
                          + " itself to open its details.");
                  btn(
                      c,
                      "Open Developer Options",
                      SUB,
                      () -> {
                        try {
                          startActivity(
                              new Intent(
                                  android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
                        } catch (Exception e) {
                          toast("Open Developer Options from system Settings.");
                        }
                      });
                  break;
                case 4:
                  hint(
                      c,
                      "Tap 'Pair device with pairing code' and keep the 6-digit code dialog"
                          + " visible.");
                  break;
                case 5:
                  hint(
                      c,
                      "Pull down the notification shade, tap 'Enter pairing code' on the Shizuku"
                          + " notification, enter the 6-digit code, and submit.");
                  break;
                case 6:
                  hint(
                      c,
                      "Return to Shizuku and tap 'Start' under Wireless Debugging until it shows"
                          + " 'Shizuku is running'.");
                  btn(c, "Open Shizuku", SUB, launch);
                  break;
                case 7:
                  hint(
                      c,
                      "1. Disable Wi-Fi & VPN, and enable Cellular Data.\n"
                          + "2. Return to Oryvex Filter → Auto Monitor → Automated Airplane Mode.\n"
                          + "3. Approve the permission prompts and start hunting unfiltered IPs.");
                  break;
              }
              LinearLayout nav = box(c, true, 0, 0);
              ((LinearLayout.LayoutParams) nav.getLayoutParams()).topMargin = dp(12);
              if (step > 0)
                btn(
                    nav,
                    "Back",
                    SUB,
                    () -> {
                      holder[0].dismiss();
                      guide(step - 1);
                    });
              btn(
                  nav,
                  step == 7 ? "Done" : "Next",
                  MINT,
                  () -> {
                    holder[0].dismiss();
                    if (step < 7) guide(step + 1);
                    else go(0);
                  });
            });
  }
}
