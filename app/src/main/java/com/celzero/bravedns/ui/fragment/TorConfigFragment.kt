package com.celzero.bravedns.ui.fragment

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import by.kirich1409.viewbindingdelegate.viewBinding
import com.celzero.bravedns.R
import com.celzero.bravedns.data.AppConfig
import com.celzero.bravedns.databinding.FragmentTorConfigBinding
import com.celzero.bravedns.service.EventLogger
import com.celzero.bravedns.service.PersistentState
import com.celzero.bravedns.tormodule.TorModule
import com.celzero.bravedns.util.Logger
import com.celzero.bravedns.util.UIUtils
import com.celzero.bravedns.util.Utilities
import com.celzero.bravedns.util.Utilities.showToastUiCentered
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.inject

/**
 * UI konfigurasi `torrc` milik modul Tor terpisah (wrapper di atas guardianproject/tor-android).
 *
 * Pengguna dapat:
 *   1. Menyalakan/mematikan Tor Module (mengontrol persistentState.torModuleEnabled).
 *   2. Melihat status native Tor (ON/OFF).
 *   3. Mengedit serta menyimpan berkas `torrc` yang digunakan proses Tor.
 *
 * Semua interaksi dengan proses Tor dilakukan melalui [TorModule] yang ada di modul
 * `tor-module` (dapat direbase ke upstream guardianproject/tor-android).
 */
class TorConfigFragment : Fragment(R.layout.fragment_tor_config) {

    private val b by viewBinding(FragmentTorConfigBinding::bind)

    private val torModule by inject<TorModule>()
    private val appConfig by inject<AppConfig>()
    private val persistentState by inject<PersistentState>()
    private val eventLogger by inject<EventLogger>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initView()
        initClickListeners()
        observeStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
        lifecycleScope.launch(Dispatchers.IO) {
            val content = torModule.readTorrc()
            withContext(Dispatchers.Main) {
                if (isAdded) {
                    b.torrcEditor.setText(content)
                    b.torrcEditor.setSelection(content.length)
                }
            }
        }
    }

    private fun initView() {
        b.torEnableSwitch.isChecked = persistentState.torModuleEnabled
        b.torStatusValue.text = getString(R.string.tor_status_off)
    }

    private fun initClickListeners() {
        b.torEnableSwitch.setOnCheckedChangeListener { _, isChecked ->
            persistentState.torModuleEnabled = isChecked
            if (isChecked) {
                lifecycleScope.launch(Dispatchers.IO) {
                    torModule.start()
                    withContext(Dispatchers.Main) { refreshStatus() }
                }
            } else {
                lifecycleScope.launch(Dispatchers.IO) {
                    torModule.stop()
                    withContext(Dispatchers.Main) { refreshStatus() }
                }
            }
            logEvent("tor module? $isChecked", "User changed tor module to $isChecked")
        }

        b.torrcSave.setOnClickListener {
            val content = b.torrcEditor.text.toString()
            lifecycleScope.launch(Dispatchers.IO) {
                torModule.writeTorrc(content)
                withContext(Dispatchers.Main) {
                    if (isAdded) {
                        Utilities.showToastUiCentered(
                            requireContext(),
                            getString(R.string.torrc_saved_toast),
                            Toast.LENGTH_SHORT
                        )
                    }
                }
            }
            logEvent("torrc saved", "User saved torrc configuration")
        }
    }

    private fun observeStatus() {
        lifecycleScope.launch {
            torModule.status.collect { status ->
                withContext(Dispatchers.Main) {
                    if (isAdded) {
                        b.torStatusValue.text = status
                    }
                }
            }
        }
    }

    private fun refreshStatus() {
        val running = torModule.isRunning
        b.torEnableSwitch.isChecked = running
        b.torStatusValue.text = if (running) getString(R.string.tor_status_on) else getString(R.string.tor_status_off)
    }

    private fun logEvent(msg: String, details: String) {
        eventLogger.log(com.celzero.bravedns.database.EventType.UI_SETTING_CHANGED,
            com.celzero.bravedns.database.Severity.LOW, msg, com.celzero.bravedns.database.EventSource.UI, false, details)
    }
}
