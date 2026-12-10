package com.devuloopers.knet.products.desktop.connectivity

import com.devuloopers.knet.application.contract.connectivity.DeviceLanFirewall
import com.devuloopers.knet.application.contract.connectivity.DeviceLanFirewallOutcome
import com.devuloopers.knet.application.contract.connectivity.DeviceLanFirewallRule
import com.devuloopers.knet.application.contract.connectivity.DeviceLanFirewallStatus
import com.devuloopers.knet.application.contract.connectivity.DeviceLanFirewallTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.future.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.io.encoding.Base64

/** Reads Windows Firewall policy and elevates a fixed, scoped rule operation on demand. */
internal class WindowsDeviceLanFirewall(
    override val supported: Boolean = System.getProperty("os.name").startsWith("Windows", ignoreCase = true),
    private val executable: String? = ProcessHandle.current().info().command().orElse(null),
    private val runPowerShell: suspend (String, Long) -> String? = ::runWindowsPowerShell,
) : DeviceLanFirewall {
    override suspend fun inspect(target: DeviceLanFirewallTarget): DeviceLanFirewallStatus {
        if (!supported) return DeviceLanFirewallStatus(DeviceLanFirewallOutcome.NOT_APPLICABLE)
        val program = executable ?: return DeviceLanFirewallStatus(DeviceLanFirewallOutcome.UNKNOWN)
        val query = scriptInputs(program, target) + inspectScript
        val outcome = parseInspectionOutcome(runPowerShell(query, INSPECTION_TIMEOUT))
        return DeviceLanFirewallStatus(outcome, DeviceLanFirewallRule(program, target.ports))
    }

    override suspend fun requestRepair(target: DeviceLanFirewallTarget): DeviceLanFirewallStatus {
        val program = executable ?: return DeviceLanFirewallStatus(DeviceLanFirewallOutcome.UNKNOWN)
        val rule = DeviceLanFirewallRule(program, target.ports)
        val nameSeed = "${program.lowercase()}|${target.ports.joinToString(",")}"
        val ruleId = MessageDigest.getInstance("SHA-256").digest(nameSeed.toByteArray())
        val ruleName = "KNet-Device-LAN-${ruleId.toHexString(0, 12)}"
        val deadline = System.currentTimeMillis() + REPAIR_TIMEOUT
        // The elevated command contains only fixed code and encoded values. It never loads code from the plugin directory.
        val command = scriptInputs(program, target) + "\n\$ruleName = '$ruleName'\n" +
            "\$ownerId = ${ProcessHandle.current().pid()}\n\$deadline = $deadline\n" + applyScript
        val encodedCommand = encodeCommand(command)
        val launch = """
            ${'$'}ProgressPreference = 'SilentlyContinue'
            try {
                ${'$'}startInfo = [Diagnostics.ProcessStartInfo]::new()
                ${'$'}startInfo.FileName = Join-Path ${'$'}PSHOME 'powershell.exe'
                ${'$'}startInfo.Arguments = '-NoProfile -NonInteractive -EncodedCommand $encodedCommand'
                ${'$'}startInfo.UseShellExecute = ${'$'}true
                ${'$'}startInfo.Verb = 'runas'
                ${'$'}startInfo.WindowStyle = [Diagnostics.ProcessWindowStyle]::Hidden
                ${'$'}process = [Diagnostics.Process]::Start(${'$'}startInfo)
                try {
                    ${'$'}process.WaitForExit()
                    if (${'$'}process.ExitCode -eq 0) { 'APPLIED' } else { 'UNKNOWN' }
                } finally {
                    ${'$'}process.Dispose()
                }
            } catch {
                # Process.Start preserves the Win32 error behind PowerShell's invocation exception.
                ${'$'}errorDetail = ${'$'}_.Exception
                while (${'$'}errorDetail -and ${'$'}errorDetail -isnot [ComponentModel.Win32Exception]) {
                    ${'$'}errorDetail = ${'$'}errorDetail.InnerException
                }
                if (${'$'}errorDetail -and ${'$'}errorDetail.NativeErrorCode -eq 1223) { 'CANCELLED' } else { 'UNKNOWN' }
            }
        """.trimIndent()
        return when (runPowerShell(launch, REPAIR_TIMEOUT)) {
            "APPLIED" -> inspect(target)
            "CANCELLED" -> DeviceLanFirewallStatus(DeviceLanFirewallOutcome.CANCELLED, rule)
            else -> DeviceLanFirewallStatus(DeviceLanFirewallOutcome.UNKNOWN, rule)
        }
    }
}

private const val INSPECTION_TIMEOUT = 12_000L
private const val REPAIR_TIMEOUT = 120_000L

private val inspectScript: String by lazy { readScript("InspectDeviceLanFirewall.ps1") }
private val applyScript: String by lazy { readScript("ApplyDeviceLanFirewall.ps1") }

private fun readScript(name: String) = checkNotNull(WindowsDeviceLanFirewall::class.java.getResourceAsStream(name))
    .bufferedReader(Charsets.UTF_8).use { it.readText() }

private fun parseInspectionOutcome(output: String?): DeviceLanFirewallOutcome = when (output) {
    "ALLOWED" -> DeviceLanFirewallOutcome.ALLOWED
    "NEEDS_RULE" -> DeviceLanFirewallOutcome.NEEDS_RULE
    "POLICY_RESTRICTED" -> DeviceLanFirewallOutcome.POLICY_RESTRICTED
    else -> DeviceLanFirewallOutcome.UNKNOWN
}

private fun scriptInputs(program: String, target: DeviceLanFirewallTarget): String = """
    ${'$'}ErrorActionPreference = 'Stop'
    ${'$'}ProgressPreference = 'SilentlyContinue'
    ${'$'}program = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String('${encodeValue(program)}'))
    ${'$'}address = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String('${encodeValue(target.address.substringBefore('%'))}'))
    ${'$'}ports = @(${target.ports.joinToString(", ")})

""".trimIndent() + "\n"

private fun encodeValue(value: String): String = Base64.encode(value.toByteArray(Charsets.UTF_8))
private fun encodeCommand(script: String): String = Base64.encode(script.toByteArray(Charsets.UTF_16LE))

private suspend fun runWindowsPowerShell(script: String, timeoutMillis: Long): String? = withContext(Dispatchers.IO) {
    val systemRoot = System.getenv("SystemRoot") ?: return@withContext null
    val powerShell = Path.of(systemRoot, "System32", "WindowsPowerShell", "v1.0", "powershell.exe")
    val process = try {
        ProcessBuilder(powerShell.toString(), "-NoProfile", "-NonInteractive", "-EncodedCommand", encodeCommand(script))
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
    } catch (_: IOException) {
        return@withContext null
    }
    try {
        withTimeoutOrNull(timeoutMillis) {
            process.onExit().await()
            if (process.exitValue() == 0) process.inputStream.bufferedReader().use { it.readText().trim() } else null
        }
    } finally {
        if (process.isAlive) process.destroyForcibly()
    }
}
