package com.muvixo.oryvexfilter

/** A single requested pulse. Never take ownership of an already enabled airplane mode. */
object RadioCycle {
    const val OK = 1
    const val FAILED = 0
    const val CHECK_RADIO = -1

    interface Radio {
        fun state(): Int
        fun set(enabled: Boolean): Boolean
        @Throws(InterruptedException::class)
        fun pause(milliseconds: Long)
    }

    @JvmStatic
    @JvmOverloads
    fun run(radio: Radio, duration: Int = 1100): Int {
        if (radio.state() != 0) return FAILED
        var observed = false
        var restored = false
        try {
            if (radio.set(true)) {
                radio.pause(duration.coerceIn(800, 3000).toLong())
                observed = radio.state() == 1
            }
        } catch (_: InterruptedException) {
            // Always attempt restoration before returning a failure.
        } catch (_: RuntimeException) {
            // Always attempt restoration before returning a failure.
        } finally {
            var i = 0
            while (i < 3 && !restored) {
                try {
                    radio.set(false)
                    radio.pause(200L)
                    restored = radio.state() == 0
                } catch (_: InterruptedException) {
                } catch (_: RuntimeException) {
                }
                i++
            }
        }
        return when {
            !restored -> CHECK_RADIO
            observed -> OK
            else -> FAILED
        }
    }
}
