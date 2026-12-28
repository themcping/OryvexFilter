package com.muvixo.oryvexfilter;

import android.Manifest;
import android.content.pm.PackageManager;
import rikka.shizuku.Shizuku;

final class Search {
  static final int PHONE = 41, ACCESS = 42;
  final MainActivity a;

  Search(MainActivity a) {
    this.a = a;
  }

  boolean shizukuAllowed() {
    try {
      return Shizuku.pingBinder()
          && Shizuku.getVersion() >= 13
          && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
    } catch (RuntimeException e) {
      return false;
    }
  }

  boolean shizukuRunning() {
    try {
      return Shizuku.pingBinder() && Shizuku.getVersion() >= 13;
    } catch (RuntimeException e) {
      return false;
    }
  }

  boolean preferRoot() {
    int pref = a.getSharedPreferences("timing", 0).getInt("backend", 0);
    if (pref == 1) return true;
    if (pref == 2) return false;
    return RootRadio.available();
  }

  void setup(boolean useFlight) {
    if (!a.visible || Monitor.live != null) return;
    boolean useRoot = useFlight && preferRoot() && RootRadio.available();

    if (useFlight && !useRoot && !shizukuAllowed()) {
      boolean running = shizukuRunning();
      Ui.confirm(
          a,
          running ? "Authorize Shizuku Engine" : "Enable Automated Airplane Mode",
          running
              ? "Oryvex Filter needs your approval in Shizuku to toggle airplane mode. You can"
                  + " revoke this permission at any time."
              : "No built-in Root (su) access was detected. On non-rooted devices, Android"
                  + " requires Shizuku v13+ (or Wireless Debugging) to cycle airplane mode."
                  + " Continuous Monitoring works without any elevated permissions.",
          running ? "Authorize" : "Setup Guide",
          false,
          () -> {
            try {
              if (running) Shizuku.requestPermission(ACCESS);
              else a.guide(0);
            } catch (RuntimeException e) {
              a.toast("Check Shizuku status and Oryvex Filter authorization.");
            }
          },
          "Use Continuous Mode Instead",
          () -> setup(false));
      return;
    }

    boolean callGuard = a.getSharedPreferences("timing", 0).getInt("callGuard", 1) == 1;
    if (useFlight && callGuard && !a.snap.can(Manifest.permission.READ_PHONE_STATE)) {
      Ui.confirm(
          a,
          "Call Safety Guard",
          "Phone state permission ensures Oryvex Filter never toggles airplane mode during an"
              + " active phone call, and records cellular radio type (LTE/5G).",
          "Allow",
          false,
          () -> a.requestPermissions(new String[] {Manifest.permission.READ_PHONE_STATE}, PHONE));
      return;
    }

    String engineNote = useRoot ? "Engine: Built-in Root (su)" : "Engine: Shizuku";
    Ui.confirm(
        a,
        useFlight ? "Start Automated Airplane Mode" : "Start Continuous Monitoring",
        "Direct HTTPS probes will be sent to your configured targets and control hosts. Background"
            + " probes consume battery and data, stopping on the first match or when you tap Stop."
            + (useFlight
                ? "\n\n"
                    + engineNote
                    + "\nAirplane mode cycles temporarily disconnect both SIM cards. Do not start"
                    + " while waiting for an important call."
                : ""),
        "Start Now",
        false,
        () -> a.launch(useFlight, useRoot));
  }

  final Shizuku.OnRequestPermissionResultListener permission = this::onPermission;

  void onPermission(int code, int grant) {
    if (code != ACCESS || !a.visible || a.isFinishing()) return;
    if (grant == PackageManager.PERMISSION_GRANTED && shizukuAllowed()) setup(true);
    else a.toast("Authorize Oryvex Filter in Shizuku or use Continuous Mode.");
  }
}
