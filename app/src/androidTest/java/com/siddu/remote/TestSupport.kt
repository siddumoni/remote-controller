package com.siddu.remote

import com.siddu.remote.remote.RemoteController
import com.siddu.remote.remote.RemoteCommand
import com.siddu.remote.remote.SendResult
import org.junit.Assert.assertTrue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** Sends [command] and blocks (up to 5 s) until the background transmit thread reports the result. */
fun RemoteController.sendBlocking(command: RemoteCommand): SendResult {
    val latch = CountDownLatch(1)
    val holder = AtomicReference<SendResult>()
    send(command) {
        holder.set(it)
        latch.countDown()
    }
    assertTrue("send($command) timed out", latch.await(5, TimeUnit.SECONDS))
    return holder.get()
}

/** Polls until [condition] is true or [timeoutMs] elapses. */
fun waitUntil(timeoutMs: Long = 5_000, condition: () -> Boolean): Boolean {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < deadline) {
        if (condition()) return true
        Thread.sleep(25)
    }
    return condition()
}
