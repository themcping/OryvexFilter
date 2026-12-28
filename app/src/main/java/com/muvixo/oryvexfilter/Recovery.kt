package com.muvixo.oryvexfilter

class Recovery {
    private var retryKey: String? = null

    fun retry(score: Int, key: String): Boolean {
        val firstUnknown = score < 0 && key != retryKey
        retryKey = if (firstUnknown) key else null
        return firstUnknown
    }

    companion object {
        const val WINDOW: Long = 8000L
        const val POLL: Long = 300L

        @JvmStatic
        fun delay(remaining: Long, usable: Boolean, validated: Boolean): Long {
            if (usable && (validated || remaining <= 0)) return 0L
            return if (remaining > 0) minOf(POLL, remaining) else POLL
        }
    }
}
