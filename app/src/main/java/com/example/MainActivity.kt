package com.example

import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.example.auth.signOutUser
import com.example.data.GameRepository
import com.example.data.LocalOfflineGameStore
import com.example.data.PlayerProfileDoc
import com.example.data.UiState
import com.example.game.HapticCue
import com.example.game.InputState
import com.example.game.MissionCatalog
import com.example.ui.AuthScreen
import com.example.ui.BannerOverlay
import com.example.ui.CharacterSwitchWheelOverlay
import com.example.ui.CrewPhoneOverlay
import com.example.ui.MinimapCanvas
import com.example.ui.MissionBriefingDialog
import com.example.ui.PhoneTab
import com.example.ui.VehicleActionCluster
import com.example.ui.VirtualThumbstick
import com.example.ui.VitalBarsRow
import com.example.ui.WantedStarsRow
import com.example.ui.WorldCanvas
import com.example.ui.characterColor
import com.example.ui.characterDrawableRes
import com.example.ui.theme.HudGlass
import com.example.ui.theme.MoneyEmerald
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SirenRed
import com.example.ui.theme.SolSantosTheme
import com.example.ui.theme.SunsetGold
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.GameViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SolSantosTheme {
                SolSantosAppRoot()
            }
        }
    }
}

@Composable
private fun SolSantosAppRoot() {
    val context = LocalContext.current
    val firebaseReady = remember(context) { FirebaseApp.getApps(context).isNotEmpty() }
    if (!firebaseReady) {
        var playOffline by remember { mutableStateOf(false) }
        if (!playOffline) {
            AuthScreen(
                onAuthSuccess = {},
                onPlayOffline = { playOffline = true }
            )
        } else {
            key("offline_local") {
                val vm: GameViewModel = viewModel(
                    key = "offline_local",
                    factory = viewModelFactory {
                        initializer {
                            GameViewModel(
                                userId = "offline_local",
                                displayNameHint = "Driver",
                                repository = LocalOfflineGameStore(),
                                isOfflineOnly = true
                            )
                        }
                    }
                )
                GameScreen(
                    vm = vm,
                    userEmail = "Offline Mode (No Cloud Save)",
                    isOfflineMode = true,
                    onSignOutComplete = { playOffline = false }
                )
            }
        }
        return
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            val context = LocalContext.current
            val vm: GameViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        GameViewModel(
                            userId = user.uid,
                            displayNameHint = user.displayName ?: user.email?.substringBefore("@"),
                            repository = GameRepository(context)
                        )
                    }
                }
            )
            GameScreen(
                vm = vm,
                userEmail = user.email,
                onSignOutComplete = { currentUser = null }
            )
        }
    }
}

