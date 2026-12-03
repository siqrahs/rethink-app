package com.celzero.bravedns.tor

import android.content.Context
import com.celzero.bravedns.util.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileWriter
import java.util.concurrent.TimeUnit

class BridgeFetcher(private val context: Context) {

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val bridgeCacheDir: File
    private val bridgeCacheFile: File

    init {
        bridgeCacheDir = File(context.filesDir, "tor_bridges")
        bridgeCacheDir.mkdirs()
        bridgeCacheFile = File(bridgeCacheDir, "bridges.json")
    }

    data class Bridge(
        val transport: String,
        val address: String,
        val port: Int,
        val fingerprint: String?,
        val args: Map<String, String> = emptyMap()
    ) {
        fun toBridgeLine(): String {
            val builder = StringBuilder()
            builder.append("$transport $address:$port")
            fingerprint?.let { builder.append(" $it") }
            args.forEach { (key, value) ->
                builder.append(" $key=$value")
            }
            return builder.toString()
        }

        override fun toString(): String = toBridgeLine()
    }

    sealed class FetchResult {
        data class Success(val bridges: List<Bridge>) : FetchResult()
        data class Cached(val bridges: List<Bridge>) : FetchResult()
        data class Failure(val error: String) : FetchResult()
    }

    suspend fun fetchBridges(transport: BridgeType): FetchResult {
        return withContext(Dispatchers.IO) {
            try {
                val url = getBridgeUrl(transport)
                val request = Request.Builder()
                    .url(url)
                    .addHeader("User-Agent", "RethinkDNS/1.0")
                    .build()

                val response = okHttpClient.newCall(request).execute()
                if (!response.isSuccessful) {
                    return@withContext FetchResult.Failure("HTTP ${response.code}: ${response.message}")
                }

                val body = response.body?.string() ?: ""
                val bridges = parseBridges(body, transport)

                if (bridges.isNotEmpty()) {
                    cacheBridges(transport, bridges)
                    FetchResult.Success(bridges)
                } else {
                    FetchResult.Failure("No bridges found in response")
                }
            } catch (e: Exception) {
                Logger.loge("Failed to fetch bridges for $transport", e)
                val cached = loadCachedBridges(transport)
                if (cached.isNotEmpty()) {
                    FetchResult.Cached(cached)
                } else {
                    FetchResult.Failure(e.message ?: "Unknown error")
                }
            }
        }
    }

    private fun getBridgeUrl(transport: BridgeType): String {
        return when (transport) {
            BridgeType.OBF4 -> "https://bridges.torproject.org/bridges?transport=obfs4"
            BridgeType.WEBTUNNEL -> "https://bridges.torproject.org/bridges?transport=webtunnel"
            BridgeType.SNOWFLAKE -> "https://bridges.torproject.org/bridges?transport=snowflake"
            BridgeType.MEEK_LITE -> "https://bridges.torproject.org/bridges?transport=meek"
            BridgeType.CONJURE -> "https://bridges.torproject.org/bridges?transport=conjure"
            BridgeType.VANILLA -> "https://bridges.torproject.org/bridges?transport=vanilla"
            else -> "https://bridges.torproject.org/bridges"
        }
    }

    private fun parseBridges(response: String, transport: BridgeType): List<Bridge> {
        val bridges = mutableListOf<Bridge>()
        val lines = response.lines().toList()

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isBlank() || trimmed.startsWith("#")) continue

            try {
                val bridge = parseBridgeLine(trimmed, transport)
                if (bridge != null) {
                    bridges.add(bridge)
                }
            } catch (e: Exception) {
                Logger.logw("Failed to parse bridge line: $trimmed")
            }
        }

        return bridges
    }

    private fun parseBridgeLine(line: String, transport: BridgeType): Bridge? {
        val parts = line.split(" ")
        if (parts.size < 2) return null

        val transportPart = parts[0]
        val addressPort = parts[1].split(":")
        if (addressPort.size != 2) return null

        val address = addressPort[0]
        val port = addressPort[1].toIntOrNull() ?: return null

        var fingerprint: String? = null
        val args = mutableMapOf<String, String>()

        for (i in 2 until parts.size) {
            val part = parts[i]
            if (part.length == 40 && part.all { it.isLetterOrDigit() }) {
                fingerprint = part
            } else if (part.contains("=")) {
                val kv = part.split("=", 2)
                if (kv.size == 2) {
                    args[kv[0]] = kv[1]
                }
            }
        }

        return Bridge(
            transport = transportPart,
            address = address,
            port = port,
            fingerprint = fingerprint,
            args = args
        )
    }

    private fun cacheBridges(transport: BridgeType, bridges: List<Bridge>) {
        try {
            val cacheFile = File(bridgeCacheDir, "${transport.name.lowercase()}_bridges.json")
            val json = bridges.map { it.toBridgeLine() }.joinToString("\n")
            FileWriter(cacheFile).use { it.write(json) }
            Logger.logi("Cached ${bridges.size} bridges for $transport")
        } catch (e: Exception) {
            Logger.loge("Failed to cache bridges", e)
        }
    }

    fun loadCachedBridges(transport: BridgeType): List<Bridge> {
        val cacheFile = File(bridgeCacheDir, "${transport.name.lowercase()}_bridges.json")
        if (!cacheFile.exists()) return emptyList()

        try {
            val lines = cacheFile.readLines()
            return lines.mapNotNull { parseBridgeLine(it, transport) }
        } catch (e: Exception) {
            Logger.loge("Failed to load cached bridges", e)
            return emptyList()
        }
    }

    fun getAllCachedBridges(): Map<BridgeType, List<Bridge>> {
        val result = mutableMapOf<BridgeType, List<Bridge>>()
        BridgeType.values().forEach { type ->
            val bridges = loadCachedBridges(type)
            if (bridges.isNotEmpty()) {
                result[type] = bridges
            }
        }
        return result
    }

    fun clearCache() {
        bridgeCacheDir.listFiles()?.forEach { it.delete() }
    }

    fun getDefaultBridges(transport: BridgeType): List<String> {
        return context.resources.getStringArray(getDefaultBridgeArrayRes(transport)).toList()
    }

    private fun getDefaultBridgeArrayRes(transport: BridgeType): Int {
        return when (transport) {
            BridgeType.OBF4 -> R.array.tor_default_obfs4_bridges
            BridgeType.WEBTUNNEL -> R.array.tor_default_webtunnel_bridges
            BridgeType.SNOWFLAKE -> R.array.tor_default_snowflake_bridges
            BridgeType.MEEK_LITE -> R.array.tor_default_meek_bridges
            BridgeType.CONJURE -> R.array.tor_default_conjure_bridges
            BridgeType.VANILLA -> R.array.tor_default_vanilla_bridges
            else -> R.array.tor_default_obfs4_bridges
        }
    }
}
