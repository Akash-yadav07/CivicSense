package com.civicsense.app.ui.report

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.civicsense.app.AppContainer
import com.civicsense.app.data.IssueCategory
import com.civicsense.app.data.UserProfile
import com.civicsense.app.domain.Verdict
import com.civicsense.app.ui.simpleFactory

@Composable
fun ReportScreen(
    profile: UserProfile,
    container: AppContainer,
    savedStateHandle: SavedStateHandle,
    onOpenCamera: () -> Unit,
    onViewMyReports: () -> Unit
) {
    val vm: ReportViewModel = viewModel(factory = simpleFactory { ReportViewModel(container, profile) })
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) vm.onImagePicked(uri)
    }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) vm.fetchLocation()
    }
    LaunchedEffect(Unit) {
        val granted = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION).any {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (granted) vm.fetchLocation()
        else locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    val capturedFlow = remember(savedStateHandle) { savedStateHandle.getStateFlow<String?>("captured_uri", null) }
    val captured by capturedFlow.collectAsStateWithLifecycle()
    LaunchedEffect(captured) {
        captured?.let {
            vm.onImagePicked(Uri.parse(it))
            savedStateHandle["captured_uri"] = null
        }
    }

    if (s.done) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(72.dp))
            Text("Report saved", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "It is being uploaded in the background. If a similar issue was already reported within 50 m, " +
                    "your report is linked to it and raises its priority.",
                modifier = Modifier.padding(vertical = 12.dp)
            )
            Button(onClick = onViewMyReports, modifier = Modifier.fillMaxWidth()) { Text("View my reports") }
            OutlinedButton(onClick = vm::reset, modifier = Modifier.fillMaxWidth()) { Text("Report another issue") }
        }
        return
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Report a civic issue", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        // Photo
        Box(
            Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (s.imageFile != null) {
                AsyncImage(model = s.imageFile, contentDescription = "Issue photo",
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Text("Take or choose a photo of the problem", color = MaterialTheme.colorScheme.outline)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = onOpenCamera, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.CameraAlt, null); Text("  Camera")
            }
            FilledTonalButton(onClick = { gallery.launch("image/*") }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.PhotoLibrary, null); Text("  Gallery")
            }
        }

        // AI analysis
        if (s.analyzing) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("AI is checking your photo…")
            }
        }
        val analysis = s.analysis
        if (analysis != null && s.verdict != null) {
            val container2 = when (s.verdict) {
                Verdict.REJECTED -> MaterialTheme.colorScheme.errorContainer
                Verdict.UNCERTAIN -> MaterialTheme.colorScheme.tertiaryContainer
                else -> MaterialTheme.colorScheme.primaryContainer
            }
            Card(colors = CardDefaults.cardColors(containerColor = container2), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    when (s.verdict) {
                        Verdict.REJECTED -> {
                            Text("This doesn't look like a civic issue", fontWeight = FontWeight.Bold)
                            Text(analysis.rejectReason.ifBlank { analysis.summary }.ifBlank { "Please retake the photo so the problem is clearly visible." })
                        }
                        Verdict.UNCERTAIN -> {
                            Text("AI isn't sure — please confirm", fontWeight = FontWeight.Bold)
                            Text(analysis.summary.ifBlank { "Choose the category that best matches the problem below." })
                        }
                        else -> {
                            Text(
                                "AI detected: ${analysis.category?.label} (${(analysis.confidence * 100).toInt()}% confidence)",
                                fontWeight = FontWeight.Bold
                            )
                            Text("${analysis.summary}  Severity ${analysis.severity}/5.")
                        }
                    }
                }
            }
            if (s.verdict != Verdict.REJECTED) {
                Text("Category", style = MaterialTheme.typography.titleSmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IssueCategory.values().forEach { c ->
                        FilterChip(selected = s.category == c, onClick = { vm.onCategorySelected(c) }, label = { Text(c.label) })
                    }
                }
            }
        }

        OutlinedTextField(
            value = s.description, onValueChange = vm::onDescriptionChange,
            label = { Text("Additional details (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth()
        )

        // Location
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Location", style = MaterialTheme.typography.titleSmall)
                    when {
                        s.locating -> Text("Getting your location…")
                        s.latitude != null -> {
                            if (s.address.isNotBlank()) Text(s.address, style = MaterialTheme.typography.bodySmall)
                            Text("%.5f, %.5f".format(s.latitude, s.longitude), style = MaterialTheme.typography.labelSmall)
                        }
                        else -> Text("Not available yet", color = MaterialTheme.colorScheme.error)
                    }
                }
                IconButton(onClick = vm::fetchLocation) { Icon(Icons.Default.MyLocation, contentDescription = "Refresh location") }
            }
        }

        s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Button(onClick = vm::submit, enabled = vm.canSubmit(s), modifier = Modifier.fillMaxWidth().height(52.dp)) {
            if (s.submitting) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Text(if (s.verdict == Verdict.UNCERTAIN) "Confirm & submit" else "Submit report")
        }
    }
}
