package com.celzero.bravedns.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.celzero.bravedns.R
import com.celzero.bravedns.databinding.FragmentTorLogsBinding
import com.celzero.bravedns.tor.TorManager
import com.celzero.bravedns.util.Logger
import com.celzero.bravedns.util.Logger.LOG_TAG_UI
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

@AndroidEntryPoint
class TorLogsFragment : Fragment(), KoinComponent {

    private var _binding: FragmentTorLogsBinding? = null
    private val binding get() = _binding!!

    private val torManager: TorManager by inject()
    private var logCallback: TorManager.TorStateCallback? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTorLogsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupToolbar()
        loadTorLogs()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        logCallback?.let { torManager.unregisterLogCallback(it) }
        _binding = null
    }

    private fun setupToolbar() {
        binding.torLogsToolbar.setNavigationOnClickListener {
            findNavController().navigateUp()
        }
    }

    private fun loadTorLogs() {
        binding.torLogsText.text = "Tor logs will appear here when Tor is running.\n\n" +
                "Start Tor from the Tor status card to see bootstrap progress and circuit information."

        // In a real implementation, this would connect to Tor's control port
        // or read from the Tor log file
        lifecycleScope.launch {
            torManager.registerLogCallback(object : TorManager.TorStateCallback {
                override fun onLog(log: String) {
                    requireActivity().runOnUiThread {
                        binding.torLogsText.append("\n$log")
                        binding.torLogsScrollView.fullScroll(View.FOCUS_DOWN)
                    }
                }
            })
        }
    }
}
