package com.muvixo.oryvexfilter;

import android.os.*;
import java.io.*;
import java.util.concurrent.TimeUnit;

/** Instantiated by Shizuku in a separate process. No command text comes from IPC. */
public final class AirService extends Binder implements RadioCycle.Radio {
  static final String TOKEN = "com.muvixo.oryvexfilter.AirService";

  public AirService() {}

  @Override
  protected synchronized boolean onTransact(int code, Parcel data, Parcel reply, int flags)
      throws RemoteException {
    if (code == 16777115) {
      System.exit(0);
      return true;
    }
    if (code != FIRST_CALL_TRANSACTION) return super.onTransact(code, data, reply, flags);
    data.enforceInterface(TOKEN);
    int result = RadioCycle.run(this, data.dataAvail() >= 4 ? data.readInt() : 1100);
    reply.writeNoException();
    reply.writeInt(result);
    return true;
  }

  private String run(String... command) {
    java.lang.Process proc = null;
    try {
      proc = new ProcessBuilder(command).start();
      if (!proc.waitFor(4, TimeUnit.SECONDS) || proc.exitValue() != 0) return null;
      try (BufferedReader reader =
          new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
        String first = reader.readLine();
        return first == null ? "" : first.trim();
      }
    } catch (Exception ignored) {
      return null;
    } finally {
      if (proc != null && proc.isAlive()) proc.destroyForcibly();
    }
  }

  public int state() {
    String value = run("/system/bin/settings", "get", "global", "airplane_mode_on");
    return "0".equals(value) ? 0 : "1".equals(value) ? 1 : -1;
  }

  public boolean set(boolean enabled) {
    return run("/system/bin/cmd", "connectivity", "airplane-mode", enabled ? "enable" : "disable")
        != null;
  }

  public void pause(long ms) throws InterruptedException {
    Thread.sleep(ms);
  }
}
