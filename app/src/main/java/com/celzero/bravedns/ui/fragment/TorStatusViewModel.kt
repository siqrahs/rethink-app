package com.celzero.bravedns.ui.fragment

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.celzero.bravedns.tor.TorManager
import com.celzero.bravedns.tor.TorProcessManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class TorStatusViewModel @Inject constructor(
    private val torManager: TorManager
) : ViewModel() {

    private val _torState = MutableLiveData<TorProcessManager.TorState>()
    val torState: LiveData<TorProcessManager.TorState> = _torState

    init {
        observeTorState()
    }

    private fun observeTorState() {
        torManager.getProcessManager()?.setStateCallback(object : TorProcessManager.StateCallback {
            override fun onStateChanged(state: TorProcessManager.TorState) {
                _torState.postValue(state)
            }

            override fun onLog(log: String) {
                // Log handled elsewhere
            }

            override fun onError(error: String) {
                _torState.postValue(TorProcessManager.TorState.ERROR)
            }
        })
    }
}
