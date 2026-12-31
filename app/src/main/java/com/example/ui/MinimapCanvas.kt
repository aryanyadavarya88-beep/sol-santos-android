package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.game.GameEngine
import com.example.game.MissionCatalog
import com.example.game.PickupKind
import com.example.game.WorldMapData
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun MinimapCanvas(
    engine: GameEngine,
    frameTick: Long,
    onTapOpenMap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val wanted = engine.wantedStars > 0
    val borderColor = if (wanted && sin(engine.worldTime * 11f) > 0f) {
        Color(0xFFFF3B47)
    } else if (wanted) {
        Color(0xFF2A7FFF)
    } else {
        Color(0xFF334155)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0E1722))
            .border(2.5.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable { onTapOpenMap() }
            .testTag("minimap_radar")
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
            val _t = frameTick
            val w = size.width
            val h = size.height
            val range = 1150f
            val scale = w / (range * 2f)

            fun toMiniX(wx: Float) = w * 0.5f + (wx - engine.playerX) * scale
            fun toMiniY(wy: Float) = h * 0.5f + (wy - engine.playerY) * scale

            clipRect {
                // Ocean background
                drawRect(Color(0xFF0E3E5C))

                // Districts
                for (d in WorldMapData.districts) {
                    drawRect(
                        color = d.groundColor.copy(alpha = 0.85f),
                        topLeft = Offset(toMiniX(d.minX), toMiniY(d.minY)),
                        size = Size((d.maxX - d.minX) * scale, (d.maxY - d.minY) * scale)
                    )
                }

                // Roads
                for (r in WorldMapData.roads) {
                    drawLine(
                        color = Color(0xFF1E242D),
                        start = Offset(toMiniX(r.x1), toMiniY(r.y1)),
                        end = Offset(toMiniX(r.x2), toMiniY(r.y2)),
                        strokeWidth = (r.width * scale).coerceAtLeast(3f)
                    )
                }

                // Pay 'N' Spray green blips
                for (pns in WorldMapData.payNSprays) {
                    drawCircle(Color(0xFF2DC66D), 4.5f, Offset(toMiniX(pns.x), toMiniY(pns.y)))
                }

                // GPS Route line
                val wp = engine.waypoint
                if (wp != null) {
                    drawLine(
                        color = Color(0xFFFACC15),
                        start = Offset(w * 0.5f, h * 0.5f),
                        end = Offset(toMiniX(wp.x), toMiniY(wp.y)),
                        strokeWidth = 3f
                    )
                    drawCircle(Color(0xFFFACC15), 5.5f, Offset(toMiniX(wp.x), toMiniY(wp.y)))
                }

                // Mission icons
                if (engine.activeMission == null) {
                    for (m in MissionCatalog.allMissions) {
                        val done = m.id in engine.completedMissionIds
                        if (done) continue
                        val c = WorldMapData.characters[m.lead]?.accent ?: Color(0xFFF5B72F)
                        drawCircle(c, 5f, Offset(toMiniX(m.startLocation.x), toMiniY(m.startLocation.y)))
                    }
                } else {
                    for (pk in engine.pickups.filter { it.kind == PickupKind.MISSION_ITEM }) {
                        drawCircle(Color(0xFFFACC15), 4.5f, Offset(toMiniX(pk.x), toMiniY(pk.y)))
                    }
                }

                // Police blips
                for (v in engine.vehicles) {
                    if (v.isPolice) {
                        val pc = if (sin(v.sirenPhase) > 0f) Color(0xFFFF3B47) else Color(0xFF2A7FFF)
                        drawCircle(pc, 4.5f, Offset(toMiniX(v.x), toMiniY(v.y)))
                    } else if (v.isMissionTarget) {
                        drawCircle(Color(0xFFFF3B47), 5f, Offset(toMiniX(v.x), toMiniY(v.y)))
                    }
                }

                // Player arrow at center
                rotate(degrees = (engine.playerAngle * 180f / PI).toFloat(), pivot = Offset(w * 0.5f, h * 0.5f)) {
                    val arrow = Path().apply {
                        moveTo(w * 0.5f + 8f, h * 0.5f)
                        lineTo(w * 0.5f - 6f, h * 0.5f - 5.5f)
                        lineTo(w * 0.5f - 3.5f, h * 0.5f)
                        lineTo(w * 0.5f - 6f, h * 0.5f + 5.5f)
                        close()
                    }
                    drawPath(arrow, Color.White)
                    drawPath(arrow, Color(0xFF0A0D12), style = Stroke(width = 1.2f))
                }
            }
        }
    }
}
