package com.celzero.bravedns.util

import android.util.Log

object ShellUtils {
    private const val TAG = "ShellUtils"

    @Suppress("UNUSED_PARAMETER")
    fun runCommand(command: List<String>): ShellResult {
        return try {
            val process = ProcessBuilder(command).start()
            val output = StringBuilder()
            val error = StringBuilder()

            process.inputStream.bufferedReader().use { reader ->
                reader.forEachLine { line ->
                    output.append(line).append('\n')
                }
            }

            process.errorStream.bufferedReader().use { reader ->
                reader.forEachLine { line ->
                    error.append(line).append('\n')
                }
            }

            val exitCode = process.waitFor()
            ShellResult(exitCode, output.toString(), error.toString())
        } catch (e: Exception) {
            Log.e(TAG, "Command execution failed: $command", e)
            ShellResult(-1, "", e.message ?: "Unknown error")
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun runCommand(vararg command: String): ShellResult {
        return runCommand(command.toList())
    }

    @Suppress("UNUSED_PARAMETER")
    fun runCommandWithTimeout(command: List<String>, timeoutSeconds: Long): ShellResult {
        return try {
            val process = ProcessBuilder(command).start()
            val output = StringBuilder()
            val error = StringBuilder()

            val outputThread = Thread {
                process.inputStream.bufferedReader().use { reader ->
                    reader.forEachLine { line ->
                        output.append(line).append('\n')
                    }
                }
            }

            val errorThread = Thread {
                process.errorStream.bufferedReader().use { reader ->
                    reader.forEachLine { line ->
                        error.append(line).append('\n')
                    }
                }
            }

            outputThread.start()
            errorThread.start()

            val finished = process.waitFor(timeoutSeconds, java.util.concurrent.TimeUnit.SECONDS)
            outputThread.join(1000)
            errorThread.join(1000)

            val exitCode = if (finished) process.exitValue() else -1
            if (!finished) {
                process.destroyForcibly()
            }

            ShellResult(exitCode, output.toString(), error.toString())
        } catch (e: Exception) {
            Log.e(TAG, "Command execution failed: $command", e)
            ShellResult(-1, "", e.message ?: "Unknown error")
        }
    }

    fun isCommandAvailable(command: String): Boolean {
        return try {
            val process = ProcessBuilder("which", command).start()
            process.waitFor() == 0
        } catch (e: Exception) {
            false
        }
    }

    data class ShellResult(
        val exitCode: Int,
        val stdout: String,
        val stderr: String
    ) {
        fun isSuccess(): Boolean = exitCode == 0
    }
}
