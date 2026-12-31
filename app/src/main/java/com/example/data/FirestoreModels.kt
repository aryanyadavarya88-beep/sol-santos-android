package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CharacterId(val displayName: String, val role: String, val code: String) {
    MARCUS("Marcus", "Street Driver", "M"),
    VINCENT("Vincent", "Mastermind", "V"),
    REX("Rex", "Wildcard Pilot", "R");

    companion object {
        fun fromRaw(raw: String?): CharacterId =
            entries.firstOrNull { it.name == raw } ?: MARCUS
    }
}

enum class MedalTier(val rank: Int, val label: String) {
    NONE(0, "—"),
    BRONZE(1, "BRONZE"),
    SILVER(2, "SILVER"),
    GOLD(3, "GOLD");

    companion object {
        fun fromRaw(raw: String?): MedalTier =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class PlayerProfileDoc(
    val userId: String = "",
    val displayName: String = "Driver",
    val cash: Long = 15000L,
    val respectXp: Long = 0L,
    val activeCharacter: String = CharacterId.MARCUS.name,
    val armorLevel: Int = 1,
    val drivingLevel: Int = 1,
    val specialLevel: Int = 1,
    val bestWantedEscaped: Int = 0,
    val ownedVehicleIds: List<String> = listOf("veloce_gt"),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MissionProgressDoc(
    val missionId: String = "",
    val userId: String = "",
    val completed: Boolean = false,
    val bestMedal: String = MedalTier.NONE.name,
    val bestTimeSeconds: Int = 0,
    val completions: Int = 0,
    val earnedCash: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
