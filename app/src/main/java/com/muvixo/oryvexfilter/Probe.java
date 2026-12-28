package com.muvixo.oryvexfilter;

import android.net.Network;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import javax.net.ssl.*;
import org.json.*;

final class Probe {
  private final Network net;
  private final Set<Socket> opened = ConcurrentHashMap.newKeySet();
  private final AtomicBoolean stopped = new AtomicBoolean();
  private final ExecutorService pool = Executors.newFixedThreadPool(12);

  Probe(Network n) {
    net = n;
  }

  static long ms() {
    return System.nanoTime() / 1000000L;
  }

  void cancel() {
    stopped.set(true);
    pool.shutdownNow();
    for (Socket s : opened)
      try {
        s.close();
      } catch (Exception ignored) {
      }
  }

  private static String line(InputStream in, int max) throws IOException {
    StringBuilder out = new StringBuilder();
    while (out.length() < max) {
      int c = in.read();
      if (c < 0) break;
      if (c == 10) break;
      if (c != 13) out.append((char) c);
    }
    return out.toString();
  }

  private static String address(InputStream in, int f) throws Exception {
    boolean chunk = false;
    for (int i = 0; i < 64; i++) {
      String h = line(in, 2048).toLowerCase(Locale.ROOT);
      if (h.isEmpty()) break;
      if (h.startsWith("transfer-encoding:") && h.contains("chunked")) chunk = true;
    }
    if (chunk) line(in, 64);
    String value = line(in, 80).trim();
    if (!value.matches("[0-9a-fA-F.:]{3,45}")) return "";
    InetAddress a = InetAddress.getByName(value);
    return (f == 4 && a instanceof Inet4Address || f == 6 && a instanceof Inet6Address)
        ? a.getHostAddress()
        : "";
  }

  private JSONObject one(String host, int f, boolean ip) throws JSONException {
    JSONObject p = new JSONObject().put("host", host).put("stage", "DNS");
    long t = ms(), began = t;
    try {
      InetAddress dst = null;
      JSONArray answers = new JSONArray();
      for (InetAddress a : net.getAllByName(host))
        if ((f == 4 && a instanceof Inet4Address) || (f == 6 && a instanceof Inet6Address)) {
          if (dst == null) dst = a;
          answers.put(a.getHostAddress());
        }
      p.put("dnsMs", ms() - t).put("answers", answers);
      if (dst == null) return p.put("error", "no_address");
      p.put("remote", dst.getHostAddress()).put("stage", "TCP");
      if (stopped.get()) throw new InterruptedIOException();
      try (Socket raw = net.getSocketFactory().createSocket()) {
        opened.add(raw);
        if (stopped.get()) throw new InterruptedIOException();
        t = ms();
        raw.connect(new InetSocketAddress(dst, 443), 2400);
        p.put("tcpMs", ms() - t)
            .put("local", raw.getLocalAddress().getHostAddress())
            .put("stage", "TLS");
        raw.setSoTimeout(2800);
        t = ms();
        SSLSocketFactory sf = (SSLSocketFactory) SSLSocketFactory.getDefault();
        try (SSLSocket tls = (SSLSocket) sf.createSocket(raw, host, 443, true)) {
          tls.setSoTimeout(2800);
          SSLParameters cfg = tls.getSSLParameters();
          cfg.setEndpointIdentificationAlgorithm("HTTPS");
          cfg.setServerNames(Collections.singletonList(new SNIHostName(host)));
          tls.setSSLParameters(cfg);
          tls.startHandshake();
          if (!HttpsURLConnection.getDefaultHostnameVerifier().verify(host, tls.getSession()))
            throw new SSLPeerUnverifiedException("host");
          p.put("tlsMs", ms() - t).put("tls", tls.getSession().getProtocol()).put("stage", "HTTPS");
          String req =
              "GET / HTTP/1.1\r\nHost: "
                  + host
                  + "\r\nUser-Agent: OryvexFilter/1.0.0\r\nAccept: */*\r\nConnection: close\r\n\r\n";
          t = ms();
          tls.getOutputStream().write(req.getBytes(StandardCharsets.US_ASCII));
          tls.getOutputStream().flush();
          InputStream in = new BufferedInputStream(tls.getInputStream());
          String line = line(in, 512);
          if (!line.matches("HTTP/1\\.[01] [1-5][0-9]{2}.*"))
            return p.put("error", "invalid_status");
          int code = Integer.parseInt(line.substring(9, 12));
          p.put("httpMs", ms() - t).put("http", code);
          if (ip && code == 200) p.put("ip", address(in, f));
        }
      }
    } catch (Exception e) {
      p.put("error", e.getClass().getSimpleName());
    }
    return p.put("elapsed", ms() - began);
  }

  JSONObject quick(int f) throws Exception {
    return quick(f, 4800);
  }

  JSONObject quick(int f, int timeout) throws Exception {
    return quick(f, timeout, false);
  }

  JSONObject quick(int f, int timeout, boolean all) throws Exception {
    return measure(f, timeout, all, false);
  }

  JSONObject measure(int f, int timeout, boolean all, boolean lookup) throws Exception {
    JSONObject row = new JSONObject();
    long until = ms() + timeout;
    CompletionService<Integer> done = new ExecutorCompletionService<>(pool);
    JSONObject[] res = new JSONObject[10];
    try {
      for (int i = 0; i < 10; i++) {
        int j = i;
        done.submit(
            () -> {
              res[j] = one(Analysis.HOSTS[j % 5], j < 5 ? f : 10 - f, false);
              return j;
            });
      }
      Map<Integer, Future<JSONObject>> echo = new HashMap<>();
      if (lookup)
        for (int family : new int[] {4, 6})
          echo.put(
              family,
              pool.submit(
                  () -> one(family == 4 ? "api.ipify.org" : "api6.ipify.org", family, true)));
      for (int i = 0; i < 10; i++) {
        Future<Integer> task = done.poll(Math.max(1, until - ms()), TimeUnit.MILLISECONDS);
        if (task == null) break;
        int j = task.get();
        row.put("p" + (j < 5 ? f : 10 - f) + (j % 5), res[j]);
        if (!all && Analysis.score(row, f) == 3) break;
      }
      for (int family : echo.keySet())
        if (echo.get(family).isDone())
          try {
            row.put("ip" + family, echo.get(family).get().optString("ip"));
          } catch (Exception ignored) {
          }
      return row;
    } finally {
      cancel();
    }
  }

  void collect(JSONObject row) throws Exception {
    Map<String, Future<JSONObject>> tasks = new LinkedHashMap<>();
    long start = ms();
    try {
      for (int f : new int[] {4, 6}) {
        String echo = f == 4 ? "api.ipify.org" : "api6.ipify.org";
        tasks.put("echo" + f, pool.submit(() -> one(echo, f, true)));
        for (int i = 0; i < Analysis.HOSTS.length; i++) {
          String host = Analysis.HOSTS[i];
          tasks.put("p" + f + i, pool.submit(() -> one(host, f, false)));
        }
      }
      for (Map.Entry<String, Future<JSONObject>> task : tasks.entrySet()) {
        JSONObject p;
        try {
          p = task.getValue().get(Math.max(1, 16000 - (ms() - start)), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
          p = new JSONObject().put("error", "deadline");
        }
        row.put(task.getKey(), p);
      }
      for (int f : new int[] {4, 6}) {
        row.put("ip" + f, row.getJSONObject("echo" + f).optString("ip"));
        row.put("v" + f, Analysis.score(row, f));
      }
      row.put("durationMs", ms() - start);
    } finally {
      cancel();
    }
  }
}
