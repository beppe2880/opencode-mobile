package com.selios.reend.components.feedback

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndRetryTest {

    @Test
    fun `default policy walks one two four seconds`() {
        val policy = ReEndRetryPolicy.Default

        assertEquals(1_000L, policy.delayForAttempt(0))
        assertEquals(2_000L, policy.delayForAttempt(1))
        assertEquals(4_000L, policy.delayForAttempt(2))
    }

    @Test
    fun `state consumes the documented backoff and exhausts`() {
        val state = ReEndRetryState()

        assertEquals(0, state.attempts)
        assertEquals(1_000L, state.nextDelayMillis)
        assertFalse(state.isExhausted)

        assertEquals(1_000L, state.consumeRetry())
        assertEquals(1, state.attempts)
        assertEquals(2_000L, state.nextDelayMillis)

        assertEquals(2_000L, state.consumeRetry())
        assertEquals(2, state.attempts)

        assertEquals(4_000L, state.consumeRetry())
        assertEquals(3, state.attempts)
        assertTrue(state.isExhausted)
        assertFalse(state.canRetry)
        assertEquals(0L, state.nextDelayMillis)
        assertNull(state.consumeRetry())
    }

    @Test
    fun `nextDelayMillis does not advance attempts`() {
        val state = ReEndRetryState()

        assertEquals(1_000L, state.nextDelayMillis)
        assertEquals(1_000L, state.nextDelayMillis)
        assertEquals(0, state.attempts)
    }

    @Test
    fun `reset restarts the sequence`() {
        val state = ReEndRetryState()
        state.consumeRetry()
        state.consumeRetry()
        state.consumeRetry()
        assertTrue(state.isExhausted)

        state.reset()

        assertEquals(0, state.attempts)
        assertFalse(state.isExhausted)
        assertEquals(1_000L, state.nextDelayMillis)
    }

    @Test
    fun `custom max attempts and cap are honored`() {
        val policy = ReEndRetryPolicy(
            maxAttempts = 5,
            initialDelayMillis = 1_000L,
            multiplier = 2.0,
            maxDelayMillis = 4_000L,
        )
        val state = ReEndRetryState(policy)

        val delays = List(5) { state.consumeRetry() }

        assertEquals(listOf(1_000L, 2_000L, 4_000L, 4_000L, 4_000L), delays)
        assertTrue(state.isExhausted)
    }

    @Test
    fun `zero attempts disables retries`() {
        val state = ReEndRetryState(ReEndRetryPolicy(maxAttempts = 0))

        assertTrue(state.isExhausted)
        assertEquals(0L, state.nextDelayMillis)
        assertNull(state.consumeRetry())
    }

    @Test
    fun `negative attempt index behaves like the initial delay`() {
        assertEquals(1_000L, ReEndRetryPolicy.Default.delayForAttempt(-4))
    }

    @Test
    fun `retry stops when the policy is exhausted`() {
        val policy = ReEndRetryPolicy(
            maxAttempts = 2,
            initialDelayMillis = 0L,
            maxDelayMillis = 0L,
        )
        val state = ReEndRetryState(policy)
        var calls = 0

        val result = runBlocking {
            state.retry {
                calls += 1
                false
            }
        }

        assertFalse(result)
        assertEquals(2, calls)
        assertTrue(state.isExhausted)
    }

    @Test
    fun `retry resets attempts after a success`() {
        val policy = ReEndRetryPolicy(
            maxAttempts = 3,
            initialDelayMillis = 0L,
            maxDelayMillis = 0L,
        )
        val state = ReEndRetryState(policy)
        var calls = 0

        val result = runBlocking {
            state.retry {
                calls += 1
                calls == 2
            }
        }

        assertTrue(result)
        assertEquals(2, calls)
        assertEquals(0, state.attempts)
        assertFalse(state.isExhausted)
    }
}
