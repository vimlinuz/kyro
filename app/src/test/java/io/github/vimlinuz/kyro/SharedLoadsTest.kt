package io.github.vimlinuz.kyro

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.Executor

class SharedLoadsTest {
    private val queue = ArrayDeque<Runnable>()
    private val loads = SharedLoads<String, Int>(Executor { queue.add(it) }.asCoroutineDispatcher())

    @Test
    fun lateSubscriberJoinsRunningRender() =
        runBlocking {
            lateinit var late: Deferred<Int>
            val first =
                async(start = CoroutineStart.UNDISPATCHED) {
                    loads.load("icon") {
                        late = async(start = CoroutineStart.UNDISPATCHED) { loads.load("icon") { 2 } }
                        1
                    }
                }
            while (queue.isNotEmpty()) queue.removeFirst().run()
            assertEquals(1, first.await())
            assertEquals(1, late.await())
        }

    @Test
    fun subscribersShareOneRender() =
        runBlocking {
            var renders = 0
            val rows =
                List(20) {
                    async(start = CoroutineStart.UNDISPATCHED) { loads.load("icon") { ++renders } }
                }
            rows.first().cancelAndJoin()
            while (queue.isNotEmpty()) queue.removeFirst().run()
            rows.drop(1).forEach { assertEquals(1, it.await()) }
            assertEquals(1, renders)
        }

    @Test
    fun obsoleteQueuedLoadIsSkippedAndCanBeRetried() =
        runBlocking {
            var renders = 0
            val old = async(start = CoroutineStart.UNDISPATCHED) { loads.load("icon") { ++renders } }
            old.cancelAndJoin()
            val fresh = async(start = CoroutineStart.UNDISPATCHED) { loads.load("icon") { ++renders } }
            while (queue.isNotEmpty()) queue.removeFirst().run()
            assertEquals(1, fresh.await())
            assertEquals(1, renders)
        }
}
