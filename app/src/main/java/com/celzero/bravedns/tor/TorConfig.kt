package com.celzero.bravedns.tor

import android.os.Parcel
import android.os.Parcelable
import kotlinx.serialization.Serializable

@Serializable
data class TorConfig(
    val socksPort: Int = 9050,
    val dnsPort: Int = 5353,
    val transPort: Int = 9040,
    val controlPort: Int = 9051,
    val dataDir: String = "",
    val geoipFile: String = "",
    val geoip6File: String = "",
    val runAsDaemon: Boolean = true,
    val useBridges: Boolean = false,
    val bridgeType: BridgeType = BridgeType.NONE,
    val customBridges: List<String> = emptyList(),
    val useDefaultBridges: Boolean = true,
    val fakeSni: String = "",
    val enableFakeSni: Boolean = false,
    val dormantClientTimeout: Int = 0,
    val maxCircuitDirtiness: Int = 600,
    val circuitBuildTimeout: Int = 60,
    val learnCircuitBuildTimeout: Boolean = true,
    val useEntryGuards: Boolean = true,
    val numEntryGuards: Int = 3,
    val guardLifetime: Int = 0,
    val safeLogging: Boolean = true,
    val logLevel: LogLevel = LogLevel.NOTICE,
    val avoidDiskWrites: Boolean = true,
    val disableNetwork: Boolean = false,
    val clientOnly: Boolean = true,
    val schedulersVanilla: Boolean = true,
    val ipv6Enabled: Boolean = true,
    val preferIPv6: Boolean = false,
    val exitNodes: String = "",
    val excludeNodes: String = "",
    val strictNodes: Boolean = false,
    val allowSingleHopCircuits: Boolean = false,
    val allowNonExitNodes: Boolean = true,
    val enforceDistinctSubnets: Boolean = true,
    val newCircuitPeriod: Int = 30,
    val maxClientCircuitsPending: Int = 32,
    val pathsNeededToBuildCircuits: Double = 0.6,
    val disableAllSwap: Boolean = true,
    val hardwareAccel: Boolean = false,
    val plugins: List<PluginConfig> = emptyList(),
) : Parcelable {
    constructor(parcel: Parcel) : this(
        socksPort = parcel.readInt(),
        dnsPort = parcel.readInt(),
        transPort = parcel.readInt(),
        controlPort = parcel.readInt(),
        dataDir = parcel.readString() ?: "",
        geoipFile = parcel.readString() ?: "",
        geoip6File = parcel.readString() ?: "",
        runAsDaemon = parcel.readByte() != 0,
        useBridges = parcel.readByte() != 0,
        bridgeType = BridgeType.valueOf(parcel.readString() ?: "NONE"),
        customBridges = parcel.createStringArrayList() ?: emptyList(),
        useDefaultBridges = parcel.readByte() != 0,
        fakeSni = parcel.readString() ?: "",
        enableFakeSni = parcel.readByte() != 0,
        dormantClientTimeout = parcel.readInt(),
        maxCircuitDirtiness = parcel.readInt(),
        circuitBuildTimeout = parcel.readInt(),
        learnCircuitBuildTimeout = parcel.readByte() != 0,
        useEntryGuards = parcel.readByte() != 0,
        numEntryGuards = parcel.readInt(),
        guardLifetime = parcel.readInt(),
        safeLogging = parcel.readByte() != 0,
        logLevel = LogLevel.valueOf(parcel.readString() ?: "NOTICE"),
        avoidDiskWrites = parcel.readByte() != 0,
        disableNetwork = parcel.readByte() != 0,
        clientOnly = parcel.readByte() != 0,
        schedulersVanilla = parcel.readByte() != 0,
        ipv6Enabled = parcel.readByte() != 0,
        preferIPv6 = parcel.readByte() != 0,
        exitNodes = parcel.readString() ?: "",
        excludeNodes = parcel.readString() ?: "",
        strictNodes = parcel.readByte() != 0,
        allowSingleHopCircuits = parcel.readByte() != 0,
        allowNonExitNodes = parcel.readByte() != 0,
        enforceDistinctSubnets = parcel.readByte() != 0,
        newCircuitPeriod = parcel.readInt(),
        maxClientCircuitsPending = parcel.readInt(),
        pathsNeededToBuildCircuits = parcel.readDouble(),
        disableAllSwap = parcel.readByte() != 0,
        hardwareAccel = parcel.readByte() != 0,
        plugins = parcel.createTypedArrayList(PluginConfig.CREATOR) ?: emptyList()
    )

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeInt(socksPort)
        parcel.writeInt(dnsPort)
        parcel.writeInt(transPort)
        parcel.writeInt(controlPort)
        parcel.writeString(dataDir)
        parcel.writeString(geoipFile)
        parcel.writeString(geoip6File)
        parcel.writeByte(if (runAsDaemon) 1 else 0)
        parcel.writeByte(if (useBridges) 1 else 0)
        parcel.writeString(bridgeType.name)
        parcel.writeStringList(customBridges)
        parcel.writeByte(if (useDefaultBridges) 1 else 0)
        parcel.writeString(fakeSni)
        parcel.writeByte(if (enableFakeSni) 1 else 0)
        parcel.writeInt(dormantClientTimeout)
        parcel.writeInt(maxCircuitDirtiness)
        parcel.writeInt(circuitBuildTimeout)
        parcel.writeByte(if (learnCircuitBuildTimeout) 1 else 0)
        parcel.writeByte(if (useEntryGuards) 1 else 0)
        parcel.writeInt(numEntryGuards)
        parcel.writeInt(guardLifetime)
        parcel.writeByte(if (safeLogging) 1 else 0)
        parcel.writeString(logLevel.name)
        parcel.writeByte(if (avoidDiskWrites) 1 else 0)
        parcel.writeByte(if (disableNetwork) 1 else 0)
        parcel.writeByte(if (clientOnly) 1 else 0)
        parcel.writeByte(if (schedulersVanilla) 1 else 0)
        parcel.writeByte(if (ipv6Enabled) 1 else 0)
        parcel.writeByte(if (preferIPv6) 1 else 0)
        parcel.writeString(exitNodes)
        parcel.writeString(excludeNodes)
        parcel.writeByte(if (strictNodes) 1 else 0)
        parcel.writeByte(if (allowSingleHopCircuits) 1 else 0)
        parcel.writeByte(if (allowNonExitNodes) 1 else 0)
        parcel.writeByte(if (enforceDistinctSubnets) 1 else 0)
        parcel.writeInt(newCircuitPeriod)
        parcel.writeInt(maxClientCircuitsPending)
        parcel.writeDouble(pathsNeededToBuildCircuits)
        parcel.writeByte(if (disableAllSwap) 1 else 0)
        parcel.writeByte(if (hardwareAccel) 1 else 0)
        parcel.writeTypedList(plugins)
    }

    override fun describeContents(): Int = 0

    companion object {
        @JvmField
        val CREATOR: Parcelable.Creator<TorConfig> = object : Parcelable.Creator<TorConfig> {
            override fun createFromParcel(parcel: Parcel): TorConfig = TorConfig(parcel)
            override fun newArray(size: Int): Array<TorConfig?> = arrayOfNulls(size)
        }
    }
}

enum class BridgeType {
    NONE,
    OBF4,
    WEBTUNNEL,
    SNOWFLAKE,
    MEEK_LITE,
    CONJURE,
    VANILLA,
    CUSTOM
}

enum class LogLevel {
    DEBUG,
    INFO,
    NOTICE,
    WARN,
    ERR
}

@Serializable
data class PluginConfig(
    val name: String,
    val path: String,
    val args: String = ""
) : Parcelable {
    constructor(parcel: Parcel) : this(
        name = parcel.readString() ?: "",
        path = parcel.readString() ?: "",
        args = parcel.readString() ?: ""
    )

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeString(name)
        parcel.writeString(path)
        parcel.writeString(args)
    }

    override fun describeContents(): Int = 0

    companion object {
        @JvmField
        val CREATOR: Parcelable.Creator<PluginConfig> = object : Parcelable.Creator<PluginConfig> {
            override fun createFromParcel(parcel: Parcel): PluginConfig = PluginConfig(parcel)
            override fun newArray(size: Int): Array<PluginConfig?> = arrayOfNulls(size)
        }
    }
}
