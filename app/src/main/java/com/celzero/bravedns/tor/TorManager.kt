package com.celzero.bravedns.tor

import android.app.Application
import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.OnLifecycleEvent
import com.celzero.bravedns.RethinkDnsApplication
import com.celzero.bravedns.service.PersistentState
import com.celzero.bravedns.util.Logger
import com.celzero.bravedns.util.Logger.LOG_TAG_VPN
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File

interface TorStateCallback {
    fun onLog(log: String)
}

object TorManager : KoinComponent, LifecycleObserver {

    private val persistentState by inject<PersistentState>()
    private val application: Application = RethinkDnsApplication.instance

    private var processManager: TorProcessManager? = null
    private var reconnector: TorReconnector? = null
    private var configGenerator: TorConfigGenerator? = null
    private var configPatcher: TorConfigPatcher? = null
    private var extractor: TorExtractor? = null
    private var bridgeFetcher: BridgeFetcher? = null

    private val logCallbacks = mutableListOf<TorStateCallback>()

    private var isInitialized = false
    private var isStarting = false

    fun initialize() {
        if (isInitialized) return

        val dataDir = File(application.filesDir, "tor")
        val torBinaryPath = File(dataDir, "tor/tor").absolutePath

        configGenerator = TorConfigGenerator(application)
        configPatcher = TorConfigPatcher(application)
        extractor = TorExtractor(application)
        bridgeFetcher = BridgeFetcher(application)

        val config = buildTorConfig(dataDir)

        processManager = TorProcessManager(application, config, torBinaryPath, dataDir)
        processManager?.setStateCallback(object : TorProcessManager.StateCallback {
            override fun onStateChanged(state: TorProcessManager.TorState) {
                onTorStateChanged(state)
            }

            override fun onLog(log: String) {
                Logger.v(LOG_TAG_VPN, "Tor: $log")
                notifyLogCallbacks(log)
            }

            override fun onError(error: String) {
                Logger.e(LOG_TAG_VPN, "Tor error: $error")
            }
        })

        reconnector = TorReconnector(
            application,
            processManager!!,
            configGenerator!!,
            configPatcher!!,
            dataDir
        )

        isInitialized = true
        Logger.i(LOG_TAG_VPN, "TorManager initialized")
    }

    private fun buildTorConfig(dataDir: File): TorConfig {
        val geoipFile = File(dataDir, "tor/geoip").absolutePath
        val geoip6File = File(dataDir, "tor/geoip6").absolutePath

        return TorConfig(
            socksPort = persistentState.torSocksPort,
            dnsPort = persistentState.torDnsPort,
            transPort = persistentState.torTransPort,
            controlPort = persistentState.torControlPort,
            dataDir = dataDir.absolutePath,
            geoipFile = geoipFile,
            geoip6File = geoip6File,
            runAsDaemon = true,
            useBridges = persistentState.torUseBridges,
            bridgeType = BridgeType.valueOf(persistentState.torBridgeType),
            customBridges = persistentState.torCustomBridges.split(",").filter { it.isNotBlank() },
            useDefaultBridges = persistentState.torUseDefaultBridges,
            fakeSni = persistentState.torFakeSni,
            enableFakeSni = persistentState.torEnableFakeSni,
            dormantClientTimeout = persistentState.torDormantClientTimeout,
            maxCircuitDirtiness = persistentState.torMaxCircuitDirtiness,
            circuitBuildTimeout = persistentState.torCircuitBuildTimeout,
            learnCircuitBuildTimeout = persistentState.torLearnCircuitBuildTimeout,
            useEntryGuards = persistentState.torUseEntryGuards,
            numEntryGuards = persistentState.torNumEntryGuards,
            guardLifetime = persistentState.torGuardLifetime,
            safeLogging = persistentState.torSafeLogging,
            logLevel = TorConfig.LogLevel.values()[persistentState.torLogLevel],
            avoidDiskWrites = persistentState.torAvoidDiskWrites,
            disableNetwork = persistentState.torDisableNetwork,
            clientOnly = persistentState.torClientOnly,
            schedulersVanilla = persistentState.torSchedulersVanilla,
            ipv6Enabled = persistentState.torIpv6Enabled,
            preferIPv6 = persistentState.torPreferIpv6,
            exitNodes = persistentState.torExitNodes,
            excludeNodes = persistentState.torExcludeNodes,
            strictNodes = persistentState.torStrictNodes,
            allowSingleHopCircuits = persistentState.torAllowSingleHop,
            allowNonExitNodes = persistentState.torAllowNonExit,
            enforceDistinctSubnets = persistentState.torEnforceDistinctSubnets,
            newCircuitPeriod = persistentState.torNewCircuitPeriod,
            maxClientCircuitsPending = persistentState.torMaxClientCircuits,
            pathsNeededToBuildCircuits = persistentState.torPathsNeeded.toDoubleOrNull() ?: 0.6,
            disableAllSwap = persistentState.torDisableAllSwap,
            hardwareAccel = persistentState.torHardwareAccel
        )
    }

