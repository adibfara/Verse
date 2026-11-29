package com.github.adibfara.verse.core.common

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class Debouncer(
    private val scope: CoroutineScope,
    private val delayMillis: Long,
) {
    private val activeJob = MutableStateFlow<Job?>(null)

    fun submit(action: suspend () -> Unit) {
        val next = scope.launch(start = CoroutineStart.LAZY) {
            delay(delayMillis)
            action()
        }
        next.invokeOnCompletion {
            activeJob.compareAndSet(next, null)
        }
        val previous = activeJob.getAndUpdate { next }
        previous?.cancel()
        next.start()
    }

    fun cancel() {
        val previous = activeJob.getAndUpdate { null }
        previous?.cancel()
    }
}

fun <T> MutableStateFlow<T>.mutate(transform: (T) -> T) = update(transform)

fun <T> StateFlow<T>.current(): T = value

fun <T> Flow<T>.launchCollect(scope: CoroutineScope, collector: suspend (T) -> Unit): Job =
    scope.launch { collect(collector) }
