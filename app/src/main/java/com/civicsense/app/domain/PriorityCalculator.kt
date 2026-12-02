
package com.civicsense.app.domain

import com.civicsense.app.data.Report
import kotlin.math.min
import kotlin.math.round

enum class PriorityLevel(val label: String) {
    CRITICAL("Critical"),
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low")
}

/**
 * Rule-based priority score (0..100):
 * Severity: 35
 * Supporting reports: 25
 * Duration open: 15
 * Location importance: 10
 * AI confidence: 15
 * Reopen bonus: +3 per reopen, maximum +9
 */
object PriorityCalculator {

    fun score(
        r: Report,
        now: Long = System.currentTimeMillis()
    ): Double {

        val severity = r.severity.coerceIn(1, 5) / 5.0

        val support = min(r.supportCount, 10) / 10.0

        val days =
            (now - r.createdAt).coerceAtLeast(0L) / 86_400_000.0

        val duration = min(days, 14.0) / 14.0

        val location = r.locationImportance.coerceIn(1, 5) / 5.0

        val confidence = r.aiConfidence.coerceIn(0.0, 1.0)

        val reopenBonus = min(r.reopenCount, 3) * 3.0

        val total =
            35 * severity +
                    25 * support +
                    15 * duration +
                    10 * location +
                    15 * confidence +
                    reopenBonus

        return round(total.coerceAtMost(100.0) * 10) / 10
    }

    fun level(score: Double): PriorityLevel = when {
        score >= 70 -> PriorityLevel.CRITICAL
        score >= 50 -> PriorityLevel.HIGH
        score >= 30 -> PriorityLevel.MEDIUM
        else -> PriorityLevel.LOW
    }
}
