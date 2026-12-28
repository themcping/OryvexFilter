package com.muvixo.oryvexfilter

import android.Manifest
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

class Search(private val a: MainActivity) {
    fun shizukuAllowed(): Boolean = try {
        Shizuku.pingBinder() &&
            Shizuku.getVersion() >= 13 &&
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: RuntimeException) {
        false
    }

    fun shizukuRunning(): Boolean = try {
        Shizuku.pingBinder() && Shizuku.getVersion() >= 13
    } catch (_: RuntimeException) {
        false
    }

    fun preferRoot(): Boolean = when (a.getSharedPreferences("timing", 0).getInt("backend", 0)) {
        1 -> true
        2 -> false
        else -> RootRadio.available()
    }

    fun setup(useFlight: Boolean) {
        if (!a.isScreenVisible || Monitor.live != null) return
        val useRoot = useFlight && preferRoot() && RootRadio.available()

        if (useFlight && !useRoot && !shizukuAllowed()) {
            val running = shizukuRunning()
            Ui.confirm(
                a = a,
                title = if (running) "Authorize Shizuku Engine" else "Enable Automated Airplane Mode",
                message = if (running) {
                    "Oryvex Filter needs your approval in Shizuku to toggle airplane mode. You can revoke this permission at any time."
                } else {
                    "No built-in Root (su) access was detected. On non-rooted devices, Android requires Shizuku v13+ (or Wireless Debugging) to cycle airplane mode. Continuous Monitoring works without any elevated permissions."
                },
                positiveLabel = if (running) "Authorize" else "Setup Guide",
                destructive = false,
                onPositive = {
                    try {
                        if (running) Shizuku.requestPermission(ACCESS) else a.guide(0)
                    } catch (_: RuntimeException) {
                        a.toast("Check Shizuku status and Oryvex Filter authorization.")
                    }
                },
                neutralLabel = "Use Continuous Mode Instead",
                onNeutral = { setup(false) }
            )
            return
        }

        val callGuard = a.getSharedPreferences("timing", 0).getInt("callGuard", 1) == 1
        if (useFlight && callGuard && !a.snap.can(Manifest.permission.READ_PHONE_STATE)) {
            Ui.confirm(
                a = a,
                title = "Call Safety Guard",
                message = "Phone state permission ensures Oryvex Filter never toggles airplane mode during an active phone call, and records cellular radio type (LTE/5G).",
                positiveLabel = "Allow",
                destructive = false,
                onPositive = {
                    a.requestPermissions(arrayOf(Manifest.permission.READ_PHONE_STATE), PHONE)
                }
            )
            return
        }

        val engineNote = if (useRoot) "Engine: Built-in Root (su)" else "Engine: Shizuku"
        Ui.confirm(
            a = a,
            title = if (useFlight) "Start Automated Airplane Mode" else "Start Continuous Monitoring",
            message = "Direct HTTPS probes will be sent to your configured targets and control hosts. Background probes consume battery and data, stopping on the first match or when you tap Stop." +
                if (useFlight) "\n\n$engineNote\nAirplane mode cycles temporarily disconnect both SIM cards. Do not start while waiting for an important call." else "",
            positiveLabel = "Start Now",
            destructive = false,
            onPositive = { a.launch(useFlight, useRoot) }
        )
    }

    val permission = Shizuku.OnRequestPermissionResultListener { code, grant ->
        if (code != ACCESS || !a.isScreenVisible || a.isFinishing) return@OnRequestPermissionResultListener
        if (grant == PackageManager.PERMISSION_GRANTED && shizukuAllowed()) {
            setup(true)
        } else {
            a.toast("Authorize Oryvex Filter in Shizuku or use Continuous Mode.")
        }
    }

    companion object {
        const val PHONE = 41
        const val ACCESS = 42
    }
}
