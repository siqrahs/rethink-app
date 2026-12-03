package com.celzero.bravedns.tor

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceManager
import com.celzero.bravedns.util.PreferencesKeys
import com.celzero.bravedns.util.Logger
import java.io.File
import java.util.regex.Pattern

class TorConfigPatcher(private val context: Context) {

    private val prefs: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)

    sealed interface ConfigPatch {
        data class AddLine(
            val afterPattern: String,
            val line: String
        ) : ConfigPatch

        data class ReplaceLine(
            val pattern: String,
            val replacement: String
        ) : ConfigPatch

        data class RemoveLine(
            val pattern: String
        ) : ConfigPatch

        data class AddSection(
            val sectionName: String,
            val lines: List<String>
        ) : ConfigPatch
    }

    fun applyPatches(configFile: File, config: TorConfig): Boolean {
        return try {
            if (!configFile.exists()) {
                Logger.logw("Tor config file does not exist: ${configFile.absolutePath}")
                return false
            }

            var lines = configFile.readLines().toMutableList()
            var modified = false

            val patches = generatePatches(config)

            for (patch in patches) {
                when (patch) {
                    is ConfigPatch.AddLine -> {
                        if (addLine(lines, patch.afterPattern, patch.line)) {
                            modified = true
                        }
                    }
                    is ConfigPatch.ReplaceLine -> {
                        if (replaceLine(lines, patch.pattern, patch.replacement)) {
                            modified = true
                        }
                    }
                    is ConfigPatch.RemoveLine -> {
                        if (removeLine(lines, patch.pattern)) {
                            modified = true
                        }
                    }
                    is ConfigPatch.AddSection -> {
                        if (addSection(lines, patch.sectionName, patch.lines)) {
                            modified = true
                        }
                    }
                }
            }

            if (modified) {
                configFile.writeText(lines.joinToString("\n") + "\n")
                Logger.logi("Tor config patches applied to ${configFile.absolutePath}")
            }

            true
        } catch (e: Exception) {
            Logger.loge("Failed to apply Tor config patches", e)
            false
        }
    }

    private fun generatePatches(config: TorConfig): List<ConfigPatch> {
        val patches = mutableListOf<ConfigPatch>()

        patches.add(ConfigPatch.ReplaceLine(
            pattern = "^RunAsDaemon\\s+\\d",
            replacement = "RunAsDaemon ${if (config.runAsDaemon) 1 else 0}"
        ))

        patches.add(ConfigPatch.ReplaceLine(
            pattern = "^ClientOnly\\s+\\d",
            replacement = "ClientOnly ${if (config.clientOnly) 1 else 0}"
        ))

        if (config.schedulersVanilla) {
            val hasSchedulers = configFileHasPattern(config, "^Schedulers\\s+")
            if (!hasSchedulers) {
                val clientOnlyIndex = findLineIndex(config, "^ClientOnly\\s+\\d")
                if (clientOnlyIndex >= 0) {
                    patches.add(ConfigPatch.AddLine(
                        afterPattern = "^ClientOnly\\s+\\d",
                        line = "Schedulers Vanilla"
                    ))
                }
            } else {
                patches.add(ConfigPatch.ReplaceLine(
                    pattern = "^Schedulers\\s+\\w+",
                    replacement = "Schedulers Vanilla"
                ))
            }
        }

        if (config.useBridges && config.bridgeType != BridgeType.NONE) {
            val pluginPath = getPluginPath(config.bridgeType)
            val savedPluginPath = prefs.getString(getPluginPathPrefKey(config.bridgeType), "")

            if (savedPluginPath != pluginPath) {
                patches.add(ConfigPatch.ReplaceLine(
                    pattern = "^ClientTransportPlugin\\s+${config.bridgeType.name.lowercase()}\\s+exec\\s+.+",
                    replacement = "ClientTransportPlugin ${config.bridgeType.name.lowercase()} exec $pluginPath"
                ))
            }
        }

        if (config.ipv6Enabled) {
            patches.add(ConfigPatch.ReplaceLine(
                pattern = "^VirtualAddrNetworkIPv6\\s+\\[FC00::\\]/7",
                replacement = "VirtualAddrNetworkIPv6 [FC00::]/8"
            ))
        }

        if (config.bridgeType == BridgeType.WEBTUNNEL) {
            val obfs4Path = prefs.getString(PreferencesKeys.TOR_OBFSPROXY_PATH, "") ?: "/system/bin/obfs4proxy"
            patches.add(ConfigPatch.ReplaceLine(
                pattern = "^ClientTransportPlugin\\s+webtunnel\\s+exec\\s+.+/libwebtunnel\\.so",
                replacement = "ClientTransportPlugin webtunnel exec $obfs4Path"
            ))
        }

        if (config.enableFakeSni && config.fakeSni.isNotBlank() && config.bridgeType == BridgeType.VANILLA) {
            val fakeHosts = getFakeSniHosts()
            if (fakeHosts.isNotBlank()) {
                patches.add(ConfigPatch.ReplaceLine(
                    pattern = "^Bridge\\s+.+\\s+fake-host=.+",
                    replacement = "Bridge ${config.customBridges.firstOrNull() ?: ""} fake-host=$fakeHosts"
                ))
            }
        }

        return patches
    }

    private fun getPluginPath(type: BridgeType): String {
        return when (type) {
            BridgeType.OBF4 -> prefs.getString(PreferencesKeys.TOR_OBFSPROXY_PATH, "") ?: "/system/bin/obfs4proxy"
            BridgeType.WEBTUNNEL -> prefs.getString(PreferencesKeys.TOR_WEBTUNNEL_PATH, "") ?: "/system/bin/webtunnel"
            BridgeType.SNOWFLAKE -> prefs.getString(PreferencesKeys.TOR_SNOWFLAKE_PATH, "") ?: "/system/bin/snowflake-client"
            BridgeType.MEEK_LITE -> prefs.getString(PreferencesKeys.TOR_MEEK_PATH, "") ?: "/system/bin/meek-client"
            BridgeType.CONJURE -> prefs.getString(PreferencesKeys.TOR_CONJURE_PATH, "") ?: "/system/bin/conjure-client"
            BridgeType.VANILLA -> prefs.getString(PreferencesKeys.TOR_OBFSPROXY_PATH, "") ?: "/system/bin/obfs4proxy"
            else -> ""
        }
    }

    private fun getPluginPathPrefKey(type: BridgeType): String {
        return when (type) {
            BridgeType.OBF4 -> PreferencesKeys.TOR_OBFSPROXY_PATH
            BridgeType.WEBTUNNEL -> PreferencesKeys.TOR_WEBTUNNEL_PATH
            BridgeType.SNOWFLAKE -> PreferencesKeys.TOR_SNOWFLAKE_PATH
            BridgeType.MEEK_LITE -> PreferencesKeys.TOR_MEEK_PATH
            BridgeType.CONJURE -> PreferencesKeys.TOR_CONJURE_PATH
            BridgeType.VANILLA -> PreferencesKeys.TOR_OBFSPROXY_PATH
            else -> ""
        }
    }

    private fun getFakeSniHosts(): String {
        val hosts = prefs.getStringSet(PreferencesKeys.TOR_FAKE_SNI_HOSTS, emptySet()) ?: emptySet()
        if (hosts.isNotEmpty()) {
            return hosts.joinToString(",")
        }
        return context.resources.getStringArray(R.array.tor_default_fake_sni).joinToString(",")
    }

    private fun configFileHasPattern(config: TorConfig, pattern: String): Boolean {
        val configFile = File(config.dataDir, "tor.conf")
        if (!configFile.exists()) return false
        val lines = configFile.readLines()
        val regex = Pattern.compile(pattern)
        return lines.any { regex.matcher(it).find() }
    }

    private fun findLineIndex(config: TorConfig, pattern: String): Int {
        val configFile = File(config.dataDir, "tor.conf")
        if (!configFile.exists()) return -1
        val lines = configFile.readLines()
        val regex = Pattern.compile(pattern)
        return lines.indexOfFirst { regex.matcher(it).find() }
    }

    private fun addLine(lines: MutableList<String>, afterPattern: String, line: String): Boolean {
        val regex = Pattern.compile(afterPattern)
        val index = lines.indexOfFirst { regex.matcher(it).find() }
        if (index >= 0) {
            lines.add(index + 1, line)
            return true
        }
        return false
    }

    private fun replaceLine(lines: MutableList<String>, pattern: String, replacement: String): Boolean {
        val regex = Pattern.compile(pattern)
        val index = lines.indexOfFirst { regex.matcher(it).find() }
        if (index >= 0) {
            lines[index] = replacement
            return true
        }
        return false
    }

    private fun removeLine(lines: MutableList<String>, pattern: String): Boolean {
        val regex = Pattern.compile(pattern)
        val index = lines.indexOfFirst { regex.matcher(it).find() }
        if (index >= 0) {
            lines.removeAt(index)
            return true
        }
        return false
    }

    private fun addSection(lines: MutableList<String>, sectionName: String, sectionLines: List<String>): Boolean {
        val sectionHeader = "## $sectionName"
        val regex = Pattern.compile("^##\\s*$sectionName")
        val index = lines.indexOfFirst { regex.matcher(it).find() }
        if (index >= 0) {
            val endIndex = lines.indexOfFirst(index + 1) { it.startsWith("## ") } ?: lines.size
            lines.subList(index + 1, endIndex).clear()
            lines.addAll(index + 1, sectionLines)
            return true
        }
        return false
    }

    fun patchDNSPort(configFile: File, newPort: Int): Boolean {
        return applySinglePatch(configFile, "^DNSPort\\s+\\d+", "DNSPort $newPort")
    }

    fun patchSocksPort(configFile: File, newPort: Int): Boolean {
        return applySinglePatch(configFile, "^SocksPort\\s+\\d+", "SocksPort $newPort IsolateDestAddr")
    }

    fun patchTransPort(configFile: File, newPort: Int): Boolean {
        return applySinglePatch(configFile, "^TransPort\\s+\\d+", "TransPort $newPort")
    }

    fun patchControlPort(configFile: File, newPort: Int): Boolean {
        return applySinglePatch(configFile, "^ControlPort\\s+\\d+", "ControlPort $newPort")
    }

    private fun applySinglePatch(configFile: File, pattern: String, replacement: String): Boolean {
        return try {
            if (!configFile.exists()) return false
            var lines = configFile.readLines().toMutableList()
            val regex = Pattern.compile(pattern)
            val index = lines.indexOfFirst { regex.matcher(it).find() }
            if (index >= 0) {
                lines[index] = replacement
                configFile.writeText(lines.joinToString("\n") + "\n")
                true
            } else {
                false
            }
        } catch (e: Exception) {
            Logger.loge("Failed to apply single patch", e)
            false
        }
    }

    companion object {
        fun createDefaultConfig(context: Context, dataDir: String): TorConfig {
            val geoipFile = File(dataDir, "tor/geoip").absolutePath
            val geoip6File = File(dataDir, "tor/geoip6").absolutePath

            return TorConfig(
                dataDir = dataDir,
                geoipFile = geoipFile,
                geoip6File = geoip6File,
                runAsDaemon = true,
                clientOnly = true,
                schedulersVanilla = true,
                avoidDiskWrites = true,
                disableAllSwap = true,
                safeLogging = true
            )
        }
    }
}
