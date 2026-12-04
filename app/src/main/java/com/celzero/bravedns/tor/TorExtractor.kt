package com.celzero.bravedns.tor

import android.content.Context
import android.content.pm.ApplicationInfo
import com.celzero.bravedns.util.Logger
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

class TorExtractor(private val context: Context) {

    interface ExtractCallback {
        fun onProgress(progress: Int, message: String)
        fun onSuccess(extractedPath: String)
        fun onError(error: String)
    }

    fun extractTor(dataDir: File, callback: ExtractCallback) {
        Thread {
            try {
                callback.onProgress(10, "Starting Tor setup...")

                val torDir = File(dataDir, "tor")
                torDir.mkdirs()

                callback.onProgress(30, "Copying Tor binary...")
                copyTorBinary(torDir)

                callback.onProgress(60, "Copying GeoIP files...")
                copyGeoipFiles(torDir)

                callback.onProgress(90, "Setting permissions...")
                setExecutablePermissions(torDir)

                callback.onProgress(100, "Setup complete")
                callback.onSuccess(torDir.absolutePath)
            } catch (e: Exception) {
                Logger.loge("Tor setup failed", e)
                callback.onError(e.message ?: "Unknown error")
            }
        }.start()
    }

    fun extractTorSynchronous(dataDir: File): Boolean {
        try {
            val torDir = File(dataDir, "tor")
            torDir.mkdirs()

            copyTorBinary(torDir)
            copyGeoipFiles(torDir)
            setExecutablePermissions(torDir)

            Logger.logi("Tor setup completed at ${torDir.absolutePath}")
            return true
        } catch (e: Exception) {
            Logger.loge("Tor setup failed", e)
            return false
        }
    }

    private fun copyTorBinary(torDir: File) {
        val torBinary = File(torDir, "tor")
        if (torBinary.exists()) {
            Logger.logi("Tor binary already exists at ${torBinary.absolutePath}")
            return
        }

        // The libtor.so is packaged in the APK's lib directory
        // We need to copy it from the native library directory
        val nativeLibDir = context.applicationInfo.nativeLibraryDir
        val sourceLib = File(nativeLibDir, "libtor.so")

        if (!sourceLib.exists()) {
            // Fallback: try to find it in the extracted build directory
            val buildLib = File("/data/data/${context.packageName}/lib/libtor.so")
            if (buildLib.exists()) {
                copyFile(buildLib, torBinary)
                return
            }
            throw IllegalStateException("libtor.so not found in native library directory: $nativeLibDir")
        }

        copyFile(sourceLib, torBinary)
        Logger.logi("Copied Tor binary from ${sourceLib.absolutePath} to ${torBinary.absolutePath}")
    }

    private fun copyGeoipFiles(torDir: File) {
        val geoipFile = File(torDir, "geoip")
        val geoip6File = File(torDir, "geoip6")

        if (!geoipFile.exists()) {
            context.assets.open("tor/geoip").use { inputStream ->
                FileOutputStream(geoipFile).use { outputStream ->
                    copyStream(inputStream, outputStream)
                }
            }
            Logger.logi("Copied geoip to ${geoipFile.absolutePath}")
        }

        if (!geoip6File.exists()) {
            context.assets.open("tor/geoip6").use { inputStream ->
                FileOutputStream(geoip6File).use { outputStream ->
                    copyStream(inputStream, outputStream)
                }
            }
            Logger.logi("Copied geoip6 to ${geoip6File.absolutePath}")
        }
    }

    private fun setExecutablePermissions(torDir: File) {
        val torBinary = File(torDir, "tor")
        if (torBinary.exists()) {
            torBinary.setExecutable(true, false)
            Logger.logi("Set executable permission on ${torBinary.absolutePath}")
        }

        // Pluggable transports - these may be in separate AARs or need separate handling
        // For now, we'll check if they exist in the native library directory
        val nativeLibDir = context.applicationInfo.nativeLibraryDir
        val transports = listOf("obfs4proxy", "webtunnel", "snowflake-client", "meek-client", "conjure-client")
        transports.forEach { transport ->
            val transportLib = File(nativeLibDir, "lib$transport.so")
            if (transportLib.exists()) {
                val target = File(torDir, transport)
                copyFile(transportLib, target)
                target.setExecutable(true, false)
                Logger.logi("Copied and set executable: $transport")
            }
        }
    }

    private fun copyFile(source: File, target: File) {
        target.parentFile?.mkdirs()
        source.copyTo(target)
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