@Composable
private fun GameScreen(
    vm: GameViewModel,
    userEmail: String?,
    onSignOutComplete: () -> Unit,
    isOfflineMode: Boolean = false
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val missionsState by vm.missionsState.collectAsStateWithLifecycle()
    val snapshot by vm.hudSnapshot.collectAsStateWithLifecycle()
    val briefingMission by vm.briefingMission.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data ?: PlayerProfileDoc(displayName = "Driver")
    val missionMap = (missionsState as? UiState.Success)?.data ?: emptyMap()

    var showPhoneTab by remember { mutableStateOf<PhoneTab?>(null) }
    var showSwitchWheel by remember { mutableStateOf(false) }

    // Continuous touch inputs
    var moveX by remember { mutableFloatStateOf(0f) }
    var moveY by remember { mutableFloatStateOf(0f) }
    var gasPressed by remember { mutableStateOf(false) }
    var brakePressed by remember { mutableStateOf(false) }
    var sprintPressed by remember { mutableStateOf(false) }
    var firePressed by remember { mutableStateOf(false) }

    val paused = showPhoneTab != null || showSwitchWheel || briefingMission != null

    // Handle Android back press cleanly across overlays
    BackHandler(enabled = showPhoneTab != null || showSwitchWheel || briefingMission != null) {
        when {
            showPhoneTab != null -> showPhoneTab = null
            showSwitchWheel -> showSwitchWheel = false
            briefingMission != null -> vm.closeBriefing()
        }
    }

    // Haptics feedback stream
    LaunchedEffect(vm) {
        vm.haptics.collect { cue ->
            val constant = when (cue) {
                HapticCue.IMPACT, HapticCue.WANTED, HapticCue.FAIL -> HapticFeedbackConstants.LONG_PRESS
                HapticCue.LIGHT, HapticCue.PASS -> HapticFeedbackConstants.KEYBOARD_TAP
            }
            view.performHapticFeedback(constant)
        }
    }

    // 60 FPS Simulation Loop
    LaunchedEffect(paused) {
        if (paused) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos == 0L) lastNanos = nanos
                val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = nanos
                vm.stepFrame(
                    dt = dt,
                    input = InputState(
                        moveX = moveX,
                        moveY = moveY,
                        gas = gasPressed,
                        brake = brakePressed,
                        sprint = sprintPressed,
                        fire = firePressed
                    )
                )
            }
        }
    }

    val charColor = characterColor(snapshot.activeCharacter)
    val avatarPreview = if (LocalInspectionMode.current) painterResource(characterDrawableRes(snapshot.activeCharacter)) else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // Full-bleed open-world 2.5D Canvas
        WorldCanvas(engine = vm.engine, frameTick = snapshot.frameTick)

        // Top HUD Safe Area (respects camera cutout on left/right in landscape)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            // Left: Compact Landscape Minimap Radar + Health/Armor/Special bars + District
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                MinimapCanvas(
                    engine = vm.engine,
                    frameTick = snapshot.frameTick,
                    onTapOpenMap = { showPhoneTab = PhoneTab.MAP },
                    modifier = Modifier.size(width = 118.dp, height = 74.dp)
                )
                VitalBarsRow(
                    snapshot = snapshot,
                    modifier = Modifier.width(118.dp)
                )
                Surface(
                    color = HudGlass,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = snapshot.districtName.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = SunsetGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            // Center: Active Mission Strip / Quick Mission Chip (keeps center viewport wide open)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                val activeM = snapshot.activeMission
                if (activeM != null) {
                    val stage = activeM.currentStage
                    Surface(
                        color = HudGlass,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .widthIn(max = 420.dp)
                            .border(1.5.dp, SunsetGold.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${activeM.def.title.uppercase()}  •  ${stage.title}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SunsetGold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (activeM.requiredCount > 1) {
                                        "${stage.instruction} (${activeM.collectedCount}/${activeM.requiredCount})"
                                    } else stage.instruction,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (activeM.stageTimeRemaining > 0f) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${activeM.stageTimeRemaining.toInt()}s",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = if (activeM.stageTimeRemaining < 15f) SirenRed else SunsetGold
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Abandon mission",
                                tint = TextSecondary,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clickable { vm.abandonMission() }
                            )
                        }
                    }
                } else {
                    val nearbyM = snapshot.nearbyMissionStart
                    when {
                        nearbyM != null -> {
                            Button(
                                onClick = { vm.openBriefing(nearbyM) },
                                colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = ObsidianVoid),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.height(48.dp).testTag("nearby_mission_button")
                            ) {
                                Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("START: ${nearbyM.title.uppercase()}", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                        snapshot.nearPayNSpray -> {
                            Button(
                                onClick = { vm.engine.triggerPayNSpray() },
                                colors = ButtonDefaults.buttonColors(containerColor = MoneyEmerald, contentColor = ObsidianVoid),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.height(48.dp).testTag("pay_n_spray_button")
                            ) {
                                Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("PAY 'N' SPRAY", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                        snapshot.toastText != null -> {
                            Surface(
                                color = HudGlass,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                            ) {
                                Text(
                                    text = snapshot.toastText.orEmpty(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                        else -> {
                            val nextM = vm.nextRecommendedMission()
                            if (nextM != null) {
                                Surface(
                                    color = HudGlass,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .border(1.dp, characterColor(nextM.lead).copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                                        .clickable { vm.openBriefing(nextM) }
                                        .testTag("next_mission_chip")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Rounded.Flag, contentDescription = null, tint = characterColor(nextM.lead), modifier = Modifier.size(15.dp))
                                        Text(
                                            text = "NEXT: ${nextM.title.uppercase()}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Right: Cash Counter, Wanted Stars, Speedometer, Character Switch & Phone
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = HudGlass,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.border(1.dp, MoneyEmerald.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    ) {
                        Text(
                            text = "$${"%,d".format(profile.cash)}",
                            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 23.sp),
                            color = MoneyEmerald,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }

                    // Character Switch Button
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(HudGlass)
                            .border(2.5.dp, charColor, CircleShape)
                            .clickable { showSwitchWheel = true }
                            .testTag("open_switch_wheel_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = characterDrawableRes(snapshot.activeCharacter),
                            contentDescription = "Switch character",
                            placeholder = avatarPreview,
                            error = avatarPreview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(charColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = ObsidianVoid, modifier = Modifier.size(12.dp))
                        }
                    }

                    // Phone Hub Button
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(HudGlass)
                            .border(2.dp, SunsetGold, CircleShape)
                            .clickable { showPhoneTab = PhoneTab.MISSIONS }
                            .testTag("open_phone_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Smartphone,
                            contentDescription = "Open crew phone",
                            tint = SunsetGold,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                WantedStarsRow(
                    stars = snapshot.wantedStars,
                    evading = snapshot.evadingPolice,
                    pulseTime = vm.engine.worldTime
                )

                if (snapshot.inVehicle) {
                    Surface(
                        color = HudGlass,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${snapshot.speedKmh} KM/H  •  ${snapshot.vehicleName.uppercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // Bottom Two-Hand Controls Row: Thumbstick (Left) + Action/Pedal Cluster (Right)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 22.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            VirtualThumbstick(
                onMoveChanged = { mx, my ->
                    moveX = mx
                    moveY = my
                }
            )
            VehicleActionCluster(
                inVehicle = snapshot.inVehicle,
                nearVehiclePrompt = snapshot.nearVehiclePrompt,
                specialActive = snapshot.specialActive,
                specialColor = charColor,
                onGas = { gasPressed = it },
                onBrake = { brakePressed = it },
                onFire = { firePressed = it },
                onSprint = { sprintPressed = it },
                onEnterExit = { vm.engine.toggleEnterExitVehicle() },
                onSpecial = { vm.engine.toggleSpecialAbility() }
            )
        }

        // Transient Notice Pill (top-center so road, car & controls stay 100% clear)
        AnimatedVisibility(
            visible = notice != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 66.dp)
        ) {
            Surface(
                color = Color(0xCC1E293B),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .clickable { vm.dismissNotice() }
            ) {
                Text(
                    text = notice.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = SunsetGold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Dramatic Mission Banner (Passed / Busted / Wasted)
        snapshot.banner?.let { b ->
            val retryMission = b.missionId?.let { MissionCatalog.byId(it) }
            BannerOverlay(
                banner = b,
                onContinue = { vm.engine.dismissBanner() },
                onRetry = retryMission?.let { m -> { vm.launchMission(m) } }
            )
        }

        // Character Switch Wheel
        if (showSwitchWheel) {
            CharacterSwitchWheelOverlay(
                current = snapshot.activeCharacter,
                onSelect = { vm.switchCharacter(it) },
                onDismiss = { showSwitchWheel = false }
            )
        }

        // Mission Briefing Dialog
        briefingMission?.let { m ->
            MissionBriefingDialog(
                mission = m,
                onStart = { vm.launchMission(m) },
                onDismiss = { vm.closeBriefing() }
            )
        }

        // Full Crew Phone Overlay
        showPhoneTab?.let { tab ->
            CrewPhoneOverlay(
                initialTab = tab,
                profile = profile,
                missionProgress = missionMap,
                engine = vm.engine,
                userEmail = userEmail,
                onSelectMission = { vm.openBriefing(it) },
                onBuyOrSpawnCar = { vm.purchaseOrSpawnVehicle(it) },
                onSwitchCharacter = { vm.switchCharacter(it) },
                onUpgradeStat = { vm.upgradeStat(it) },
                onRefillVitals = { vm.refillArmorAndHealth() },
                onSetWaypoint = { vm.setWaypoint(it) },
                onFastTravel = { vm.fastTravel(it) },
                onSignOut = {
                    showPhoneTab = null
                    if (isOfflineMode) onSignOutComplete()
                    else signOutUser(credentialManager, scope, onSignOutComplete)
                },
                onClose = { showPhoneTab = null }
            )
        }
    }
}
