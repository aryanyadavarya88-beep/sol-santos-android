package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CharacterId
import com.example.data.GameDataSource
import com.example.data.MissionProgressDoc
import com.example.data.PlayerProfileDoc
import com.example.data.UiState
import com.example.game.GameEngine
import com.example.game.GameHudSnapshot
import com.example.game.HapticCue
import com.example.game.InputState
import com.example.game.MissionCatalog
import com.example.game.MissionCompletionEvent
import com.example.game.MissionDef
import com.example.game.Vec2
import com.example.game.WorldMapData
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GameViewModel(
    private val userId: String,
    private val displayNameHint: String?,
    private val repository: GameDataSource,
    val isOfflineOnly: Boolean = false
) : ViewModel() {

    private val _haptics = MutableSharedFlow<HapticCue>(extraBufferCapacity = 8)
    val haptics: SharedFlow<HapticCue> = _haptics.asSharedFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    val profileState: StateFlow<UiState<PlayerProfileDoc>> = repository.observeProfile(userId)
        .map<PlayerProfileDoc?, UiState<PlayerProfileDoc>> { doc ->
            UiState.Success(doc ?: PlayerProfileDoc(userId = userId, displayName = displayNameHint ?: "Driver"))
        }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error((fsError ?: error).message ?: "Failed to sync profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val missionsState: StateFlow<UiState<Map<String, MissionProgressDoc>>> =
        repository.observeMissionProgress(userId)
            .map<Map<String, MissionProgressDoc>, UiState<Map<String, MissionProgressDoc>>> {
                UiState.Success(it)
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error((fsError ?: error).message ?: "Failed to load mission progress"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private var cachedProfile = PlayerProfileDoc(userId = userId, displayName = displayNameHint ?: "Driver")
    private var cachedMissions = emptyMap<String, MissionProgressDoc>()

    val engine: GameEngine = GameEngine(
        onMissionCompleted = { event -> handleMissionCompleted(event) },
        onWantedEscaped = { stars -> handleWantedEscaped(stars) },
        onAmbientCashEarned = { amount -> handleAmbientCash(amount) },
        onHaptic = { cue -> _haptics.tryEmit(cue) }
    )

    private val _hudSnapshot = MutableStateFlow(GameHudSnapshot())
    val hudSnapshot: StateFlow<GameHudSnapshot> = _hudSnapshot.asStateFlow()

    private val _briefingMission = MutableStateFlow<MissionDef?>(null)
    val briefingMission: StateFlow<MissionDef?> = _briefingMission.asStateFlow()

    init {
        if (isOfflineOnly) {
            _notice.value = "Offline mode • No cloud save"
            viewModelScope.launch {
                kotlinx.coroutines.delay(3500L)
                if (_notice.value == "Offline mode • No cloud save") _notice.value = null
            }
        }
        viewModelScope.launch {
            repository.ensureProfileExists(displayNameHint)
                .onFailure { _notice.value = "Offline mode: cloud save unavailable right now." }
        }
        viewModelScope.launch {
            profileState.collect { st ->
                if (st is UiState.Success) {
                    cachedProfile = st.data
                    engine.applyProfileStats(
                        character = CharacterId.fromRaw(st.data.activeCharacter),
                        armorLvl = st.data.armorLevel,
                        drivingLvl = st.data.drivingLevel,
                        specialLvl = st.data.specialLevel,
                        completedIds = cachedMissions.filterValues { it.completed }.keys
                    )
                }
            }
        }
        viewModelScope.launch {
            missionsState.collect { st ->
                if (st is UiState.Success) {
                    cachedMissions = st.data
                    engine.completedMissionIds = st.data.filterValues { it.completed }.keys
                }
            }
        }
    }

    fun stepFrame(dt: Float, input: InputState) {
        _hudSnapshot.value = engine.step(dt, input)
    }

    fun openBriefing(mission: MissionDef) {
        _briefingMission.value = mission
    }

    fun closeBriefing() {
        _briefingMission.value = null
    }

    fun launchMission(mission: MissionDef) {
        _briefingMission.value = null
        engine.startMission(mission)
    }

    fun abandonMission() {
        engine.abandonMission()
    }

    fun switchCharacter(character: CharacterId) {
        engine.switchCharacter(character)
        viewModelScope.launch {
            repository.updateProfileFields(mapOf("activeCharacter" to character.name))
        }
    }

    fun setWaypoint(pos: Vec2?) {
        engine.setWaypoint(pos)
    }

    fun fastTravel(pos: Vec2) {
        engine.fastTravelTo(pos)
    }

    fun purchaseOrSpawnVehicle(specId: String) {
        val spec = WorldMapData.vehicleSpecMap[specId] ?: return
        val owned = cachedProfile.ownedVehicleIds
        if (specId in owned || spec.price == 0L) {
            engine.spawnGarageVehicle(specId)
            return
        }
        if (cachedProfile.cash < spec.price) {
            _notice.value = "Need $${formatCash(spec.price - cachedProfile.cash)} more for ${spec.name}."
            return
        }
        val newCash = (cachedProfile.cash - spec.price).coerceAtLeast(0L)
        val newOwned = (owned + specId).distinct().take(20)
        cachedProfile = cachedProfile.copy(cash = newCash, ownedVehicleIds = newOwned)
        engine.spawnGarageVehicle(specId)
        viewModelScope.launch {
            repository.updateProfileFields(
                mapOf("cash" to newCash, "ownedVehicleIds" to newOwned)
            ).onFailure {
                _notice.value = "Could not save garage purchase to cloud."
            }
        }
    }

    fun upgradeStat(statKey: String) {
        val currentLvl = when (statKey) {
            "armorLevel" -> cachedProfile.armorLevel
            "drivingLevel" -> cachedProfile.drivingLevel
            "specialLevel" -> cachedProfile.specialLevel
            else -> return
        }
        if (currentLvl >= 5) return
        val cost = currentLvl * 35000L
        if (cachedProfile.cash < cost) {
            _notice.value = "Need $${formatCash(cost)} to upgrade."
            return
        }
        val newLvl = (currentLvl + 1).coerceAtMost(5)
        val newCash = (cachedProfile.cash - cost).coerceAtLeast(0L)
        cachedProfile = when (statKey) {
            "armorLevel" -> cachedProfile.copy(cash = newCash, armorLevel = newLvl)
            "drivingLevel" -> cachedProfile.copy(cash = newCash, drivingLevel = newLvl)
            else -> cachedProfile.copy(cash = newCash, specialLevel = newLvl)
        }
        engine.applyProfileStats(
            CharacterId.fromRaw(cachedProfile.activeCharacter),
            cachedProfile.armorLevel,
            cachedProfile.drivingLevel,
            cachedProfile.specialLevel,
            cachedMissions.filterValues { it.completed }.keys
        )
        _haptics.tryEmit(HapticCue.PASS)
        viewModelScope.launch {
            repository.updateProfileFields(mapOf("cash" to newCash, statKey to newLvl))
        }
    }

    fun refillArmorAndHealth() {
        val cost = 1500L
        if (cachedProfile.cash < cost) {
            engine.refillArmorAndHealth()
            return
        }
        val newCash = (cachedProfile.cash - cost).coerceAtLeast(0L)
        cachedProfile = cachedProfile.copy(cash = newCash)
        engine.refillArmorAndHealth()
        viewModelScope.launch {
            repository.updateProfileFields(mapOf("cash" to newCash))
        }
    }

    fun dismissNotice() {
        _notice.value = null
    }

    fun nextRecommendedMission(): MissionDef? {
        return MissionCatalog.allMissions.firstOrNull { cachedMissions[it.id]?.completed != true }
            ?: MissionCatalog.allMissions.lastOrNull()
    }

    private fun handleMissionCompleted(event: MissionCompletionEvent) {
        val prevProfile = cachedProfile
        val prevMission = cachedMissions[event.missionId]
        cachedProfile = cachedProfile.copy(
            cash = (cachedProfile.cash + event.cashReward).coerceAtMost(999_999_999L),
            respectXp = (cachedProfile.respectXp + event.respectReward).coerceAtMost(999_999_999L)
        )
        viewModelScope.launch {
            repository.recordMissionCompletion(
                missionId = event.missionId,
                medal = event.medal,
                elapsedSeconds = event.elapsedSeconds,
                cashReward = event.cashReward,
                respectReward = event.respectReward,
                currentProfile = prevProfile,
                existingProgress = prevMission
            ).onFailure {
                _notice.value = "Mission reward saved locally; cloud sync will retry."
            }
        }
    }

    private fun handleWantedEscaped(stars: Int) {
        if (stars <= cachedProfile.bestWantedEscaped) return
        cachedProfile = cachedProfile.copy(bestWantedEscaped = stars.coerceIn(0, 5))
        viewModelScope.launch {
            repository.updateProfileFields(mapOf("bestWantedEscaped" to stars.coerceIn(0, 5)))
        }
    }

    private fun handleAmbientCash(amount: Long) {
        val newCash = (cachedProfile.cash + amount).coerceIn(0L, 999_999_999L)
        cachedProfile = cachedProfile.copy(cash = newCash)
        viewModelScope.launch {
            repository.updateProfileFields(mapOf("cash" to newCash))
        }
    }

    companion object {
        fun formatCash(amount: Long): String {
            return "%,d".format(amount)
        }
    }
}
