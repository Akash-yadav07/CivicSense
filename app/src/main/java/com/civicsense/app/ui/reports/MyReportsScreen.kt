package com.civicsense.app.ui.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.civicsense.app.AppContainer
import com.civicsense.app.data.IssueCategory
import com.civicsense.app.data.UserProfile
import com.civicsense.app.ui.components.ReportCard
import com.civicsense.app.ui.simpleFactory

@Composable
fun MyReportsScreen(profile: UserProfile, container: AppContainer, onOpenReport: (String) -> Unit) {
    val vm: ReportsViewModel = viewModel(factory = simpleFactory { ReportsViewModel(container.reportRepo, profile.uid) })
    val mine by vm.mine.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.retryNow() }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text("My reports", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 16.dp))
        val list = mine
        if (list == null && pending.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (list.isNullOrEmpty() && pending.isEmpty()) {
            Text("You haven't reported anything yet. Use the Report tab to submit your first issue.",
                color = MaterialTheme.colorScheme.outline)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(pending, key = { it.id }) { p ->
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${IssueCategory.from(p.category)?.label ?: p.category} — waiting to upload",
                                fontWeight = FontWeight.SemiBold)
                            Text(
                                when {
                                    syncing -> "Uploading…"
                                    p.lastError.isBlank() -> "Not uploaded yet. Tap Retry now."
                                    else -> "Last attempt failed: ${p.lastError}"
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                            Button(onClick = vm::retryNow, enabled = !syncing) { Text("Retry now") }
                        }
                    }
                }
                items(list.orEmpty(), key = { it.id }) { r ->
                    ReportCard(r, onClick = { onOpenReport(r.id) })
                }
            }
        }
    }
}