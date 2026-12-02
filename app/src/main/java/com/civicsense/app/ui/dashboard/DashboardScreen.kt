package com.civicsense.app.ui.dashboard

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.civicsense.app.AppContainer
import com.civicsense.app.data.IssueCategory
import com.civicsense.app.data.Report
import com.civicsense.app.data.ReportStatus
import com.civicsense.app.data.UserProfile
import com.civicsense.app.domain.PriorityCalculator
import com.civicsense.app.domain.PriorityLevel
import com.civicsense.app.ui.components.ReportCard
import com.civicsense.app.ui.reports.ReportsViewModel
import com.civicsense.app.ui.simpleFactory

private enum class StatusFilter(val label: String) { OPEN("Open"), ALL("All"), VERIFY("Awaiting verification"), REOPENED("Reopened"), RESOLVED("Resolved") }

@Composable
fun DashboardScreen(profile: UserProfile, container: AppContainer, onOpenReport: (String) -> Unit) {
    val vm: ReportsViewModel = viewModel(factory = simpleFactory { ReportsViewModel(container.reportRepo, profile.uid) })
    val all by vm.all.collectAsStateWithLifecycle()

    var category by remember { mutableStateOf<IssueCategory?>(null) }
    var statusFilter by remember { mutableStateOf(StatusFilter.OPEN) }
    var query by remember { mutableStateOf("") }

    val reports = all
    if (reports == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    val now = System.currentTimeMillis()
    val scored: List<Pair<Report, Double>> = reports.map { it to PriorityCalculator.score(it, now) }
    val filtered = scored.filter { (r, _) ->
        (category == null || r.category == category?.name) &&
            when (statusFilter) {
                StatusFilter.OPEN -> r.statusEnum != ReportStatus.RESOLVED
                StatusFilter.ALL -> true
                StatusFilter.VERIFY -> r.statusEnum == ReportStatus.PENDING_VERIFICATION
                StatusFilter.REOPENED -> r.statusEnum == ReportStatus.REOPENED
                StatusFilter.RESOLVED -> r.statusEnum == ReportStatus.RESOLVED
            } &&
            (query.isBlank() || r.address.contains(query, true) || r.description.contains(query, true))
    }.sortedByDescending { it.second }

    val open = scored.filter { it.first.statusEnum != ReportStatus.RESOLVED }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Authority dashboard", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 16.dp))
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("Open", open.size.toString(), Modifier.weight(1f))
                Stat("Critical", open.count { PriorityCalculator.level(it.second) == PriorityLevel.CRITICAL }.toString(), Modifier.weight(1f))
                Stat("To verify", reports.count { it.statusEnum == ReportStatus.PENDING_VERIFICATION }.toString(), Modifier.weight(1f))
            }
        }
        item {
            OutlinedTextField(query, { query = it }, label = { Text("Search location / description") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(category == null, { category = null }, label = { Text("All categories") })
                IssueCategory.values().forEach { c ->
                    FilterChip(category == c, { category = if (category == c) null else c }, label = { Text(c.label) })
                }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusFilter.values().forEach { f ->
                    FilterChip(statusFilter == f, { statusFilter = f }, label = { Text(f.label) })
                }
            }
        }
        if (filtered.isEmpty()) {
            item { Text("No reports match these filters.", color = MaterialTheme.colorScheme.outline) }
        }
        items(filtered, key = { it.first.id }) { (r, score) ->
            ReportCard(r, priority = score, onClick = { onOpenReport(r.id) })
        }
        item { Box(Modifier.padding(8.dp)) }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Card(modifier) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}
