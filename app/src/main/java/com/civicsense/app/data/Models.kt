package com.civicsense.app.data

import com.google.firebase.firestore.Exclude

object Role {
    const val CITIZEN = "CITIZEN"
    const val AUTHORITY = "AUTHORITY"
}

object Teams {
    const val SANITATION = "Sanitation Team"
    const val ROADS = "Roads & Works Team"
    const val ELECTRICAL = "Electrical Team"
    const val DRAINAGE = "Drainage & Water Team"
    const val HORTICULTURE = "Horticulture Team"
    const val GENERAL = "General Maintenance"
    val all = listOf(SANITATION, ROADS, ELECTRICAL, DRAINAGE, HORTICULTURE, GENERAL)
}

enum class IssueCategory(val label: String, val suggestedTeam: String) {
    GARBAGE("Garbage / Waste", Teams.SANITATION),
    POTHOLE("Pothole / Road Damage", Teams.ROADS),
    STREETLIGHT("Broken Streetlight", Teams.ELECTRICAL),
    WATERLOGGING("Waterlogging / Drainage", Teams.DRAINAGE),
    FALLEN_TREE("Fallen Tree", Teams.HORTICULTURE),
    INFRASTRUCTURE("Damaged Public Infrastructure", Teams.GENERAL);

    companion object {
        fun from(name: String?): IssueCategory? = values().firstOrNull { it.name == name }
    }
}

enum class ReportStatus(val label: String) {
    SUBMITTED("Submitted"),
    ASSIGNED("Assigned"),
    IN_PROGRESS("In progress"),
    PENDING_VERIFICATION("Awaiting verification"),
    RESOLVED("Resolved"),
    REOPENED("Reopened");

    companion object {
        fun from(name: String?): ReportStatus = values().firstOrNull { it.name == name } ?: SUBMITTED
    }
}

/** Firestore: users/{uid} */
data class UserProfile(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = Role.CITIZEN,
    val fcmToken: String = ""
)

data class HistoryEntry(
    val status: String = "",
    val note: String = "",
    val by: String = "",
    val at: Long = 0L
)

/** Firestore: reports/{id} */
data class Report(
    val id: String = "",
    val reporterId: String = "",
    val reporterName: String = "",
    val description: String = "",
    val category: String = IssueCategory.GARBAGE.name,
    val aiCategory: String = "",
    val aiConfidence: Double = 0.0,
    val aiVerdict: String = "",          // ACCEPTED (AI sure) or USER_CONFIRMED (AI unsure / unavailable)
    val aiSummary: String = "",
    val severity: Int = 3,               // 1..5
    val locationImportance: Int = 1,     // 1..5
    val imageUrl: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val address: String = "",
    val status: String = ReportStatus.SUBMITTED.name,
    val priorityScore: Double = 0.0,
    val duplicateOf: String = "",        // id of primary report when this one is a duplicate
    val supportCount: Int = 1,
    val supporterIds: List<String> = emptyList(),
    val assignedTeam: String = "",
    val resolutionImageUrl: String = "",
    val resolutionNote: String = "",
    val reopenCount: Int = 0,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val history: List<HistoryEntry> = emptyList()
) {
    @get:Exclude
    val categoryEnum: IssueCategory get() = IssueCategory.from(category) ?: IssueCategory.INFRASTRUCTURE
    @get:Exclude
    val statusEnum: ReportStatus get() = ReportStatus.from(status)
}
