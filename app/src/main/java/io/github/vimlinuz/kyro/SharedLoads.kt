package io.github.vimlinuz.kyro

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

// A row owns its subscription. The last subscriber can discard queued work,
// but an Android drawable already being rendered must finish before another starts.
internal class SharedLoads<K, V>(
    dispatcher: CoroutineDispatcher,
) {
    private val workers = CoroutineScope(SupervisorJob() + dispatcher)
    private val pending = mutableMapOf<K, Request<V>>()

    private class Request<V> {
        lateinit var result: Deferred<V>
        var waiting = 0
        var started = false
    }

    suspend fun load(
        key: K,
        render: () -> V,
    ): V {
        currentCoroutineContext().ensureActive()
        val request =
            synchronized(pending) {
                pending
                    .getOrPut(key) {
                        val entry = Request<V>()
                        entry.result =
                            workers.async(start = CoroutineStart.LAZY) {
                                synchronized(pending) {
                                    ensureActive()
                                    entry.started = true
                                }
                                try {
                                    render()
                                } finally {
                                    synchronized(pending) { pending.remove(key) }
                                }
                            }
                        entry
                    }.also { it.waiting++ }
            }
        try {
            return request.result.await()
        } finally {
            synchronized(pending) {
                if (--request.waiting == 0 && !request.started) {
                    pending.remove(key)
                    request.result.cancel()
                }
            }
        }
    }
}