    fun start(): Boolean {
        // Ensure initialization happened
        if (!isInitialized) {
            Logger.i(LOG_TAG_VPN, "TorManager not initialized, initializing now")
            initialize()
        }

        if (!persistentState.torEnabled) {
            Logger.i(LOG_TAG_VPN, "Tor is disabled in settings")
            return false
        }

        if (isStarting) {
            Logger.w(LOG_TAG_VPN, "Tor start already in progress")
            return false
        }

        if (processManager?.isRunning() == true) {
            Logger.i(LOG_TAG_VPN, "Tor already running")
            return true
        }

        isStarting = true

        // Ensure Tor is extracted
        val dataDir = File(application.filesDir, "tor")
        if (!extractor!!.isTorExtracted(dataDir)) {
            Logger.i(LOG_TAG_VPN, "Extracting Tor binary...")
            val success = extractor!!.extractTorSynchronous(dataDir)
            if (!success) {
                Logger.e(LOG_TAG_VPN, "Failed to extract Tor")
                isStarting = false
                return false
            }
        }

        // Generate and write config
        val config = buildTorConfig(dataDir)
        val configFile = File(dataDir, "tor.conf")
        val success = configGenerator!!.writeTorConfig(config, configFile)
        if (!success) {
            Logger.e(LOG_TAG_VPN, "Failed to write Tor config")
            isStarting = false
            return false
        }

        // Apply patches
        configPatcher!!.applyPatches(configFile, config)

        // Update plugin paths in persistent state
        updatePluginPaths(dataDir)

        // Start Tor process
        val started = processManager!!.start()
        if (started) {
            reconnector!!.start()
        }

        isStarting = false
        return started
    }

    fun stop() {
        reconnector?.stop()
        processManager?.stop()
        Logger.i(LOG_TAG_VPN, "Tor stopped")
    }

    fun restart(): Boolean {
        stop()
        Thread.sleep(1000)
        return start()
    }

    fun isRunning(): Boolean {
        return processManager?.isRunning() == true
    }

    fun getSocksPort(): Int {
        return persistentState.torSocksPort
    }

    fun getDnsPort(): Int {
        return persistentState.torDnsPort
    }

    fun getTransPort(): Int {
        return persistentState.torTransPort
    }

    fun getControlPort(): Int {
        return persistentState.torControlPort
    }

    fun getProcessManager(): TorProcessManager? {
        return processManager
    }

    fun getReconnector(): TorReconnector? {
        return reconnector
    }

    fun getBridgeFetcher(): BridgeFetcher? {
        return bridgeFetcher
    }

    fun registerLogCallback(callback: TorStateCallback) {
        logCallbacks.add(callback)
    }

    fun unregisterLogCallback(callback: TorStateCallback) {
        logCallbacks.remove(callback)
    }

    private fun notifyLogCallbacks(log: String) {
        logCallbacks.forEach { it.onLog(log) }
    }

    private fun updatePluginPaths(dataDir: File) {
        val torDir = File(dataDir, "tor")
        persistentState.torObfsproxyPath = extractor!!.getObfs4ProxyPath(dataDir)
        persistentState.torWebtunnelPath = extractor!!.getWebtunnelPath(dataDir)
        persistentState.torSnowflakePath = extractor!!.getSnowflakePath(dataDir)
    }

    private fun onTorStateChanged(state: TorProcessManager.TorState) {
        // Update VpnState
        val vpnState = VpnState(false, false, null)
        vpnState.torState = state
        vpnState.torEnabled = persistentState.torEnabled

        Logger.i(LOG_TAG_VPN, "Tor state changed: $state")

        // Update connection status LiveData
        persistentState.torConnectionStatus.postValue(state == TorProcessManager.TorState.RUNNING)

        // Notify VpnController of state change
        // VpnController will handle UI updates
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_START)
    fun onStart() {
        if (persistentState.torEnabled) {
            start()
        }
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_STOP)
    fun onStop() {
        // Don't stop Tor on lifecycle stop, only when explicitly disabled
        // Tor should continue running in background
    }

    fun onDestroy() {
        stop()
        processManager?.shutdown()
        reconnector?.scope.coroutineContext.cancelChildren()
        isInitialized = false
    }
}
