package com.celzero.bravedns.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.observer
import com.celzero.bravedns.R
import com.celzero.bravedns.databinding.FragmentTorStatusBinding
import com.celzero.bravedns.service.PersistentState
import com.celzero.bravedns.tor.TorManager
import com.celzero.bravedns.tor.TorProcessManager
import com.celzero.bravedns.util.Logger
import com.celzero.bravedns.util.Logger.LOG_TAG_UI
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

@AndroidEntryPoint
class TorStatusFragment : Fragment(), KoinComponent {

    private var _binding: FragmentTorStatusBinding? = null
    private val binding get() = _binding!!

    private val persistentState: PersistentState by inject()
    private val torManager: TorManager by inject()

    private val viewModel: TorStatusViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTorStatusBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupTorToggle()
        setupActionButtons()
        observeTorState()
        updateUI()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun setupTorToggle() {
        binding.torToggleSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                enableTor()
            } else {
                disableTor()
            }
        }
    }

    private fun setupActionButtons() {
        binding.torSettingsBtn.setOnClickListener {
            findNavController().navigate(R.id.action_torStatusFragment_to_torSettingsFragment)
        }

        binding.torLogsBtn.setOnClickListener {
            findNavController().navigate(R.id.action_torStatusFragment_to_torLogsFragment)
        }

        binding.torNewCircuitBtn.setOnClickListener {
            requestNewCircuit()
        }
    }

    private fun enableTor() {
        binding.torToggleSwitch.isEnabled = false
        binding.torConnectionStatusText.text = getString(R.string.tor_starting)
        binding.torConnectionStatusIcon.setImageResource(R.drawable.ic_tor_circuit_connected)

        lifecycleScope.launch {
            val success = torManager.start()
            if (!success) {
                requireActivity().runOnUiThread {
                    binding.torToggleSwitch.isChecked = false
                    binding.torToggleSwitch.isEnabled = true
                    Toast.makeText(requireContext(), R.string.tor_error, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun disableTor() {
        binding.torToggleSwitch.isEnabled = false
        binding.torConnectionStatusText.text = getString(R.string.tor_stopping)

        lifecycleScope.launch {
            torManager.stop()
            requireActivity().runOnUiThread {
                binding.torToggleSwitch.isEnabled = true
                updateUI()
            }
        }
    }

    private fun requestNewCircuit() {
        torManager.getReconnector()?.forceRestart()
        Toast.makeText(requireContext(), R.string.tor_new_circuit, Toast.LENGTH_SHORT).show()
    }

    private fun observeTorState() {
        persistentState.torConnectionStatus.observe(viewLifecycleOwner) { isRunning ->
            requireActivity().runOnUiThread {
                updateUI()
            }
        }

        // Observe Tor process state for more granular updates
        viewModel.torState.observe(viewLifecycleOwner) { state ->
            requireActivity().runOnUiThread {
                updateConnectionStatus(state)
            }
        }
    }

    private fun updateUI() {
        val isTorEnabled = persistentState.torEnabled
        val isTorRunning = torManager.isRunning()

        binding.torToggleSwitch.isChecked = isTorEnabled
        binding.torToggleSwitch.isEnabled = true

        if (isTorEnabled) {
            if (isTorRunning) {
                binding.torConnectionStatusText.text = getString(R.string.tor_connected)
                binding.torConnectionStatusIcon.setImageResource(R.drawable.ic_tor_circuit_connected)
                binding.torCircuitInfoLayout.visibility = View.VISIBLE
                binding.torNewCircuitBtn.visibility = View.VISIBLE
                updateCircuitInfo()
                checkBridgeStatus()
            } else {
                binding.torConnectionStatusText.text = getString(R.string.tor_connecting)
                binding.torConnectionStatusIcon.setImageResource(R.drawable.ic_tor_circuit_connected)
                binding.torCircuitInfoLayout.visibility = View.GONE
                binding.torBridgeInfoLayout.visibility = View.GONE
            }
        } else {
            binding.torConnectionStatusText.text = getString(R.string.tor_disconnected)
            binding.torConnectionStatusIcon.setImageResource(R.drawable.ic_tor_circuit_connected)
            binding.torCircuitInfoLayout.visibility = View.GONE
            binding.torBridgeInfoLayout.visibility = View.GONE
        }
    }

    private fun updateConnectionStatus(state: TorProcessManager.TorState?) {
        when (state) {
            TorProcessManager.TorState.RUNNING -> {
                binding.torConnectionStatusText.text = getString(R.string.tor_connected)
                binding.torCircuitInfoLayout.visibility = View.VISIBLE
                binding.torNewCircuitBtn.visibility = View.VISIBLE
                updateCircuitInfo()
                checkBridgeStatus()
            }
            TorProcessManager.TorState.STARTING -> {
                binding.torConnectionStatusText.text = getString(R.string.tor_starting)
            }
            TorProcessManager.TorState.STOPPING -> {
                binding.torConnectionStatusText.text = getString(R.string.tor_stopping)
            }
            TorProcessManager.TorState.ERROR -> {
                binding.torConnectionStatusText.text = getString(R.string.tor_error)
                binding.torToggleSwitch.isChecked = false
                persistentState.torEnabled = false
            }
            else -> {
                binding.torConnectionStatusText.text = getString(R.string.tor_disconnected)
                binding.torCircuitInfoLayout.visibility = View.GONE
                binding.torBridgeInfoLayout.visibility = View.GONE
            }
        }
    }

    private fun updateCircuitInfo() {
        // In a real implementation, this would fetch the current circuit from Tor control port
        // For now, show a placeholder
        binding.torCircuitPath.text = getString(R.string.tor_circuit_loading)
    }

    private fun checkBridgeStatus() {
        val useBridges = persistentState.torUseBridges
        val bridgeType = persistentState.torBridgeType

        if (useBridges && bridgeType != "NONE") {
            binding.torBridgeInfoLayout.visibility = View.VISIBLE
            val bridgeTypeStr = when (bridgeType) {
                "OBF4" -> "obfs4"
                "WEBTUNNEL" -> "webtunnel"
                "SNOWFLAKE" -> "snowflake"
                "MEEK_LITE" -> "meek_lite"
                "CONJURE" -> "conjure"
                "VANILLA" -> "vanilla"
                else -> bridgeType
            }
            binding.torBridgeTypeText.text = getString(R.string.tor_bridge_type, bridgeTypeStr)
        } else {
            binding.torBridgeInfoLayout.visibility = View.GONE
        }
    }
}
