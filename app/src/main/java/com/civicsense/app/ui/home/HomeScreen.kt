package com.civicsense.app.ui.home

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.SavedStateHandle
import com.civicsense.app.AppContainer
import com.civicsense.app.data.Role
import com.civicsense.app.data.UserProfile
import com.civicsense.app.ui.dashboard.DashboardScreen
import com.civicsense.app.ui.profile.ProfileScreen
import com.civicsense.app.ui.report.ReportScreen
import com.civicsense.app.ui.reports.MyReportsScreen

private data class Tab(val label: String, val icon: ImageVector)

@Composable
fun HomeScreen(
    profile: UserProfile,
    container: AppContainer,
    savedStateHandle: SavedStateHandle,
    onOpenCamera: () -> Unit,
    onOpenReport: (String) -> Unit,
    onLogout: () -> Unit
) {
    val isAuthority = profile.role == Role.AUTHORITY
    val tabs = if (isAuthority) listOf(
        Tab("Dashboard", Icons.Default.Dashboard),
        Tab("Profile", Icons.Default.Person)
    ) else listOf(
        Tab("Report", Icons.Default.AddAPhoto),
        Tab("My reports", Icons.Default.ListAlt),
        Tab("Profile", Icons.Default.Person)
    )
    var selected by rememberSaveable { mutableIntStateOf(0) }
    NotificationPermission()

    Scaffold(bottomBar = {
        NavigationBar {
            tabs.forEachIndexed { i, t ->
                NavigationBarItem(
                    selected = selected == i, onClick = { selected = i },
                    icon = { Icon(t.icon, contentDescription = t.label) }, label = { Text(t.label) }
                )
            }
        }
    }) { inner ->
        Box(Modifier.padding(inner).fillMaxSize()) {
            when (tabs[selected.coerceIn(0, tabs.lastIndex)].label) {
                "Report" -> ReportScreen(profile, container, savedStateHandle, onOpenCamera, onViewMyReports = { selected = 1 })
                "My reports" -> MyReportsScreen(profile, container, onOpenReport)
                "Dashboard" -> DashboardScreen(profile, container, onOpenReport)
                else -> ProfileScreen(profile, container, onLogout)
            }
        }
    }
}

@Composable
private fun NotificationPermission() {
    if (Build.VERSION.SDK_INT < 33) return
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
