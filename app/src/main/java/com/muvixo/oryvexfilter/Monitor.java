package com.muvixo.oryvexfilter;

import android.app.*;
import android.content.*;
import android.media.*;
import android.net.*;
import android.os.*;
import android.provider.Settings;
import android.telecom.TelecomManager;
import java.util.concurrent.*;
import org.json.*;
import rikka.shizuku.Shizuku;

public final class Monitor extends Service {
  static Monitor live;
  static Runnable observer, onStored;
  static String status = "Tap Run Probe to check unfiltered reachability", link = "";
  boolean once, useRoot;
  static long tested;
  static int family = 4;
  static JSONObject row;
  static long tries;
  static boolean won;
  static final ExecutorService records = Executors.newSingleThreadExecutor();
  static volatile boolean storageError;

  int pref(String k, int def) {
    return getSharedPreferences("timing", 0).getInt(k, def);
  }

  JSONObject copy(JSONObject q) throws JSONException {
    JSONObject o = new JSONObject();
    for (String key :
        new String[] {
          "http", "error", "stage", "elapsed", "dnsMs", "tcpMs", "tlsMs", "httpMs", "tls"
        }) if (q.has(key)) o.put(key, q.get(key));
    return o;
  }

  long restoredAt;

  void metadata(JSONObject r, Network n) {
    try {
      r.put("session", snap.session(n));
      LinkProperties l = snap.cm.getLinkProperties(n);
      if (l != null) {
        StringBuilder dns = new StringBuilder();
        for (java.net.InetAddress a : l.getDnsServers()) {
          if (dns.length() > 0) dns.append(" · ");
          dns.append(a.getHostAddress());
        }
        r.put("dnsText", dns.toString())
            .put(
                "private",
                l.isPrivateDnsActive()
                    ? l.getPrivateDnsServerName() == null ? "Enabled" : l.getPrivateDnsServerName()
                    : "Disabled");
      }
      if (!mobile(n)) return;
      android.telephony.TelephonyManager tm =
          getSystemService(android.telephony.TelephonyManager.class)
              .createForSubscriptionId(
                  android.telephony.SubscriptionManager.getDefaultDataSubscriptionId());
      String op = tm.getNetworkOperatorName();
      if (!op.isEmpty()) r.put("operator", op);
      try {
        android.telephony.SignalStrength sig = tm.getSignalStrength();
        if (sig != null)
          for (android.telephony.CellSignalStrength c : sig.getCellSignalStrengths()) {
            int d = c.getDbm();
            if (d < 0 && d > -160) {
              r.put("dbm", d);
              break;
            }
          }
      } catch (Exception ignored) {
      }
      int t = tm.getDataNetworkType();
      String radio =
          t == 13
              ? "LTE"
              : t == 20
                  ? "5G"
                  : t == 3 || t == 8 || t == 9 || t == 10 || t == 15
                      ? "3G"
                      : t == 1 || t == 2 ? "2G" : "";
      r.put("radio", radio);
    } catch (Exception ignored) {
    }
  }

  void record(JSONObject r, int ip, Network n, long duration) {
    long stamp = System.currentTimeMillis();
    String network = mobile(n) ? "Cellular" : "Wi-Fi";
    long attempt = tries;
    String mode = once ? "Manual" : flight ? (useRoot ? "Root Air" : "Shizuku Air") : "Continuous";
    long recovery = restoredAt == 0 ? 0 : Probe.ms() - duration - restoredAt;
    restoredAt = 0;
    records.execute(
        () -> {
          try (Store db = new Store(getApplicationContext())) {
            JSONObject item =
                new JSONObject()
                    .put("time", stamp)
                    .put("family", ip)
                    .put("dual", true)
                    .put("operator", network)
                    .put("mode", mode)
                    .put("attempt", attempt)
                    .put("recovery", recovery)
                    .put("ip4", r == null ? "" : r.optString("ip4"))
                    .put("ip6", r == null ? "" : r.optString("ip6"))
                    .put("durationMs", duration)
                    .put("air", flight);
            for (int i = 0; i < 5; i++) {
              for (int fam : new int[] {4, 6}) {
                String key = "p" + fam + i;
                JSONObject q = r == null ? null : r.optJSONObject(key);
                item.put(key, q == null ? new JSONObject().put("error", "deadline") : copy(q));
              }
            }
            metadata(item, n);
            db.add(item);
            storageError = false;
          } catch (Exception e) {
            storageError = true;
          }
          main.post(
              () -> {
                if (onStored != null) onStored.run();
              });
        });
  }

