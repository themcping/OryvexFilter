package com.muvixo.oryvexfilter

object RadioCycleTest {
    class Sim : RadioCycle.Radio {
        var state = 0
        var enables = 0
        var disables = 0
        var reject = 0
        var interrupt = false
        var deny = false

        override fun state(): Int = state

        override fun set(on: Boolean): Boolean {
            if (on) {
                enables++
                if (deny) return false
                state = 1
            } else {
                disables++
                if (disables <= reject) return false
                state = 0
            }
            return true
        }

        @Throws(InterruptedException::class)
        override fun pause(ms: Long) {
            if (interrupt && ms > 500) throw InterruptedException()
        }

        fun check(expected: Int, on: Int, off: Int, finalState: Int) {
            if (RadioCycle.run(this) != expected || enables != on || disables != off || state != finalState) {
                throw AssertionError()
            }
        }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        Sim().check(RadioCycle.OK, 1, 1, 0)
        Sim().apply { state = 1 }.check(RadioCycle.FAILED, 0, 0, 1)
        Sim().apply { state = -1 }.check(RadioCycle.FAILED, 0, 0, -1)
        Sim().apply { interrupt = true }.check(RadioCycle.FAILED, 1, 1, 0)
        Sim().apply { deny = true }.check(RadioCycle.FAILED, 1, 1, 0)
        Sim().apply { reject = 2 }.check(RadioCycle.OK, 1, 3, 0)
        Sim().apply { reject = 3 }.check(RadioCycle.CHECK_RADIO, 1, 3, 1)
        println("7 simulated radio cycle checks passed")
    }
}
