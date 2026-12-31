package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.CharacterId
import com.example.data.MedalTier
import com.example.game.BannerState
import com.example.game.GameHudSnapshot
import com.example.game.MissionBannerKind
import com.example.game.MissionDef
import com.example.game.WorldMapData
import com.example.ui.theme.ArmorBlue
import com.example.ui.theme.AsphaltCard
import com.example.ui.theme.AsphaltElevated
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.HudGlass
import com.example.ui.theme.MarcusGreen
import com.example.ui.theme.MoneyEmerald
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RexOrange
import com.example.ui.theme.SirenBlue
import com.example.ui.theme.SirenRed
import com.example.ui.theme.SpecialGold
import com.example.ui.theme.SunsetGold
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VincentBlue
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

fun characterDrawableRes(id: CharacterId): Int = when (id) {
    CharacterId.MARCUS -> R.drawable.img_char_marcus_1798713332411
    CharacterId.VINCENT -> R.drawable.img_char_vincent_1798713333317
    CharacterId.REX -> R.drawable.img_char_rex_1798713332603
}

fun characterColor(id: CharacterId): Color = when (id) {
    CharacterId.MARCUS -> MarcusGreen
    CharacterId.VINCENT -> VincentBlue
    CharacterId.REX -> RexOrange
}

@Composable
fun VitalBarsRow(
    snapshot: GameHudSnapshot,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(HudGlass)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        BarSegment(snapshot.health / snapshot.maxHealth.coerceAtLeast(1f), HealthGreen, Modifier.weight(1f))
        BarSegment(snapshot.armor / snapshot.maxArmor.coerceAtLeast(1f), ArmorBlue, Modifier.weight(1f))
        BarSegment(
            fraction = snapshot.specialCharge / 100f,
            color = if (snapshot.specialActive) Color.White else SpecialGold,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun BarSegment(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(7.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(color.copy(alpha = 0.22f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .background(color)
        )
    }
}

@Composable
fun WantedStarsRow(
    stars: Int,
    evading: Boolean,
    pulseTime: Float,
    modifier: Modifier = Modifier
) {
    if (stars <= 0) return
    val flashRed = sin(pulseTime * 11f) > 0f
    val activeColor = if (evading) Color.White.copy(alpha = if (flashRed) 0.95f else 0.4f)
    else if (flashRed) SirenRed else SirenBlue

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(HudGlass)
            .border(1.dp, activeColor.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        for (i in 1..5) {
            Icon(
                imageVector = if (i <= stars) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = "Wanted star $i",
                tint = if (i <= stars) activeColor else Color(0x55FFFFFF),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun VirtualThumbstick(
    onMoveChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val maxRadiusPx = 92f
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(136.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMoveChanged(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMoveChanged(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val raw = knobOffset + dragAmount
                        val dist = hypot(raw.x, raw.y)
                        val clamped = if (dist > maxRadiusPx) {
                            Offset(raw.x / dist * maxRadiusPx, raw.y / dist * maxRadiusPx)
                        } else raw
                        knobOffset = clamped
                        onMoveChanged(clamped.x / maxRadiusPx, clamped.y / maxRadiusPx)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(Color(0x440A0D12), radius = size.minDimension * 0.46f, center = c)
            drawCircle(Color(0x55FFFFFF), radius = size.minDimension * 0.46f, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(2.5f))
            drawCircle(Color(0x28FFFFFF), radius = size.minDimension * 0.2f, center = c)
        }
        Box(
            modifier = Modifier
                .offset { IntOffset(knobOffset.x.roundToInt(), knobOffset.y.roundToInt()) }
                .size(54.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(SunsetGold.copy(alpha = 0.85f), Color(0xBB1E293B))
                    )
                )
                .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
        )
    }
}

@Composable
fun HoldActionPad(
    label: String,
    icon: ImageVector,
    accent: Color,
    onPressedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    sizeDp: Int = 58
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    androidx.compose.runtime.LaunchedEffect(pressed) {
        onPressedChange(pressed)
    }

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(if (pressed) accent else HudGlass)
            .border(2.dp, if (pressed) Color.White else accent.copy(alpha = 0.85f), CircleShape)
            .clickable(interactionSource = interaction, indication = null) {},
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (pressed) ObsidianVoid else accent,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                color = if (pressed) ObsidianVoid else Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
fun CharacterSwitchWheelOverlay(
    current: CharacterId,
    onSelect: (CharacterId) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBB05080D))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = AsphaltCard,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .fillMaxWidth(0.78f)
                .border(1.5.dp, SunsetGold.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SWITCH CREW LEAD",
                        style = MaterialTheme.typography.headlineLarge,
                        color = SunsetGold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_switch_wheel")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextPrimary)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CharacterId.entries.forEach { cid ->
                        val spec = WorldMapData.characters[cid]!!
                        val selected = cid == current
                        val preview = if (LocalInspectionMode.current) painterResource(characterDrawableRes(cid)) else null
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) spec.accent.copy(alpha = 0.2f) else AsphaltElevated)
                                .border(if (selected) 2.5.dp else 1.dp, if (selected) spec.accent else Color(0xFF334155), RoundedCornerShape(16.dp))
                                .clickable {
                                    onSelect(cid)
                                    onDismiss()
                                }
                                .padding(10.dp)
                                .testTag("switch_char_${cid.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AsyncImage(
                                model = characterDrawableRes(cid),
                                contentDescription = "${cid.displayName} portrait",
                                placeholder = preview,
                                error = preview,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .aspectRatio(1f)
                                    .clip(CircleShape)
                                    .border(2.5.dp, spec.accent, CircleShape)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = cid.displayName.uppercase(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = spec.specialName,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = spec.accent,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MissionBriefingDialog(
    mission: MissionDef,
    onStart: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = characterColor(mission.lead)
    val preview = if (LocalInspectionMode.current) painterResource(characterDrawableRes(mission.lead)) else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC805080D))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = AsphaltCard,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .fillMaxWidth(0.76f)
                .border(1.5.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
                .clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AsyncImage(
                        model = characterDrawableRes(mission.lead),
                        contentDescription = "${mission.lead.displayName} briefing",
                        placeholder = preview,
                        error = preview,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .border(2.5.dp, accent, CircleShape)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MISSION ${mission.order}  •  ${mission.inspiredTag}",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent
                        )
                        Text(
                            text = mission.title.uppercase(),
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = mission.crewSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = mission.briefing,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AsphaltElevated)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("PAYOUT", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text(
                            "$${"%,d".format(mission.cashReward)}",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MoneyEmerald
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("GOLD TIME", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text(
                            "${mission.goldTimeSeconds}s",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = SunsetGold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("RESPECT", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text(
                            "+${mission.respectReward} XP",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = VincentBlue
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onStart,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = ObsidianVoid),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("start_mission_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "LAUNCH MISSION",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@Composable
fun BannerOverlay(
    banner: BannerState,
    onContinue: () -> Unit,
    onRetry: (() -> Unit)? = null
) {
    val isPass = banner.kind == MissionBannerKind.PASSED
    val titleColor = when (banner.kind) {
        MissionBannerKind.PASSED -> SunsetGold
        MissionBannerKind.BUSTED -> SirenBlue
        MissionBannerKind.WASTED, MissionBannerKind.MISSION_FAILED -> SirenRed
    }

    AnimatedVisibility(visible = true, enter = fadeIn() + scaleIn(initialScale = 0.88f), exit = fadeOut()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xBB05080D)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, Color(0xF00A0D12), Color(0xF00A0D12), Color.Transparent)
                        )
                    )
                    .padding(vertical = 28.dp, horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = banner.title,
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 58.sp),
                    color = titleColor,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = banner.subtitle.uppercase(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                if (isPass) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("CASH", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text("+$${"%,d".format(banner.cashDelta)}", style = MaterialTheme.typography.headlineMedium, color = MoneyEmerald)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("MEDAL", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text(
                                banner.medal.label,
                                style = MaterialTheme.typography.headlineMedium,
                                color = when (banner.medal) {
                                    MedalTier.GOLD -> SunsetGold
                                    MedalTier.SILVER -> Color(0xFFCBD5E1)
                                    else -> RexOrange
                                }
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("TIME", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text("${banner.elapsedSeconds}s", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (onRetry != null && !isPass) {
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianVoid),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(50.dp)
                        ) {
                            Text("RETRY", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                    Button(
                        onClick = onContinue,
                        colors = ButtonDefaults.buttonColors(containerColor = if (isPass) MoneyEmerald else AsphaltElevated, contentColor = if (isPass) ObsidianVoid else Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("banner_continue_button")
                    ) {
                        Text("CONTINUE", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }
    }
}

@Composable
fun VehicleActionCluster(
    inVehicle: Boolean,
    nearVehiclePrompt: String?,
    specialActive: Boolean,
    specialColor: Color,
    onGas: (Boolean) -> Unit,
    onBrake: (Boolean) -> Unit,
    onFire: (Boolean) -> Unit,
    onSprint: (Boolean) -> Unit,
    onEnterExit: () -> Unit,
    onSpecial: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top row: Special + Enter/Exit Car
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(if (specialActive) specialColor else HudGlass)
                    .border(2.dp, specialColor, CircleShape)
                    .clickable { onSpecial() }
                    .testTag("special_ability_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = "Special ability",
                    tint = if (specialActive) ObsidianVoid else specialColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            if (inVehicle || nearVehiclePrompt != null) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(if (inVehicle) SirenRed.copy(alpha = 0.25f) else MoneyEmerald.copy(alpha = 0.28f))
                        .border(2.dp, if (inVehicle) SirenRed else MoneyEmerald, CircleShape)
                        .clickable { onEnterExit() }
                        .testTag("enter_exit_car_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (inVehicle) Icons.Rounded.ExitToApp else Icons.Rounded.DirectionsCar,
                        contentDescription = if (inVehicle) "Exit vehicle" else "Enter vehicle",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        // Bottom row: Fire + Pedals or Sprint
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            HoldActionPad(
                label = "FIRE",
                icon = Icons.Rounded.GpsFixed,
                accent = SunsetGold,
                onPressedChange = onFire,
                sizeDp = 56,
                modifier = Modifier.testTag("fire_button")
            )
            if (inVehicle) {
                HoldActionPad(
                    label = "DRIFT",
                    icon = Icons.Rounded.Close,
                    accent = SirenRed,
                    onPressedChange = onBrake,
                    sizeDp = 58,
                    modifier = Modifier.testTag("brake_button")
                )
                HoldActionPad(
                    label = "GAS",
                    icon = Icons.Rounded.Speed,
                    accent = MoneyEmerald,
                    onPressedChange = onGas,
                    sizeDp = 68,
                    modifier = Modifier.testTag("gas_button")
                )
            } else {
                HoldActionPad(
                    label = "RUN",
                    icon = Icons.Rounded.DirectionsRun,
                    accent = VincentBlue,
                    onPressedChange = onSprint,
                    sizeDp = 64,
                    modifier = Modifier.testTag("sprint_button")
                )
            }
        }
    }
}
