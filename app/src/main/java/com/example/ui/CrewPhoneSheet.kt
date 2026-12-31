package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.CharacterId
import com.example.data.MedalTier
import com.example.data.MissionProgressDoc
import com.example.data.PlayerProfileDoc
import com.example.game.GameEngine
import com.example.game.MissionCatalog
import com.example.game.MissionDef
import com.example.game.Vec2
import com.example.game.WorldMapData
import com.example.ui.theme.AsphaltCard
import com.example.ui.theme.AsphaltDark
import com.example.ui.theme.AsphaltElevated
import com.example.ui.theme.AsphaltOutline
import com.example.ui.theme.MoneyEmerald
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RexOrange
import com.example.ui.theme.SirenRed
import com.example.ui.theme.SunsetGold
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VincentBlue

enum class PhoneTab(val label: String, val icon: ImageVector) {
    MISSIONS("Missions", Icons.Rounded.Flag),
    GARAGE("Garage", Icons.Rounded.DirectionsCar),
    CREW("Crew", Icons.Rounded.Group),
    MAP("Map", Icons.Rounded.Map),
    ACCOUNT("Cloud", Icons.Rounded.AccountCircle)
}

@Composable
fun CrewPhoneOverlay(
    initialTab: PhoneTab,
    profile: PlayerProfileDoc,
    missionProgress: Map<String, MissionProgressDoc>,
    engine: GameEngine,
    userEmail: String?,
    onSelectMission: (MissionDef) -> Unit,
    onBuyOrSpawnCar: (String) -> Unit,
    onSwitchCharacter: (CharacterId) -> Unit,
    onUpgradeStat: (String) -> Unit,
    onRefillVitals: () -> Unit,
    onSetWaypoint: (Vec2) -> Unit,
    onFastTravel: (Vec2) -> Unit,
    onSignOut: () -> Unit,
    onClose: () -> Unit
) {
    var activeTab by remember { mutableStateOf(initialTab) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xDD06090E))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Phone Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AsphaltDark)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "SOL SANTOS PHONE",
                        style = MaterialTheme.typography.headlineLarge,
                        color = SunsetGold
                    )
                    Text(
                        text = "$${"%,d".format(profile.cash)}  •  ${missionProgress.values.count { it.completed }}/${MissionCatalog.allMissions.size} MISSIONS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MoneyEmerald
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_phone_button")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close phone", tint = Color.White)
                }
            }

            // Tab Content
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (activeTab) {
                    PhoneTab.MISSIONS -> MissionsTab(
                        missionProgress = missionProgress,
                        activeMissionId = engine.activeMission?.def?.id,
                        onLaunch = {
                            onSelectMission(it)
                            onClose()
                        }
                    )
                    PhoneTab.GARAGE -> GarageTab(
                        profile = profile,
                        onSelectVehicle = {
                            onBuyOrSpawnCar(it)
                            onClose()
                        }
                    )
                    PhoneTab.CREW -> CrewTab(
                        profile = profile,
                        onSwitch = {
                            onSwitchCharacter(it)
                            onClose()
                        },
                        onUpgrade = onUpgradeStat,
                        onRefill = {
                            onRefillVitals()
                            onClose()
                        }
                    )
                    PhoneTab.MAP -> InteractiveMapTab(
                        engine = engine,
                        missionProgress = missionProgress,
                        onSetWaypoint = {
                            onSetWaypoint(it)
                        },
                        onFastTravel = {
                            onFastTravel(it)
                            onClose()
                        }
                    )
                    PhoneTab.ACCOUNT -> AccountTab(
                        profile = profile,
                        completedCount = missionProgress.values.count { it.completed },
                        userEmail = userEmail,
                        onSignOut = onSignOut
                    )
                }
            }

            // Bottom Navigation Bar inside Phone
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AsphaltDark)
                    .border(width = 1.dp, color = AsphaltOutline)
                    .padding(vertical = 6.dp, horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                PhoneTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) SunsetGold.copy(alpha = 0.16f) else Color.Transparent)
                            .clickable { activeTab = tab }
                            .padding(vertical = 8.dp)
                            .testTag("phone_tab_${tab.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) SunsetGold else TextMuted,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (selected) SunsetGold else TextMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MissionsTab(
    missionProgress: Map<String, MissionProgressDoc>,
    activeMissionId: String?,
    onLaunch: (MissionDef) -> Unit
) {
    val doneCount = missionProgress.values.count { it.completed }
    val total = MissionCatalog.allMissions.size
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                color = AsphaltCard,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("STORY CAMPAIGN PROGRESS", style = MaterialTheme.typography.labelLarge, color = SunsetGold)
                        Text("${(doneCount * 100 / total)}%", style = MaterialTheme.typography.titleMedium, color = MoneyEmerald)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { doneCount.toFloat() / total.toFloat() },
                        color = MoneyEmerald,
                        trackColor = AsphaltElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }
            }
        }

        items(MissionCatalog.allMissions, key = { it.id }) { m ->
            val prog = missionProgress[m.id]
            val completed = prog?.completed == true
            val medal = MedalTier.fromRaw(prog?.bestMedal)
            val accent = characterColor(m.lead)
            val isActive = activeMissionId == m.id

            Surface(
                color = if (isActive) accent.copy(alpha = 0.14f) else AsphaltCard,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (isActive || m.isFinale) 1.5.dp else 1.dp,
                        color = if (m.isFinale) SunsetGold else if (isActive) accent else AsphaltOutline,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable { onLaunch(m) }
                    .testTag("mission_card_${m.id}")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(if (completed) MoneyEmerald.copy(alpha = 0.2f) else accent.copy(alpha = 0.2f))
                            .border(2.dp, if (completed) MoneyEmerald else accent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (completed) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Completed", tint = MoneyEmerald, modifier = Modifier.size(24.dp))
                        } else {
                            Text(
                                text = "${m.order}",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${m.inspiredTag}  •  ${m.crewSummary}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (m.isFinale) SunsetGold else accent
                        )
                        Text(
                            text = m.title.uppercase(),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "$${"%,d".format(m.cashReward)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MoneyEmerald
                            )
                            if (medal != MedalTier.NONE) {
                                Text(
                                    text = medal.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SunsetGold
                                )
                            }
                        }
                    }

                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Launch mission",
                        tint = if (completed) TextSecondary else SunsetGold,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun GarageTab(
    profile: PlayerProfileDoc,
    onSelectVehicle: (String) -> Unit
) {
    val cars = WorldMapData.vehicleSpecs.filter { it.id != "police_cruiser" }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(cars, key = { it.id }) { car ->
            val owned = car.id in profile.ownedVehicleIds || car.price == 0L
            val affordable = profile.cash >= car.price
            Surface(
                color = AsphaltCard,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, if (owned) MoneyEmerald.copy(alpha = 0.5f) else AsphaltOutline, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(car.defaultColor.copy(alpha = 0.25f))
                            .border(2.dp, car.defaultColor, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.DirectionsCar, contentDescription = null, tint = car.defaultColor, modifier = Modifier.size(26.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(car.name.uppercase(), style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text(car.tagline, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "SPD ${(car.maxSpeed * 0.28f).toInt()}  •  ARM ${car.maxHealth.toInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SunsetGold
                        )
                    }
                    Button(
                        onClick = { onSelectVehicle(car.id) },
                        enabled = owned || affordable,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (owned) MoneyEmerald else SunsetGold,
                            contentColor = ObsidianVoid
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(
                            text = if (owned) "SPAWN" else "$${car.price / 1000}K",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CrewTab(
    profile: PlayerProfileDoc,
    onSwitch: (CharacterId) -> Unit,
    onUpgrade: (String) -> Unit,
    onRefill: () -> Unit
) {
    val active = CharacterId.fromRaw(profile.activeCharacter)
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("PLAYABLE LEADS", style = MaterialTheme.typography.labelLarge, color = SunsetGold)
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CharacterId.entries.forEach { cid ->
                    val spec = WorldMapData.characters[cid]!!
                    val selected = cid == active
                    val preview = if (LocalInspectionMode.current) painterResource(characterDrawableRes(cid)) else null
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) spec.accent.copy(alpha = 0.2f) else AsphaltCard)
                            .border(if (selected) 2.dp else 1.dp, if (selected) spec.accent else AsphaltOutline, RoundedCornerShape(14.dp))
                            .clickable { onSwitch(cid) }
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AsyncImage(
                            model = characterDrawableRes(cid),
                            contentDescription = cid.displayName,
                            placeholder = preview,
                            error = preview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(60.dp)
                                .aspectRatio(1f)
                                .clip(CircleShape)
                                .border(2.dp, spec.accent, CircleShape)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(cid.displayName.uppercase(), style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text(spec.specialName, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = spec.accent, maxLines = 1)
                    }
                }
            }
        }

        item {
            Text("UPGRADES & GEAR", style = MaterialTheme.typography.labelLarge, color = SunsetGold)
            Spacer(modifier = Modifier.height(6.dp))
            UpgradeRow("Heavy Armor", Icons.Rounded.Shield, VincentBlue, profile.armorLevel) { onUpgrade("armorLevel") }
            Spacer(modifier = Modifier.height(8.dp))
            UpgradeRow("Street Driving", Icons.Rounded.Speed, MoneyEmerald, profile.drivingLevel) { onUpgrade("drivingLevel") }
            Spacer(modifier = Modifier.height(8.dp))
            UpgradeRow("Special Recharge", Icons.Rounded.Bolt, RexOrange, profile.specialLevel) { onUpgrade("specialLevel") }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onRefill,
                colors = ButtonDefaults.buttonColors(containerColor = MoneyEmerald, contentColor = ObsidianVoid),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Icon(Icons.Rounded.LocalHospital, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("FULL HEALTH & ARMOR REFILL ($1,500)", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
private fun UpgradeRow(
    title: String,
    icon: ImageVector,
    color: Color,
    level: Int,
    onBuy: () -> Unit
) {
    val max = level >= 5
    val cost = level * 35000L
    Surface(
        color = AsphaltCard,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(28.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title.uppercase(), style = MaterialTheme.typography.titleMedium, color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                    for (i in 1..5) {
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(20.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (i <= level) color else AsphaltElevated)
                        )
                    }
                }
            }
            Button(
                onClick = onBuy,
                enabled = !max,
                colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = ObsidianVoid),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text(
                    text = if (max) "MAX" else "$${cost / 1000}K",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun InteractiveMapTab(
    engine: GameEngine,
    missionProgress: Map<String, MissionProgressDoc>,
    onSetWaypoint: (Vec2) -> Unit,
    onFastTravel: (Vec2) -> Unit
) {
    var selectedPos by remember { mutableStateOf(engine.waypoint) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "TAP ANYWHERE ON SOL SANTOS TO SET GPS WAYPOINT",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0E3E5C))
                .border(2.dp, SunsetGold.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { tap ->
                            val wx = (tap.x / size.width) * WorldMapData.WORLD_WIDTH
                            val wy = (tap.y / size.height) * WorldMapData.WORLD_HEIGHT
                            val clamped = Vec2(wx.coerceIn(WorldMapData.OCEAN_WIDTH + 40f, WorldMapData.WORLD_WIDTH - 40f), wy.coerceIn(60f, WorldMapData.WORLD_HEIGHT - 60f))
                            selectedPos = clamped
                            onSetWaypoint(clamped)
                        }
                    }
            ) {
                val sx = size.width / WorldMapData.WORLD_WIDTH
                val sy = size.height / WorldMapData.WORLD_HEIGHT

                for (d in WorldMapData.districts) {
                    drawRect(
                        color = d.groundColor,
                        topLeft = Offset(d.minX * sx, d.minY * sy),
                        size = Size((d.maxX - d.minX) * sx, (d.maxY - d.minY) * sy)
                    )
                }
                for (r in WorldMapData.roads) {
                    drawLine(
                        color = Color(0xFF1F242D),
                        start = Offset(r.x1 * sx, r.y1 * sy),
                        end = Offset(r.x2 * sx, r.y2 * sy),
                        strokeWidth = (r.width * sx).coerceAtLeast(4f)
                    )
                }
                for (m in MissionCatalog.allMissions) {
                    val done = missionProgress[m.id]?.completed == true
                    val c = if (done) Color(0xFF64748B) else characterColor(m.lead)
                    drawCircle(c, 10f, Offset(m.startLocation.x * sx, m.startLocation.y * sy))
                }
                selectedPos?.let { wp ->
                    drawCircle(SunsetGold, 12f, Offset(wp.x * sx, wp.y * sy))
                    drawCircle(ObsidianVoid, 5f, Offset(wp.x * sx, wp.y * sy))
                }
                // Player marker
                drawCircle(Color.White, 10f, Offset(engine.playerX * sx, engine.playerY * sy))
                drawCircle(characterColor(engine.activeCharacter), 6f, Offset(engine.playerX * sx, engine.playerY * sy))
            }
        }

        val wp = selectedPos
        if (wp != null) {
            Button(
                onClick = { onFastTravel(wp) },
                colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianVoid),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("FAST TRAVEL TO WAYPOINT", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
private fun AccountTab(
    profile: PlayerProfileDoc,
    completedCount: Int,
    userEmail: String?,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = AsphaltCard,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("CLOUD SAVE ACTIVE", style = MaterialTheme.typography.labelLarge, color = MoneyEmerald)
                Text(profile.displayName.uppercase(), style = MaterialTheme.typography.headlineLarge, color = Color.White)
                if (!userEmail.isNullOrBlank()) {
                    Text(userEmail, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatMini("CASH", "$${"%,d".format(profile.cash)}", MoneyEmerald)
                    StatMini("RESPECT", "${profile.respectXp} XP", VincentBlue)
                    StatMini("MISSIONS", "$completedCount/${MissionCatalog.allMissions.size}", SunsetGold)
                    StatMini("MAX HEAT", "${profile.bestWantedEscaped}★", RexOrange)
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        OutlinedButton(
            onClick = onSignOut,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("sign_out_button")
        ) {
            Icon(Icons.Rounded.Logout, contentDescription = null, tint = SirenRed)
            Spacer(modifier = Modifier.width(8.dp))
            Text("SIGN OUT", style = MaterialTheme.typography.titleMedium, color = SirenRed)
        }
    }
}

@Composable
private fun StatMini(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextMuted)
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = color)
    }
}
