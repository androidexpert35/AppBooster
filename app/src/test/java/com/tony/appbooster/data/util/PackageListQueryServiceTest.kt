package com.tony.appbooster.data.util

import com.tony.appbooster.domain.client.AdbShellDataSource
import com.tony.appbooster.domain.model.common.ShellCommandResult
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for the fallback chain of [PackageListQueryService]. */
class PackageListQueryServiceTest {

    private val shell = mockk<AdbShellDataSource>()
    private val local = mockk<LocalPackageSource> {
        every { currentUserId() } returns 0
        every { launchablePackages() } returns emptyList()
    }
    private val service = PackageListQueryService(shell, local, mockk(relaxed = true))

    private val securityError = ShellCommandResult(
        exitCode = 255,
        stdout = "",
        stderr = "java.lang.SecurityException: Shell does not have permission to access user 150"
    )

    @Test
    fun `queries the current user explicitly and excludes itself`() = runTest {
        every { local.currentUserId() } returns 10
        coEvery { shell.executeCommandDetailed("pm list packages --user 10") } returns
            ok("package:com.a.b\r\npackage:com.tony.appbooster\r\n")

        assertEquals(listOf("com.a.b"), service.queryInstalledPackages())
        coVerify(exactly = 1) { shell.executeCommandDetailed(any()) }
    }

    @Test
    fun `tries the next command when one fails`() = runTest {
        coEvery { shell.executeCommandDetailed(any()) } returns Result.success(securityError)
        coEvery { shell.executeCommandDetailed("pm list packages") } returns ok("package:com.a.b")

        assertEquals(listOf("com.a.b"), service.queryInstalledPackages())
    }

    @Test
    fun `uses launchable apps when every command fails`() = runTest {
        coEvery { shell.executeCommandDetailed(any()) } returns Result.success(securityError)
        every { local.launchablePackages() } returns listOf("com.a.b", "com.tony.appbooster")

        assertEquals(listOf("com.a.b"), service.queryInstalledPackages())
    }

    @Test
    fun `reports the shell error when nothing works`() = runTest {
        coEvery { shell.executeCommandDetailed(any()) } returns Result.success(securityError)

        val error = runCatching { service.queryInstalledPackages() }.exceptionOrNull()
        assertTrue(error!!.message!!.contains("access user 150"))
    }

    @Test
    fun `stops immediately when the shell service is unreachable`() = runTest {
        coEvery { shell.executeCommandDetailed(any()) } returns
            Result.success(ShellCommandResult(-1, "", "binding timed out"))

        val error = runCatching { service.queryInstalledPackages() }.exceptionOrNull()
        assertEquals("binding timed out", error!!.message)
        coVerify(exactly = 1) { shell.executeCommandDetailed(any()) }
    }

    @Test
    fun `keeps packages printed by a failing command`() = runTest {
        coEvery { shell.executeCommandDetailed(any()) } returns
            Result.success(ShellCommandResult(255, "package:com.a.b", "SecurityException"))

        assertEquals(listOf("com.a.b"), service.queryInstalledPackages())
    }

    private fun ok(stdout: String) = Result.success(ShellCommandResult(0, stdout, ""))
}
