package com.tony.appbooster.presentation.tools

import android.content.pm.PackageManager
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ShizukuStartCommandTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `uses the starter of the installed version`() {
        folder.newFile("libshizuku.so")
        val dir = folder.root.path

        assertEquals("adb shell $dir/libshizuku.so", shizukuStartCommand(dir))
    }

    @Test
    fun `falls back to the script when the starter is missing`() {
        assertEquals(LEGACY_START_COMMAND, shizukuStartCommand(folder.root.path))
    }

    @Test
    fun `falls back to the script when Shizuku cannot be found`() {
        val packageManager = mockk<PackageManager> {
            every { getApplicationInfo(any<String>(), any<Int>()) } throws PackageManager.NameNotFoundException()
        }

        assertEquals(LEGACY_START_COMMAND, shizukuStartCommand(packageManager))
    }
}
