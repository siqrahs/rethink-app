package com.celzero.bravedns.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.celzero.bravedns.R
import com.celzero.bravedns.databinding.FragmentTorSettingsBinding
import com.celzero.bravedns.service.PersistentState
import com.celzero.bravedns.tor.TorManager
import com.celzero.bravedns.util.Logger
import com.celzero.bravedns.util.Logger.LOG_TAG_UI
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

@AndroidEntryPoint
class TorSettingsFragment : Fragment(), KoinComponent {

    private var _binding: FragmentTorSettingsBinding? = null
    private val binding get() = _binding!!

    private val persistentState: PersistentState by inject()
    private val torManager: TorManager by inject()

    private val bridgeTypes = arrayOf("NONE", "OBF4", "WEBTUNNEL", "SNOWFLAKE", "MEEK_LITE", "CONJURE", "VANILLA", "CUSTOM")
    private val bridgeTypeLabels = arrayOf(
        "None",
        "obfs4",
        "webtunnel",
        "snowflake",
        "meek_lite",
        "conjure",
        "vanilla",
        "Custom"
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTorSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupToolbar()
        loadCurrentSettings()
        setupListeners()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun setupToolbar() {
        binding.torSettingsToolbar.setNavigationOnClickListener {
            findNavController().navigateUp()
        }
    }

    private fun loadCurrentSettings() {
        // Use bridges toggle
        binding.torUseBridgesSwitch.isChecked = persistentState.torUseBridges

        // Bridge type spinner
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, bridgeTypeLabels)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.torBridgeTypeSpinner.adapter = adapter

        val currentBridgeType = persistentState.torBridgeType
        val bridgeTypeIndex = bridgeTypes.indexOf(currentBridgeType)
        if (bridgeTypeIndex >= 0) {
            binding.torBridgeTypeSpinner.setSelection(bridgeTypeIndex)
        }

        // Custom bridges
        binding.torCustomBridgesInput.setText(persistentState.torCustomBridges)

        // Default bridges
        binding.torUseDefaultBridgesSwitch.isChecked = persistentState.torUseDefaultBridges

        // Fake SNI
        binding.torEnableFakeSniSwitch.isChecked = persistentState.torEnableFakeSni
        binding.torFakeSniInput.setText(persistentState.torFakeSni)

        // Ports
        binding.torSocksPortInput.setText(persistentState.torSocksPort.toString())
        binding.torDnsPortInput.setText(persistentState.torDnsPort.toString())
        binding.torTransPortInput.setText(persistentState.torTransPort.toString())
        binding.torControlPortInput.setText(persistentState.torControlPort.toString())

        updateVisibility()
    }

    private fun setupListeners() {
        // Use bridges toggle
        binding.torUseBridgesSwitch.setOnCheckedChangeListener { _, isChecked ->
            updateVisibility()
        }

        // Bridge type spinner
        binding.torBridgeTypeSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                updateVisibility()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // Default bridges toggle
        binding.torUseDefaultBridgesSwitch.setOnCheckedChangeListener { _, isChecked ->
            // No additional action needed
        }

        // Fake SNI toggle
        binding.torEnableFakeSniSwitch.setOnCheckedChangeListener { _, isChecked ->
            binding.torFakeSniInputLayout.visibility = if (isChecked) View.VISIBLE else View.GONE
        }

        // Save button
        binding.torSettingsSaveBtn.setOnClickListener {
            saveSettings()
        }
    }

    private fun updateVisibility() {
        val useBridges = binding.torUseBridgesSwitch.isChecked
        val selectedBridgeType = bridgeTypes[binding.torBridgeTypeSpinner.selectedItemPosition]

        binding.torBridgeTypeLayout.visibility = if (useBridges) View.VISIBLE else View.GONE
        binding.torCustomBridgesLayout.visibility = if (useBridges && selectedBridgeType == "CUSTOM") View.VISIBLE else View.GONE
        binding.torDefaultBridgesLayout.visibility = if (useBridges && selectedBridgeType != "NONE" && selectedBridgeType != "CUSTOM") View.VISIBLE else View.GONE

        val isVanilla = selectedBridgeType == "VANILLA"
        binding.torFakeSniLayout.visibility = if (useBridges && isVanilla) View.VISIBLE else View.GONE
        if (!isVanilla) {
            binding.torEnableFakeSniSwitch.isChecked = false
            binding.torFakeSniInputLayout.visibility = View.GONE
        }
    }

    private fun saveSettings() {
        // Validate ports
        val socksPort = binding.torSocksPortInput.text.toString().toIntOrNull()
        val dnsPort = binding.torDnsPortInput.text.toString().toIntOrNull()
        val transPort = binding.torTransPortInput.text.toString().toIntOrNull()
        val controlPort = binding.torControlPortInput.text.toString().toIntOrNull()

        if (socksPort == null || socksPort !in 1..65535) {
            Toast.makeText(requireContext(), "Invalid SOCKS port", Toast.LENGTH_SHORT).show()
            return
        }
        if (dnsPort == null || dnsPort !in 1..65535) {
            Toast.makeText(requireContext(), "Invalid DNS port", Toast.LENGTH_SHORT).show()
            return
        }
        if (transPort == null || transPort !in 1..65535) {
            Toast.makeText(requireContext(), "Invalid TransPort", Toast.LENGTH_SHORT).show()
            return
        }
        if (controlPort == null || controlPort !in 1..65535) {
            Toast.makeText(requireContext(), "Invalid Control port", Toast.LENGTH_SHORT).show()
            return
        }

        // Check for port conflicts
        val ports = setOf(socksPort, dnsPort, transPort, controlPort)
        if (ports.size != 4) {
            Toast.makeText(requireContext(), "Ports must be unique", Toast.LENGTH_SHORT).show()
            return
        }

        // Save all settings
        persistentState.torUseBridges = binding.torUseBridgesSwitch.isChecked
        persistentState.torBridgeType = bridgeTypes[binding.torBridgeTypeSpinner.selectedItemPosition]
        persistentState.torCustomBridges = binding.torCustomBridgesInput.text.toString()
        persistentState.torUseDefaultBridges = binding.torUseDefaultBridgesSwitch.isChecked
        persistentState.torEnableFakeSni = binding.torEnableFakeSniSwitch.isChecked
        persistentState.torFakeSni = binding.torFakeSniInput.text.toString()
        persistentState.torSocksPort = socksPort
        persistentState.torDnsPort = dnsPort
        persistentState.torTransPort = transPort
        persistentState.torControlPort = controlPort

        // If Tor is running, restart it to apply new settings
        if (torManager.isRunning()) {
            lifecycleScope.launch {
                torManager.restart()
                Toast.makeText(requireContext(), "Tor settings saved. Restarting Tor...", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(requireContext(), "Tor settings saved", Toast.LENGTH_SHORT).show()
        }

        findNavController().navigateUp()
    }
}
