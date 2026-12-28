package com.muvixo.oryvexfilter

import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

/** Built-in Root (su) radio controller so rooted devices require no external Shizuku app. */
class RootRadio : RadioCycle.Radio {
    private fun su(cmd: String): String? {
        var proc: Process? = null
        return try {
            proc = ProcessBuilder("su", "-c", cmd).start()
            if (!proc.waitFor(4, TimeUnit.SECONDS) || proc.exitValue() != 0) return null
            BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                reader.readLine()?.trim() ?: ""
            }
        } catch (_: Exception) {
            null
        } finally {
            if (proc != null && proc.isAlive) proc.destroyForcibly()
        }
    }

    override fun state(): Int = when (su("/system/bin/settings get global airplane_mode_on")) {
        "0" -> 0
        "1" -> 1
        else -> -1
    }

    override fun set(enabled: Boolean): Boolean =
        su("/system/bin/cmd connectivity airplane-mode ${if (enabled) "enable" else "disable"}") != null

    @Throws(InterruptedException::class)
    override fun pause(milliseconds: Long) {
        Thread.sleep(milliseconds)
    }

    companion object {
        @JvmStatic
        fun available(): Boolean {
            var proc: Process? = null
            return try {
                proc = ProcessBuilder("su", "-c", "id").start()
                if (!proc.waitFor(2, TimeUnit.SECONDS) || proc.exitValue() != 0) return false
                BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                    reader.readLine()?.contains("uid=0") == true
                }
            } catch (_: Exception) {
                false
            } finally {
                if (proc != null && proc.isAlive) proc.destroyForcibly()
            }
        }
    }
}
