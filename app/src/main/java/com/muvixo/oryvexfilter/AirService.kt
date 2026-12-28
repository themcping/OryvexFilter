package com.muvixo.oryvexfilter

import android.os.Binder
import android.os.Parcel
import android.os.RemoteException
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

/** Instantiated by Shizuku in a separate process. No command text comes from IPC. */
class AirService : Binder(), RadioCycle.Radio {
    @Synchronized
    @Throws(RemoteException::class)
    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        if (code == 16777115) {
            System.exit(0)
            return true
        }
        if (code != FIRST_CALL_TRANSACTION) return super.onTransact(code, data, reply, flags)
        data.enforceInterface(TOKEN)
        val duration = if (data.dataAvail() >= 4) data.readInt() else 1100
        val result = RadioCycle.run(this, duration)
        reply?.writeNoException()
        reply?.writeInt(result)
        return true
    }

    private fun run(vararg command: String): String? {
        var proc: Process? = null
        return try {
            proc = ProcessBuilder(*command).start()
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

    override fun state(): Int = when (run("/system/bin/settings", "get", "global", "airplane_mode_on")) {
        "0" -> 0
        "1" -> 1
        else -> -1
    }

    override fun set(enabled: Boolean): Boolean =
        run("/system/bin/cmd", "connectivity", "airplane-mode", if (enabled) "enable" else "disable") != null

    @Throws(InterruptedException::class)
    override fun pause(milliseconds: Long) {
        Thread.sleep(milliseconds)
    }

    companion object {
        const val TOKEN = "com.muvixo.oryvexfilter.AirService"
    }
}
