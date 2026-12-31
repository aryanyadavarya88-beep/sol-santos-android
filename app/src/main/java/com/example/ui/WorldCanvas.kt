package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.game.BuildingStyle
import com.example.game.GameEngine
import com.example.game.MissionCatalog
import com.example.game.MissionObjectiveType
import com.example.game.PickupKind
import com.example.game.Vec2
import com.example.game.WorldMapData
import com.example.ui.theme.BarlowCondensedFamily
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun WorldCanvas(
    engine: GameEngine,
    frameTick: Long,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier.fillMaxSize()) {
        // Use frameTick to guarantee redraw every simulation tick
        val _tick = frameTick
        val w = size.width
        val h = size.height
        val zoom = engine.camZoom
        val shakeX = if (engine.shakeAmount > 0.1f) (sin(engine.worldTime * 57f) * engine.shakeAmount) else 0f
        val shakeY = if (engine.shakeAmount > 0.1f) (cos(engine.worldTime * 63f) * engine.shakeAmount) else 0f
        val camX = engine.camX + shakeX
        val camY = engine.camY + shakeY
        val isSnow = engine.activeMission?.def?.isSnowPrologue == true

        val halfW = (w * 0.5f) / zoom
        val halfH = (h * 0.5f) / zoom

        // Ocean base background
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF0E4D75), Color(0xFF156B9A), Color(0xFF0D4468))
            )
        )

        withTransform({
            translate(left = w * 0.5f, top = h * 0.5f)
            scale(scaleX = zoom, scaleY = zoom, pivot = Offset.Zero)
            translate(left = -camX, top = -camY)
        }) {
            // Animated shoreline wave bands
            val waveShift = sin(engine.worldTime * 1.4f) * 14f
            drawRect(
                color = Color(0xFF1E88B5),
                topLeft = Offset(WorldMapData.OCEAN_WIDTH - 95f + waveShift, 0f),
                size = Size(120f, WorldMapData.WORLD_HEIGHT)
            )
            drawRect(
                color = Color(0x55FFFFFF),
                topLeft = Offset(WorldMapData.OCEAN_WIDTH - 22f + waveShift * 0.7f, 0f),
                size = Size(16f, WorldMapData.WORLD_HEIGHT)
            )

            // Districts ground fill
            for (d in WorldMapData.districts) {
                val baseColor = if (isSnow) Color(0xFFCFD8E3) else d.groundColor
                drawRect(
                    color = baseColor,
                    topLeft = Offset(d.minX, d.minY),
                    size = Size(d.maxX - d.minX, d.maxY - d.minY)
                )
            }

            // Subtle city block texture lines
            val blockColor = if (isSnow) Color(0x3394A3B8) else Color(0x18FFFFFF)
            for (gx in 600..4700 step 160) {
                drawLine(blockColor, Offset(gx.toFloat(), 0f), Offset(gx.toFloat(), WorldMapData.WORLD_HEIGHT), 1.5f)
            }
            for (gy in 0..3500 step 160) {
                drawLine(blockColor, Offset(560f, gy.toFloat()), Offset(WorldMapData.WORLD_WIDTH, gy.toFloat()), 1.5f)
            }

            // Sandy Flats Airstrip runway
            drawRect(
                color = Color(0xFF3A3F47),
                topLeft = Offset(3240f, 340f),
                size = Size(920f, 110f)
            )
            drawLine(
                color = Color(0xFFFACC15),
                start = Offset(3280f, 395f),
                end = Offset(4120f, 395f),
                strokeWidth = 6f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(34f, 26f), 0f)
            )

            // Roads: Sidewalk curb -> Asphalt -> Dashed yellow center divider
            for (r in WorldMapData.roads) {
                val roadColor = if (isSnow) Color(0xFF4B5563) else Color(0xFF262B33)
                val curbColor = if (isSnow) Color(0xFF94A3B8) else Color(0xFF6B7280)
                drawLine(curbColor, Offset(r.x1, r.y1), Offset(r.x2, r.y2), strokeWidth = r.width + 20f, cap = StrokeCap.Round)
                drawLine(roadColor, Offset(r.x1, r.y1), Offset(r.x2, r.y2), strokeWidth = r.width, cap = StrokeCap.Round)
                drawLine(
                    color = if (r.isHighway) Color(0xFFF5B72F) else Color(0xCCFFE082),
                    start = Offset(r.x1, r.y1),
                    end = Offset(r.x2, r.y2),
                    strokeWidth = if (r.isHighway) 4.5f else 3f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(28f, 24f), 0f)
                )
            }

            // Tire skid marks
            for (sk in engine.skidMarks) {
                drawLine(
                    color = Color(0xFF0A0A0A).copy(alpha = sk.alpha),
                    start = Offset(sk.x1, sk.y1),
                    end = Offset(sk.x2, sk.y2),
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )
            }

            // Pay 'N' Spray repair bays
            for (pns in WorldMapData.payNSprays) {
                val pulse = 0.5f + 0.5f * sin(engine.worldTime * 3.5f)
                drawCircle(
                    color = Color(0xFF2DC66D).copy(alpha = 0.16f + pulse * 0.12f),
                    radius = 74f + pulse * 8f,
                    center = Offset(pns.x, pns.y)
                )
                drawCircle(
                    color = Color(0xFF2DC66D),
                    radius = 52f,
                    center = Offset(pns.x, pns.y),
                    style = Stroke(width = 4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f))
                )
                val label = textMeasurer.measure(
                    "PAY 'N' SPRAY",
                    TextStyle(fontFamily = BarlowCondensedFamily, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF9DF0B8))
                )
                drawText(label, topLeft = Offset(pns.x - label.size.width / 2f, pns.y - label.size.height / 2f))
            }

            // Active GPS Dotted Route Line from player to waypoint
            val wp = engine.waypoint
            if (wp != null) {
                drawLine(
                    color = Color(0xFFF5B72F).copy(alpha = 0.85f),
                    start = Offset(engine.playerX, engine.playerY),
                    end = Offset(wp.x, wp.y),
                    strokeWidth = 8f,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 16f), -engine.worldTime * 48f)
                )
                val pulse = 0.5f + 0.5f * sin(engine.worldTime * 6f)
                drawCircle(
                    color = Color(0xFFF5B72F).copy(alpha = 0.25f + pulse * 0.2f),
                    radius = 58f + pulse * 14f,
                    center = Offset(wp.x, wp.y)
                )
                drawCircle(
                    color = Color(0xFFFACC15),
                    radius = 40f,
                    center = Offset(wp.x, wp.y),
                    style = Stroke(width = 5f)
                )
            }

            // Mission Start Markers in Free Roam
            if (engine.activeMission == null) {
                for (m in MissionCatalog.allMissions) {
                    val loc = m.startLocation
                    if (loc.x < camX - halfW - 120f || loc.x > camX + halfW + 120f || loc.y < camY - halfH - 120f || loc.y > camY + halfH + 120f) continue
                    val done = m.id in engine.completedMissionIds
                    val leadColor = WorldMapData.characters[m.lead]?.accent ?: Color(0xFFF5B72F)
                    val markerColor = if (done) Color(0xFF475569) else leadColor
                    val pulse = 0.5f + 0.5f * sin(engine.worldTime * 4f + m.order)
                    drawCircle(
                        color = markerColor.copy(alpha = if (done) 0.14f else 0.25f + pulse * 0.14f),
                        radius = 48f + pulse * 10f,
                        center = Offset(loc.x, loc.y)
                    )
                    drawCircle(
                        color = markerColor,
                        radius = 24f,
                        center = Offset(loc.x, loc.y)
                    )
                    val code = if (m.isFinale) "H" else m.lead.code
                    val txt = textMeasurer.measure(
                        code,
                        TextStyle(fontFamily = BarlowCondensedFamily, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0A0D12))
                    )
                    drawText(txt, topLeft = Offset(loc.x - txt.size.width / 2f, loc.y - txt.size.height / 2f))
                }
            }

            // Pickups (Cash, Health, Armor, Mission Bullion/Diamonds)
            for (pk in engine.pickups) {
                val pColor = when (pk.kind) {
                    PickupKind.CASH -> Color(0xFF2DC66D)
                    PickupKind.HEALTH -> Color(0xFF4CD964)
                    PickupKind.ARMOR -> Color(0xFF4FC3F7)
                    PickupKind.MISSION_ITEM -> Color(0xFFFACC15)
                }
                val glow = 0.5f + 0.5f * sin(pk.pulse)
                val r = if (pk.kind == PickupKind.MISSION_ITEM) 22f else 15f
                drawCircle(pColor.copy(alpha = 0.28f + glow * 0.22f), r + 10f + glow * 6f, Offset(pk.x, pk.y))
                drawCircle(pColor, r, Offset(pk.x, pk.y))
                drawCircle(Color.White.copy(alpha = 0.7f), r * 0.4f, Offset(pk.x, pk.y))
            }

            // Pedestrians & Hostile Guards
            for (ped in engine.peds) {
                val stride = sin(ped.walkPhase) * 4f
                drawCircle(Color(0x55000000), 12f, Offset(ped.x + 3f, ped.y + 4f))
                if (ped.isGuard || ped.isMissionTarget) {
                    drawCircle(Color(0x66FF3B47), 22f, Offset(ped.x, ped.y), style = Stroke(width = 3f))
                }
                drawCircle(ped.shirtColor, 11f, Offset(ped.x, ped.y + stride * 0.25f))
                drawCircle(Color(0xFFF1C27D), 5.5f, Offset(ped.x, ped.y))
            }

            // Vehicles
            for (v in engine.vehicles) {
                if (v.x < camX - halfW - 140f || v.x > camX + halfW + 140f || v.y < camY - halfH - 140f || v.y > camY + halfH + 140f) continue
                val spec = WorldMapData.vehicleSpecMap[v.specId] ?: continue
                drawVehicle(v, spec.width, spec.length, spec.stripeColor, engine.worldTime, v.id == engine.currentVehicleId)
            }

            // Player (on foot)
            if (engine.currentVehicleId == null) {
                val spec = WorldMapData.characters[engine.activeCharacter]
                val accent = spec?.accent ?: Color(0xFF34D399)
                drawCircle(accent.copy(alpha = if (engine.specialActive) 0.5f else 0.26f), if (engine.specialActive) 28f else 22f, Offset(engine.playerX, engine.playerY))
                drawCircle(Color(0x66000000), 13f, Offset(engine.playerX + 3f, engine.playerY + 4f))
                rotate(degrees = (engine.playerAngle * 180f / PI).toFloat(), pivot = Offset(engine.playerX, engine.playerY)) {
                    val armSwing = sin(engine.playerWalkPhase) * 4f
                    drawRoundRect(
                        color = spec?.outfitColor ?: accent,
                        topLeft = Offset(engine.playerX - 9f, engine.playerY - 12f + armSwing * 0.3f),
                        size = Size(18f, 24f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    // Head
                    drawCircle(Color(0xFFE0AC69), 7f, Offset(engine.playerX + 2f, engine.playerY))
                    // Accent visor/band
                    drawLine(accent, Offset(engine.playerX + 7f, engine.playerY - 4f), Offset(engine.playerX + 7f, engine.playerY + 4f), 3f)
                }
            }

            // Projectiles
            for (pr in engine.projectiles) {
                drawLine(
                    color = pr.color,
                    start = Offset(pr.x, pr.y),
                    end = Offset(pr.x - pr.vx * 0.03f, pr.y - pr.vy * 0.03f),
                    strokeWidth = if (pr.fromPlayer) 6f else 5f,
                    cap = StrokeCap.Round
                )
            }

            // 2.5D Extruded Buildings with Perspective Roof Shift & Ground Drop Shadow
            for (b in WorldMapData.buildings) {
                if (b.x + b.w < camX - halfW - 180f || b.x > camX + halfW + 180f || b.y + b.h < camY - halfH - 180f || b.y > camY + halfH + 180f) continue
                val shiftX = ((b.center.x - camX) / 1400f) * b.height * 0.85f
                val shiftY = ((b.center.y - camY) / 1400f) * b.height * 0.85f
                val roofX = b.x + shiftX
                val roofY = b.y + shiftY

                // Directional shadow on ground
                drawRect(
                    color = Color(0x55000000),
                    topLeft = Offset(b.x + 18f, b.y + 22f),
                    size = Size(b.w, b.h)
                )
                // Base walls
                drawRect(
                    color = b.sideColor,
                    topLeft = Offset(b.x, b.y),
                    size = Size(b.w, b.h)
                )
                // Roof quad extrusion edges (subtle side connectors)
                drawLine(b.sideColor, Offset(b.x, b.y), Offset(roofX, roofY), 4f)
                drawLine(b.sideColor, Offset(b.x + b.w, b.y), Offset(roofX + b.w, roofY), 4f)
                drawLine(b.sideColor, Offset(b.x, b.y + b.h), Offset(roofX, roofY + b.h), 4f)
                drawLine(b.sideColor, Offset(b.x + b.w, b.y + b.h), Offset(roofX + b.w, roofY + b.h), 4f)

                // Roof surface
                val roofFill = if (isSnow) Color(0xFFE2E8F0) else b.roofColor
                drawRect(
                    color = roofFill,
                    topLeft = Offset(roofX, roofY),
                    size = Size(b.w, b.h)
                )
                drawRect(
                    color = if (b.accentColor != Color.Transparent) b.accentColor.copy(alpha = 0.72f) else Color(0x33FFFFFF),
                    topLeft = Offset(roofX + 6f, roofY + 6f),
                    size = Size(b.w - 12f, b.h - 12f),
                    style = Stroke(width = 4f)
                )

                // Iconic rooftop details
                when (b.style) {
                    BuildingStyle.GLASS_TOWER -> {
                        drawCircle(Color(0x55FFFFFF), 34f, Offset(roofX + b.w * 0.5f, roofY + b.h * 0.5f), style = Stroke(4f))
                        val hTxt = textMeasurer.measure(
                            "H",
                            TextStyle(fontFamily = BarlowCondensedFamily, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xAAFFFFFF))
                        )
                        drawText(hTxt, topLeft = Offset(roofX + b.w * 0.5f - hTxt.size.width / 2f, roofY + b.h * 0.5f - hTxt.size.height / 2f))
                    }
                    BuildingStyle.MANSION -> {
                        // Turquoise hillside pool
                        drawRoundRect(
                            color = Color(0xFF0EA5E9),
                            topLeft = Offset(roofX + b.w * 0.62f, roofY + b.h * 0.25f),
                            size = Size(b.w * 0.26f, b.h * 0.5f),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                    }
                    BuildingStyle.BANK_VAULT -> {
                        drawRect(
                            color = Color(0xFFF5B72F).copy(alpha = 0.22f),
                            topLeft = Offset(roofX + b.w * 0.22f, roofY + b.h * 0.28f),
                            size = Size(b.w * 0.56f, b.h * 0.44f)
                        )
                    }
                    else -> {
                        drawRect(
                            color = Color(0x28000000),
                            topLeft = Offset(roofX + 24f, roofY + 24f),
                            size = Size(42f, 34f)
                        )
                    }
                }

                if (b.label != null) {
                    val lt = textMeasurer.measure(
                        b.label,
                        TextStyle(fontFamily = BarlowCondensedFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (isSnow) Color(0xFF1E293B) else Color(0xEEFFFFFF))
                    )
                    drawText(lt, topLeft = Offset(roofX + b.w * 0.5f - lt.size.width / 2f, roofY + 14f))
                }
            }

            // Palm trees gently swaying
            for (pt in WorldMapData.palmTrees) {
                if (pt.x < camX - halfW - 60f || pt.x > camX + halfW + 60f || pt.y < camY - halfH - 60f || pt.y > camY + halfH + 60f) continue
                val sway = sin(engine.worldTime * 1.8f + pt.seed) * 4f
                val rad = 26f * pt.scale
                drawCircle(Color(0x33000000), rad, Offset(pt.x + 12f, pt.y + 12f))
                for (f in 0 until 6) {
                    val a = f * (PI.toFloat() / 3f) + sway * 0.02f
                    val ex = pt.x + cos(a) * rad + sway
                    val ey = pt.y + sin(a) * rad
                    drawLine(
                        color = if (isSnow) Color(0xFF4B6B65) else Color(0xFF2D6A38),
                        start = Offset(pt.x, pt.y),
                        end = Offset(ex, ey),
                        strokeWidth = 9f * pt.scale,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(Color(0xFF5D4037), 5f * pt.scale, Offset(pt.x, pt.y))
            }

            // Particles (explosions, drift smoke, cash sparkles)
            for (p in engine.particles) {
                val ratio = (p.life / p.maxLife).coerceIn(0f, 1f)
                drawCircle(
                    color = p.color.copy(alpha = ratio),
                    radius = p.size * (0.5f + (1f - ratio) * 0.9f),
                    center = Offset(p.x, p.y)
                )
            }
        }

        // Special Ability Cinematic Tint
        if (engine.specialActive) {
            val accent = WorldMapData.characters[engine.activeCharacter]?.accent ?: Color(0xFFF5B72F)
            drawRect(color = accent.copy(alpha = 0.14f))
        }

        // Police Siren Red/Blue Screen Edge Flash when wanted
        if (engine.wantedStars > 0) {
            val flash = sin(engine.worldTime * 10f)
            val edgeColor = if (flash > 0f) Color(0x22FF3B47) else Color(0x222A7FFF)
            drawRect(color = edgeColor, style = Stroke(width = 22f))
        }

        // Off-screen GPS Waypoint Arrow Indicator
        val activeWp = engine.waypoint
        if (activeWp != null) {
            val dx = activeWp.x - engine.camX
            val dy = activeWp.y - engine.camY
            val dist = hypot(dx, dy)
            if (dist > 340f) {
                val ang = atan2(dy, dx)
                val edgeR = (minOf(w, h) * 0.36f)
                val ax = w * 0.5f + cos(ang) * edgeR
                val ay = h * 0.5f + sin(ang) * edgeR
                rotate(degrees = (ang * 180f / PI).toFloat(), pivot = Offset(ax, ay)) {
                    val arrow = Path().apply {
                        moveTo(ax + 18f, ay)
                        lineTo(ax - 12f, ay - 12f)
                        lineTo(ax - 6f, ay)
                        lineTo(ax - 12f, ay + 12f)
                        close()
                    }
                    drawPath(arrow, color = Color(0xFFFACC15))
                }
            }
        }

        // Character Switch Sky-Zoom Flash Transition
        if (engine.switchFlashAlpha > 0.01f) {
            drawRect(color = Color.White.copy(alpha = engine.switchFlashAlpha * 0.8f))
        }
    }
}

private fun DrawScope.drawVehicle(
    v: com.example.game.VehicleEntity,
    width: Float,
    length: Float,
    stripeColor: Color?,
    worldTime: Float,
    isPlayerCar: Boolean
) {
    rotate(degrees = (v.angle * 180f / PI).toFloat(), pivot = Offset(v.x, v.y)) {
        // Drop shadow
        drawRoundRect(
            color = Color(0x66000000),
            topLeft = Offset(v.x - length * 0.5f + 5f, v.y - width * 0.5f + 6f),
            size = Size(length, width),
            cornerRadius = CornerRadius(7f, 7f)
        )

        // Headlight beams
        if (isPlayerCar || v.isPolice || v.isMissionTarget) {
            val beamColor = Color(0x33FFF8C5)
            drawRect(
                color = beamColor,
                topLeft = Offset(v.x + length * 0.45f, v.y - width * 0.42f),
                size = Size(68f, width * 0.84f)
            )
        }

        // Police siren cone glow
        if (v.isPolice) {
            val redOn = sin(v.sirenPhase) > 0f
            drawCircle(
                color = (if (redOn) Color(0x44FF2D43) else Color(0x442A7FFF)),
                radius = 52f,
                center = Offset(v.x, v.y)
            )
        }

        // Chassis body
        drawRoundRect(
            color = v.color,
            topLeft = Offset(v.x - length * 0.5f, v.y - width * 0.5f),
            size = Size(length, width),
            cornerRadius = CornerRadius(8f, 8f)
        )

        // Optional center racing stripe
        if (stripeColor != null) {
            drawRect(
                color = stripeColor.copy(alpha = 0.85f),
                topLeft = Offset(v.x - length * 0.48f, v.y - width * 0.16f),
                size = Size(length * 0.96f, width * 0.32f)
            )
        }

        // Windshield & Rear window
        drawRoundRect(
            color = Color(0xFF0F172A),
            topLeft = Offset(v.x - length * 0.24f, v.y - width * 0.38f),
            size = Size(length * 0.52f, width * 0.76f),
            cornerRadius = CornerRadius(4f, 4f)
        )

        // Police flashing roof lightbar
        if (v.isPolice) {
            val redOn = sin(v.sirenPhase) > 0f
            drawRect(
                color = if (redOn) Color(0xFFFF2436) else Color(0xFF6B151D),
                topLeft = Offset(v.x - 4f, v.y - width * 0.36f),
                size = Size(8f, width * 0.36f)
            )
            drawRect(
                color = if (!redOn) Color(0xFF2B88FF) else Color(0xFF142D52),
                topLeft = Offset(v.x - 4f, v.y),
                size = Size(8f, width * 0.36f)
            )
        }

        // Brake tail lights
        if (v.brakeOn) {
            drawRect(Color(0xFFFF2B38), Offset(v.x - length * 0.51f, v.y - width * 0.42f), Size(4f, 7f))
            drawRect(Color(0xFFFF2B38), Offset(v.x - length * 0.51f, v.y + width * 0.42f - 7f), Size(4f, 7f))
        }

        // Mission target beacon ring
        if (v.isMissionTarget) {
            val pulse = 0.5f + 0.5f * sin(worldTime * 7f)
            drawCircle(
                color = Color(0xFFFF3B47).copy(alpha = 0.65f + pulse * 0.3f),
                radius = length * 0.65f + pulse * 6f,
                center = Offset(v.x, v.y),
                style = Stroke(width = 4f)
            )
        }
    }
}
