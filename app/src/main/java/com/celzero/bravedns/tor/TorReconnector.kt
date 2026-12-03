package com.celzero.bravedns.tor

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.OnLifecycleEvent
import com.celzero.bravedns.util.Logger
import kotlinx.coroutines.*
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class TorReconnector(
    private val context: Context,
    private val processManager: TorProcessManager,
    private val configGenerator: TorConfigGenerator,
    private val configPatcher: TorConfigPatcher,
    private val dataDir: File
) : LifecycleObserver {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val networkCallback: ConnectivityManager.NetworkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            Logger.logi("Network available, checking Tor connection")
            scope.launch { handleNetworkChange() }
        }

        override fun onLost(network: Network) {
            Logger.logi("Network lost, Tor may need restart")
            scope.launch { handleNetworkChange() }
        }
    }

    private val partialRestartCounter = AtomicInteger(0)
    private val fullRestartCounter = AtomicInteger(0)
    private val isReconnecting = AtomicBoolean(false)
    private var networkMonitorJob: Job? = null

    private val PARTIAL_RESTART_DELAY_MS = 10_000L
    private val FULL_RESTART_DELAY_MS = 60_000L
    private val MAX_PARTIAL_RESTARTS = 3
    private val MAX_FULL_RESTARTS = 2

    @OnLifecycleEvent(Lifecycle.Event.ON_START)
    fun start() {
        Logger.logi("TorReconnector started")
        registerNetworkCallback()
        startNetworkMonitor()
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_STOP)
    fun stop() {
        Logger.logi("TorReconnector stopped")
        unregisterNetworkCallback()
        stopNetworkMonitor()
        stopRestarterCounters()
    }

    private fun registerNetworkCallback() {
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        connectivityManager.registerNetworkCallback(request, networkCallback)
    }

    private fun unregisterNetworkCallback() {
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (e: Exception) {
            Logger.loge("Error unregistering network callback", e)
        }
    }

    private fun startNetworkMonitor() {
        networkMonitorJob = scope.launch {
            while (isActive) {
                delay(30_000)
                checkTorHealth()
            }
        }
    }

    private fun stopNetworkMonitor() {
        networkMonitorJob?.cancel()
        networkMonitorJob = null
    }

    private fun checkTorHealth() {
        if (!processManager.isRunning()) {
            Logger.logw("Tor process not running, attempting restart")
            schedulePartialRestart()
            return
        }

        if (!isNetworkAvailable()) {
            Logger.logw("Network not available, waiting for connectivity")
            return
        }

        if (!isTorBootstrapped()) {
            Logger.logw("Tor not fully bootstrapped, scheduling restart")
            schedulePartialRestart()
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val activeNetwork = connectivityManager.activeNetwork
        if (activeNetwork == null) return false

        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)
        return capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }

    private fun isTorBootstrapped(): Boolean {
        val logFile = File(dataDir, "tor.log")
        if (!logFile.exists()) return false

        try {
            val lines = logFile.readLines()
            return lines.any { it.contains("Bootstrapped 100%") || it.contains("Done") }
        } catch (e: Exception) {
            return false
        }
    }

    private fun handleNetworkChange() {
        if (!isNetworkAvailable()) {
            Logger.logi("Network lost, stopping Tor")
            processManager.stop()
            return
        }

        if (processManager.isRunning()) {
            Logger.logi("Network changed, restarting Tor to establish new circuits")
            schedulePartialRestart()
        } else {
            Logger.logi("Network restored, starting Tor")
            processManager.start()
        }
    }

    fun schedulePartialRestart() {
        if (isReconnecting.getAndSet(true)) {
            Logger.logi("Restart already in progress")
            return
        }

        val count = partialRestartCounter.incrementAndGet()
        Logger.logi("Scheduling partial restart #$count")

        if (count > MAX_PARTIAL_RESTARTS) {
            Logger.logw("Max partial restarts reached, scheduling full restart")
            partialRestartCounter.set(0)
            scheduleFullRestart()
            isReconnecting.set(false)
            return
        }

        scope.launch {
            delay(PARTIAL_RESTART_DELAY_MS * count)
            performPartialRestart()
        }
    }

    private fun performPartialRestart() {
        Logger.logi("Performing partial restart")
        try {
            processManager.restart()
            partialRestartCounter.decrementAndGet()
        } catch (e: Exception) {
            Logger.loge("Partial restart failed", e)
        } finally {
            isReconnecting.set(false)
        }
    }

    fun scheduleFullRestart() {
        if (isReconnecting.getAndSet(true)) {
            Logger.logi("Full restart already in progress")
            return
        }

        val count = fullRestartCounter.incrementAndGet()
        Logger.logi("Scheduling full restart #$count")

        if (count > MAX_FULL_RESTARTS) {
            Logger.loge("Max full restarts reached, giving up")
            fullRestartCounter.set(0)
            isReconnecting.set(false)
            return
        }

        scope.launch {
            delay(FULL_RESTART_DELAY_MS * count)
            performFullRestart()
        }
    }

    private fun performFullRestart() {
        Logger.logi("Performing full restart with config regeneration")
        try {
            val newConfig = TorConfigPatcher.createDefaultConfig(context, dataDir.absolutePath)
            val configFile = File(dataDir, "tor.conf")
            configGenerator.writeTorConfig(newConfig, configFile)
            configPatcher.applyPatches(configFile, newConfig)

            processManager.stop()
            Thread.sleep(2000)
            processManager.start()

            fullRestartCounter.decrementAndGet()
        } catch (e: Exception) {
            Logger.loge("Full restart failed", e)
        } finally {
            isReconnecting.set(false)
        }
    }

    fun stopRestarterCounters() {
        val partial = partialRestartCounter.get()
        val full = fullRestartCounter.get()

        if (partial > 0 || partial < 0) {
            Logger.logi("Stopping partial restart counter: $partial")
        }
        if (full > 0 || full < 0) {
            Logger.logi("Stopping full restart counter: $full")
        }

        scope.coroutineContext.cancelChildren()
        partialRestartCounter.set(0)
        fullRestartCounter.set(0)
        isReconnecting.set(false)
    }

    fun forceRestart() {
        Logger.logi("Force restart requested")
        stopRestarterCounters()
        scheduleFullRestart()
    }

    fun resetCounters() {
        partialRestartCounter.set(0)
        fullRestartCounter.set(0)
    }
}
