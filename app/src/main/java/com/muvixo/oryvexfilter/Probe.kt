package com.muvixo.oryvexfilter

import android.net.Network
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.Collections
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

class Probe(private val net: Network) {
    private val opened = ConcurrentHashMap.newKeySet<Socket>()
    private val stopped = AtomicBoolean(false)
    private val pool = Executors.newFixedThreadPool(12)

    fun cancel() {
        stopped.set(true)
        pool.shutdownNow()
        for (s in opened) {
            try {
                s.close()
            } catch (_: Exception) {
            }
        }
    }

    @Throws(JSONException::class)
    private fun one(host: String, f: Int, ip: Boolean): JSONObject {
        val p = JSONObject().put("host", host).put("stage", "DNS")
        var t = ms()
        val began = t
        try {
            var dst: InetAddress? = null
            val answers = JSONArray()
            for (a in net.getAllByName(host)) {
                if ((f == 4 && a is Inet4Address) || (f == 6 && a is Inet6Address)) {
                    if (dst == null) dst = a
                    answers.put(a.hostAddress)
                }
            }
            p.put("dnsMs", ms() - t).put("answers", answers)
            if (dst == null) return p.put("error", "no_address")
            p.put("remote", dst.hostAddress).put("stage", "TCP")
            if (stopped.get()) throw InterruptedIOException()
            net.socketFactory.createSocket().use { raw ->
                opened.add(raw)
                if (stopped.get()) throw InterruptedIOException()
                t = ms()
                raw.connect(InetSocketAddress(dst, 443), 2400)
                p.put("tcpMs", ms() - t)
                    .put("local", raw.localAddress.hostAddress)
                    .put("stage", "TLS")
                raw.soTimeout = 2800
                t = ms()
                val sf = SSLSocketFactory.getDefault() as SSLSocketFactory
                (sf.createSocket(raw, host, 443, true) as SSLSocket).use { tls ->
                    tls.soTimeout = 2800
                    val cfg = tls.sslParameters
                    cfg.endpointIdentificationAlgorithm = "HTTPS"
                    cfg.serverNames = Collections.singletonList(SNIHostName(host))
                    tls.sslParameters = cfg
                    tls.startHandshake()
                    if (!HttpsURLConnection.getDefaultHostnameVerifier().verify(host, tls.session)) {
                        throw SSLPeerUnverifiedException("host")
                    }
                    p.put("tlsMs", ms() - t)
                        .put("tls", tls.session.protocol)
                        .put("stage", "HTTPS")
                    val req = "GET / HTTP/1.1\r\nHost: $host\r\nUser-Agent: OryvexFilter/1.1.0\r\nAccept: */*\r\nConnection: close\r\n\r\n"
                    t = ms()
                    tls.outputStream.write(req.toByteArray(StandardCharsets.US_ASCII))
                    tls.outputStream.flush()
                    val input = BufferedInputStream(tls.inputStream)
                    val statusLine = line(input, 512)
                    if (!statusLine.matches(Regex("HTTP/1\\.[01] [1-5][0-9]{2}.*"))) {
                        return p.put("error", "invalid_status")
                    }
                    val code = statusLine.substring(9, 12).toInt()
                    p.put("httpMs", ms() - t).put("http", code)
                    if (ip && code == 200) p.put("ip", address(input, f))
                }
            }
        } catch (e: Exception) {
            p.put("error", e.javaClass.simpleName)
        }
        return p.put("elapsed", ms() - began)
    }

    @JvmOverloads
    @Throws(Exception::class)
    fun quick(f: Int, timeout: Int = 4800, all: Boolean = false): JSONObject =
        measure(f, timeout, all, false)

    @Throws(Exception::class)
    fun measure(f: Int, timeout: Int, all: Boolean, lookup: Boolean): JSONObject {
        val row = JSONObject()
        val until = ms() + timeout
        val done = ExecutorCompletionService<Int>(pool)
        val res = arrayOfNulls<JSONObject>(10)
        try {
            for (i in 0 until 10) {
                done.submit {
                    res[i] = one(Analysis.HOSTS[i % 5], if (i < 5) f else 10 - f, false)
                    i
                }
            }
            val echo = HashMap<Int, Future<JSONObject>>()
            if (lookup) {
                for (family in intArrayOf(4, 6)) {
                    echo[family] = pool.submit<JSONObject> {
                        one(if (family == 4) "api.ipify.org" else "api6.ipify.org", family, true)
                    }
                }
            }
            for (i in 0 until 10) {
                val task = done.poll(maxOf(1L, until - ms()), TimeUnit.MILLISECONDS) ?: break
                val j = task.get()
                row.put("p${if (j < 5) f else 10 - f}${j % 5}", res[j])
                if (!all && Analysis.score(row, f) == 3) break
            }
            for ((family, future) in echo) {
                if (future.isDone) {
                    try {
                        row.put("ip$family", future.get().optString("ip"))
                    } catch (_: Exception) {
                    }
                }
            }
            return row
        } finally {
            cancel()
        }
    }

    @Throws(Exception::class)
    fun collect(row: JSONObject) {
        val tasks = LinkedHashMap<String, Future<JSONObject>>()
        val start = ms()
        try {
            for (f in intArrayOf(4, 6)) {
                val echo = if (f == 4) "api.ipify.org" else "api6.ipify.org"
                tasks["echo$f"] = pool.submit<JSONObject> { one(echo, f, true) }
                for (i in Analysis.HOSTS.indices) {
                    val host = Analysis.HOSTS[i]
                    tasks["p$f$i"] = pool.submit<JSONObject> { one(host, f, false) }
                }
            }
            for ((key, future) in tasks) {
                val p = try {
                    future.get(maxOf(1L, 16000L - (ms() - start)), TimeUnit.MILLISECONDS)
                } catch (_: TimeoutException) {
                    JSONObject().put("error", "deadline")
                }
                row.put(key, p)
            }
            for (f in intArrayOf(4, 6)) {
                row.put("ip$f", row.getJSONObject("echo$f").optString("ip"))
                row.put("v$f", Analysis.score(row, f))
            }
            row.put("durationMs", ms() - start)
        } finally {
            cancel()
        }
    }

    companion object {
        @JvmStatic
        fun ms(): Long = System.nanoTime() / 1_000_000L

        @Throws(IOException::class)
        private fun line(input: InputStream, max: Int): String {
            val out = StringBuilder()
            while (out.length < max) {
                val c = input.read()
                if (c < 0 || c == 10) break
                if (c != 13) out.append(c.toChar())
            }
            return out.toString()
        }

        @Throws(Exception::class)
        private fun address(input: InputStream, f: Int): String {
            var chunk = false
            for (i in 0 until 64) {
                val h = line(input, 2048).lowercase(Locale.ROOT)
                if (h.isEmpty()) break
                if (h.startsWith("transfer-encoding:") && h.contains("chunked")) chunk = true
            }
            if (chunk) line(input, 64)
            val value = line(input, 80).trim()
            if (!value.matches(Regex("[0-9a-fA-F.:]{3,45}"))) return ""
            val a = InetAddress.getByName(value)
            return if ((f == 4 && a is Inet4Address) || (f == 6 && a is Inet6Address)) {
                a.hostAddress ?: ""
            } else {
                ""
            }
        }
    }
}
