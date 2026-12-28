package com.muvixo.oryvexfilter

import android.net.Network
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.InetAddress
import java.util.concurrent.Executors
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLServerSocketFactory

object ProbeTest {
    @JvmStatic
    fun main(args: Array<String>) {
        HttpsURLConnection.setDefaultHostnameVerifier { host, s -> host == s.peerHost }
        (SSLServerSocketFactory.getDefault().createServerSocket(0, 20, InetAddress.getByName("127.0.0.1")) as SSLServerSocket).use { server ->
            val threads = Executors.newCachedThreadPool()
            threads.execute {
                try {
                    for (j in 0 until 64) {
                        val s = server.accept()
                        val full = j >= 32
                        threads.execute {
                            try {
                                s.use { sock ->
                                    val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                                    reader.readLine()
                                    val h = reader.readLine()
                                    while (reader.readLine().isNotEmpty()) {}
                                    val body = if (h.contains("api6.")) "2001:db8::1" else "192.0.2.44"
                                    val code = if (!full && h.contains("youtube")) "403 Denied" else "200 OK"
                                    val data = "HTTP/1.1 $code\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body"
                                    sock.getOutputStream().write(data.toByteArray())
                                }
                            } catch (ex: Exception) {
                                throw RuntimeException(ex)
                            }
                        }
                    }
                } catch (ex: IOException) {
                    throw RuntimeException(ex)
                }
            }
            val row = JSONObject()
            try {
                Probe(Network(server.localPort)).collect(row)
                for (f in intArrayOf(4, 6)) {
                    if (Analysis.score(Probe(Network(server.localPort)).quick(f, 4800, true), f) != 2) {
                        throw AssertionError()
                    }
                }
                for (f in intArrayOf(4, 6)) {
                    if (Analysis.score(Probe(Network(server.localPort)).quick(f, 4800, true), f) != 3) {
                        throw AssertionError()
                    }
                }
                val measured = Probe(Network(server.localPort)).measure(4, 4800, true, true)
                if (Analysis.score(measured, 4) != 3 || Analysis.score(measured, 6) != 3 || !measured.getJSONObject("p42").has("elapsed")) {
                    throw AssertionError(measured.toString())
                }
            } finally {
                threads.shutdownNow()
            }
            if (row.getInt("v4") != 2 || row.getInt("v6") != 2 || row.getString("ip4") != "192.0.2.44" ||
                !row.getString("ip6").contains("2001:db8") || row.getJSONObject("p43").getInt("http") != 403
            ) {
                throw AssertionError(row.toString())
            }
            println("Loopback IPv4/IPv6 simulation: 64 HTTPS probes passed")
        }
    }
}
