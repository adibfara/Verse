package com.github.adibfara.verse.core.common

expect fun startupTimerMark(phase: String)

expect fun startupTimerFinish(phase: String)

object StartupTimer {
    fun mark(phase: String) = startupTimerMark(phase)
    fun finish(phase: String) = startupTimerFinish(phase)
}
