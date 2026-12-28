package com.muvixo.oryvexfilter;

import java.io.*;
import java.util.concurrent.TimeUnit;

/** Built-in Root (su) radio controller so rooted devices require no external Shizuku app. */
final class RootRadio implements RadioCycle.Radio {
  static boolean available() {
    java.lang.Process p = null;
    try {
      p = new ProcessBuilder("su", "-c", "id").start();
      if (!p.waitFor(2, TimeUnit.SECONDS) || p.exitValue() != 0) return false;
      try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
        String line = r.readLine();
        return line != null && line.contains("uid=0");
      }
    } catch (Exception ignored) {
      return false;
    } finally {
      if (p != null && p.isAlive()) p.destroyForcibly();
    }
  }

  private String su(String cmd) {
    java.lang.Process p = null;
    try {
      p = new ProcessBuilder("su", "-c", cmd).start();
      if (!p.waitFor(4, TimeUnit.SECONDS) || p.exitValue() != 0) return null;
      try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
        String line = r.readLine();
        return line == null ? "" : line.trim();
      }
    } catch (Exception ignored) {
      return null;
    } finally {
      if (p != null && p.isAlive()) p.destroyForcibly();
    }
  }

  public int state() {
    String v = su("/system/bin/settings get global airplane_mode_on");
    return "0".equals(v) ? 0 : "1".equals(v) ? 1 : -1;
  }

  public boolean set(boolean enabled) {
    return su("/system/bin/cmd connectivity airplane-mode " + (enabled ? "enable" : "disable"))
        != null;
  }

  public void pause(long ms) throws InterruptedException {
    Thread.sleep(ms);
  }
}
