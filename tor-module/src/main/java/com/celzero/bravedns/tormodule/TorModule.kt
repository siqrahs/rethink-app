package com.celzero.bravedns.tormodule

import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.torproject.jni.TorService
import java.io.File

/**
 * Fasade utama untuk modul Tor terpisah (wrapper di atas guardianproject/tor-android).
 *
 * Modul ini disengaja ringan dan tiruan upstream agar dapat direbase ke
 * guardianproject/tor-android tanpa mengubah sisa aplikasi. Semua interaksi dengan
 * [TorService] (service bawaan tor-android yang menjalankan proses native Tor)
 * dikonsolidasikan di sini.
 *
 * Arsitektur:
 *   BraveVPNService (satu service di dalam VPN) --> TorModule --> TorService (libtor.so)
 *
 * @param context Konteks aplikasi.
 */
class TorModule(private val context: Context) {

    private val serviceConnection = TorServiceConnection(this)
    private var boundService: TorService? = null

    private val _status = MutableStateFlow(TorService.STATUS_OFF)
    val status: StateFlow<String> = _status.asStateFlow()

    /** Apakah Tor sedang berjalan (status ON). */
    val isRunning: Boolean
        get() = _status.value == TorService.STATUS_ON

    /**
     * Mulai Tor. Meminta TorService memulai proses native Tor (libtor.so) dengan
     * berkas torrc yang telah dikonfigurasi.
     */
    fun start() {
        if (isRunning) return
        _status.value = TorService.STATUS_STARTING
        val intent = Intent(context, TorService::class.java).apply {
            action = TorService.ACTION_START
            setPackage(context.packageName)
        }
        context.startService(intent)
        bind()
    }

    /**
     * Hentikan Tor. Meminta TorService mengakhiri proses native Tor.
     * ACTION_STOP di TorService adalah private, jadi gunakan stopService()
     * yang akan memicu onDestroy() -> shutdownTor().
     */
    fun stop() {
        if (_status.value == TorService.STATUS_OFF) return
        _status.value = TorService.STATUS_STOPPING
        val intent = Intent(context, TorService::class.java).apply {
            setPackage(context.packageName)
        }
        context.stopService(intent)
        unbind()
        _status.value = TorService.STATUS_OFF
    }

    /** Bind ke TorService agar dapat mengakses control port dan port SOCKS. */
    fun bind() {
        if (boundService != null) return
        val intent = Intent(context, TorService::class.java).apply {
            setPackage(context.packageName)
        }
        context.bindService(intent, serviceConnection, android.content.Context.BIND_AUTO_CREATE)
    }

    /** Lepas binding ke TorService. */
    fun unbind() {
        boundService?.let {
            context.unbindService(serviceConnection)
            boundService = null
        }
    }

    /** Referensi ke TorService yang sedang di-bind (null jika belum terbind). */
    val service: TorService? get() = boundService

    /** Port SOCKS yang digunakan Tor untuk proxy, atau 0 jika belum siap. */
    val socksPort: Int
        get() = boundService?.let { it.socksPort } ?: 0

    /** Port HTTP tunnel yang digunakan Tor, atau 0 jika belum siap. */
    val httpTunnelPort: Int
        get() = boundService?.let { it.httpTunnelPort } ?: 0

    /** Koneksi control port Tor, atau null jika belum siap. */
    val controlConnection: net.freehaven.tor.control.TorControlConnection?
        get() = boundService?.torControlConnection

    internal fun onServiceConnected(service: TorService) {
        boundService = service
        _status.value = TorService.STATUS_ON
    }

    internal fun onServiceDisconnected() {
        boundService = null
        if (_status.value != TorService.STATUS_OFF) {
            _status.value = TorService.STATUS_OFF
        }
    }

    // -------------------- torrc --------------------

    /** Berkas torrc yang digunakan oleh TorService untuk konfigurasi native Tor. */
    val torrcFile: File get() = TorService.getTorrc(context)

    /** Berkas torrc-defaults bawaan tor-android. */
    val defaultsTorrcFile: File get() = TorService.getDefaultsTorrc(context)

    /** Baca isi berkas torrc saat ini. */
    fun readTorrc(): String = TorrcConfig.read(torrcFile)

    /** Tulis isi berkas torrc (diganti sepenuhnya). */
    fun writeTorrc(content: String) = TorrcConfig.write(torrcFile, content)

    /** Tambahkan satu baris konfigurasi ke akhir berkas torrc. */
    fun appendTorrcLine(line: String) = TorrcConfig.append(torrcFile, line)
}

/** Koneksi layanan ke TorService. */
class TorServiceConnection(private val torModule: TorModule) : ServiceConnection {
    override fun onServiceConnected(name: android.content.ComponentName, binder: IBinder) {
        val binderObj = binder as? org.torproject.jni.TorService.LocalBinder
            ?: return
        torModule.onServiceConnected(binderObj.getService())
    }

    override fun onServiceDisconnected(name: android.content.ComponentName) {
        torModule.onServiceDisconnected()
    }
}
