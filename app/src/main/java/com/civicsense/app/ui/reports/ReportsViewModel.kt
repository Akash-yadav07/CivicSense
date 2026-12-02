package com.civicsense.app.ui.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.civicsense.app.data.Report
import com.civicsense.app.data.ReportRepository
import com.civicsense.app.data.local.PendingReport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ReportsViewModel(private val repo: ReportRepository, private val uid: String) : ViewModel() {
    /** null = still loading */
    val mine: StateFlow<List<Report>?> =
        repo.observeMyReports(uid).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val pending: StateFlow<List<PendingReport>> =
        repo.observePending(uid).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val all: StateFlow<List<Report>?> =
        repo.observeAllReports().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    fun retryNow() {
        if (_syncing.value) return
        viewModelScope.launch {
            _syncing.update { true }
            try { repo.syncAll(uid) } finally { _syncing.update { false } }
        }
    }
}