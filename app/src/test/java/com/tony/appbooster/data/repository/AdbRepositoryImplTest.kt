package com.tony.appbooster.data.repository

import com.tony.appbooster.data.util.CompilationInfoResolver
import com.tony.appbooster.data.util.PackageListQueryService
import com.tony.appbooster.domain.client.AdbShellClient
import com.tony.appbooster.domain.client.AdbShellDataSource
import com.tony.appbooster.domain.model.common.OptimizationResult
import com.tony.appbooster.domain.model.common.Resource
import com.tony.appbooster.domain.model.common.ShellCommandResult
import com.tony.appbooster.domain.model.settings.AppOptimizationType
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import com.tony.appbooster.data.util.CoolingGate
import com.tony.appbooster.domain.client.ThermalMonitor
import com.tony.appbooster.domain.model.settings.AppPreferences
import com.tony.appbooster.domain.model.thermal.ThermalLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for connection, package and compile failure handling in [AdbRepositoryImpl]. */
class AdbRepositoryImplTest {

    private val mode = AppOptimizationType.SPEED_PROFILE
    private val shell = mockk<AdbShellDataSource>()
    private val query = mockk<PackageListQueryService>()
    private val resolver = mockk<CompilationInfoResolver>(relaxed = true) {
        coEvery { withoutCodelessPackages(any()) } answers { firstArg() }
        coEvery { queryPackageCompilationInfo(any(), any()) } returns mockk(relaxed = true) {
            every { needsOptimization } returns true
        }
    }
    private val thermal = MutableStateFlow(ThermalLevel.NORMAL)
    private val gate = CoolingGate(
        thermalMonitor = object : ThermalMonitor { override val level = thermal },
        settingsRepository = mockk { every { observePreferences() } returns flowOf(AppPreferences()) }
    )
    private val repository = AdbRepositoryImpl(shell, mockk(relaxed = true), query, resolver, gate)

    @Test
    fun `empty shell response is a connection error`() = runTest {
        shellReturns(ShellCommandResult(-1, "", "binding timed out"))
        assertTrue(repository.ensureConnected() is Resource.Error)
    }

    @Test
    fun `failed package query is an error and stops scanning`() = runTest {
        coEvery { query.queryInstalledPackages() } throws IllegalStateException("denied")
        assertTrue(repository.analyzeOptimizationStatus(mode) is Resource.Error)
        assertEquals(false, repository.optimizationAnalysis.value.isScanning)
    }

    @Test
    fun `failed compilations are not reported as optimized`() = runTest {
        coEvery { query.queryInstalledPackages() } returns listOf("a.ok", "a.bad")
        shellReturns(ShellCommandResult(0, "Success", ""))
        coEvery { shell.executeCommandDetailed(match { it.endsWith("a.bad") }) } returns
            Result.success(ShellCommandResult(1, "Failure", ""))

        assertTrue(repository.executeOptimizationCommand(mode, true) is Resource.Success)

        verify(exactly = 0) { resolver.markOptimized("a.bad", any()) }
        assertEquals(listOf("a.bad"), repository.optimizationAnalysis.value.packagesNeedingOptimization)
    }

    @Test
    fun `lost shell service aborts the run`() = runTest {
        coEvery { query.queryInstalledPackages() } returns listOf("a.one", "a.two")
        shellReturns(ShellCommandResult(-1, "", "lost"))

        assertTrue(repository.executeOptimizationCommand(mode, true) is Resource.Error)
        assertEquals(false, repository.optimizationProgress.value.isRunning)
        coVerify(exactly = 1) { shell.executeCommandDetailed(any()) }
    }

    @Test
    fun `app installed after a run is picked up by the next one`() = runTest {
        shellReturns(ShellCommandResult(0, "Success", ""))
        coEvery { query.queryInstalledPackages() } returns listOf("a.one")
        repository.executeOptimizationCommand(mode, false)
        coEvery { query.queryInstalledPackages() } returns listOf("a.one", "a.new")
        repository.executeOptimizationCommand(mode, false)

        coVerify { shell.executeCommandDetailed(match { it.endsWith("a.new") }) }
        assertEquals(OptimizationResult.Completed, repository.optimizationProgress.value.result)
    }

    @Test
    fun `hot phone pauses between apps and the run resumes when it cools`() = runTest {
        coEvery { query.queryInstalledPackages() } returns listOf("a.one", "a.two")
        coEvery { shell.executeCommandDetailed(any()) } coAnswers {
            if (firstArg<String>().endsWith("a.one")) thermal.value = ThermalLevel.HOT
            Result.success(ShellCommandResult(0, "Success", ""))
        }

        val run = async { repository.executeOptimizationCommand(mode, true) }
        runCurrent()
        assertTrue(repository.optimizationProgress.value.isCoolingDown)
        assertEquals(1, repository.optimizationProgress.value.processedCount)

        thermal.value = ThermalLevel.LIGHT
        run.await()
        assertEquals(false, repository.optimizationProgress.value.isCoolingDown)
        assertEquals(OptimizationResult.Completed, repository.optimizationProgress.value.result)
        assertEquals(2, repository.optimizationProgress.value.processedCount)
    }

    @Test
    fun `stopping while hot ends the run and the next one skips finished apps`() = runTest {
        coEvery { query.queryInstalledPackages() } returns listOf("a.one", "a.two")
        coEvery { shell.executeCommandDetailed(any()) } coAnswers {
            thermal.value = ThermalLevel.HOT
            Result.success(ShellCommandResult(0, "Success", ""))
        }
        val run = async { repository.executeOptimizationCommand(mode, false) }
        runCurrent()
        repository.cancelOptimization()
        run.await()

        assertEquals(OptimizationResult.Canceled, repository.optimizationProgress.value.result)
        assertEquals(false, repository.optimizationProgress.value.isCoolingDown)
        coVerify(exactly = 0) { shell.executeCommandDetailed(match { it.endsWith("a.two") }) }

        thermal.value = ThermalLevel.NORMAL
        repository.executeOptimizationCommand(mode, false)
        coVerify(exactly = 1) { shell.executeCommandDetailed(match { it.endsWith("a.one") }) }
        coVerify(exactly = 1) { shell.executeCommandDetailed(match { it.endsWith("a.two") }) }
    }

    @Test
    fun `failed apps are counted and a failed run says so`() = runTest {
        coEvery { query.queryInstalledPackages() } returns listOf("a.ok", "a.bad")
        shellReturns(ShellCommandResult(0, "Success", ""))
        coEvery { shell.executeCommandDetailed(match { it.endsWith("a.bad") }) } returns
            Result.success(ShellCommandResult(1, "Failure", ""))
        repository.executeOptimizationCommand(mode, true)
        assertEquals(1, repository.optimizationProgress.value.failedCount)

        shellReturns(ShellCommandResult(-1, "", "lost"))
        repository.executeOptimizationCommand(mode, true)
        assertTrue(repository.optimizationProgress.value.result is OptimizationResult.Failed)
    }

    @Test(expected = CancellationException::class)
    fun `data source does not turn cancellation into a failure`() = runTest {
        val client = mockk<AdbShellClient> {
            coEvery { executeDetailed(any()) } throws CancellationException("stop")
        }
        AdbShellDataSourceImpl(client).executeCommandDetailed("x")
    }

    private fun shellReturns(result: ShellCommandResult) {
        coEvery { shell.executeCommandDetailed(any()) } returns Result.success(result)
    }
}
