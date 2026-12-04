package com.celzero.bravedns.tor

import android.content.Context
import android.os.Process
import com.celzero.bravedns.util.Logger
import com.celzero.bravedns.util.ShellUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.*
import java.io.File

class TorProcessManager(
    private val context: Context,
    private val config: TorConfig,
    private val torBinaryPath: String,
    private val dataDir: File
) {

    private var torProcess: Process? = null
    private var pid: Int = -1
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Object()
    private var isRunning = false
    private var stateCallback: StateCallback? = null

    interface StateCallback {
        fun onStateChanged(state: TorState)
        fun onLog(log: String)
        fun onError(error: String)
    }

    enum class TorState {
        STOPPED,
        STARTING,
        RUNNING,
        STOPPING,
        ERROR
    }

    fun setStateCallback(callback: StateCallback) {
        stateCallback = callback
    }

    fun start(): Boolean {
        synchronized(lock) {
            if (isRunning) {
                Logger.logw("Tor is already running")
                return true
            }

            if (!File(torBinaryPath).exists()) {
                val error = "Tor binary not found at $torBinaryPath"
                Logger.loge(error)
                stateCallback?.onError(error)
                return false
            }

            isRunning = true
            notifyState(TorState.STARTING)

            scope.launch {
                doStart()
            }
            return true
        }
    }

    private fun doStart() {
        try {
            val configFile = File(dataDir, "tor.conf")
            if (!configFile.exists()) {
                throw IllegalStateException("Tor config file not found: ${configFile.absolutePath}")
            }

            // Verify Tor binary is executable
            val torBinary = File(torBinaryPath)
            if (!torBinary.canExecute()) {
                Logger.logw("Tor binary not executable, attempting to set executable bit")
                torBinary.setExecutable(true, false)
                if (!torBinary.canExecute()) {
                    throw IllegalStateException("Tor binary cannot be executed (SELinux may be blocking)")
                }
            }

            val command = buildTorCommand()
            Logger.logi("Starting Tor with command: $command")

            val processBuilder = ProcessBuilder(*command.toTypedArray())
            processBuilder.directory(dataDir)
            processBuilder.redirectErrorStream(true)

            torProcess = processBuilder.start()
            pid = getPid(torProcess!!)

            Logger.logi("Tor process started with PID: $pid")
            savePidFile(pid)

            val inputStream = torProcess!!.inputStream
            val reader = java.io.BufferedReader(java.io.InputStreamReader(inputStream))

            notifyState(TorState.RUNNING)

            var line: String?
            while (true) {
                line = reader.readLine()
                if (line == null) break

                Logger.logd("Tor: $line")
                stateCallback?.onLog(line)

                if (line.contains("Bootstrapped 100%") || line.contains("Done")) {
                    Logger.logi("Tor bootstrap completed")
                }
            }

            val exitCode = torProcess!!.waitFor()
            Logger.logi("Tor process exited with code: $exitCode")

            synchronized(lock) {
                isRunning = false
                torProcess = null
                pid = -1
            }

            if (exitCode != 0) {
                notifyState(TorState.ERROR)
            } else {
                notifyState(TorState.STOPPED)
            }

        } catch (e: Exception) {
            Logger.loge("Tor process error", e)
            synchronized(lock) {
                isRunning = false
                torProcess = null
                pid = -1
            }
            notifyState(TorState.ERROR)
            stateCallback?.onError(e.message ?: "Unknown error")
        }
    }

    private fun buildTorCommand(): List<String> {
        val command = mutableListOf<String>()
        command.add(torBinaryPath)
        command.add("-f")
        command.add(File(dataDir, "tor.conf").absolutePath)
        command.add("--DataDirectory")
        command.add(dataDir.absolutePath)
        return command
    }

    private fun getPid(process: Process): Int {
        // First try to read from PID file (Tor writes this when PidFile is set in torrc)
        val pidFile = File(dataDir, "tor.pid")
        if (pidFile.exists()) {
            try {
                val pidText = pidFile.readText().trim()
                return pidText.toIntOrNull() ?: -1
            } catch (e: Exception) {
                Logger.logw("Failed to read PID file: ${e.message}")
            }
        }
        // Fallback: reflection (unreliable on Android)
        try {
            val field = process.javaClass.getDeclaredField("pid")
            field.isAccessible = true
            return field.getInt(process)
        } catch (e: Exception) {
            return -1
        }
    }

    private fun savePidFile(pid: Int) {
        try {
            File(dataDir, "tor.pid").writeText(pid.toString())
        } catch (e: Exception) {
            Logger.loge("Failed to save PID file", e)
        }
    }

    fun stop(): Boolean {
        synchronized(lock) {
            if (!isRunning || torProcess == null) {
                Logger.logw("Tor is not running")
                return true
            }

            notifyState(TorState.STOPPING)

            try {
                torProcess!!.destroy()
                val exited = torProcess!!.waitFor(5, java.util.concurrent.TimeUnit.SECONDS)

                if (!exited) {
                    torProcess!!.destroyForcibly()
                    torProcess!!.waitFor(2, java.util.concurrent.TimeUnit.SECONDS)
                }

                File(dataDir, "tor.pid").delete()
                Logger.logi("Tor process stopped")
            } catch (e: Exception) {
                Logger.loge("Error stopping Tor", e)
            } finally {
                isRunning = false
                torProcess = null
                pid = -1
                notifyState(TorState.STOPPED)
            }
            return true
        }
    }

    fun restart(): Boolean {
        stop()
        Thread.sleep(1000)
        return start()
    }

    fun isRunning(): Boolean {
        synchronized(lock) {
            return isRunning && torProcess != null && pid > 0 && isProcessAlive(pid)
        }
    }

    private fun isProcessAlive(pid: Int): Boolean {
        try {
            Process.sendSignal(pid, 0)
            return true
        } catch (e: Exception) {
            return false
        }
    }

    fun getPid(): Int {
        synchronized(lock) {
            return pid
        }
    }

    fun getTorBinaryPath(): String {
        return torBinaryPath
    }

    fun getDataDir(): File {
        return dataDir
    }

    fun getConfig(): TorConfig {
        return config
    }

    private fun notifyState(state: TorState) {
        stateCallback?.onStateChanged(state)
    }

    fun shutdown() {
        stop()
        scope.coroutineContext.cancelChildren()
    }
}
