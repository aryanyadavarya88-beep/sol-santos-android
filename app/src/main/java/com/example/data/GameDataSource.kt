package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

interface GameDataSource {
    fun observeProfile(expectedUid: String): Flow<PlayerProfileDoc?>
    fun observeMissionProgress(expectedUid: String): Flow<Map<String, MissionProgressDoc>>
    suspend fun ensureProfileExists(displayNameHint: String?): Result<Unit>
    suspend fun updateProfileFields(fields: Map<String, Any>): Result<Unit>
    suspend fun recordMissionCompletion(
        missionId: String,
        medal: MedalTier,
        elapsedSeconds: Int,
        cashReward: Long,
        respectReward: Long,
        currentProfile: PlayerProfileDoc,
        existingProgress: MissionProgressDoc?
    ): Result<Unit>
}

/**
 * In-memory session store used strictly when an APK is built without google-services.json
 * (e.g. standalone GitHub Actions artifacts without Firebase secrets). Never touches Firestore.
 */
class LocalOfflineGameStore(
    private val userId: String = "offline_local",
    displayNameHint: String? = "Driver"
) : GameDataSource {

    private val _profile = MutableStateFlow(
        PlayerProfileDoc(
            userId = userId,
            displayName = displayNameHint?.trim().takeUnless { it.isNullOrEmpty() } ?: "Driver",
            cash = 15000L,
            respectXp = 0L,
            activeCharacter = CharacterId.MARCUS.name,
            armorLevel = 1,
            drivingLevel = 1,
            specialLevel = 1,
            bestWantedEscaped = 0,
            ownedVehicleIds = listOf("veloce_gt")
        )
    )

    private val _missions = MutableStateFlow<Map<String, MissionProgressDoc>>(emptyMap())

    override fun observeProfile(expectedUid: String): Flow<PlayerProfileDoc?> =
        _profile.asStateFlow()

    override fun observeMissionProgress(expectedUid: String): Flow<Map<String, MissionProgressDoc>> =
        _missions.asStateFlow()

    override suspend fun ensureProfileExists(displayNameHint: String?): Result<Unit> =
        Result.success(Unit)

    @Suppress("UNCHECKED_CAST")
    override suspend fun updateProfileFields(fields: Map<String, Any>): Result<Unit> {
        val current = _profile.value
        _profile.value = current.copy(
            displayName = (fields["displayName"] as? String) ?: current.displayName,
            cash = (fields["cash"] as? Number)?.toLong()?.coerceIn(0L, 999_999_999L) ?: current.cash,
            respectXp = (fields["respectXp"] as? Number)?.toLong()?.coerceIn(0L, 999_999_999L) ?: current.respectXp,
            activeCharacter = (fields["activeCharacter"] as? String) ?: current.activeCharacter,
            armorLevel = (fields["armorLevel"] as? Number)?.toInt()?.coerceIn(1, 5) ?: current.armorLevel,
            drivingLevel = (fields["drivingLevel"] as? Number)?.toInt()?.coerceIn(1, 5) ?: current.drivingLevel,
            specialLevel = (fields["specialLevel"] as? Number)?.toInt()?.coerceIn(1, 5) ?: current.specialLevel,
            bestWantedEscaped = (fields["bestWantedEscaped"] as? Number)?.toInt()?.coerceIn(0, 5) ?: current.bestWantedEscaped,
            ownedVehicleIds = (fields["ownedVehicleIds"] as? List<*>)
                ?.filterIsInstance<String>()
                ?.distinct()
                ?.take(20)
                ?: current.ownedVehicleIds
        )
        return Result.success(Unit)
    }

    override suspend fun recordMissionCompletion(
        missionId: String,
        medal: MedalTier,
        elapsedSeconds: Int,
        cashReward: Long,
        respectReward: Long,
        currentProfile: PlayerProfileDoc,
        existingProgress: MissionProgressDoc?
    ): Result<Unit> {
        val safeElapsed = elapsedSeconds.coerceIn(1, 99999)
        val safeCash = cashReward.coerceIn(0L, 50_000_000L)
        val prev = _missions.value[missionId]
        val updatedDoc = if (prev == null) {
            MissionProgressDoc(
                missionId = missionId,
                userId = userId,
                completed = true,
                bestMedal = medal.name,
                bestTimeSeconds = safeElapsed,
                completions = 1,
                earnedCash = safeCash
            )
        } else {
            val prevMedal = MedalTier.fromRaw(prev.bestMedal)
            val bestMedal = if (medal.rank >= prevMedal.rank) medal else prevMedal
            val bestTime = if (prev.bestTimeSeconds <= 0) safeElapsed else minOf(prev.bestTimeSeconds, safeElapsed)
            prev.copy(
                completed = true,
                bestMedal = bestMedal.name,
                bestTimeSeconds = bestTime,
                completions = (prev.completions + 1).coerceIn(0, 9999),
                earnedCash = (prev.earnedCash + safeCash).coerceIn(0L, 999_999_999L)
            )
        }
        _missions.value = _missions.value + (missionId to updatedDoc)

        val live = _profile.value
        _profile.value = live.copy(
            cash = (live.cash + safeCash).coerceIn(0L, 999_999_999L),
            respectXp = (live.respectXp + respectReward.coerceAtLeast(0L)).coerceIn(0L, 999_999_999L)
        )
        return Result.success(Unit)
    }
}
