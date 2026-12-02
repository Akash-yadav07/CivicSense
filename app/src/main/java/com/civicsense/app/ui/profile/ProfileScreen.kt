package com.civicsense.app.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.civicsense.app.AppContainer
import com.civicsense.app.data.Role
import com.civicsense.app.data.UserProfile

@Composable
fun ProfileScreen(profile: UserProfile, container: AppContainer, onLogout: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Profile", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(profile.name.ifBlank { "—" }, style = MaterialTheme.typography.titleMedium)
                Text(profile.email, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Role: " + if (profile.role == Role.AUTHORITY) "Authority / Staff" else "Citizen",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    if (container.gemini.isConfigured) "AI service: configured" else "AI service: NOT configured (add GEMINI_API_KEY to local.properties)",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (container.gemini.isConfigured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
        }
        Button(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
            Text("  Sign out")
        }
    }
}
