package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.data.CharacterId
import com.example.data.MedalTier

data class Vec2(val x: Float = 0f, val y: Float = 0f) {
    operator fun plus(other: Vec2) = Vec2(x + other.x, y + other.y)
    operator fun minus(other: Vec2) = Vec2(x - other.x, y - other.y)
    operator fun times(scalar: Float) = Vec2(x * scalar, y * scalar)
    fun length(): Float = kotlin.math.sqrt(x * x + y * y)
    fun normalized(): Vec2 {
        val len = length()
        return if (len > 0.0001f) Vec2(x / len, y / len) else Vec2(0f, 0f)
    }
    fun distTo(other: Vec2): Float = (this - other).length()
}

data class District(
    val id: String,
    val name: String,
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float,
    val groundColor: Color,
    val labelCenter: Vec2
)

enum class BuildingStyle {
    SKYSCRAPER,
    GLASS_TOWER,
    BANK_VAULT,
    MANSION,
    WAREHOUSE,
    HANGAR,
    HOUSE,
    SHOP,
    DEALERSHIP
}

data class Building(
    val id: String,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val height: Float, // Visual extrusion height for 2.5D roof parallax
    val roofColor: Color,
    val sideColor: Color,
    val accentColor: Color = Color.Transparent,
    val style: BuildingStyle = BuildingStyle.SKYSCRAPER,
    val label: String? = null
) {
    val center: Vec2 get() = Vec2(x + w * 0.5f, y + h * 0.5f)
}

data class PalmTree(val x: Float, val y: Float, val scale: Float = 1f, val seed: Float = 0f)

data class PayNSpray(val id: String, val x: Float, val y: Float, val name: String)

data class RoadLine(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val width: Float, val isHighway: Boolean = false)

enum class VehicleClass {
    COUPE,
    HYPERCAR,
    MUSCLE,
    SUV,
    VAN,
    ARMORED,
    BUGGY,
    POLICE
}

data class VehicleSpec(
    val id: String,
    val name: String,
    val vClass: VehicleClass,
    val price: Long,
    val maxSpeed: Float,
    val accel: Float,
    val turnRate: Float,
    val maxHealth: Float,
    val width: Float,
    val length: Float,
    val defaultColor: Color,
    val stripeColor: Color? = null,
    val tagline: String
)

data class VehicleEntity(
    val id: Int,
    val specId: String,
    val x: Float,
    val y: Float,
    val angle: Float, // radians, 0 = facing right (+X)
    val speed: Float = 0f,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val color: Color,
    val health: Float,
    val maxHealth: Float,
    val isPolice: Boolean = false,
    val isMissionTarget: Boolean = false,
    val isAiTraffic: Boolean = false,
    val aiDirX: Float = 1f,
    val aiDirY: Float = 0f,
    val policeChaseCooldown: Float = 0f,
    val sirenPhase: Float = 0f,
    val brakeOn: Boolean = false,
    val drifting: Boolean = false
)

data class PedEntity(
    val id: Int,
    val x: Float,
    val y: Float,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val shirtColor: Color,
    val isGuard: Boolean = false,
    val isMissionTarget: Boolean = false,
    val health: Float = 40f,
    val maxHealth: Float = 40f,
    val fireCooldown: Float = 0f,
    val walkPhase: Float = 0f,
    val alertRange: Float = 260f
)

enum class PickupKind { CASH, HEALTH, ARMOR, MISSION_ITEM }

data class PickupEntity(
    val id: Int,
    val x: Float,
    val y: Float,
    val kind: PickupKind,
    val label: String = "",
    val value: Int = 500,
    val pulse: Float = 0f
)

data class Projectile(
    val id: Int,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val fromPlayer: Boolean,
    val damage: Float,
    val color: Color,
    val life: Float = 1.2f
)

data class Particle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val color: Color,
    val life: Float,
    val maxLife: Float
)

data class SkidMark(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val alpha: Float
)

data class CharacterSpec(
    val id: CharacterId,
    val accent: Color,
    val specialName: String,
    val specialDesc: String,
    val outfitColor: Color,
    val homeSpawn: Vec2
)

enum class MissionObjectiveType {
    REACH_POINT,
    COLLECT_CRATES,
    INTERCEPT_TARGETS,
    ESCAPE_WANTED,
    DELIVER_TO_ZONE
}

data class MissionStage(
    val title: String,
    val instruction: String,
    val type: MissionObjectiveType,
    val targetPoints: List<Vec2> = emptyList(),
    val spawnTargetsAsVehicles: Boolean = false,
    val spawnTargetsAsGuards: Boolean = false,
    val triggerWantedStars: Int = 0,
    val timeLimitSeconds: Float = 0f,
    val itemLabel: String = "LOOT"
)

data class MissionDef(
    val id: String,
    val order: Int,
    val title: String,
    val inspiredTag: String,
    val lead: CharacterId,
    val crewSummary: String,
    val briefing: String,
    val cashReward: Long,
    val respectReward: Long,
    val goldTimeSeconds: Int,
    val silverTimeSeconds: Int,
    val startLocation: Vec2,
    val spawnVehicleSpecId: String,
    val stages: List<MissionStage>,
    val isFinale: Boolean = false,
    val isSnowPrologue: Boolean = false
)

enum class MissionBannerKind {
    PASSED,
    BUSTED,
    WASTED,
    MISSION_FAILED
}

data class BannerState(
    val kind: MissionBannerKind,
    val title: String,
    val subtitle: String,
    val cashDelta: Long = 0L,
    val respectDelta: Long = 0L,
    val medal: MedalTier = MedalTier.NONE,
    val elapsedSeconds: Int = 0,
    val missionId: String? = null
)

data class MissionCompletionEvent(
    val missionId: String,
    val medal: MedalTier,
    val elapsedSeconds: Int,
    val cashReward: Long,
    val respectReward: Long
)

data class ActiveMissionState(
    val def: MissionDef,
    val stageIndex: Int,
    val elapsedSeconds: Float,
    val collectedCount: Int = 0,
    val requiredCount: Int = 1,
    val stageTimeRemaining: Float = 0f
) {
    val currentStage: MissionStage get() = def.stages[stageIndex.coerceIn(def.stages.indices)]
}

enum class HapticCue { LIGHT, IMPACT, WANTED, PASS, FAIL }

data class InputState(
    val moveX: Float = 0f,
    val moveY: Float = 0f,
    val gas: Boolean = false,
    val brake: Boolean = false,
    val sprint: Boolean = false,
    val fire: Boolean = false
)

data class GameHudSnapshot(
    val activeCharacter: CharacterId = CharacterId.MARCUS,
    val health: Float = 100f,
    val maxHealth: Float = 100f,
    val armor: Float = 50f,
    val maxArmor: Float = 100f,
    val specialCharge: Float = 100f,
    val specialActive: Boolean = false,
    val wantedStars: Int = 0,
    val evadingPolice: Boolean = false,
    val evasionProgress: Float = 0f,
    val inVehicle: Boolean = false,
    val vehicleName: String = "",
    val vehicleHealthPct: Float = 1f,
    val speedKmh: Int = 0,
    val nearVehiclePrompt: String? = null,
    val nearPayNSpray: Boolean = false,
    val districtName: String = "Grove South",
    val activeMission: ActiveMissionState? = null,
    val nearbyMissionStart: MissionDef? = null,
    val waypoint: Vec2? = null,
    val switchFlashAlpha: Float = 0f,
    val toastText: String? = null,
    val banner: BannerState? = null,
    val isSnowTint: Boolean = false,
    val frameTick: Long = 0L
)
