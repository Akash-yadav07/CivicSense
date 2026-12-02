package com.civicsense.app.ui.detail

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.civicsense.app.AppContainer
import com.civicsense.app.data.Report
import com.civicsense.app.data.ReportStatus
import com.civicsense.app.data.UserProfile
import com.civicsense.app.util.ImageUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class DetailUiState(
    val busy: Boolean = false,
    val message: String? = null,
    val resolutionFile: File? = null
)

class DetailViewModel(
    private val container: AppContainer,
    reportId: String,
    private val profile: UserProfile
) : ViewModel() {
    private val repo = container.reportRepo

    val report: StateFlow<Report?> =
        repo.observeReport(reportId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _ui = MutableStateFlow(DetailUiState())
    val ui: StateFlow<DetailUiState> = _ui.asStateFlow()

    fun consumeMessage() = _ui.update { it.copy(message = null) }

    fun onResolutionPhoto(uri: Uri) {
        viewModelScope.launch {
            val dest = File(container.context.cacheDir, "resolution_${UUID.randomUUID()}.jpg")
            val ok = withContext(Dispatchers.IO) { ImageUtils.compressTo(container.context, uri, dest) }
            _ui.update {
                if (ok) it.copy(resolutionFile = dest) else it.copy(message = "Could not read that image")
            }
        }
    }

    fun assign(team: String) = perform("Assigned to $team") { repo.assign(it, team, profile.name) }

    fun markInProgress() = perform("Marked in progress") {
        repo.updateStatus(it, ReportStatus.IN_PROGRESS, "Work started", profile.name)
    }

    fun submitResolution(note: String) {
        val file = _ui.value.resolutionFile ?: return
        perform("Resolution submitted - citizens will be asked to verify") {
            repo.submitResolution(it, file, note.trim(), profile.name)
            _ui.update { s -> s.copy(resolutionFile = null) }
        }
    }

    fun verify(fixed: Boolean) = perform(if (fixed) "Thanks! Marked as resolved." else "Report reopened.") {
        repo.verifyResolution(it, fixed, profile.name)
    }

    private fun perform(okMessage: String, block: suspend (Report) -> Unit) {
        val r = report.value ?: return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            try {
                block(r)
                _ui.update { it.copy(message = okMessage) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _ui.update { it.copy(message = "Failed: ${e.localizedMessage}") }
            } finally {
                _ui.update { it.copy(busy = false) }
            }
        }
    }
}
