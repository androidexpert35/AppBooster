package com.tony.appbooster.data.util

import com.tony.appbooster.domain.client.AdbShellDataSource
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompilationInfoResolverTest {

    private val shell = mockk<AdbShellDataSource> {
        coEvery { executeCommandDetailed(any()) } returns Result.failure(IllegalStateException("no shell"))
        coEvery { executeCommand(any()) } returns Result.failure(IllegalStateException("no shell"))
    }
    private val resolver = CompilationInfoResolver(shell, mockk(relaxed = true))

    @Test
    fun `an app done with the profile still needs the full mode`() = runTest {
        resolver.markOptimized("a.app", "speed-profile")

        assertFalse(resolver.queryPackageCompilationInfo("a.app", "speed-profile").needsOptimization)
        assertTrue(resolver.queryPackageCompilationInfo("a.app", "speed").needsOptimization)
    }

    @Test
    fun `an app fully compiled needs nothing in either mode`() = runTest {
        resolver.markOptimized("a.app", "speed")

        assertFalse(resolver.queryPackageCompilationInfo("a.app", "speed").needsOptimization)
        assertFalse(resolver.queryPackageCompilationInfo("a.app", "speed-profile").needsOptimization)
    }

    @Test
    fun `keeps every package when the dump is not available`() = runTest {
        assertEquals(listOf("a.app"), resolver.withoutCodelessPackages(listOf("a.app")))
    }
}
