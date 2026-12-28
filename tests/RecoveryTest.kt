package com.muvixo.oryvexfilter

object RecoveryTest {
    private fun check(value: Boolean) {
        if (!value) throw AssertionError()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val r = Recovery()
        check(Recovery.delay(8000, false, false) == 300L)
        check(Recovery.delay(6500, true, true) == 0L)
        check(Recovery.delay(200, true, false) == 200L)
        check(Recovery.delay(0, true, false) == 0L)
        check(Recovery.delay(-1, false, false) == 300L)
        check(r.retry(-1, "mobile"))
        check(!r.retry(-1, "mobile"))
        check(r.retry(-1, "mobile"))
        check(r.retry(-1, "new"))
        check(!r.retry(2, "new"))
        check(r.retry(-1, "new"))
        check(!r.retry(3, "new"))
        println("12 recovery and retry checks passed")
    }
}
