package com.muvixo.oryvexfilter;

import android.net.Network;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import javax.net.ssl.*;
import org.json.*;

public class ProbeTest {
  public static void main(String[] args) throws Exception {
    // Test-only hostname verifier for OpenJDK's HTTPS fallback. Endpoint identification remains
    // enabled.
    HttpsURLConnection.setDefaultHostnameVerifier((host, s) -> host.equals(s.getPeerHost()));
    try (SSLServerSocket server =
        (SSLServerSocket)
            SSLServerSocketFactory.getDefault()
                .createServerSocket(0, 20, InetAddress.getByName("127.0.0.1"))) {
      ExecutorService threads = Executors.newCachedThreadPool();
      threads.execute(
          () -> {
            try {
              for (int j = 0; j < 64; j++) {
                Socket s = server.accept();
                boolean full = j >= 32;
                threads.execute(
                    () -> {
                      try (Socket sock = s) {
                        BufferedReader in =
                            new BufferedReader(new InputStreamReader(sock.getInputStream()));
                        String line = in.readLine(), h = in.readLine();
                        while (!in.readLine().isEmpty()) {}
                        String body = h.contains("api6.") ? "2001:db8::1" : "192.0.2.44";
                        String code = !full && h.contains("youtube") ? "403 Denied" : "200 OK";
                        String data =
                            "HTTP/1.1 "
                                + code
                                + "\r\nContent-Length: "
                                + body.length()
                                + "\r\nConnection: close\r\n\r\n"
                                + body;
                        sock.getOutputStream().write(data.getBytes());
                      } catch (Exception ex) {
                        throw new RuntimeException(ex);
                      }
                    });
              }
            } catch (IOException ex) {
              throw new RuntimeException(ex);
            }
          });
      JSONObject row = new JSONObject();
      try {
        new Probe(new Network(server.getLocalPort())).collect(row);
        for (int f : new int[] {4, 6})
          if (Analysis.score(new Probe(new Network(server.getLocalPort())).quick(f, 4800, true), f)
              != 2) throw new AssertionError();
        for (int f : new int[] {4, 6})
          if (Analysis.score(new Probe(new Network(server.getLocalPort())).quick(f, 4800, true), f)
              != 3) throw new AssertionError();
        JSONObject measured =
            new Probe(new Network(server.getLocalPort())).measure(4, 4800, true, true);
        if (Analysis.score(measured, 4) != 3
            || Analysis.score(measured, 6) != 3
            || !measured.getJSONObject("p42").has("elapsed"))
          throw new AssertionError(measured.toString());
      } finally {
        threads.shutdownNow();
      }
      if (row.getInt("v4") != 2
          || row.getInt("v6") != 2
          || !row.getString("ip4").equals("192.0.2.44")
          || !row.getString("ip6").contains("2001:db8")
          || row.getJSONObject("p43").getInt("http") != 403)
        throw new AssertionError(row.toString());
      System.out.println("Loopback IPv4/IPv6 simulation: 64 HTTPS probes passed");
    }
  }
}
