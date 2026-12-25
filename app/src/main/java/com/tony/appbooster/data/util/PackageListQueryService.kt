package com.tony.appbooster.data.util

import com.tony.appbooster.data.util.PackageListQueryService.Companion.SELF_PACKAGE_NAME
import com.tony.appbooster.domain.client.AdbShellDataSource
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Queries installed packages from the device via shell commands.
 *
 * Encapsulates the `pm list packages` parsing logic so that repository
 * classes can stay focused on orchestration. Parsing is unified in a
 * single [parsePackageLines] method shared by all command variants.
 *
 * @property shellDataSource Data source that executes shell commands.
 * @property localPackageSource Current user id and unprivileged package listing.
 * @property logger Shared logger for diagnostic output.
 * @constructor Creates a query service with required shell and logging dependencies.
 */
@Singleton
class PackageListQueryService @Inject constructor(
    private val shellDataSource: AdbShellDataSource,
    private val localPackageSource: LocalPackageSource,
    private val logger: OptimizationLogger
) {

    companion object {
        /** Package name of this app, excluded from optimization to prevent self-crash. */
        internal const val SELF_PACKAGE_NAME = "com.tony.appbooster"

        /** Maximum characters shown when previewing raw command output for diagnostics. */
        private const val OUTPUT_PREVIEW_LENGTH = 500
    }

    /**
     * Queries the installed package names of the current Android user.
     *
     * The user is always passed explicitly first: without `--user`, `pm` may also target Secure
     * Folder, work or cloned-app profiles, which the shell UID cannot access, and the whole command
     * fails with a SecurityException. If every shell variant fails, launchable apps reported by
     * the PackageManager are used instead.
     *
     * @return Non-empty list of package names.
     * @throws IllegalStateException when the shell is unreachable or no package can be found.
     */
    suspend fun queryInstalledPackages(): List<String> {
        val userId = localPackageSource.currentUserId()
        val commands = listOf(
            "pm list packages --user $userId",
            "cmd package list packages --user $userId",
            "pm list packages",
            "pm list packages -3 --user $userId"
        )

        var lastError = "no packages returned"
        var partial = emptyList<String>()
        for (command in commands) {
            logger.addLog("> $command")
            val result = shellDataSource.executeCommandDetailed(command).getOrElse { throwable ->
                throw IllegalStateException(throwable.message ?: "Shell unavailable", throwable)
            }
            // A negative code means the command never ran: other variants would fail the same way.
            check(result.exitCode >= 0) { result.stderr.ifBlank { "Shell unavailable" } }

            val packages = if (result.isSuccess) parsePackageLines(result.stdout) else emptyList()
            if (packages.isNotEmpty()) {
                logger.addLog("Found ${packages.size} packages")
                return packages
            }

            // Keep what a failing command managed to print, in case no variant succeeds.
            val printed = parsePackageLines(
                result.stdout.lineSequence().filter { it.startsWith("package:") }.joinToString("\n")
            )
            if (printed.size > partial.size) partial = printed

            val output = result.stderr.ifBlank { result.stdout }.trim().take(OUTPUT_PREVIEW_LENGTH)
            if (output.isNotEmpty()) lastError = output
            logger.addLog("No packages (exit ${result.exitCode}): $output")
        }

        if (partial.isNotEmpty()) {
            logger.addLog("Using ${partial.size} packages from a command that reported an error")
            return partial
        }

        logger.addLog("Shell listing failed, falling back to launchable apps")
        val launchable = runCatching { localPackageSource.launchablePackages() }
            .onFailure { logger.addLog("PackageManager query failed: ${it.message}") }
            .getOrDefault(emptyList())
            .filter { it != SELF_PACKAGE_NAME }
        check(launchable.isNotEmpty()) { "Unable to list installed apps: $lastError" }

        logger.addLog("Found ${launchable.size} launchable packages")
        return launchable
    }

    /**
     * Parses raw `pm list packages` output into a deduplicated list of
     * valid package names, excluding [SELF_PACKAGE_NAME].
     *
     * Handles multiple line-ending formats (CRLF, LF, CR) and the
     * standard `package:<name>` prefix used by most Android versions.
     *
     * @param output Raw shell command output.
     * @return Parsed and filtered package name list.
     */
    internal fun parsePackageLines(output: String): List<String> {
        val normalised = output
            .replace("\r\n", "\n")
            .replace("\r", "\n")

        return normalised.split("\n")
            .asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { line -> extractPackageName(line) }
            .filter { pkg ->
                pkg.contains(".") &&
                    pkg != SELF_PACKAGE_NAME &&
                    !pkg.contains(SELF_PACKAGE_NAME)
            }
            .toList()
    }

    /**
     * Extracts a package name from a single output line.
     *
     * @param line Trimmed, non-empty line from `pm list packages`.
     * @return Extracted package name, or null if the line is not parseable.
     */
    private fun extractPackageName(line: String): String? = when {
        line.startsWith("package:") -> line.removePrefix("package:").trim().ifEmpty { null }
        // Some Android versions emit bare package names
        line.contains(".") && !line.contains(" ") && !line.contains("=") -> line
        else -> null
    }
}

