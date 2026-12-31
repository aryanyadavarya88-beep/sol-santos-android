package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.ui.theme.AsphaltCard
import com.example.ui.theme.MarcusGreen
import com.example.ui.theme.MoneyEmerald
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RexOrange
import com.example.ui.theme.SirenRed
import com.example.ui.theme.SunsetGold
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VincentBlue

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onPlayOffline: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var contentVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        contentVisible = true
        if (onPlayOffline == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val heroPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_hero_splash_1798713332889) else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        AsyncImage(
            model = R.drawable.img_hero_splash_1798713332889,
            contentDescription = "Sol Santos sunset skyline hero art",
            placeholder = heroPainter,
            error = heroPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Cinematic left-to-right + bottom noir gradient scrim for crisp landscape legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xBB0A0D12),
                        0.5f to Color(0x660A0D12),
                        1.0f to Color(0xEE0A0D12)
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 28.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            // Left: Edition Badge, Big Display Title & Crew Trio
            AnimatedVisibility(
                visible = contentVisible,
                enter = fadeIn() + slideInVertically { it / 5 },
                modifier = Modifier.weight(1.1f)
            ) {
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.Start
                ) {
                    Surface(
                        color = Color(0x990A0D12),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.border(1.dp, SunsetGold.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = SunsetGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "OPEN-WORLD HEIST CAMPAIGN",
                                style = MaterialTheme.typography.labelMedium,
                                color = SunsetGold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "SOL SANTOS",
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 62.sp, lineHeight = 58.sp),
                        color = Color.White
                    )

                    Text(
                        text = "3 LEADS  •  12 HEIST MISSIONS  •  5-STAR CHASES",
                        style = MaterialTheme.typography.labelLarge,
                        color = MoneyEmerald
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy((-10).dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CrewAvatarCircle(R.drawable.img_char_marcus_1798713332411, MarcusGreen, "Marcus portrait")
                        CrewAvatarCircle(R.drawable.img_char_vincent_1798713333317, VincentBlue, "Vincent portrait", isCenter = true)
                        CrewAvatarCircle(R.drawable.img_char_rex_1798713332603, RexOrange, "Rex portrait")
                    }
                }
            }

            // Right: Sign-In Action Card
            Surface(
                color = Color(0xCC0D1219),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .weight(0.9f)
                    .border(1.dp, SunsetGold.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "READY TO ROLL?",
                        style = MaterialTheme.typography.headlineLarge,
                        color = SunsetGold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Sign in to sync your story missions, heist cash, upgrades, and garage across devices.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    if (errorMessage != null) {
                        Surface(
                            color = SirenRed.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, SirenRed.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFFFB4B8),
                                modifier = Modifier.padding(10.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    if (onPlayOffline != null) {
                        Surface(
                            color = SunsetGold.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, SunsetGold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = "Cloud Save is disabled in this APK (no Firebase config). You can jump right in offline!",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = SunsetGold,
                                modifier = Modifier.padding(10.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onPlayOffline,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SunsetGold,
                                contentColor = ObsidianVoid
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("play_offline_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "PLAY OFFLINE",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Add Firebase config (google-services.json) to enable Google Sign-In & Cloud Save.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF8C98AA),
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Button(
                            onClick = {
                                errorMessage = null
                                isLoading = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isLoading = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isLoading = false
                                        errorMessage = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        isLoading = false
                                    }
                                )
                            },
                            enabled = !isLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SunsetGold,
                                contentColor = ObsidianVoid
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = ObsidianVoid,
                                    strokeWidth = 2.5.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "ENTERING...",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Login,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "SIGN IN WITH GOOGLE",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Cloud Save powered securely by Firebase",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF8C98AA)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CrewAvatarCircle(
    drawableRes: Int,
    ringColor: Color,
    contentDesc: String,
    isCenter: Boolean = false
) {
    val sizeDp = if (isCenter) 74.dp else 62.dp
    val previewPainter = if (LocalInspectionMode.current) painterResource(drawableRes) else null
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(AsphaltCard)
            .border(3.dp, ringColor, CircleShape)
    ) {
        AsyncImage(
            model = drawableRes,
            contentDescription = contentDesc,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .aspectRatio(1f)
        )
    }
}
