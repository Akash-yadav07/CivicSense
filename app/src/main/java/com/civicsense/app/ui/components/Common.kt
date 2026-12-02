package com.civicsense.app.ui.components



import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asImageBitmap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.civicsense.app.data.Report
import com.civicsense.app.data.ReportStatus
import com.civicsense.app.domain.PriorityCalculator
import com.civicsense.app.domain.PriorityLevel
import com.civicsense.app.util.formatAge

@Composable
fun Pill(text: String, color: Color) {
    Surface(color = color.copy(alpha = 0.14f), shape = RoundedCornerShape(50)) {
        Text(
            text, color = color, style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun StatusChip(status: ReportStatus) {
    val color = when (status) {
        ReportStatus.SUBMITTED -> Color(0xFF546E7A)
        ReportStatus.ASSIGNED -> Color(0xFF1565C0)
        ReportStatus.IN_PROGRESS -> Color(0xFFEF6C00)
        ReportStatus.PENDING_VERIFICATION -> Color(0xFF6A1B9A)
        ReportStatus.RESOLVED -> Color(0xFF2E7D32)
        ReportStatus.REOPENED -> Color(0xFFC62828)
    }
    Pill(status.label, color)
}

@Composable
fun PriorityBadge(score: Double) {
    val level = PriorityCalculator.level(score)
    val color = when (level) {
        PriorityLevel.CRITICAL -> Color(0xFFC62828)
        PriorityLevel.HIGH -> Color(0xFFEF6C00)
        PriorityLevel.MEDIUM -> Color(0xFFF9A825)
        PriorityLevel.LOW -> Color(0xFF2E7D32)
    }
    Pill("${level.label} · ${score.toInt()}", color)
}

@Composable
fun ReportCard(report: Report, priority: Double? = null, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ReportImage(
                data = report.imageUrl, contentDescription = null,
                modifier = Modifier.size(76.dp).clip(RoundedCornerShape(10.dp))
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(report.categoryEnum.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    report.address.ifBlank { report.description.ifBlank { "No description" } },
                    maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusChip(report.statusEnum)
                    if (priority != null) PriorityBadge(priority)
                }
                Text(
                    "${report.supportCount} report(s) · ${formatAge(report.createdAt)}" +
                        if (report.statusEnum == ReportStatus.PENDING_VERIFICATION) " · Action needed" else "",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}


@Composable
fun ReportImage(
    data: String,
    contentDescription: String?,
    modifier: Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    if (data.startsWith("http")) {
        AsyncImage(model = data, contentDescription = contentDescription, contentScale = contentScale, modifier = modifier)
    } else {
        val bitmap = remember(data) {
            runCatching {
                val bytes = Base64.decode(data, Base64.NO_WRAP)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
        if (bitmap != null) {
            Image(bitmap = bitmap, contentDescription = contentDescription, contentScale = contentScale, modifier = modifier)
        } else {
            Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
        }
    }
}
