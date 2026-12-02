package com.civicsense.app.ui.detail

import com.civicsense.app.ui.components.ReportImage
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.civicsense.app.AppContainer
import com.civicsense.app.data.Report
import com.civicsense.app.data.ReportStatus
import com.civicsense.app.data.Role
import com.civicsense.app.data.Teams
import com.civicsense.app.data.UserProfile
import com.civicsense.app.domain.PriorityCalculator
import com.civicsense.app.ui.components.Pill
import com.civicsense.app.ui.components.PriorityBadge
import com.civicsense.app.ui.components.StatusChip
import com.civicsense.app.ui.simpleFactory
import com.civicsense.app.util.formatDateTime

@Composable
fun DetailScreen(
    reportId: String,
    profile: UserProfile,
    container: AppContainer,
    savedStateHandle: SavedStateHandle,
    onOpenCamera: () -> Unit,
    onBack: () -> Unit
) {
    val vm: DetailViewModel = viewModel(
        key = "detail_$reportId",
        factory = simpleFactory { DetailViewModel(container, reportId, profile) }
    )
    val report by vm.report.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(ui.message) {
        ui.message?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show(); vm.consumeMessage() }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) vm.onResolutionPhoto(uri)
    }
    val capturedFlow = remember(savedStateHandle) { savedStateHandle.getStateFlow<String?>("captured_uri", null) }
    val captured by capturedFlow.collectAsStateWithLifecycle()
    LaunchedEffect(captured) {
        captured?.let { vm.onResolutionPhoto(Uri.parse(it)); savedStateHandle["captured_uri"] = null }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Report details") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
        )
    }) { inner ->
        val r = report
        if (r == null) {
            Box(Modifier.padding(inner).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        val isAuthority = profile.role == Role.AUTHORITY
        val canVerify = !isAuthority && r.statusEnum == ReportStatus.PENDING_VERIFICATION &&
            (profile.uid in r.supporterIds || profile.uid == r.reporterId)

        Column(
            Modifier.padding(inner).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (r.resolutionImageUrl.isNotBlank()) {
                Text("Before / After", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabeledImage("Before", r.imageUrl, Modifier.weight(1f))
                    LabeledImage("After", r.resolutionImageUrl, Modifier.weight(1f))
                }
                if (r.resolutionNote.isNotBlank()) Text("Authority note: ${r.resolutionNote}")
            } else {
                AsyncImage(
                    model = r.imageUrl, contentDescription = "Issue photo", contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(16.dp))
                )
            }

            Text(r.categoryEnum.label, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusChip(r.statusEnum)
                PriorityBadge(PriorityCalculator.score(r))
            }

            if (canVerify) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("The authority says this issue has been fixed. Is it?", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { vm.verify(true) }, enabled = !ui.busy, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.CheckCircle, null); Text("  Issue fixed")
                            }
                            OutlinedButton(onClick = { vm.verify(false) }, enabled = !ui.busy, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Close, null); Text("  Not fixed")
                            }
                        }
                    }
                }
            }

            InfoCard(r)

            if (isAuthority && r.statusEnum != ReportStatus.RESOLVED) {
                AuthorityPanel(
                    r = r, busy = ui.busy, resolutionPath = ui.resolutionFile?.absolutePath,
                    onAssign = vm::assign, onInProgress = vm::markInProgress,
                    onCamera = onOpenCamera, onGallery = { gallery.launch("image/*") },
                    onSubmitResolution = vm::submitResolution
                )
            }

            Text("Timeline", style = MaterialTheme.typography.titleSmall)
            r.history.sortedByDescending { it.at }.forEach { h ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip(ReportStatus.from(h.status))
                    Column {
                        if (h.note.isNotBlank()) Text(h.note, style = MaterialTheme.typography.bodySmall)
                        Text("${formatDateTime(h.at)} · ${h.by}", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }
    }
}

@Composable
private fun LabeledImage(label: String, url: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ReportImage(
            data = url, contentDescription = label,
            modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp))
        )
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun InfoCard(r: Report) {
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (r.description.isNotBlank()) Text(r.description)
            Text("Reported by ${r.reporterName.ifBlank { "citizen" }} on ${formatDateTime(r.createdAt)}",
                style = MaterialTheme.typography.bodySmall)
            Text("Supporting reports: ${r.supportCount}", style = MaterialTheme.typography.bodySmall)
            if (r.assignedTeam.isNotBlank()) Text("Assigned to: ${r.assignedTeam}", style = MaterialTheme.typography.bodySmall)
            if (r.address.isNotBlank()) Text(r.address, style = MaterialTheme.typography.bodySmall)
            Text("%.5f, %.5f".format(r.latitude, r.longitude), style = MaterialTheme.typography.labelSmall)
            FilledTonalButton(onClick = {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW,
                        Uri.parse("geo:${r.latitude},${r.longitude}?q=${r.latitude},${r.longitude}(Civic issue)")))
                } catch (e: Exception) {
                    Toast.makeText(context, "No maps app found", Toast.LENGTH_SHORT).show()
                }
            }) { Icon(Icons.Default.Map, null); Text("  Open in Maps") }

            // AI details
            Text("AI analysis", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(if (r.aiVerdict == "ACCEPTED") "AI verified" else "User confirmed", MaterialTheme.colorScheme.primary)
                Pill("Confidence ${(r.aiConfidence * 100).toInt()}%", MaterialTheme.colorScheme.secondary)
                Pill("Severity ${r.severity}/5", MaterialTheme.colorScheme.tertiary)
            }
            if (r.aiSummary.isNotBlank()) Text(r.aiSummary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun AuthorityPanel(
    r: Report,
    busy: Boolean,
    resolutionPath: String?,
    onAssign: (String) -> Unit,
    onInProgress: () -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onSubmitResolution: (String) -> Unit
) {
    var team by remember(r.id) { mutableStateOf(r.assignedTeam.ifBlank { r.categoryEnum.suggestedTeam }) }
    var expanded by remember { mutableStateOf(false) }
    var note by remember(r.id) { mutableStateOf("") }

    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Authority actions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                OutlinedTextField(
                    value = team, onValueChange = {}, readOnly = true, label = { Text("Assign to team") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier.menuAnchor().fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    Teams.all.forEach { t ->
                        DropdownMenuItem(text = { Text(t) }, onClick = { team = t; expanded = false })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onAssign(team) }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Assign") }
                if (r.statusEnum == ReportStatus.ASSIGNED) {
                    OutlinedButton(onClick = onInProgress, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Start work") }
                }
            }

            Text("Resolution proof", style = MaterialTheme.typography.titleSmall)
            if (resolutionPath != null) {
                AsyncImage(
                    model = java.io.File(resolutionPath), contentDescription = "Resolution photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp))
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onCamera, modifier = Modifier.weight(1f)) { Icon(Icons.Default.CameraAlt, null); Text("  Camera") }
                FilledTonalButton(onClick = onGallery, modifier = Modifier.weight(1f)) { Icon(Icons.Default.PhotoLibrary, null); Text("  Gallery") }
            }
            OutlinedTextField(note, { note = it }, label = { Text("Resolution note (optional)") }, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = { onSubmitResolution(note) },
                enabled = !busy && resolutionPath != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text("Submit resolution for citizen verification")
            }
        }
    }
}
