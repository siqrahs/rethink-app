package com.celzero.bravedns.tor

import android.content.Context
import com.celzero.bravedns.util.Logger
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

class TorExtractor(private val context: Context) {

    private val torAssetName = "tor.zip"
    private val geoipAssetName = "geoip"
    private val geoip6AssetName = "geoip6"

    interface ExtractCallback {
        fun onProgress(progress: Int, message: String)
        fun onSuccess(extractedPath: String)
        fun onError(error: String)
    }

    fun extractTor(dataDir: File, callback: ExtractCallback) {
        Thread {
            try {
                callback.onProgress(10, "Starting Tor extraction...")

                val torDir = File(dataDir, "tor")
                torDir.mkdirs()

                callback.onProgress(20, "Extracting Tor binary...")
                extractZipAsset(torAssetName, torDir)

                callback.onProgress(60, "Extracting GeoIP files...")
                extractGeoipFiles(torDir)

                callback.onProgress(90, "Setting permissions...")
                setExecutablePermissions(torDir)

                callback.onProgress(100, "Extraction complete")
                callback.onSuccess(torDir.absolutePath)
            } catch (e: Exception) {
                Logger.loge("Tor extraction failed", e)
                callback.onError(e.message ?: "Unknown error")
            }
        }.start()
    }

    fun extractTorSynchronous(dataDir: File): Boolean {
        try {
            val torDir = File(dataDir, "tor")
            torDir.mkdirs()

            extractZipAsset(torAssetName, torDir)
            extractGeoipFiles(torDir)
            setExecutablePermissions(torDir)

            Logger.logi("Tor extracted to ${torDir.absolutePath}")
            return true
        } catch (e: Exception) {
            Logger.loge("Tor extraction failed", e)
            return false
        }
    }

    private fun extractZipAsset(assetName: String, outputDir: File) {
        context.assets.open(assetName).use { inputStream ->
            ZipInputStream(inputStream).use { zipInputStream ->
                var entry = zipInputStream.nextEntry
                while (entry != null) {
                    val fileName = entry.name
                    val outputFile = File(outputDir, fileName)

                    if (entry.isDirectory) {
                        outputFile.mkdirs()
                    } else {
                        outputFile.parentFile?.mkdirs()
                        FileOutputStream(outputFile).use { outputStream ->
                            copyStream(zipInputStream, outputStream)
                        }
                    }
                    entry = zipInputStream.nextEntry
                }
            }
        }
    }

    private fun extractGeoipFiles(torDir: File) {
        val geoipFile = File(torDir, "geoip")
        val geoip6File = File(torDir, "geoip6")

        if (!geoipFile.exists()) {
            context.assets.open(geoipAssetName).use { inputStream ->
                FileOutputStream(geoipFile).use { outputStream ->
                    copyStream(inputStream, outputStream)
                }
            }
        }

        if (!geoip6File.exists()) {
            context.assets.open(geoip6AssetName).use { inputStream ->
                FileOutputStream(geoip6File).use { outputStream ->
                    copyStream(inputStream, outputStream)
                }
            }
        }
    }

    private fun setExecutablePermissions(torDir: File) {
        val torBinary = File(torDir, "tor")
        if (torBinary.exists()) {
            torBinary.setExecutable(true, false)
            Logger.logi("Set executable permission on ${torBinary.absolutePath}")
        }

        val obfs4proxy = File(torDir, "obfs4proxy")
        if (obfs4proxy.exists()) {
            obfs4proxy.setExecutable(true, false)
        }

        val webtunnel = File(torDir, "webtunnel")
        if (webtunnel.exists()) {
            webtunnel.setExecutable(true, false)
        }

        val snowflake = File(torDir, "snowflake-client")
        if (snowflake.exists()) {
            snowflake.setExecutable(true, false)
        }
    }

    private fun copyStream(input: InputStream, output: FileOutputStream) {
        val buffer = ByteArray(8192)
        var len: Int
        while (input.read(buffer).also { len = it } > 0) {
            output.write(buffer, 0, len)
        }
    }

    fun isTorExtracted(dataDir: File): Boolean {
        val torBinary = File(dataDir, "tor/tor")
        val geoipFile = File(dataDir, "tor/geoip")
        val geoip6File = File(dataDir, "tor/geoip6")
        return torBinary.exists() && geoipFile.exists() && geoip6File.exists()
    }

    fun getTorBinaryPath(dataDir: File): String {
        return File(dataDir, "tor/tor").absolutePath
    }

    fun getObfs4ProxyPath(dataDir: File): String {
        return File(dataDir, "tor/obfs4proxy").absolutePath
    }

    fun getWebtunnelPath(dataDir: File): String {
        return File(dataDir, "tor/webtunnel").absolutePath
    }

    fun getSnowflakePath(dataDir: File): String {
        return File(dataDir, "tor/snowflake-client").absolutePath
    }

    fun getGeoipPath(dataDir: File): String {
        return File(dataDir, "tor/geoip").absolutePath
    }

    fun getGeoip6Path(dataDir: File): String {
        return File(dataDir, "tor/geoip6").absolutePath
    }
}
