package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.data.CharacterId
import com.example.data.MedalTier
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class GameEngine(
    private val onMissionCompleted: (MissionCompletionEvent) -> Unit,
    private val onWantedEscaped: (Int) -> Unit,
    private val onAmbientCashEarned: (Long) -> Unit,
    private val onHaptic: (HapticCue) -> Unit
) {
    // Player state
    var playerX = 2440f
        private set
    var playerY = 1220f
        private set
    var playerAngle = (PI / 2).toFloat()
        private set
    var playerWalkPhase = 0f
        private set
    var activeCharacter: CharacterId = CharacterId.MARCUS
        private set
    var health = 100f
        private set
    var maxHealth = 100f
        private set
    var armor = 50f
        private set
    var maxArmor = 100f
        private set
    var specialCharge = 100f
        private set
    var specialActive = false
        private set

    // Upgrade levels synced from cloud profile
    private var armorLevel = 1
    private var drivingLevel = 1
    private var specialLevel = 1

    // Camera state
    var camX = playerX
        private set
    var camY = playerY
        private set
    var camZoom = 1.0f
        private set
    var shakeAmount = 0f
        private set
    var switchFlashAlpha = 0f
        private set

    // Wanted state
    var wantedStars = 0
        private set
    private var highestWantedInChase = 0
    private var evasionTimer = 0f
    private var policeSpawnTimer = 0f
    private var fireCooldown = 0f

    private val worldLock = Any()

    // World entities
    val vehicles = mutableListOf<VehicleEntity>()
    val peds = mutableListOf<PedEntity>()
    val pickups = mutableListOf<PickupEntity>()
    val projectiles = mutableListOf<Projectile>()
    val particles = mutableListOf<Particle>()
    val skidMarks = mutableListOf<SkidMark>()
    private var nextEntityId = 100

    // Mission state
    var activeMission: ActiveMissionState? = null
        private set
    var completedMissionIds: Set<String> = emptySet()
    var waypoint: Vec2? = null
        private set

    // Transient UI feedback
    var banner: BannerState? = null
        private set
    private var toastText: String? = null
    private var toastTimer = 0f
    var worldTime = 0f
        private set
    private var frameTick = 0L

    // Vehicle driving reference
    var currentVehicleId: Int? = null
        private set
    val currentVehicle: VehicleEntity? get() = currentVehicleId?.let { id -> vehicles.firstOrNull { it.id == id } }

    private val trafficColors = listOf(
        Color(0xFFE11D48), Color(0xFF2563EB), Color(0xFFF59E0B), Color(0xFF10B981),
        Color(0xFF8B5CF6), Color(0xFFF4F4F5), Color(0xFF64748B), Color(0xFFEA580C),
        Color(0xFF06B6D4), Color(0xFF475569)
    )

    init {
        populateInitialWorld()
    }

    fun applyProfileStats(
        character: CharacterId,
        armorLvl: Int,
        drivingLvl: Int,
        specialLvl: Int,
        completedIds: Set<String>
    ) {
        activeCharacter = character
        armorLevel = armorLvl.coerceIn(1, 5)
        drivingLevel = drivingLvl.coerceIn(1, 5)
        specialLevel = specialLvl.coerceIn(1, 5)
        maxArmor = 60f + armorLevel * 20f
        armor = armor.coerceAtMost(maxArmor)
        completedMissionIds = completedIds
    }

    fun populateInitialWorld() {
        vehicles.clear()
        peds.clear()
        pickups.clear()
        projectiles.clear()
        particles.clear()
        skidMarks.clear()
        currentVehicleId = null

        // Spawn starter player coupe right beside player, facing south down Downtown canyon
        val starter = spawnVehicleInternal("veloce_gt", playerX + 64f, playerY + 40f, (PI / 2).toFloat())
        // Spawn a couple iconic parked vehicles at districts
        spawnVehicleInternal("sol_suv", 1420f, 820f, 0f)
        spawnVehicleInternal("sand_buggy", 3620f, 440f, (PI / 2).toFloat())
        spawnVehicleInternal("sol_spyder", 2040f, 1780f, 0f)
        spawnVehicleInternal("apex_muscle", 3120f, 2560f, (-PI / 2).toFloat())

        // Ambient traffic cars
        for (i in 0 until 14) {
            spawnTrafficCar(i)
        }

        // Ambient wandering pedestrians
        for (i in 0 until 20) {
            val rx = WorldMapData.roadVerticalXs.random()
            val side = if (Random.nextBoolean()) 90f else -90f
            val ry = Random.nextFloat() * (WorldMapData.WORLD_HEIGHT - 500f) + 250f
            peds.add(
                PedEntity(
                    id = nextEntityId++,
                    x = rx + side,
                    y = ry,
                    vx = 0f,
                    vy = if (Random.nextBoolean()) 34f else -34f,
                    shirtColor = trafficColors.random()
                )
            )
        }

        // Scattered ambient health/armor/cash pickups
        listOf(
            Vec2(1420f, 1780f) to PickupKind.CASH,
            Vec2(2100f, 1120f) to PickupKind.ARMOR,
            Vec2(3120f, 1780f) to PickupKind.HEALTH,
            Vec2(3840f, 1780f) to PickupKind.CASH,
            Vec2(1760f, 2460f) to PickupKind.HEALTH,
            Vec2(1080f, 1540f) to PickupKind.CASH,
            Vec2(3480f, 2460f) to PickupKind.ARMOR,
            Vec2(2440f, 420f) to PickupKind.CASH
        ).forEach { (pos, kind) ->
            pickups.add(
                PickupEntity(
                    id = nextEntityId++,
                    x = pos.x,
                    y = pos.y,
                    kind = kind,
                    value = if (kind == PickupKind.CASH) 1500 else 50
                )
            )
        }

        camX = playerX
        camY = playerY
        if (starter.id > 0) {
            showToast("SOL SANTOS READY — TAP CAR TO DRIVE")
        }
    }

    private fun spawnTrafficCar(index: Int) {
        val horizontal = index % 2 == 0
        val specId = listOf("veloce_gt", "apex_muscle", "sol_suv", "heist_van").random()
        val x: Float
        val y: Float
        val dirX: Float
        val dirY: Float
        if (horizontal) {
            y = WorldMapData.roadHorizontalYs.random() + if (Random.nextBoolean()) 32f else -32f
            x = Random.nextFloat() * 3200f + 1000f
            dirX = if (y % 64f < 32f) 1f else -1f
            dirY = 0f
        } else {
            x = WorldMapData.roadVerticalXs.random() + if (Random.nextBoolean()) 32f else -32f
            y = Random.nextFloat() * 2800f + 350f
            dirX = 0f
            dirY = if (x % 64f < 32f) 1f else -1f
        }
        val spec = WorldMapData.vehicleSpecMap[specId] ?: WorldMapData.vehicleSpecs.first()
        vehicles.add(
            VehicleEntity(
                id = nextEntityId++,
                specId = spec.id,
                x = x,
                y = y,
                angle = atan2(dirY, dirX),
                speed = 190f,
                color = trafficColors.random(),
                health = spec.maxHealth,
                maxHealth = spec.maxHealth,
                isAiTraffic = true,
                aiDirX = dirX,
                aiDirY = dirY
            )
        )
    }

    private fun spawnVehicleInternal(specId: String, x: Float, y: Float, angle: Float, colorOverride: Color? = null, missionTarget: Boolean = false): VehicleEntity {
        val spec = WorldMapData.vehicleSpecMap[specId] ?: WorldMapData.vehicleSpecs.first()
        val v = VehicleEntity(
            id = nextEntityId++,
            specId = spec.id,
            x = x,
            y = y,
            angle = angle,
            color = colorOverride ?: spec.defaultColor,
            health = spec.maxHealth,
            maxHealth = spec.maxHealth,
            isMissionTarget = missionTarget
        )
        vehicles.add(v)
        return v
    }

    fun switchCharacter(newChar: CharacterId) {
        if (newChar == activeCharacter) return
        activeCharacter = newChar
        specialActive = false
        switchFlashAlpha = 0.85f
        val home = WorldMapData.characters[newChar]?.homeSpawn ?: Vec2(playerX, playerY)
        // If not currently in a mission, teleport cleanly to their iconic district safehouse
        if (activeMission == null) {
            currentVehicleId = null
            playerX = home.x
            playerY = home.y
            camX = home.x
            camY = home.y
            spawnVehicleInternal(
                when (newChar) {
                    CharacterId.MARCUS -> "veloce_gt"
                    CharacterId.VINCENT -> "sol_spyder"
                    CharacterId.REX -> "sand_buggy"
                },
                home.x + 70f,
                home.y + 30f,
                0f
            )
            showToast("SWITCHED TO ${newChar.displayName.uppercase()}")
        } else {
            showToast("${newChar.displayName.uppercase()} TOOK THE LEAD!")
        }
        onHaptic(HapticCue.LIGHT)
    }

    fun spawnGarageVehicle(specId: String) {
        val spec = WorldMapData.vehicleSpecMap[specId] ?: return
        val spawnX = (playerX + cos(playerAngle) * 76f).coerceIn(WorldMapData.OCEAN_WIDTH + 90f, WorldMapData.WORLD_WIDTH - 100f)
        val spawnY = (playerY + sin(playerAngle) * 76f).coerceIn(120f, WorldMapData.WORLD_HEIGHT - 120f)
        val v = spawnVehicleInternal(specId, spawnX, spawnY, playerAngle)
        currentVehicleId = v.id
        showToast("DELIVERED: ${spec.name.uppercase()}")
        onHaptic(HapticCue.IMPACT)
    }

    fun setWaypoint(pos: Vec2?) {
        waypoint = pos
        if (pos != null) showToast("GPS WAYPOINT SET")
    }

    fun fastTravelTo(pos: Vec2) {
        val safeX = pos.x.coerceIn(WorldMapData.OCEAN_WIDTH + 100f, WorldMapData.WORLD_WIDTH - 120f)
        val safeY = pos.y.coerceIn(120f, WorldMapData.WORLD_HEIGHT - 120f)
        currentVehicle?.let { v ->
            val idx = vehicles.indexOfFirst { it.id == v.id }
            if (idx >= 0) {
                vehicles[idx] = v.copy(x = safeX, y = safeY, speed = 0f, vx = 0f, vy = 0f)
            }
        }
        playerX = safeX
        playerY = safeY
        camX = safeX
        camY = safeY
        switchFlashAlpha = 0.6f
        onHaptic(HapticCue.LIGHT)
    }

    fun refillArmorAndHealth() {
        health = maxHealth
        armor = maxArmor
        specialCharge = 100f
        showToast("HEALTH & ARMOR RESTORED")
        onHaptic(HapticCue.LIGHT)
    }

    fun startMission(def: MissionDef) {
        banner = null
        // Clear old mission items/targets
        pickups.removeAll { it.kind == PickupKind.MISSION_ITEM }
        vehicles.removeAll { it.isMissionTarget }
        peds.removeAll { it.isGuard || it.isMissionTarget }
        wantedStars = 0
        highestWantedInChase = 0
        evasionTimer = 0f
        health = maxHealth
        armor = maxArmor

        // Move player to mission start & spawn signature crew vehicle
        activeCharacter = def.lead
        val startX = def.startLocation.x
        val startY = def.startLocation.y
        playerX = startX
        playerY = startY
        camX = startX
        camY = startY
        val firstTarget = def.stages.firstOrNull()?.targetPoints?.firstOrNull()
        val startAngle = if (firstTarget != null) atan2(firstTarget.y - startY, firstTarget.x - startX) else (PI / 2).toFloat()
        playerAngle = startAngle
        val veh = spawnVehicleInternal(def.spawnVehicleSpecId, startX, startY, startAngle)
        currentVehicleId = veh.id
        switchFlashAlpha = 0.7f

        activeMission = ActiveMissionState(
            def = def,
            stageIndex = 0,
            elapsedSeconds = 0f
        )
        setupMissionStage(def.stages.first())
        showToast("MISSION: ${def.title.uppercase()}")
        onHaptic(HapticCue.IMPACT)
    }

    private fun setupMissionStage(stage: MissionStage) {
        pickups.removeAll { it.kind == PickupKind.MISSION_ITEM }
        vehicles.removeAll { it.isMissionTarget }
        peds.removeAll { it.isMissionTarget }

        var required = 1
        when (stage.type) {
            MissionObjectiveType.COLLECT_CRATES -> {
                stage.targetPoints.forEach { pt ->
                    pickups.add(
                        PickupEntity(
                            id = nextEntityId++,
                            x = pt.x,
                            y = pt.y,
                            kind = PickupKind.MISSION_ITEM,
                            label = stage.itemLabel,
                            value = 0
                        )
                    )
                }
                required = stage.targetPoints.size.coerceAtLeast(1)
            }
            MissionObjectiveType.INTERCEPT_TARGETS -> {
                if (stage.spawnTargetsAsVehicles) {
                    stage.targetPoints.forEach { pt ->
                        spawnVehicleInternal(
                            specId = if (activeMission?.def?.id == "m09_cargo_convoy" || activeMission?.def?.id == "m10_blitz_takedown") "heist_van" else "sol_suv",
                            x = pt.x,
                            y = pt.y,
                            angle = 0f,
                            colorOverride = Color(0xFFDC2626),
                            missionTarget = true
                        )
                    }
                    required = stage.targetPoints.size.coerceAtLeast(1)
                } else if (stage.spawnTargetsAsGuards) {
                    stage.targetPoints.forEach { pt ->
                        peds.add(
                            PedEntity(
                                id = nextEntityId++,
                                x = pt.x,
                                y = pt.y,
                                shirtColor = Color(0xFFEF4444),
                                isGuard = true,
                                isMissionTarget = true,
                                health = 65f,
                                maxHealth = 65f
                            )
                        )
                    }
                    required = stage.targetPoints.size.coerceAtLeast(1)
                }
            }
            MissionObjectiveType.REACH_POINT,
            MissionObjectiveType.DELIVER_TO_ZONE -> {
                required = 1
                waypoint = stage.targetPoints.firstOrNull()
            }
            MissionObjectiveType.ESCAPE_WANTED -> {
                required = 1
            }
        }

        if (stage.triggerWantedStars > wantedStars) {
            raiseWantedTo(stage.triggerWantedStars)
        }

        activeMission = activeMission?.copy(
            collectedCount = 0,
            requiredCount = required,
            stageTimeRemaining = stage.timeLimitSeconds
        )
        if (stage.targetPoints.isNotEmpty()) {
            waypoint = stage.targetPoints.first()
        }
    }

    fun abandonMission() {
        activeMission = null
        pickups.removeAll { it.kind == PickupKind.MISSION_ITEM }
        vehicles.removeAll { it.isMissionTarget }
        peds.removeAll { it.isMissionTarget }
        wantedStars = 0
        banner = null
        showToast("RETURNED TO FREE ROAM")
    }

    fun dismissBanner() {
        val prev = banner
        banner = null
        if (prev?.kind == MissionBannerKind.BUSTED || prev?.kind == MissionBannerKind.WASTED) {
            // Respawn player at hospital / safehouse cleanly
            val home = WorldMapData.characters[activeCharacter]?.homeSpawn ?: Vec2(3160f, 2720f)
            playerX = home.x
            playerY = home.y
            camX = home.x
            camY = home.y
            health = maxHealth
            armor = maxArmor * 0.5f
            wantedStars = 0
            currentVehicleId = null
            vehicles.removeAll { it.isPolice }
            switchFlashAlpha = 0.6f
        }
    }

    fun toggleSpecialAbility() {
        if (specialActive) {
            specialActive = false
        } else if (specialCharge >= 20f) {
            specialActive = true
            val name = WorldMapData.characters[activeCharacter]?.specialName ?: "SPECIAL"
            showToast("$name ACTIVE!")
            onHaptic(HapticCue.LIGHT)
        }
    }

    fun toggleEnterExitVehicle() {
        if (currentVehicleId != null) {
            val v = currentVehicle
            if (v != null) {
                playerX = v.x - sin(v.angle) * (WorldMapData.vehicleSpecMap[v.specId]?.width ?: 32f) * 1.4f
                playerY = v.y + cos(playerAngle) * 32f
            }
            currentVehicleId = null
            onHaptic(HapticCue.LIGHT)
            return
        }

        // Find nearest vehicle within reach
        val near = vehicles
            .filter { hypot(it.x - playerX, it.y - playerY) <= 105f }
            .minByOrNull { hypot(it.x - playerX, it.y - playerY) }

        if (near != null) {
            currentVehicleId = near.id
            val idx = vehicles.indexOfFirst { it.id == near.id }
            if (idx >= 0) {
                val updated = near.copy(isAiTraffic = false)
                vehicles[idx] = updated
                if (near.isPolice && wantedStars < 2) {
                    raiseWantedTo(2)
                } else if (near.isAiTraffic && wantedStars < 1 && Random.nextFloat() < 0.55f) {
                    raiseWantedTo(1)
                }
            }
            val specName = WorldMapData.vehicleSpecMap[near.specId]?.name ?: "Vehicle"
            showToast("JACKED: ${specName.uppercase()}")
            onHaptic(HapticCue.IMPACT)
        }
    }

    fun triggerPayNSpray() {
        val near = WorldMapData.payNSprays.firstOrNull { hypot(it.x - playerX, it.y - playerY) <= 135f }
        if (near != null) {
            currentVehicle?.let { v ->
                val idx = vehicles.indexOfFirst { it.id == v.id }
                if (idx >= 0) {
                    vehicles[idx] = v.copy(
                        health = v.maxHealth,
                        color = trafficColors.random()
                    )
                }
            }
            health = maxHealth
            armor = maxArmor
            if (wantedStars > 0) {
                val cleared = highestWantedInChase
                wantedStars = 0
                highestWantedInChase = 0
                evasionTimer = 0f
                vehicles.removeAll { it.isPolice }
                if (cleared > 0) onWantedEscaped(cleared)
            }
            spawnBurst(playerX, playerY, Color(0xFF2DC66D), 18)
            showToast("RESPRAYED & HEAT CLEARED!")
            onHaptic(HapticCue.PASS)
        }
    }

    fun fireAction() {
        if (fireCooldown > 0f || banner != null) return
        fireCooldown = if (specialActive && activeCharacter == CharacterId.VINCENT) 0.14f else 0.22f
        val angle = if (currentVehicle != null) currentVehicle!!.angle else playerAngle
        // Auto-aim gently toward nearest hostile guard or mission target vehicle within 420 units
        val target = findAutoAimTarget()
        val fireAngle = if (target != null) atan2(target.y - playerY, target.x - playerX) else angle
        val speed = 880f
        val dmg = if (specialActive && activeCharacter == CharacterId.REX) 44f else 28f
        val color = WorldMapData.characters[activeCharacter]?.accent ?: Color(0xFFF5B72F)
        projectiles.add(
            Projectile(
                id = nextEntityId++,
                x = playerX + cos(fireAngle) * 24f,
                y = playerY + sin(fireAngle) * 24f,
                vx = cos(fireAngle) * speed,
                vy = sin(fireAngle) * speed,
                fromPlayer = true,
                damage = dmg,
                color = color,
                life = 0.85f
            )
        )
        shakeAmount = max(shakeAmount, 3.5f)
        onHaptic(HapticCue.LIGHT)
    }

    private fun findAutoAimTarget(): Vec2? {
        val guardTarget = peds
            .filter { it.isGuard || it.isMissionTarget }
            .filter { hypot(it.x - playerX, it.y - playerY) < 420f }
            .minByOrNull { hypot(it.x - playerX, it.y - playerY) }
        if (guardTarget != null) return Vec2(guardTarget.x, guardTarget.y)

        val vehTarget = vehicles
            .filter { it.isMissionTarget || (wantedStars > 0 && it.isPolice) }
            .filter { hypot(it.x - playerX, it.y - playerY) < 440f }
            .minByOrNull { hypot(it.x - playerX, it.y - playerY) }
        if (vehTarget != null) return Vec2(vehTarget.x, vehTarget.y)

        return null
    }

    private fun raiseWantedTo(stars: Int) {
        val clamped = stars.coerceIn(0, 5)
        if (clamped > wantedStars) {
            wantedStars = clamped
            highestWantedInChase = max(highestWantedInChase, clamped)
            evasionTimer = 0f
            onHaptic(HapticCue.WANTED)
            showToast("WANTED LEVEL: ${"★".repeat(wantedStars)}")
        }
    }

    fun step(rawDt: Float, input: InputState): GameHudSnapshot = synchronized(worldLock) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        worldTime += dt
        frameTick++

        if (switchFlashAlpha > 0f) {
            switchFlashAlpha = (switchFlashAlpha - dt * 1.9f).coerceAtLeast(0f)
        }
        if (shakeAmount > 0f) {
            shakeAmount = (shakeAmount - dt * 26f).coerceAtLeast(0f)
        }
        if (toastTimer > 0f) {
            toastTimer -= dt
            if (toastTimer <= 0f) toastText = null
        }
        if (fireCooldown > 0f) fireCooldown -= dt

        // Update special ability meter
        if (specialActive) {
            val drain = 22f - specialLevel * 2.2f
            specialCharge = (specialCharge - drain * dt).coerceAtLeast(0f)
            if (specialCharge <= 0f) specialActive = false
        } else {
            val recharge = 5.5f + specialLevel * 1.6f
            specialCharge = (specialCharge + recharge * dt).coerceAtMost(100f)
        }

        // Slow-mo scaling for Vincent/Marcus special ability
        val worldDt = if (specialActive && activeCharacter == CharacterId.VINCENT) dt * 0.55f else dt

        if (banner == null) {
            if (input.fire) fireAction()
            updatePlayerAndVehicle(dt, input)
            updateTrafficAndMissionVehicles(worldDt)
            updatePoliceAI(worldDt)
            updatePeds(worldDt)
            updateProjectiles(worldDt)
            updatePickups(dt)
            updateMissionProgress(dt)
        }

        updateParticlesAndSkids(dt)
        updateCamera(dt)

        val curVeh = currentVehicle
        val curSpec = curVeh?.let { WorldMapData.vehicleSpecMap[it.specId] }
        val nearVeh = if (curVeh == null) {
            vehicles.firstOrNull { hypot(it.x - playerX, it.y - playerY) <= 105f }
                ?.let { WorldMapData.vehicleSpecMap[it.specId]?.name ?: "Vehicle" }
        } else null

        val nearPns = WorldMapData.payNSprays.any { hypot(it.x - playerX, it.y - playerY) <= 135f }
        val nearbyMission = if (activeMission == null) {
            MissionCatalog.allMissions.firstOrNull {
                hypot(it.startLocation.x - playerX, it.startLocation.y - playerY) <= 110f
            }
        } else null

        val evasionNeed = (6.5f + wantedStars * 2.2f)
        val evading = wantedStars > 0 && evasionTimer > 0.25f

        return GameHudSnapshot(
            activeCharacter = activeCharacter,
            health = health,
            maxHealth = maxHealth,
            armor = armor,
            maxArmor = maxArmor,
            specialCharge = specialCharge,
            specialActive = specialActive,
            wantedStars = wantedStars,
            evadingPolice = evading,
            evasionProgress = (evasionTimer / evasionNeed).coerceIn(0f, 1f),
            inVehicle = curVeh != null,
            vehicleName = curSpec?.name.orEmpty(),
            vehicleHealthPct = if (curVeh != null) (curVeh.health / curVeh.maxHealth).coerceIn(0f, 1f) else 1f,
            speedKmh = if (curVeh != null) (abs(curVeh.speed) * 0.28f).toInt() else 0,
            nearVehiclePrompt = nearVeh,
            nearPayNSpray = nearPns,
            districtName = WorldMapData.districtAt(Vec2(playerX, playerY)).name,
            activeMission = activeMission,
            nearbyMissionStart = nearbyMission,
            waypoint = waypoint,
            switchFlashAlpha = switchFlashAlpha,
            toastText = toastText,
            banner = banner,
            isSnowTint = activeMission?.def?.isSnowPrologue == true,
            frameTick = frameTick
        )
    }

    private fun updatePlayerAndVehicle(dt: Float, input: InputState) {
        val vehId = currentVehicleId
        if (vehId != null) {
            val idx = vehicles.indexOfFirst { it.id == vehId }
            if (idx < 0) {
                currentVehicleId = null
                return
            }
            val v = vehicles[idx]
            val spec = WorldMapData.vehicleSpecMap[v.specId] ?: return
            val driveBoost = 1f + (drivingLevel - 1) * 0.08f
            val specialBoost = when {
                specialActive && activeCharacter == CharacterId.MARCUS -> 1.32f
                specialActive && activeCharacter == CharacterId.REX -> 1.18f
                else -> 1f
            }

            var speed = v.speed
            var angle = v.angle
            val throttle = when {
                input.gas -> 1f
                input.brake -> -0.75f
                abs(input.moveY) > 0.25f && !input.gas && !input.brake -> -input.moveY
                else -> 0f
            }

            val topSpeed = spec.maxSpeed * driveBoost * specialBoost
            if (throttle > 0f) {
                speed += spec.accel * throttle * driveBoost * specialBoost * dt
            } else if (throttle < 0f) {
                speed += spec.accel * 1.15f * throttle * dt
            } else {
                speed *= (1f - 1.9f * dt).coerceAtLeast(0f)
            }
            speed = speed.coerceIn(-topSpeed * 0.4f, topSpeed)

            // Steering
            val steerStrength = if (abs(input.moveX) > 0.12f) input.moveX else 0f
            val speedFactor = (abs(speed) / 140f).coerceIn(0f, 1f)
            val turnSign = if (speed >= 0f) 1f else -1f
            val driftTurn = if (input.brake && abs(speed) > 160f) 1.45f else 1f
            val marcusTurn = if (specialActive && activeCharacter == CharacterId.MARCUS) 1.38f else 1f
            angle += steerStrength * spec.turnRate * driftTurn * marcusTurn * speedFactor * turnSign * dt

            // Lateral grip & drift feel
            val fwdX = cos(angle)
            val fwdY = sin(angle)
            val desiredVx = fwdX * speed
            val desiredVy = fwdY * speed
            val grip = if (input.brake && abs(speed) > 160f) 3.2f else if (specialActive && activeCharacter == CharacterId.MARCUS) 11.5f else 7.2f
            val newVx = v.vx + (desiredVx - v.vx) * (grip * dt).coerceAtMost(1f)
            val newVy = v.vy + (desiredVy - v.vy) * (grip * dt).coerceAtMost(1f)

            val prevX = v.x
            val prevY = v.y
            var nextX = (v.x + newVx * dt).coerceIn(WorldMapData.OCEAN_WIDTH + 32f, WorldMapData.WORLD_WIDTH - 40f)
            var nextY = (v.y + newVy * dt).coerceIn(40f, WorldMapData.WORLD_HEIGHT - 40f)

            // Building collisions
            val radius = spec.width * 0.62f
            var hitBuilding = false
            for (b in WorldMapData.buildings) {
                val closestX = nextX.coerceIn(b.x, b.x + b.w)
                val closestY = nextY.coerceIn(b.y, b.y + b.h)
                val dx = nextX - closestX
                val dy = nextY - closestY
                val distSq = dx * dx + dy * dy
                if (distSq < radius * radius) {
                    hitBuilding = true
                    val dist = kotlin.math.sqrt(distSq).coerceAtLeast(0.01f)
                    nextX = closestX + (dx / dist) * radius
                    nextY = closestY + (dy / dist) * radius
                }
            }

            if (hitBuilding && abs(speed) > 120f) {
                val impact = abs(speed)
                speed *= -0.25f
                shakeAmount = max(shakeAmount, (impact / 70f).coerceAtMost(11f))
                spawnBurst(nextX, nextY, Color(0xFFFDE047), 6)
                onHaptic(HapticCue.IMPACT)
            }

            val isDrifting = (abs(steerStrength) > 0.45f && abs(speed) > 250f) || (input.brake && abs(speed) > 170f)
            if (isDrifting) {
                val rearX = nextX - fwdX * (spec.length * 0.36f)
                val rearY = nextY - fwdY * (spec.length * 0.36f)
                val prevRearX = prevX - fwdX * (spec.length * 0.36f)
                val prevRearY = prevY - fwdY * (spec.length * 0.36f)
                skidMarks.add(SkidMark(prevRearX, prevRearY, rearX, rearY, 0.55f))
                if (skidMarks.size > 160) skidMarks.removeAt(0)
                if (Random.nextFloat() < 0.45f) {
                    particles.add(
                        Particle(rearX, rearY, Random.nextFloat() * 30f - 15f, Random.nextFloat() * 30f - 15f, 10f, Color(0xFFD6D3D1), 0.42f, 0.42f)
                    )
                }
            }

            vehicles[idx] = v.copy(
                x = nextX,
                y = nextY,
                angle = angle,
                speed = speed,
                vx = newVx,
                vy = newVy,
                brakeOn = input.brake || throttle < 0f,
                drifting = isDrifting
            )
            playerX = nextX
            playerY = nextY
            playerAngle = angle
        } else {
            // Camera-relative third-person on-foot movement (GTA 5 / Free Fire feel)
            val forwardInput = -input.moveY
            val turnInput = input.moveX
            if (abs(turnInput) > 0.14f) {
                playerAngle += turnInput * 2.6f * dt
            }
            val moveAmt = hypot(turnInput, forwardInput).coerceAtMost(1f)
            if (moveAmt > 0.08f) {
                val sprintBoost = if (input.sprint) 1.55f else 1f
                val footSpeed = 205f * sprintBoost
                val fwdX = cos(playerAngle)
                val fwdY = sin(playerAngle)
                val rightX = -fwdY
                val rightY = fwdX
                val rawDir = Vec2(fwdX * forwardInput + rightX * turnInput * 0.45f, fwdY * forwardInput + rightY * turnInput * 0.45f)
                val dir = rawDir.normalized()
                var nextX = (playerX + dir.x * footSpeed * moveAmt * dt).coerceIn(WorldMapData.OCEAN_WIDTH + 18f, WorldMapData.WORLD_WIDTH - 24f)
                var nextY = (playerY + dir.y * footSpeed * moveAmt * dt).coerceIn(24f, WorldMapData.WORLD_HEIGHT - 24f)
                val radius = 14f
                for (b in WorldMapData.buildings) {
                    val cx = nextX.coerceIn(b.x, b.x + b.w)
                    val cy = nextY.coerceIn(b.y, b.y + b.h)
                    val dx = nextX - cx
                    val dy = nextY - cy
                    val dSq = dx * dx + dy * dy
                    if (dSq < radius * radius) {
                        val d = kotlin.math.sqrt(dSq).coerceAtLeast(0.01f)
                        nextX = cx + (dx / d) * radius
                        nextY = cy + (dy / d) * radius
                    }
                }
                playerX = nextX
                playerY = nextY
                playerWalkPhase += dt * (if (input.sprint) 13f else 8.5f)
            }
        }
    }

    private fun updateTrafficAndMissionVehicles(dt: Float) {
        val playerCar = currentVehicle
        val toRemove = mutableListOf<Int>()

        for (i in vehicles.indices) {
            val v = vehicles[i]
            if (v.id == currentVehicleId || v.isPolice) continue

            if (v.isMissionTarget) {
                // Fleeing mission target drives away from player along roads/open ground
                val awayX = v.x - playerX
                val awayY = v.y - playerY
                val dist = hypot(awayX, awayY).coerceAtLeast(1f)
                val speed = if (dist < 620f) 260f else 155f
                val targetAngle = atan2(awayY, awayX)
                var nx = (v.x + cos(targetAngle) * speed * dt).coerceIn(WorldMapData.OCEAN_WIDTH + 80f, WorldMapData.WORLD_WIDTH - 80f)
                var ny = (v.y + sin(targetAngle) * speed * dt).coerceIn(80f, WorldMapData.WORLD_HEIGHT - 80f)
                for (b in WorldMapData.buildings) {
                    if (nx in b.x - 20f..b.x + b.w + 20f && ny in b.y - 20f..b.y + b.h + 20f) {
                        nx = v.x
                        ny = v.y + sin(targetAngle + 1.2f) * speed * dt
                    }
                }
                vehicles[i] = v.copy(x = nx, y = ny, angle = targetAngle, speed = speed)
            } else if (v.isAiTraffic) {
                var nx = v.x + v.aiDirX * v.speed * dt
                var ny = v.y + v.aiDirY * v.speed * dt
                if (nx < WorldMapData.OCEAN_WIDTH + 80f) nx = WorldMapData.WORLD_WIDTH - 120f
                if (nx > WorldMapData.WORLD_WIDTH - 80f) nx = WorldMapData.OCEAN_WIDTH + 120f
                if (ny < 100f) ny = WorldMapData.WORLD_HEIGHT - 120f
                if (ny > WorldMapData.WORLD_HEIGHT - 100f) ny = 120f
                vehicles[i] = v.copy(x = nx, y = ny)
            }

            // Player car ramming interaction
            if (playerCar != null && i < vehicles.size) {
                val other = vehicles[i]
                val d = hypot(other.x - playerCar.x, other.y - playerCar.y)
                if (d < 46f) {
                    val nx = (other.x - playerCar.x) / d.coerceAtLeast(1f)
                    val ny = (other.y - playerCar.y) / d.coerceAtLeast(1f)
                    val ramDmg = (abs(playerCar.speed) * 0.14f) * (if (specialActive && activeCharacter == CharacterId.REX) 2.2f else 1f)
                    val newHealth = other.health - ramDmg
                    vehicles[i] = other.copy(
                        x = other.x + nx * 18f,
                        y = other.y + ny * 18f,
                        health = newHealth
                    )
                    if (ramDmg > 15f) {
                        shakeAmount = max(shakeAmount, 7f)
                        spawnBurst(other.x, other.y, Color(0xFFFB923C), 10)
                        onHaptic(HapticCue.IMPACT)
                    }
                    if (newHealth <= 0f) {
                        spawnBurst(other.x, other.y, Color(0xFFFF6B00), 22)
                        if (other.isMissionTarget) {
                            onMissionTargetDefeated(other.x, other.y)
                        } else if (wantedStars < 2) {
                            raiseWantedTo(wantedStars + 1)
                        }
                        toRemove.add(other.id)
                    }
                }
            }
        }
        if (toRemove.isNotEmpty()) {
            vehicles.removeAll { it.id in toRemove }
        }
    }

    private fun updatePoliceAI(dt: Float) {
        if (wantedStars <= 0) {
            vehicles.removeAll { it.isPolice }
            evasionTimer = 0f
            return
        }

        val desiredCops = (1 + wantedStars).coerceAtMost(6)
        val currentCops = vehicles.count { it.isPolice }
        policeSpawnTimer -= dt
        if (currentCops < desiredCops && policeSpawnTimer <= 0f) {
            policeSpawnTimer = (3.8f - wantedStars * 0.45f).coerceAtLeast(1.4f)
            val spawnAngle = Random.nextFloat() * (2 * PI).toFloat()
            val spawnDist = 760f
            val sx = (playerX + cos(spawnAngle) * spawnDist).coerceIn(WorldMapData.OCEAN_WIDTH + 90f, WorldMapData.WORLD_WIDTH - 90f)
            val sy = (playerY + sin(spawnAngle) * spawnDist).coerceIn(90f, WorldMapData.WORLD_HEIGHT - 90f)
            val spec = WorldMapData.vehicleSpecMap["police_cruiser"]!!
            vehicles.add(
                VehicleEntity(
                    id = nextEntityId++,
                    specId = spec.id,
                    x = sx,
                    y = sy,
                    angle = atan2(playerY - sy, playerX - sx),
                    color = spec.defaultColor,
                    health = spec.maxHealth,
                    maxHealth = spec.maxHealth,
                    isPolice = true,
                    sirenPhase = Random.nextFloat() * 6f
                )
            )
        }

        var anyCopClose = false
        for (i in vehicles.indices) {
            val cop = vehicles[i]
            if (!cop.isPolice || cop.id == currentVehicleId) continue
            val dx = playerX - cop.x
            val dy = playerY - cop.y
            val dist = hypot(dx, dy).coerceAtLeast(1f)
            if (dist < 460f) anyCopClose = true

            val targetAngle = atan2(dy, dx)
            val copSpeed = (340f + wantedStars * 38f).coerceAtMost(530f)
            var nx = cop.x + cos(targetAngle) * copSpeed * dt
            var ny = cop.y + sin(targetAngle) * copSpeed * dt

            // Slide smoothly around buildings
            for (b in WorldMapData.buildings) {
                val cx = nx.coerceIn(b.x, b.x + b.w)
                val cy = ny.coerceIn(b.y, b.y + b.h)
                val bdx = nx - cx
                val bdy = ny - cy
                val dSq = bdx * bdx + bdy * bdy
                if (dSq < 26f * 26f) {
                    val d = kotlin.math.sqrt(dSq).coerceAtLeast(0.01f)
                    nx = cx + (bdx / d) * 26f
                    ny = cy + (bdy / d) * 26f
                }
            }

            vehicles[i] = cop.copy(
                x = nx,
                y = ny,
                angle = targetAngle,
                speed = copSpeed,
                sirenPhase = cop.sirenPhase + dt * 11f
            )

            // Damage player if cruiser slams into player
            if (dist < 44f) {
                val rawDmg = (14f + wantedStars * 2.5f) * dt
                applyPlayerDamage(rawDmg)
                // Busted check if on foot & surrounded at low speed
                if (currentVehicleId == null && health <= 0f) {
                    triggerBanner(MissionBannerKind.BUSTED, "BUSTED", "SSPD apprehended you — stay fast!", null)
                }
            }
        }

        if (!anyCopClose) {
            evasionTimer += dt
            val needed = 6.5f + wantedStars * 2.2f
            if (evasionTimer >= needed) {
                val cleared = highestWantedInChase
                wantedStars = 0
                highestWantedInChase = 0
                evasionTimer = 0f
                vehicles.removeAll { it.isPolice }
                onWantedEscaped(cleared)
                showToast("ESCAPED THE COPS!")
                onHaptic(HapticCue.PASS)
            }
        } else {
            evasionTimer = (evasionTimer - dt * 1.6f).coerceAtLeast(0f)
        }
    }

    private fun updatePeds(dt: Float) {
        val toRemove = mutableListOf<Int>()
        for (i in peds.indices) {
            val p = peds[i]
            if (p.isGuard || p.isMissionTarget) {
                val dist = hypot(playerX - p.x, playerY - p.y)
                var cd = p.fireCooldown - dt
                if (dist < p.alertRange && cd <= 0f) {
                    cd = 1.25f
                    val ang = atan2(playerY - p.y, playerX - p.x)
                    projectiles.add(
                        Projectile(
                            id = nextEntityId++,
                            x = p.x,
                            y = p.y,
                            vx = cos(ang) * 480f,
                            vy = sin(ang) * 480f,
                            fromPlayer = false,
                            damage = 9f,
                            color = Color(0xFFFF4D4F),
                            life = 1.1f
                        )
                    )
                }
                peds[i] = p.copy(fireCooldown = cd, walkPhase = p.walkPhase + dt * 2f)
            } else {
                var ny = p.y + p.vy * dt
                if (ny < 120f || ny > WorldMapData.WORLD_HEIGHT - 120f) {
                    peds[i] = p.copy(vy = -p.vy)
                } else {
                    peds[i] = p.copy(y = ny, walkPhase = p.walkPhase + dt * 5f)
                }
            }
        }
        if (toRemove.isNotEmpty()) peds.removeAll { it.id in toRemove }
    }

    private fun updateProjectiles(dt: Float) {
        val removeIds = mutableSetOf<Int>()
        val deadPeds = mutableSetOf<Int>()
        val deadVehicles = mutableSetOf<Int>()

        for (i in projectiles.indices) {
            val pr = projectiles[i]
            val nx = pr.x + pr.vx * dt
            val ny = pr.y + pr.vy * dt
            val life = pr.life - dt
            if (life <= 0f) {
                removeIds.add(pr.id)
                continue
            }

            if (pr.fromPlayer) {
                // Check hit against hostile peds
                val hitPed = peds.firstOrNull { (it.isGuard || it.isMissionTarget) && hypot(it.x - nx, it.y - ny) < 26f }
                if (hitPed != null) {
                    val idx = peds.indexOfFirst { it.id == hitPed.id }
                    if (idx >= 0) {
                        val remHp = hitPed.health - pr.damage
                        spawnBurst(nx, ny, Color(0xFFF5B72F), 7)
                        if (remHp <= 0f) {
                            deadPeds.add(hitPed.id)
                            if (hitPed.isMissionTarget) onMissionTargetDefeated(hitPed.x, hitPed.y)
                        } else {
                            peds[idx] = hitPed.copy(health = remHp)
                        }
                    }
                    removeIds.add(pr.id)
                    continue
                }

                // Check hit against mission target vehicles or police
                val hitVeh = vehicles.firstOrNull {
                    it.id != currentVehicleId && (it.isMissionTarget || it.isPolice) && hypot(it.x - nx, it.y - ny) < 34f
                }
                if (hitVeh != null) {
                    val idx = vehicles.indexOfFirst { it.id == hitVeh.id }
                    if (idx >= 0) {
                        val remHp = hitVeh.health - pr.damage
                        spawnBurst(nx, ny, Color(0xFFFB923C), 8)
                        if (remHp <= 0f) {
                            deadVehicles.add(hitVeh.id)
                            spawnBurst(hitVeh.x, hitVeh.y, Color(0xFFFF5500), 24)
                            shakeAmount = max(shakeAmount, 9f)
                            onHaptic(HapticCue.IMPACT)
                            if (hitVeh.isMissionTarget) onMissionTargetDefeated(hitVeh.x, hitVeh.y)
                            else if (hitVeh.isPolice) {
                                onAmbientCashEarned(500L)
                                if (wantedStars < 5) raiseWantedTo(min(5, wantedStars + 1))
                            }
                        } else {
                            vehicles[idx] = hitVeh.copy(health = remHp)
                        }
                    }
                    removeIds.add(pr.id)
                    continue
                }
            } else {
                if (hypot(playerX - nx, playerY - ny) < 22f) {
                    applyPlayerDamage(pr.damage)
                    removeIds.add(pr.id)
                    continue
                }
            }

            projectiles[i] = pr.copy(x = nx, y = ny, life = life)
        }

        if (removeIds.isNotEmpty()) projectiles.removeAll { it.id in removeIds }
        if (deadPeds.isNotEmpty()) peds.removeAll { it.id in deadPeds }
        if (deadVehicles.isNotEmpty()) vehicles.removeAll { it.id in deadVehicles }
    }

    private fun applyPlayerDamage(rawDmg: Float) {
        val dmg = if (specialActive && activeCharacter == CharacterId.REX) rawDmg * 0.35f
        else if (currentVehicleId != null) rawDmg * 0.55f
        else rawDmg
        if (armor > 0f) {
            val absorbed = min(armor, dmg)
            armor -= absorbed
            val leftover = dmg - absorbed
            health = (health - leftover).coerceAtLeast(0f)
        } else {
            health = (health - dmg).coerceAtLeast(0f)
        }
        if (health <= 0f && banner == null) {
            if (activeMission != null) {
                triggerBanner(MissionBannerKind.WASTED, "WASTED", "Mission failed — retry from your phone.", activeMission?.def?.id)
            } else {
                triggerBanner(MissionBannerKind.WASTED, "WASTED", "Recovered at Sol Santos Medical.", null)
            }
        }
    }

    private fun updatePickups(dt: Float) {
        val collected = mutableListOf<Int>()
        for (i in pickups.indices) {
            val pk = pickups[i]
            pickups[i] = pk.copy(pulse = pk.pulse + dt * 4.5f)
            if (hypot(pk.x - playerX, pk.y - playerY) < 48f) {
                collected.add(pk.id)
                when (pk.kind) {
                    PickupKind.CASH -> {
                        onAmbientCashEarned(pk.value.toLong())
                        spawnBurst(pk.x, pk.y, Color(0xFF2DC66D), 12)
                        showToast("+$${pk.value}")
                    }
                    PickupKind.HEALTH -> {
                        health = (health + pk.value).coerceAtMost(maxHealth)
                        spawnBurst(pk.x, pk.y, Color(0xFF4CD964), 10)
                        showToast("HEALTH +${pk.value}")
                    }
                    PickupKind.ARMOR -> {
                        armor = (armor + pk.value).coerceAtMost(maxArmor)
                        spawnBurst(pk.x, pk.y, Color(0xFF4FC3F7), 10)
                        showToast("ARMOR +${pk.value}")
                    }
                    PickupKind.MISSION_ITEM -> {
                        spawnBurst(pk.x, pk.y, Color(0xFFFACC15), 16)
                        showToast("SECURED: ${pk.label}")
                        onMissionTargetDefeated(pk.x, pk.y)
                    }
                }
                onHaptic(HapticCue.LIGHT)
            }
        }
        if (collected.isNotEmpty()) pickups.removeAll { it.id in collected }
    }

    private fun onMissionTargetDefeated(x: Float, y: Float) {
        val m = activeMission ?: return
        val newCount = m.collectedCount + 1
        activeMission = m.copy(collectedCount = newCount)
        spawnBurst(x, y, Color(0xFFF5B72F), 14)
        if (newCount >= m.requiredCount) {
            advanceMissionStage()
        } else {
            showToast("${newCount}/${m.requiredCount} COMPLETE")
        }
    }

    private fun updateMissionProgress(dt: Float) {
        val m = activeMission ?: return
        val stage = m.currentStage
        val elapsed = m.elapsedSeconds + dt
        var timeRem = m.stageTimeRemaining
        if (timeRem > 0f) {
            timeRem -= dt
            if (timeRem <= 0f) {
                triggerBanner(MissionBannerKind.MISSION_FAILED, "MISSION FAILED", "Time expired — run it back!", m.def.id)
                activeMission = null
                return
            }
        }
        activeMission = m.copy(elapsedSeconds = elapsed, stageTimeRemaining = timeRem)

        when (stage.type) {
            MissionObjectiveType.REACH_POINT,
            MissionObjectiveType.DELIVER_TO_ZONE -> {
                val target = stage.targetPoints.firstOrNull() ?: return
                if (hypot(playerX - target.x, playerY - target.y) < 76f) {
                    advanceMissionStage()
                }
            }
            MissionObjectiveType.ESCAPE_WANTED -> {
                if (wantedStars == 0) {
                    advanceMissionStage()
                }
            }
            MissionObjectiveType.COLLECT_CRATES,
            MissionObjectiveType.INTERCEPT_TARGETS -> {
                // Updated via onMissionTargetDefeated
                val nextTarget = when (stage.type) {
                    MissionObjectiveType.COLLECT_CRATES -> pickups.firstOrNull { it.kind == PickupKind.MISSION_ITEM }?.let { Vec2(it.x, it.y) }
                    else -> vehicles.firstOrNull { it.isMissionTarget }?.let { Vec2(it.x, it.y) }
                        ?: peds.firstOrNull { it.isMissionTarget }?.let { Vec2(it.x, it.y) }
                }
                if (nextTarget != null) waypoint = nextTarget
            }
        }
    }

    private fun advanceMissionStage() {
        val m = activeMission ?: return
        val nextIndex = m.stageIndex + 1
        if (nextIndex >= m.def.stages.size) {
            val totalSec = m.elapsedSeconds.toInt().coerceAtLeast(1)
            val medal = when {
                totalSec <= m.def.goldTimeSeconds -> MedalTier.GOLD
                totalSec <= m.def.silverTimeSeconds -> MedalTier.SILVER
                else -> MedalTier.BRONZE
            }
            val event = MissionCompletionEvent(
                missionId = m.def.id,
                medal = medal,
                elapsedSeconds = totalSec,
                cashReward = m.def.cashReward,
                respectReward = m.def.respectReward
            )
            activeMission = null
            waypoint = null
            banner = BannerState(
                kind = MissionBannerKind.PASSED,
                title = "MISSION PASSED",
                subtitle = m.def.title,
                cashDelta = m.def.cashReward,
                respectDelta = m.def.respectReward,
                medal = medal,
                elapsedSeconds = totalSec,
                missionId = m.def.id
            )
            onHaptic(HapticCue.PASS)
            onMissionCompleted(event)
        } else {
            activeMission = m.copy(stageIndex = nextIndex)
            setupMissionStage(m.def.stages[nextIndex])
            showToast("STAGE ${nextIndex + 1}: ${m.def.stages[nextIndex].title}")
            onHaptic(HapticCue.LIGHT)
        }
    }

    private fun triggerBanner(kind: MissionBannerKind, title: String, subtitle: String, missionId: String?) {
        banner = BannerState(kind = kind, title = title, subtitle = subtitle, missionId = missionId)
        onHaptic(HapticCue.FAIL)
    }

    private fun spawnBurst(x: Float, y: Float, color: Color, count: Int) {
        repeat(count) {
            val ang = Random.nextFloat() * (2 * PI).toFloat()
            val spd = Random.nextFloat() * 140f + 40f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = cos(ang) * spd,
                    vy = sin(ang) * spd,
                    size = Random.nextFloat() * 6f + 4f,
                    color = color,
                    life = 0.45f,
                    maxLife = 0.45f
                )
            )
        }
    }

    private fun updateParticlesAndSkids(dt: Float) {
        for (i in particles.indices.reversed()) {
            val p = particles[i]
            val nl = p.life - dt
            if (nl <= 0f) particles.removeAt(i)
            else particles[i] = p.copy(x = p.x + p.vx * dt, y = p.y + p.vy * dt, life = nl)
        }
        for (i in skidMarks.indices.reversed()) {
            val s = skidMarks[i]
            val na = s.alpha - dt * 0.08f
            if (na <= 0.02f) skidMarks.removeAt(i)
            else skidMarks[i] = s.copy(alpha = na)
        }
    }

    private fun updateCamera(dt: Float) {
        val veh = currentVehicle
        val lookAheadX = if (veh != null) veh.vx * 0.28f else 0f
        val lookAheadY = if (veh != null) veh.vy * 0.28f else 0f
        val targetX = playerX + lookAheadX
        val targetY = playerY + lookAheadY
        val lerp = (dt * 7.5f).coerceAtMost(1f)
        camX += (targetX - camX) * lerp
        camY += (targetY - camY) * lerp

        val speed = if (veh != null) abs(veh.speed) else 0f
        val targetZoom = (1.05f - (speed / 1200f) * 0.34f).coerceIn(0.68f, 1.05f)
        camZoom += (targetZoom - camZoom) * (dt * 4f).coerceAtMost(1f)
    }

    private fun showToast(text: String) {
        toastText = text
        toastTimer = 2.6f
    }

    fun snapshotForRender(): RenderWorldSnapshot = synchronized(worldLock) {
        RenderWorldSnapshot(
            playerX = playerX,
            playerY = playerY,
            playerAngle = playerAngle,
            playerWalkPhase = playerWalkPhase,
            activeCharacter = activeCharacter,
            currentVehicleId = currentVehicleId,
            specialActive = specialActive,
            inMission = activeMission != null,
            isSnow = activeMission?.def?.isSnowPrologue == true,
            completedMissionIds = completedMissionIds,
            waypoint = waypoint,
            worldTime = worldTime,
            shakeAmount = shakeAmount,
            vehicles = vehicles.toList(),
            peds = peds.toList(),
            pickups = pickups.toList(),
            projectiles = projectiles.toList(),
            particles = particles.toList(),
            skidMarks = skidMarks.toList()
        )
    }
}

data class RenderWorldSnapshot(
    val playerX: Float,
    val playerY: Float,
    val playerAngle: Float,
    val playerWalkPhase: Float,
    val activeCharacter: CharacterId,
    val currentVehicleId: Int?,
    val specialActive: Boolean,
    val inMission: Boolean,
    val isSnow: Boolean,
    val completedMissionIds: Set<String>,
    val waypoint: Vec2?,
    val worldTime: Float,
    val shakeAmount: Float,
    val vehicles: List<VehicleEntity>,
    val peds: List<PedEntity>,
    val pickups: List<PickupEntity>,
    val projectiles: List<Projectile>,
    val particles: List<Particle>,
    val skidMarks: List<SkidMark>
)
