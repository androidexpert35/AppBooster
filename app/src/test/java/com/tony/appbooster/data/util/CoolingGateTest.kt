package com.tony.appbooster.data.util

import com.tony.appbooster.domain.client.ThermalMonitor
import com.tony.appbooster.domain.model.settings.AppPreferences
import com.tony.appbooster.domain.model.thermal.ThermalLevel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifies when [CoolingGate] pauses and what lets it go on. */
@OptIn(ExperimentalCoroutinesApi::class)
class CoolingGateTest {

    private val thermal = MutableStateFlow(ThermalLevel.HOT)
    private val preferences = MutableStateFlow(AppPreferences())
    private val stopped = MutableStateFlow(false)
    private val gate = CoolingGate(
        thermalMonitor = object : ThermalMonitor { override val level = thermal },
        settingsRepository = mockk { every { observePreferences() } returns preferences }
    )
    private var pauses = 0

    private fun TestScope.enterGate() =
        backgroundScope.launch { gate.awaitCool(stopped) { pauses++ } }.also { runCurrent() }

    @Test
    fun `cool phones and unknown temperature never pause`() = runTest {
        (ThermalLevel.entries - ThermalLevel.HOT).forEach {
            thermal.value = it
            assertTrue(enterGate().isCompleted)
        }
        assertEquals(0, pauses)
    }

    @Test
    fun `hot phone pauses until it is only slightly warm`() = runTest {
        val job = enterGate()
        assertEquals(1, pauses)
        thermal.value = ThermalLevel.MODERATE
        runCurrent()
        assertFalse(job.isCompleted)
        thermal.value = ThermalLevel.LIGHT
        runCurrent()
        assertTrue(job.isCompleted)
    }

    @Test
    fun `moderate is enough after a while, hot never is`() = runTest {
        val job = enterGate()
        advanceTimeBy(CoolingGate.MODERATE_RESUME_DELAY_MS * 5)
        assertFalse(job.isCompleted)
        thermal.value = ThermalLevel.MODERATE
        runCurrent()
        assertTrue(job.isCompleted)
    }

    @Test
    fun `stopping or turning the preference off ends the pause`() = runTest {
        val first = enterGate()
        stopped.value = true
        runCurrent()
        assertTrue(first.isCompleted)

        stopped.value = false
        val second = enterGate()
        preferences.value = AppPreferences(pauseWhenHot = false)
        runCurrent()
        assertTrue(second.isCompleted)
        assertTrue(enterGate().isCompleted)
        assertEquals(2, pauses)
    }
}