  static void refresh() {
    if (observer != null) observer.run();
  }

  final Handler main = new Handler(Looper.getMainLooper());
  final ExecutorService work = Executors.newSingleThreadExecutor();
  Snapshot snap;
  NotificationManager nm;
  volatile boolean active;
  boolean flight, pulsing;
  Probe job;
  String previous = "";
  final Recovery recovery = new Recovery();
  IBinder remote;
  ServiceConnection connection;
  Shizuku.UserServiceArgs args;
  static final String WARN = "Check airplane mode state in Quick Settings.";

  public IBinder onBind(Intent i) {
    return null;
  }

  public void onCreate() {
    super.onCreate();
    snap = new Snapshot(this);
    nm = getSystemService(NotificationManager.class);
    nm.createNotificationChannel(new NotificationChannel("run", "Active Monitoring", 2));
    NotificationChannel c = new NotificationChannel("found", "Unfiltered Match Alert", 4);
    c.enableVibration(true);
    c.setVibrationPattern(new long[] {0, 450, 150, 550});
    c.setSound(
        Settings.System.DEFAULT_ALARM_ALERT_URI,
        new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
    nm.createNotificationChannel(c);
  }

  Notification note(boolean success, boolean ongoing) {
    int flags = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
    Notification.Builder b =
        new Notification.Builder(this, success ? "found" : "run")
            .setSmallIcon(getApplicationInfo().icon)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(ongoing)
            .setContentTitle(
                success ? "Unfiltered Link Found • Oryvex Filter" : "Oryvex Filter  ·  #" + tries)
            .setContentText(status)
            .setStyle(new Notification.BigTextStyle().bigText(status))
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    flags));
    if (ongoing)
      b.addAction(
          new Notification.Action.Builder(
                  null,
                  "Stop",
                  PendingIntent.getService(
                      this, 1, new Intent(this, Monitor.class).setAction("stop"), flags))
              .build());
    return b.build();
  }

  public int onStartCommand(Intent i, int f, int id) {
    if (i == null || !"start".equals(i.getAction())) {
      if (active) finish("Monitoring stopped", false);
      else if (!pulsing) stopSelf();
      return START_NOT_STICKY;
    }
    if (live != null) return START_NOT_STICKY;
    live = this;
    active = true;
    won = false;
    row = null;
    tries = 0;
    family = i.getIntExtra("ip", 4);
    once = i.getBooleanExtra("once", false);
    flight = i.getBooleanExtra("air", false);
    useRoot = i.getBooleanExtra("root", false);
    status = "Preparing probe…";
    if (!once) nm.cancel(2);
    startForeground(1, note(false, true));
    test();
    return START_NOT_STICKY;
  }

  void show(String s) {
    status = s;
    nm.notify(1, note(false, true));
    refresh();
  }

  Network net() {
    return snap.cm.getActiveNetwork();
  }

  boolean mobile(Network n) {
    NetworkCapabilities c = snap.cm.getNetworkCapabilities(n);
    return c != null && c.hasTransport(0) && !c.hasTransport(1);
  }

  boolean valid(Network n) {
    return n != null && snap.issue(n).isEmpty() && (!flight || mobile(n));
  }

  void test() {
    if (!active) return;
    Network n = net();
    if (!valid(n)) {
      if (once) {
        finish("No eligible connection available", false);
        return;
      }
      if (flight && n != null && !mobile(n)) {
        finish("Airplane mode stopped after network switch", false);
        return;
      }
      show("Waiting for direct internet without VPN");
      main.postDelayed(this::test, 1500);
      return;
    }
    String key = snap.fingerprint(n);
    tries++;
    long started = Probe.ms();
    Probe p = job = new Probe(n);
    show("Probing " + (mobile(n) ? "Cellular" : "Wi-Fi") + " • IPv" + family);
    work.execute(
        () -> {
          JSONObject result;
          try {
            result = p.measure(family, pref("timeout", 4800), once, pref("publicIp", 1) == 1);
          } catch (Exception e) {
            result = null;
          }
          JSONObject r = result;
          main.post(
              () -> {
                if (!active || p != job) return;
                job = null;
                if (!valid(net()) || !n.equals(net()) || !key.equals(snap.fingerprint(n))) {
                  if (once) {
                    finish("Network changed during probe", false);
                    return;
                  }
                  main.postDelayed(this::test, 800);
                  return;
                }
                record(r, family, n, Probe.ms() - started);
                tested = System.currentTimeMillis();
                row = r;
                link = key;
                int score = r == null ? -1 : Analysis.score(r, family);
                int threshold = Math.max(1, Math.min(3, pref("threshold", 3)));
                if (once) {
                  finish("Probe complete", false);
                  return;
                }
                if (score >= threshold) {
                  if (pref("autoCopy", 0) == 1 && r != null) {
                    String ip = r.optString("ip" + family);
                    if (!ip.isEmpty())
                      try {
                        getSystemService(ClipboardManager.class)
                            .setPrimaryClip(ClipData.newPlainText("OryvexFilter", ip));
                      } catch (Exception ignored) {
                      }
                  }
                  finish(
                      score + "/3 targets responded on IPv" + family + ". Monitoring stopped.",
                      true);
                  return;
                }
                if (flight && recovery.retry(score, key)) {
                  show("Inconclusive result • retrying once on same link");
                  main.postDelayed(this::test, 600);
                  return;
                }
                if (flight) {
                  previous = key;
                  show("Cycling cellular link (" + (useRoot ? "Root" : "Shizuku") + ")");
                  main.postDelayed(this::prepare, pref("pause", 1500));
                } else {
                  show(
                      score < 0
                          ? "Inconclusive result • retrying without reset"
                          : "Retrying on current network");
                  main.postDelayed(
                      this::test,
                      score < 0 ? Math.max(2500, pref("pause", 1500)) : pref("pause", 1500));
                }
              });
        });
  }

  boolean safe() {
    try {
      boolean callGuard = pref("callGuard", 1) == 1;
      boolean callOk =
          !callGuard
              || (!getSystemService(TelecomManager.class).isInCall()
                  && getSystemService(AudioManager.class).getMode() == 0);
      boolean airOff =
          Settings.Global.getInt(getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, -1) == 0;
      if (useRoot) return airOff && callOk;
      return airOff && callOk && Shizuku.pingBinder() && Shizuku.checkSelfPermission() == 0;
    } catch (Exception e) {
      return false;
    }
  }

  boolean check() {
    if (!active || pulsing) return false;
    if (!valid(net()) || !previous.equals(snap.fingerprint(net()))) {
      test();
      return false;
    }
    if (!safe()) {
      finish("Monitoring paused. Check active calls and privilege engine.", false);
      return false;
    }
    return true;
  }

  void prepare() {
    if (!check()) return;
    if (useRoot) {
      pulseRoot();
      return;
    }
    if (remote != null) {
      pulse();
      return;
    }
    args =
        new Shizuku.UserServiceArgs(new ComponentName(this, AirService.class))
            .daemon(false)
            .processNameSuffix("air")
            .version(6)
            .debuggable(false);
    connection =
        new ServiceConnection() {
          public void onServiceConnected(ComponentName n, IBinder b) {
            if (!active || remote != null) return;
            main.removeCallbacksAndMessages(null);
            remote = b;
            pulse();
          }

          public void onServiceDisconnected(ComponentName n) {
            if (active && !pulsing) finish("Shizuku service disconnected", false);
          }
        };
    main.postDelayed(() -> finish("Shizuku did not respond in time", false), 10000);
    try {
      Shizuku.bindUserService(args, connection);
    } catch (Exception e) {
      finish("Failed to bind Shizuku service", false);
    }
  }

  void pulseRoot() {
    if (!check()) return;
    pulsing = true;
    row = null;
    show("Cycling cellular link • Built-in Root");
    work.execute(
        () -> {
          int out = RadioCycle.run(new RootRadio(), pref("flight", 1100));
          main.post(
              () -> {
                pulsing = false;
                if (!active || out != 1) {
                  finish(
                      out < 0
                          ? WARN
                          : active ? "Root airplane mode cycle failed" : "Monitoring stopped",
                      false);
                  return;
                }
                restoredAt = Probe.ms();
                show("Waiting for cellular data to return");
                waitData(SystemClock.elapsedRealtime() + Recovery.WINDOW);
              });
        });
  }

  void pulse() {
    if (!check()) return;
    pulsing = true;
    row = null;
    show("Cycling cellular link • Shizuku");
    work.execute(
        () -> {
          Parcel d = Parcel.obtain(), r = Parcel.obtain();
          int code = -1;
          try {
            d.writeInterfaceToken(AirService.TOKEN);
            d.writeInt(pref("flight", 1100));
            if (active && remote.transact(1, d, r, 0)) {
              r.readException();
              code = r.readInt();
            } else code = 0;
          } catch (Exception ignored) {
          } finally {
            d.recycle();
            r.recycle();
          }
          int out = code;
          main.post(
              () -> {
                pulsing = false;
                if (!active || out != 1) {
                  finish(
                      out < 0
                          ? WARN
                          : active ? "Airplane mode cycle could not be verified" : "Monitoring stopped",
                      false);
                  return;
                }
                restoredAt = Probe.ms();
                show("Waiting for cellular data to return");
                waitData(SystemClock.elapsedRealtime() + Recovery.WINDOW);
              });
        });
  }

  void waitData(long until) {
    if (!active) return;
    Network n = net();
    NetworkCapabilities caps = n == null ? null : snap.cm.getNetworkCapabilities(n);
    if (caps != null
        && (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            || caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))) {
      finish("Airplane mode stopped after network switch", false);
      return;
    }
    long remaining = until - SystemClock.elapsedRealtime();
    boolean usable =
        valid(n) && caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    boolean ready = usable && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    long delay = Recovery.delay(remaining, usable, ready);
    if (delay == 0) {
      test();
      return;
    }
    if (remaining <= 0 && until != 0) show("Cellular data not back yet; waiting for network");
    long next = remaining <= 0 ? 0 : until;
    main.postDelayed(() -> waitData(next), delay);
  }

  void finish(String s, boolean success) {
    active = false;
    main.removeCallbacksAndMessages(null);
    if (job != null) {
      Probe p = job;
      job = null;
      work.execute(p::cancel);
    }
    if (pulsing) {
      show("Stopping once airplane mode turns off");
      return;
    }
    won = success;
    status = s;
    release();
    live = null;
    stopForeground(STOP_FOREGROUND_REMOVE);
    stopSelf();
    if (!once) nm.notify(2, note(success, false));
    refresh();
  }

  void release() {
    if (connection != null)
      try {
        Shizuku.unbindUserService(args, connection, true);
      } catch (Exception ignored) {
      }
    connection = null;
  }

  public void onDestroy() {
    active = false;
    if (live == this) live = null;
    if (!pulsing) {
      main.removeCallbacksAndMessages(null);
      release();
    }
    if (job != null) job.cancel();
    work.shutdown();
    super.onDestroy();
  }
}
