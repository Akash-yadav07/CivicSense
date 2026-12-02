package com.civicsense.app.domain

import com.civicsense.app.data.IssueCategory

enum class Verdict { ACCEPTED, UNCERTAIN, REJECTED }

data class AiAnalysis(
    val isCivicIssue: Boolean,
    val category: IssueCategory?,
    val confidence: Double,
    val severity: Int,
    val locationImportance: Int,
    val summary: String,
    val rejectReason: String = "",
    val available: Boolean = true
) {
    fun verdict(): Verdict = when {
        !available -> Verdict.UNCERTAIN
        !isCivicIssue && confidence >= 0.6 -> Verdict.REJECTED
        isCivicIssue && category != null && confidence >= 0.7 -> Verdict.ACCEPTED
        else -> Verdict.UNCERTAIN
    }

    companion object {
        fun unavailable(reason: String) = AiAnalysis(
            isCivicIssue = false, category = null, confidence = 0.0,
            severity = 3, locationImportance = 1, summary = reason, available = false
        )
    }
}
