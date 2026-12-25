package com.tony.appbooster.presentation.screen.dashboard

import com.tony.appbooster.domain.model.common.OptimizationAnalysis
import com.tony.appbooster.domain.model.common.OptimizationProgress
import com.tony.appbooster.domain.model.common.OptimizationResult
import com.tony.appbooster.presentation.viewmodel.main.MainUiModel
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardPhaseTest {

    private val analyzed = OptimizationAnalysis(appsNeedingOptimization = 5, appsAlreadyOptimized = 2, lastScanTimeMs = 1L)
    private val allDone = analyzed.copy(appsNeedingOptimization = 0)

    private fun phase(
        analysis: OptimizationAnalysis = analyzed,
        progress: OptimizationProgress = OptimizationProgress(),
        starting: Boolean = false,
        dismissed: Boolean = false
    ) = MainUiModel(
        optimizationAnalysis = analysis,
        optimizationProgress = progress,
        isStartingOptimization = starting,
        isCurrentResultDismissed = dismissed
    ).toDashboardPhase()

    private fun result(result: OptimizationResult, total: Int = 10) =
        OptimizationProgress(result = result, totalCount = total)

    @Test
    fun `undismissed results are shown`() {
        assertEquals(DashboardPhase.COMPLETED, phase(progress = result(OptimizationResult.Completed)))
        assertEquals(DashboardPhase.STOPPED, phase(progress = result(OptimizationResult.Canceled)))
        assertEquals(DashboardPhase.FAILED, phase(progress = result(OptimizationResult.Failed("x"), total = 0)))
    }

    @Test
    fun `dismissed result goes back to the analysis`() {
        assertEquals(DashboardPhase.READY, phase(progress = result(OptimizationResult.Completed), dismissed = true))
    }

    @Test
    fun `running and cooling down`() {
        val running = OptimizationProgress(isRunning = true, totalCount = 10)
        assertEquals(DashboardPhase.RUNNING, phase(progress = running))
        assertEquals(DashboardPhase.COOLING, phase(progress = running.copy(isCoolingDown = true)))
    }

    @Test
    fun `starting wins over analysis and previous result`() {
        assertEquals(DashboardPhase.RUNNING, phase(analysis = analyzed.copy(isScanning = true), starting = true))
        assertEquals(DashboardPhase.RUNNING, phase(progress = result(OptimizationResult.Completed), starting = true))
    }

    @Test
    fun `analysis states`() {
        assertEquals(DashboardPhase.ANALYZING, phase(analysis = analyzed.copy(isScanning = true)))
        assertEquals(DashboardPhase.ALL_OPTIMIZED, phase(analysis = allDone))
        assertEquals(DashboardPhase.READY, phase())
        assertEquals(DashboardPhase.NOT_ANALYZED, phase(analysis = OptimizationAnalysis()))
    }

    @Test
    fun `a run with nothing to do is not reported as a result`() {
        val empty = result(OptimizationResult.Completed, total = 0)
        assertEquals(DashboardPhase.ALL_OPTIMIZED, phase(analysis = OptimizationAnalysis(), progress = empty))
        assertEquals(DashboardPhase.ALL_OPTIMIZED, phase(analysis = allDone, progress = empty))
        assertEquals(DashboardPhase.READY, phase(progress = empty))
        assertEquals(DashboardPhase.ANALYZING, phase(analysis = analyzed.copy(isScanning = true), progress = empty))
    }

    @Test
    fun `days are counted on the calendar`() {
        val day = 86_400_000L
        assertEquals(0, calendarDaysBetween(0L, day - 1, ZoneOffset.UTC))
        assertEquals(1, calendarDaysBetween(day - 1, day, ZoneOffset.UTC))
        assertEquals(0, calendarDaysBetween(day, 0L, ZoneOffset.UTC))
    }
}
