package com.example.ui.gl

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.compose.ui.graphics.Color
import com.example.game.BuildingStyle
import com.example.game.GameEngine
import com.example.game.MissionCatalog
import com.example.game.PickupKind
import com.example.game.Vec2
import com.example.game.WorldMapData
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private const val MAX_DYN_FLOATS = 260_000

/**
 * Hardware-accelerated OpenGL ES 2.0 3D Third-Person Open-World Renderer for Sol Santos.
 * Maps 2D GameEngine coordinates (x, y) to 3D world space (X = x, Y = up, Z = y).
 */
class City3DRenderer(private val engine: GameEngine) : GLSurfaceView.Renderer {

    private var skyProgram = 0
    private var worldProgram = 0

    // Sky uniforms/attribs
    private var skyPosLoc = 0
    private var skyYawLoc = 0
    private var skyTimeLoc = 0
    private var skySnowLoc = 0
    private lateinit var skyQuadBuffer: FloatBuffer

    // World uniforms/attribs
    private var wMvpLoc = 0
    private var wModelLoc = 0
    private var wCamPosLoc = 0
    private var wSunDirLoc = 0
    private var wFogColLoc = 0
    private var wFogStartLoc = 0
    private var wFogEndLoc = 0
    private var wTimeLoc = 0
    private var wMatLoc = 0
    private var wSnowLoc = 0

    private var wPosLoc = 0
    private var wNormLoc = 0
    private var wColLoc = 0
    private var wUvLoc = 0

    // Static world buffers split by material shader mode for ultra-fast GPU rendering
    private lateinit var oceanBuf: FloatBuffer
    private var oceanVerts = 0

    private lateinit var terrainBuf: FloatBuffer
    private var terrainVerts = 0

    private lateinit var roadBuf: FloatBuffer
    private var roadVerts = 0

    private lateinit var markingsBuf: FloatBuffer
    private var markingsVerts = 0

    private lateinit var buildingsBuf: FloatBuffer
    private var buildingsVerts = 0

    private lateinit var propsBuf: FloatBuffer
    private var propsVerts = 0

    private lateinit var lampGlowBuf: FloatBuffer
    private var lampGlowVerts = 0

    // Reusable dynamic per-frame batches (zero GC churn)
    private val dynCarBatch = MeshBatch(48_000)
    private val dynMatteBatch = MeshBatch(48_000)
    private val dynEmissiveBatch = MeshBatch(64_000)
    private val dynBuffer: FloatBuffer = ByteBuffer.allocateDirect(MAX_DYN_FLOATS * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    // Matrices
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val identityModel = FloatArray(16).also { Matrix.setIdentityM(it, 0) }

    // Smooth 3D chase camera state
    private var smoothYaw = (PI / 2.0).toFloat()
    private var smoothCamX = 2440f
    private var smoothCamY = 66f
    private var smoothCamZ = 1080f
    private var smoothLookX = 2440f
    private var smoothLookY = 18f
    private var smoothLookZ = 1360f
    private var camInitialized = false
    private var aspect = 16f / 9f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.14f, 0.10f, 0.18f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        skyProgram = buildProgram(Shaders3D.SKY_VERTEX_SHADER, Shaders3D.SKY_FRAGMENT_SHADER)
        skyPosLoc = GLES20.glGetAttribLocation(skyProgram, "aPosition")
        skyYawLoc = GLES20.glGetUniformLocation(skyProgram, "uCamYaw")
        skyTimeLoc = GLES20.glGetUniformLocation(skyProgram, "uTime")
        skySnowLoc = GLES20.glGetUniformLocation(skyProgram, "uIsSnow")

        val quad = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        skyQuadBuffer = ByteBuffer.allocateDirect(quad.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        skyQuadBuffer.put(quad).position(0)

        worldProgram = buildProgram(Shaders3D.WORLD_VERTEX_SHADER, Shaders3D.WORLD_FRAGMENT_SHADER)
        wMvpLoc = GLES20.glGetUniformLocation(worldProgram, "uMVP")
        wModelLoc = GLES20.glGetUniformLocation(worldProgram, "uModel")
        wCamPosLoc = GLES20.glGetUniformLocation(worldProgram, "uCamPos")
        wSunDirLoc = GLES20.glGetUniformLocation(worldProgram, "uSunDir")
        wFogColLoc = GLES20.glGetUniformLocation(worldProgram, "uFogColor")
        wFogStartLoc = GLES20.glGetUniformLocation(worldProgram, "uFogStart")
        wFogEndLoc = GLES20.glGetUniformLocation(worldProgram, "uFogEnd")
        wTimeLoc = GLES20.glGetUniformLocation(worldProgram, "uTime")
        wMatLoc = GLES20.glGetUniformLocation(worldProgram, "uMaterial")
        wSnowLoc = GLES20.glGetUniformLocation(worldProgram, "uIsSnow")

        wPosLoc = GLES20.glGetAttribLocation(worldProgram, "aPosition")
        wNormLoc = GLES20.glGetAttribLocation(worldProgram, "aNormal")
        wColLoc = GLES20.glGetAttribLocation(worldProgram, "aColor")
        wUvLoc = GLES20.glGetAttribLocation(worldProgram, "aUV")

        buildStaticCity()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspect = if (height > 0) width.toFloat() / height.toFloat() else 1.77f
    }

    private fun buildStaticCity() {
        val ocean = MeshBatch(512)
        // Massive coastal ocean stretching far into the western/southern sunset horizon
        ocean.addGroundRect(-3500f, -3500f, WorldMapData.OCEAN_WIDTH + 40f, 8000f, -2.5f, 0.05f, 0.28f, 0.45f, 1f, 0.01f)
        ocean.addGroundRect(-3500f, WorldMapData.WORLD_HEIGHT - 20f, 8500f, 8000f, -2.5f, 0.05f, 0.28f, 0.45f, 1f, 0.01f)
        ocean.addGroundRect(-3500f, -3500f, 8500f, 40f, -2.5f, 0.05f, 0.28f, 0.45f, 1f, 0.01f)
        oceanBuf = ocean.toFloatBuffer()
        oceanVerts = ocean.vertexCount

        val terrain = MeshBatch(4096)
        // Base island concrete pad
        terrain.addGroundRect(WorldMapData.OCEAN_WIDTH, -120f, WorldMapData.WORLD_WIDTH + 220f, WorldMapData.WORLD_HEIGHT + 160f, -0.4f, 0.26f, 0.28f, 0.31f, 1f, 0.025f)

        // District ground zones
        for (d in WorldMapData.districts) {
            terrain.addGroundRect(d.minX, d.minY, d.maxX, d.maxY, 0.0f, d.groundColor.red, d.groundColor.green, d.groundColor.blue, 1f, 0.028f)
        }
        // Beach boardwalk pier deck extending over the ocean
        terrain.addBox(200f, -2.5f, 1485f, 1080f, 2.5f, 1595f, 0.46f, 0.34f, 0.23f, 1f, 0.56f, 0.42f, 0.29f, 0.04f, 0.04f)
        // Distant Vinecrest & East desert coastal mountain silhouette ridges for epic Los Santos skyline
        addMountainRange(terrain, startX = 1100f, startZ = -340f, endX = 5200f, endZ = -340f, count = 14, baseH = 260f, seed = 1.2f)
        addMountainRange(terrain, startX = 5150f, startZ = 0f, endX = 5150f, endZ = 3900f, count = 12, baseH = 240f, seed = 4.7f)
        // Seawall embankment
        terrain.addBox(WorldMapData.OCEAN_WIDTH - 24f, -3f, 0f, WorldMapData.OCEAN_WIDTH + 12f, 2.2f, WorldMapData.WORLD_HEIGHT, 0.58f, 0.55f, 0.50f, 1f, 0.65f, 0.62f, 0.56f, 0.05f, 0.05f)

        val roads = MeshBatch(12_000)
        val marks = MeshBatch(18_000)

        // Elevated sidewalks + dark gritty asphalt roads + centerlines + lane dashes + crosswalks
        for (r in WorldMapData.roads) {
            val isVert = abs(r.x1 - r.x2) < 5f
            val hw = r.width * 0.5f
            val curbW = hw + 24f
            if (isVert) {
                val minZ = minOf(r.y1, r.y2) - 40f
                val maxZ = maxOf(r.y1, r.y2) + 40f
                // Raised concrete sidewalk edges (beneath roadbed!)
                terrain.addGroundRect(r.x1 - curbW, minZ, r.x1 + curbW, maxZ, 0.18f, 0.50f, 0.52f, 0.56f, 1f, 0.045f)
                // Dark asphalt roadbed
                roads.addGroundRect(r.x1 - hw, minZ, r.x1 + hw, maxZ, 0.42f, 0.14f, 0.15f, 0.18f, 1f, 0.04f)
                // Double yellow highway centerline or dashed yellow
                if (r.isHighway) {
                    marks.addGroundRect(r.x1 - 5.5f, minZ, r.x1 - 2f, maxZ, 0.66f, 0.96f, 0.72f, 0.18f)
                    marks.addGroundRect(r.x1 + 2f, minZ, r.x1 + 5.5f, maxZ, 0.66f, 0.96f, 0.72f, 0.18f)
                } else {
                    var z = minZ
                    while (z < maxZ - 30f) {
                        marks.addGroundRect(r.x1 - 2.5f, z, r.x1 + 2.5f, z + 38f, 0.66f, 0.96f, 0.78f, 0.32f)
                        z += 82f
                    }
                }
                // White dashed lane dividers
                var lz = minZ
                while (lz < maxZ - 26f) {
                    marks.addGroundRect(r.x1 - hw * 0.52f - 1.5f, lz, r.x1 - hw * 0.52f + 1.5f, lz + 26f, 0.65f, 0.90f, 0.92f, 0.95f, 0.80f)
                    marks.addGroundRect(r.x1 + hw * 0.52f - 1.5f, lz, r.x1 + hw * 0.52f + 1.5f, lz + 26f, 0.65f, 0.90f, 0.92f, 0.95f, 0.80f)
                    lz += 70f
                }
            } else {
                val minX = minOf(r.x1, r.x2) - 40f
                val maxX = maxOf(r.x1, r.x2) + 40f
                terrain.addGroundRect(minX, r.y1 - curbW, maxX, r.y1 + curbW, 0.20f, 0.50f, 0.52f, 0.56f, 1f, 0.045f)
                roads.addGroundRect(minX, r.y1 - hw, maxX, r.y1 + hw, 0.46f, 0.14f, 0.15f, 0.18f, 1f, 0.04f)
                if (r.isHighway) {
                    marks.addGroundRect(minX, r.y1 - 5.5f, maxX, r.y1 - 2f, 0.70f, 0.96f, 0.72f, 0.18f)
                    marks.addGroundRect(minX, r.y1 + 2f, maxX, r.y1 + 5.5f, 0.70f, 0.96f, 0.72f, 0.18f)
                } else {
                    var x = minX
                    while (x < maxX - 30f) {
                        marks.addGroundRect(x, r.y1 - 2.5f, x + 38f, r.y1 + 2.5f, 0.70f, 0.96f, 0.78f, 0.32f)
                        x += 82f
                    }
                }
                var lx = minX
                while (lx < maxX - 26f) {
                    marks.addGroundRect(lx, r.y1 - hw * 0.52f - 1.5f, lx + 26f, r.y1 - hw * 0.52f + 1.5f, 0.69f, 0.90f, 0.92f, 0.95f, 0.80f)
                    marks.addGroundRect(lx, r.y1 + hw * 0.52f - 1.5f, lx + 26f, r.y1 + hw * 0.52f + 1.5f, 0.69f, 0.90f, 0.92f, 0.95f, 0.80f)
                    lx += 70f
                }
            }
        }

        // Crosswalk stripes at every road intersection
        for (ix in WorldMapData.roadVerticalXs) {
            for (iy in WorldMapData.roadHorizontalYs) {
                for (s in -3..3) {
                    val off = s * 16f
                    marks.addGroundRect(ix + off - 4f, iy - 98f, ix + off + 4f, iy - 76f, 0.74f, 0.92f, 0.92f, 0.90f, 0.86f)
                    marks.addGroundRect(ix + off - 4f, iy + 76f, ix + off + 4f, iy + 98f, 0.74f, 0.92f, 0.92f, 0.90f, 0.86f)
                }
            }
        }

        // Sandy Flats Airstrip Runway
        roads.addGroundRect(3240f, 340f, 4160f, 450f, 0.48f, 0.16f, 0.17f, 0.20f, 1f, 0.035f)
        var rx = 3280f
        while (rx < 4100f) {
            marks.addGroundRect(rx, 391f, rx + 44f, 399f, 0.72f, 0.98f, 0.85f, 0.18f)
            rx += 82f
        }
        terrainBuf = terrain.toFloatBuffer()
        terrainVerts = terrain.vertexCount
        roadBuf = roads.toFloatBuffer()
        roadVerts = roads.vertexCount
        markingsBuf = marks.toFloatBuffer()
        markingsVerts = marks.vertexCount

        // Towering 3D extruded buildings with procedural glowing glass windows, setbacks, rooftops & details!
        val bldg = MeshBatch(48_000)
        val props = MeshBatch(40_000)
        val lamps = MeshBatch(12_000)

        for (b in WorldMapData.buildings) {
            // Dramatic real-world vertical scale so Downtown feels like Los Santos skyline!
            val scaleH = when (b.style) {
                BuildingStyle.GLASS_TOWER -> 2.75f
                BuildingStyle.SKYSCRAPER -> 2.45f
                BuildingStyle.BANK_VAULT -> 1.95f
                BuildingStyle.MANSION -> 1.15f
                BuildingStyle.HANGAR -> 1.25f
                BuildingStyle.WAREHOUSE -> 1.15f
                else -> 1.25f
            }
            val h3d = (b.height * scaleH).coerceAtLeast(32f)
            val sr = b.sideColor.red
            val sg = b.sideColor.green
            val sb = b.sideColor.blue
            val rr = b.roofColor.red
            val rg = b.roofColor.green
            val rb = b.roofColor.blue

            // Window density tuned per architectural style
            val (uvX, uvY) = when (b.style) {
                BuildingStyle.GLASS_TOWER, BuildingStyle.SKYSCRAPER -> 0.052f to 0.042f
                BuildingStyle.BANK_VAULT -> 0.038f to 0.045f
                BuildingStyle.MANSION -> 0.025f to 0.05f
                else -> 0.028f to 0.045f
            }

            // Ground plaza apron under every building
            props.addBox(b.x - 16f, 0f, b.y - 16f, b.x + b.w + 16f, 2.2f, b.y + b.h + 16f, 0.40f, 0.42f, 0.46f, 1f, 0.48f, 0.50f, 0.54f)

            // Main building tower volume
            bldg.addBox(b.x, 2f, b.y, b.x + b.w, h3d, b.y + b.h, sr, sg, sb, 1f, rr, rg, rb, uvX, uvY)

            // Glowing accent trim crown band at top of building
            if (b.accentColor != Color.Transparent) {
                lamps.addBox(
                    b.x - 2f, h3d - 5f, b.y - 2f,
                    b.x + b.w + 2f, h3d + 1.5f, b.y + b.h + 2f,
                    b.accentColor.red, b.accentColor.green, b.accentColor.blue, 0.92f
                )
            }

            // Architectural style-specific 3D rooftop & facade landmarks
            when (b.style) {
                BuildingStyle.GLASS_TOWER -> {
                    // Upper setback tier + glowing helipad + spire antenna + red warning beacon!
                    val padX = b.w * 0.16f
                    val padZ = b.h * 0.16f
                    val tier2H = h3d + h3d * 0.42f
                    bldg.addBox(
                        b.x + padX, h3d, b.y + padZ,
                        b.x + b.w - padX, tier2H, b.y + b.h - padZ,
                        sr * 1.15f, sg * 1.15f, sb * 1.15f, 1f,
                        rr * 1.1f, rg * 1.1f, rb * 1.1f,
                        uvX, uvY
                    )
                    // Helipad ring
                    lamps.addHorizontalDisc(b.center.x, tier2H + 1.2f, b.center.y, 26f, 34f, 16, 1f, 0.85f, 0.25f, 0.85f)
                    // Tall rooftop spire + aviation light
                    props.addCylinder(b.center.x, b.center.y, tier2H, tier2H + 75f, 4f, 1.2f, 6, 0.72f, 0.76f, 0.82f)
                    lamps.addBox(b.center.x - 5f, tier2H + 73f, b.center.y - 5f, b.center.x + 5f, tier2H + 83f, b.center.y + 5f, 1f, 0.18f, 0.22f, 1f)
                }
                BuildingStyle.SKYSCRAPER -> {
                    val padX = b.w * 0.20f
                    val padZ = b.h * 0.20f
                    bldg.addBox(
                        b.x + padX, h3d, b.y + padZ,
                        b.x + b.w - padX, h3d + 48f, b.y + b.h - padZ,
                        sr * 1.1f, sg * 1.1f, sb * 1.1f, 1f, rr, rg, rb, uvX, uvY
                    )
                }
                BuildingStyle.BANK_VAULT -> {
                    // Grand Union Depository classical pillars along street facade!
                    val colCount = 6
                    for (c in 0 until colCount) {
                        val cx = b.x + 28f + c * ((b.w - 56f) / (colCount - 1))
                        props.addCylinder(cx, b.y - 10f, 2f, h3d * 0.72f, 8f, 7f, 8, 0.84f, 0.80f, 0.72f)
                        props.addCylinder(cx, b.y + b.h + 10f, 2f, h3d * 0.72f, 8f, 7f, 8, 0.84f, 0.80f, 0.72f)
                    }
                    // Gold pediment cap
                    props.addBox(b.x + 10f, h3d, b.y + 10f, b.x + b.w - 10f, h3d + 16f, b.y + b.h - 10f, 0.90f, 0.76f, 0.42f, 1f)
                }
                BuildingStyle.MANSION -> {
                    // Glowing turquoise hillside infinity pool
                    lamps.addGroundRect(b.x + b.w * 0.62f, b.y + b.h + 26f, b.x + b.w * 0.95f, b.y + b.h + 88f, 2.5f, 0.14f, 0.78f, 0.95f, 0.92f)
                }
                BuildingStyle.WAREHOUSE -> {
                    // Colorful Port Santos shipping containers stacked beside warehouses
                    val contCols = listOf(Triple(0.84f, 0.28f, 0.22f), Triple(0.18f, 0.46f, 0.74f), Triple(0.92f, 0.64f, 0.18f), Triple(0.18f, 0.62f, 0.42f))
                    val c = contCols[(b.id.hashCode().let { if (it < 0) -it else it }) % contCols.size]
                    props.addBox(b.x + 20f, h3d, b.y + 20f, b.x + 130f, h3d + 18f, b.y + 70f, c.first, c.second, c.third)
                }
                else -> Unit
            }
        }

        // Real 3D Palm Trees swaying along coastal beach, Vinecrest, & Downtown
        for (pt in WorldMapData.palmTrees) {
            props.addPalmTree(pt.x, pt.y, pt.scale * 1.15f, pt.seed)
        }

        // Warm sodium-vapor Streetlamps lining the main avenues + glowing light pools on asphalt
        val lampPositions = mutableListOf<Vec2>()
        for (rx in WorldMapData.roadVerticalXs) {
            var z = 260f
            while (z < WorldMapData.WORLD_HEIGHT - 220f) {
                if (WorldMapData.roadHorizontalYs.none { abs(it - z) < 130f }) {
                    lampPositions.add(Vec2(rx - 86f, z))
                    lampPositions.add(Vec2(rx + 86f, z + 180f))
                }
                z += 420f
            }
        }
        for (lp in lampPositions) {
            val sideRight = WorldMapData.roadVerticalXs.any { abs(lp.x - (it - 86f)) < 8f }
            val armDir = if (sideRight) 1f else -1f
            props.addCylinder(lp.x, lp.y, 0f, 38f, 1.5f, 1.0f, 5, 0.22f, 0.24f, 0.28f)
            props.addBox(
                minOf(lp.x, lp.x + armDir * 14f), 36.5f, lp.y - 1f,
                maxOf(lp.x, lp.x + armDir * 14f), 38.5f, lp.y + 1f,
                0.28f, 0.30f, 0.34f
            )
            val bulbX = lp.x + armDir * 13f
            lamps.addBox(bulbX - 2.6f, 34.5f, lp.y - 2.6f, bulbX + 2.6f, 37f, lp.y + 2.6f, 1.0f, 0.88f, 0.62f, 1f)
            // Soft amber light pool splashed on the road
            lamps.addHorizontalDisc(bulbX + armDir * 10f, 0.78f, lp.y, 0f, 34f, 10, 1.0f, 0.76f, 0.36f, 0.14f)
        }

        buildingsBuf = bldg.toFloatBuffer()
        buildingsVerts = bldg.vertexCount
        propsBuf = props.toFloatBuffer()
        propsVerts = props.vertexCount
        lampGlowBuf = lamps.toFloatBuffer()
        lampGlowVerts = lamps.vertexCount
    }

    private fun addMountainRange(batch: MeshBatch, startX: Float, startZ: Float, endX: Float, endZ: Float, count: Int, baseH: Float, seed: Float) {
        val dx = (endX - startX) / count
        val dz = (endZ - startZ) / count
        for (i in 0 until count) {
            val x1 = startX + dx * i
            val z1 = startZ + dz * i
            val x2 = x1 + dx * 1.35f
            val z2 = z1 + dz * 1.35f
            val px = (x1 + x2) * 0.5f + sin(i * 1.7f + seed) * 140f
            val pz = (z1 + z2) * 0.5f + cos(i * 1.3f + seed) * 140f
            val peakH = baseH + sin(i * 2.1f + seed) * 130f + 90f
            val r = 0.28f + (i % 3) * 0.04f
            val g = 0.22f + (i % 3) * 0.03f
            val b = 0.30f + (i % 3) * 0.04f
            batch.tri(x1, -2f, z1, x2, -2f, z2, px, peakH, pz, 0f, 0.6f, 0.8f, r, g, b, 1f)
            batch.tri(x2, -2f, z2, x1 - dx * 0.2f, -2f, z1 + dz * 0.3f, px, peakH, pz, 0.6f, 0.6f, 0.4f, r * 0.82f, g * 0.82f, b * 0.9f, 1f)
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val snap = engine.snapshotForRender()
        val isSnow = if (snap.isSnow) 1f else 0f
        val time = snap.worldTime

        val px = snap.playerX
        val pz = snap.playerY
        val pAngle = snap.playerAngle
        val curVehId = snap.currentVehicleId
        val curVeh = if (curVehId != null) snap.vehicles.firstOrNull { it.id == curVehId } else null
        val inVeh = curVeh != null
        val speedAbs = if (curVeh != null) abs(curVeh.speed) else 0f

        // Smooth GTA 5 / Free Fire third-person chase camera behind player/car
        if (!camInitialized) {
            smoothYaw = pAngle
            smoothCamX = px - cos(pAngle) * 124f
            smoothCamZ = pz - sin(pAngle) * 124f
            smoothCamY = 48f
            smoothLookX = px + cos(pAngle) * 120f
            smoothLookZ = pz + sin(pAngle) * 120f
            smoothLookY = 18f
            camInitialized = true
        }

        val yawDiff = normalizeAngle(pAngle - smoothYaw)
        smoothYaw += yawDiff * (if (inVeh) 0.16f else 0.18f)

        val distBack = if (inVeh) 114f + (speedAbs / 700f) * 42f else 82f
        val camHeight = if (inVeh) 42f + (speedAbs / 700f) * 13f else 34f
        val lookAhead = if (inVeh) 125f + (speedAbs / 700f) * 60f else 68f

        val targetCamX = px - cos(smoothYaw) * distBack
        val targetCamZ = pz - sin(smoothYaw) * distBack
        val targetCamY = camHeight

        val targetLookX = px + cos(smoothYaw) * lookAhead
        val targetLookZ = pz + sin(smoothYaw) * lookAhead
        val targetLookY = if (inVeh) 18f else 20f

        smoothCamX += (targetCamX - smoothCamX) * 0.24f
        smoothCamY += (targetCamY - smoothCamY) * 0.24f
        smoothCamZ += (targetCamZ - smoothCamZ) * 0.24f
        smoothLookX += (targetLookX - smoothLookX) * 0.28f
        smoothLookY += (targetLookY - smoothLookY) * 0.28f
        smoothLookZ += (targetLookZ - smoothLookZ) * 0.28f

        // Impact & gunfire shake
        val shake = snap.shakeAmount * 0.55f
        val sx = if (shake > 0.1f) sin(time * 57f) * shake else 0f
        val sy = if (shake > 0.1f) cos(time * 63f) * shake * 0.6f else 0f

        val camX = smoothCamX + sx
        val camY = smoothCamY + sy
        val camZ = smoothCamZ

        // Speed-reactive FOV like GTA V / Need For Speed!
        val fov = if (inVeh) 60f + (speedAbs / 820f) * 12f else 58f
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 4f, 4600f)
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, smoothLookX, smoothLookY, smoothLookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // 1. Render Sunset Sky Dome first (depth write disabled)
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(skyProgram)
        GLES20.glUniform1f(skyYawLoc, smoothYaw)
        GLES20.glUniform1f(skyTimeLoc, time)
        GLES20.glUniform1f(skySnowLoc, isSnow)
        GLES20.glEnableVertexAttribArray(skyPosLoc)
        GLES20.glVertexAttribPointer(skyPosLoc, 2, GLES20.GL_FLOAT, false, 0, skyQuadBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(skyPosLoc)
        GLES20.glDepthMask(true)

        // 2. Render 3D World
        GLES20.glUseProgram(worldProgram)
        GLES20.glUniformMatrix4fv(wMvpLoc, 1, false, vpMatrix, 0)
        GLES20.glUniformMatrix4fv(wModelLoc, 1, false, identityModel, 0)
        GLES20.glUniform3f(wCamPosLoc, camX, camY, camZ)
        GLES20.glUniform3f(wSunDirLoc, -0.82f, 0.34f, -0.35f)
        if (isSnow > 0.5f) {
            GLES20.glUniform3f(wFogColLoc, 0.72f, 0.80f, 0.88f)
        } else {
            GLES20.glUniform3f(wFogColLoc, 0.76f, 0.42f, 0.32f)
        }
        GLES20.glUniform1f(wFogStartLoc, 540f)
        GLES20.glUniform1f(wFogEndLoc, 2450f)
        GLES20.glUniform1f(wTimeLoc, time)
        GLES20.glUniform1f(wSnowLoc, isSnow)

        // Draw static GPU geometry grouped by material shader
        drawStaticBuffer(oceanBuf, oceanVerts, 3f)
        drawStaticBuffer(terrainBuf, terrainVerts, 5f)
        drawStaticBuffer(roadBuf, roadVerts, 2f)
        drawStaticBuffer(markingsBuf, markingsVerts, 4f)
        drawStaticBuffer(buildingsBuf, buildingsVerts, 1f)
        drawStaticBuffer(propsBuf, propsVerts, 0f)

        // 3. Build dynamic entities safely from thread-safe snapshot
        dynCarBatch.clear()
        dynMatteBatch.clear()
        dynEmissiveBatch.clear()

        val vehiclesSnap = snap.vehicles
        val pedsSnap = snap.peds
        val pickupsSnap = snap.pickups
        val projSnap = snap.projectiles
        val partSnap = snap.particles
        val skidsSnap = snap.skidMarks
        val wp = snap.waypoint

        // Skid marks on road
        for (sk in skidsSnap) {
            val ang = kotlin.math.atan2(sk.y2 - sk.y1, sk.x2 - sk.x1)
            val len = hypot(sk.x2 - sk.x1, sk.y2 - sk.y1).coerceAtLeast(1f) * 0.5f
            dynEmissiveBatch.addOrientedBox((sk.x1 + sk.x2) * 0.5f, 0.65f, (sk.y1 + sk.y2) * 0.5f, ang, len, 0.1f, 3.2f, 0.05f, 0.05f, 0.06f, sk.alpha)
        }

        // Pay 'N' Spray Glowing Green Archways & pulsing pads
        for (pns in WorldMapData.payNSprays) {
            val pulse = 0.5f + 0.5f * sin(time * 3.5f)
            dynEmissiveBatch.addHorizontalDisc(pns.x, 0.9f, pns.y, 44f, 58f + pulse * 6f, 18, 0.18f, 0.85f, 0.44f, 0.65f)
            dynEmissiveBatch.addCylinder(pns.x, pns.y, 0f, 90f, 46f, 42f, 12, 0.18f, 0.85f, 0.44f, 0.24f, 0.0f)
        }

        // Mission Start Pillars (tall vertical beacons visible down the avenue!)
        if (!snap.inMission) {
            for (m in MissionCatalog.allMissions) {
                val loc = m.startLocation
                if (m.id in snap.completedMissionIds) continue
                val d = hypot(loc.x - camX, loc.y - camZ)
                if (d > 2200f) continue
                val col = WorldMapData.characters[m.lead]?.accent ?: Color(0xFFF5B72F)
                val pulse = 0.5f + 0.5f * sin(time * 4f + m.order)
                dynEmissiveBatch.addHorizontalDisc(loc.x, 1.0f, loc.y, 18f, 30f + pulse * 8f, 16, col.red, col.green, col.blue, 0.72f)
                dynEmissiveBatch.addCylinder(loc.x, loc.y, 1f, 220f, 16f, 8f, 10, col.red, col.green, col.blue, 0.40f, 0.0f)
            }
        }

        // GPS Route Floating Gold Chevrons + Destination Sky-Beacon!
        if (wp != null) {
            val dx = wp.x - px
            val dz = wp.y - pz
            val dist = hypot(dx, dz)
            if (dist > 45f) {
                val steps = ((dist / 78f).toInt()).coerceIn(1, 14)
                val dirX = dx / dist
                val dirZ = dz / dist
                val ang = kotlin.math.atan2(dirZ, dirX)
                for (s in 1..steps) {
                    val shift = ((time * 1.8f + s * 0.45f) % 1f)
                    val cx = px + dirX * (s * 72f + shift * 20f)
                    val cz = pz + dirZ * (s * 72f + shift * 20f)
                    val bob = 3.5f + sin(time * 5f - s * 0.6f) * 1.6f
                    dynEmissiveBatch.addOrientedBox(cx, bob, cz, ang, 10f, 0.9f, 5f, 0.98f, 0.78f, 0.18f, 0.85f)
                }
            }
            val pulse = 0.5f + 0.5f * sin(time * 6f)
            dynEmissiveBatch.addHorizontalDisc(wp.x, 1.1f, wp.y, 26f, 44f + pulse * 10f, 18, 0.98f, 0.80f, 0.16f, 0.78f)
            dynEmissiveBatch.addCylinder(wp.x, wp.y, 1f, 340f, 28f, 12f, 12, 0.98f, 0.80f, 0.16f, 0.42f, 0.0f)
        }

        // Pickups (glowing spinning 3D crates, cash stacks, health & armor)
        for (pk in pickupsSnap) {
            val pColor = when (pk.kind) {
                PickupKind.CASH -> Triple(0.18f, 0.82f, 0.42f)
                PickupKind.HEALTH -> Triple(0.28f, 0.90f, 0.44f)
                PickupKind.ARMOR -> Triple(0.26f, 0.76f, 0.98f)
                PickupKind.MISSION_ITEM -> Triple(1.0f, 0.82f, 0.14f)
            }
            val bob = 14f + sin(pk.pulse * 1.4f) * 4.5f
            val rot = pk.pulse * 1.2f
            val sz = if (pk.kind == PickupKind.MISSION_ITEM) 10f else 7f
            dynEmissiveBatch.addOrientedBox(pk.x, bob, pk.y, rot, sz, sz * 0.75f, sz * 0.55f, pColor.first, pColor.second, pColor.third, 0.96f)
            if (pk.kind == PickupKind.MISSION_ITEM) {
                dynEmissiveBatch.addCylinder(pk.x, pk.y, 1f, 190f, 14f, 6f, 10, pColor.first, pColor.second, pColor.third, 0.40f, 0.0f)
            }
            dynEmissiveBatch.addHorizontalDisc(pk.x, 0.95f, pk.y, 0f, 16f, 12, pColor.first, pColor.second, pColor.third, 0.35f)
        }

        // Multi-part 3D Vehicles (skip offscreen very far away)
        for (v in vehiclesSnap) {
            val dist = hypot(v.x - camX, v.y - camZ)
            if (dist > 1800f) continue
            val spec = WorldMapData.vehicleSpecMap[v.specId] ?: continue
            draw3DVehicle(v, spec.width, spec.length, spec.stripeColor, time, v.id == curVehId)
        }

        // Articulated 3D Pedestrians & Hostile Guards
        for (ped in pedsSnap) {
            val dist = hypot(ped.x - camX, ped.y - camZ)
            if (dist > 1300f) continue
            val stride = sin(ped.walkPhase) * 3.5f
            draw3DCharacter(
                x = ped.x, z = ped.y,
                yaw = if (ped.vy >= 0f) (PI / 2).toFloat() else (-PI / 2).toFloat(),
                shirtR = ped.shirtColor.red, shirtG = ped.shirtColor.green, shirtB = ped.shirtColor.blue,
                accentR = if (ped.isGuard) 1f else 0.9f, accentG = if (ped.isGuard) 0.2f else 0.8f, accentB = if (ped.isGuard) 0.2f else 0.6f,
                stride = stride,
                isHostile = ped.isGuard || ped.isMissionTarget
            )
        }

        // Player character (when on foot)
        if (!inVeh) {
            val spec = WorldMapData.characters[snap.activeCharacter]
            val outfit = spec?.outfitColor ?: Color(0xFF1F7A4C)
            val accent = spec?.accent ?: Color(0xFF34D399)
            draw3DCharacter(
                x = px, z = pz,
                yaw = pAngle,
                shirtR = outfit.red, shirtG = outfit.green, shirtB = outfit.blue,
                accentR = accent.red, accentG = accent.green, accentB = accent.blue,
                stride = sin(snap.playerWalkPhase) * 4.5f,
                isHostile = false,
                specialAura = snap.specialActive
            )
        }

        // Blazing 3D tracer bullets
        for (pr in projSnap) {
            val ang = kotlin.math.atan2(pr.vy, pr.vx)
            dynEmissiveBatch.addOrientedBox(pr.x, 12f, pr.y, ang, 10f, 1.4f, 1.4f, pr.color.red, pr.color.green, pr.color.blue, 1f)
        }

        // 3D drift smoke puffs, sparks, fireballs
        for (p in partSnap) {
            val ratio = (p.life / p.maxLife).coerceIn(0f, 1f)
            val sz = p.size * (0.4f + (1f - ratio) * 0.7f)
            val h = 3f + (1f - ratio) * 18f
            dynEmissiveBatch.addOrientedBox(p.x, h, p.y, time * 2f, sz * 0.65f, sz * 0.55f, sz * 0.65f, p.color.red, p.color.green, p.color.blue, ratio * 0.85f)
        }

        // Draw solid dynamic geometry first (cars & characters), then translucent emissives!
        drawDynamicBatch(dynCarBatch, 6f)
        drawDynamicBatch(dynMatteBatch, 0f)

        GLES20.glDepthMask(false)
        drawStaticBuffer(lampGlowBuf, lampGlowVerts, 4f)
        drawDynamicBatch(dynEmissiveBatch, 4f)
        GLES20.glDepthMask(true)
    }

    private fun draw3DVehicle(
        v: com.example.game.VehicleEntity,
        width: Float,
        length: Float,
        stripeColor: Color?,
        worldTime: Float,
        isPlayerCar: Boolean
    ) {
        val x = v.x
        val z = v.y
        val yaw = v.angle
        val hx = length * 0.52f
        val hz = width * 0.52f
        val bodyH = 6.2f
        val cabinH = 5.4f

        // Contact ground drop shadow
        dynEmissiveBatch.addOrientedBox(x, 0.7f, z, yaw, hx * 1.12f, 0.1f, hz * 1.18f, 0.02f, 0.02f, 0.04f, 0.55f)

        // Lower metallic chassis body
        dynCarBatch.addOrientedBox(x, 4.0f + bodyH, z, yaw, hx, bodyH, hz, v.color.red, v.color.green, v.color.blue, 1f, 1.18f)

        // Hood racing stripe
        if (stripeColor != null) {
            dynCarBatch.addOrientedBox(x, 4.2f + bodyH * 2f, z, yaw, hx * 0.96f, 0.4f, hz * 0.28f, stripeColor.red, stripeColor.green, stripeColor.blue, 1f, 1.05f)
        }

        // Elevated tinted glass cabin greenhouse
        val cs = cos(yaw); val sn = sin(yaw)
        val cabOff = -hx * 0.12f
        dynCarBatch.addOrientedBox(
            x + cs * cabOff, 4.0f + bodyH * 2f + cabinH, z + sn * cabOff, yaw,
            hx * 0.50f, cabinH, hz * 0.84f,
            0.09f, 0.13f, 0.19f, 1f, 1.35f
        )
        // Painted roof panel
        dynCarBatch.addOrientedBox(
            x + cs * cabOff, 4.2f + bodyH * 2f + cabinH * 2f, z + sn * cabOff, yaw,
            hx * 0.42f, 0.8f, hz * 0.78f,
            v.color.red, v.color.green, v.color.blue, 1f, 1.22f
        )

        // 4 dark wheels
        val wheelOffX = hx * 0.62f
        val wheelOffZ = hz * 0.96f
        for (sx in listOf(-1f, 1f)) {
            for (sz in listOf(-1f, 1f)) {
                val wx = x + cs * (wheelOffX * sx) - sn * (wheelOffZ * sz)
                val wz = z + sn * (wheelOffX * sx) + cs * (wheelOffZ * sz)
                dynMatteBatch.addOrientedBox(wx, 4.2f, wz, yaw, 6.2f, 4.2f, 2.5f, 0.08f, 0.09f, 0.11f, 1f)
            }
        }

        // Headlights + long glowing headlight ground cones
        for (sz in listOf(-0.62f, 0.62f)) {
            val lx = x + cs * (hx + 0.5f) - sn * (hz * sz)
            val lz = z + sn * (hx + 0.5f) + cs * (hz * sz)
            dynEmissiveBatch.addOrientedBox(lx, 9.2f, lz, yaw, 1.0f, 1.6f, 3.2f, 1.0f, 0.96f, 0.76f, 1f)
            if (isPlayerCar || v.isPolice || v.isMissionTarget) {
                val bx = x + cs * (hx + 46f) - sn * (hz * sz * 0.85f)
                val bz = z + sn * (hx + 46f) + cs * (hz * sz * 0.85f)
                dynEmissiveBatch.addOrientedBox(bx, 1.1f, bz, yaw, 44f, 0.15f, 9f, 1.0f, 0.92f, 0.62f, 0.20f)
            }
        }

        // Rear taillights (super bright crimson when braking!)
        val tailGlow = if (v.brakeOn) 1.0f else 0.72f
        val tailH = if (v.brakeOn) 2.2f else 1.5f
        for (sz in listOf(-0.64f, 0.64f)) {
            val rx = x - cs * (hx + 0.5f) - sn * (hz * sz)
            val rz = z - sn * (hx + 0.5f) + cs * (hz * sz)
            dynEmissiveBatch.addOrientedBox(rx, 9.5f, rz, yaw, 1.0f, tailH, 3.6f, 1.0f, 0.12f * (1f - tailGlow * 0.5f), 0.14f, tailGlow)
            if (v.brakeOn && isPlayerCar) {
                val gx = x - cs * (hx + 18f) - sn * (hz * sz)
                val gz = z - sn * (hx + 18f) + cs * (hz * sz)
                dynEmissiveBatch.addOrientedBox(gx, 1.1f, gz, yaw, 16f, 0.15f, 7f, 1.0f, 0.12f, 0.16f, 0.34f)
            }
        }

        // Police flashing roof lightbar & ground reflection
        if (v.isPolice) {
            val redOn = sin(v.sirenPhase) > 0f
            val rX = x + cs * cabOff + sn * 5.2f
            val rZ = z + sn * cabOff - cs * 5.2f
            val bX = x + cs * cabOff - sn * 5.2f
            val bZ = z + sn * cabOff + cs * 5.2f
            val roofY = 4.8f + bodyH * 2f + cabinH * 2f + 1.8f
            dynEmissiveBatch.addOrientedBox(rX, roofY, rZ, yaw, 3.2f, 2.0f, 4.8f, if (redOn) 1f else 0.25f, 0.08f, 0.12f, 1f)
            dynEmissiveBatch.addOrientedBox(bX, roofY, bZ, yaw, 3.2f, 2.0f, 4.8f, 0.10f, if (!redOn) 0.55f else 0.12f, if (!redOn) 1f else 0.28f, 1f)
            dynEmissiveBatch.addHorizontalDisc(
                x, 1.0f, z, 0f, 64f, 14,
                if (redOn) 1f else 0.14f, if (redOn) 0.12f else 0.45f, if (redOn) 0.16f else 1f, 0.22f
            )
        }

        // Mission target vertical beacon
        if (v.isMissionTarget) {
            val pulse = 0.5f + 0.5f * sin(worldTime * 7f)
            dynEmissiveBatch.addHorizontalDisc(x, 1.1f, z, hx + 8f, hx + 18f + pulse * 6f, 16, 1f, 0.22f, 0.26f, 0.72f)
            dynEmissiveBatch.addCylinder(x, z, 2f, 180f, 14f, 6f, 10, 1f, 0.22f, 0.26f, 0.35f, 0f)
        }
    }

    private fun draw3DCharacter(
        x: Float, z: Float, yaw: Float,
        shirtR: Float, shirtG: Float, shirtB: Float,
        accentR: Float, accentG: Float, accentB: Float,
        stride: Float,
        isHostile: Boolean,
        specialAura: Boolean = false
    ) {
        val cs = cos(yaw); val sn = sin(yaw)
        // Shadow
        dynEmissiveBatch.addHorizontalDisc(x, 0.7f, z, 0f, 10f, 10, 0.02f, 0.02f, 0.04f, 0.5f)
        if (isHostile) {
            dynEmissiveBatch.addHorizontalDisc(x, 1.0f, z, 14f, 20f, 12, 1f, 0.2f, 0.25f, 0.75f)
            dynEmissiveBatch.addCylinder(x, z, 1f, 95f, 9f, 4f, 8, 1f, 0.2f, 0.25f, 0.26f, 0f)
        } else if (specialAura) {
            dynEmissiveBatch.addHorizontalDisc(x, 1.0f, z, 12f, 22f, 14, accentR, accentG, accentB, 0.65f)
        }
        // Legs swinging along forward direction
        val lxOff = cs * stride
        val lzOff = sn * stride
        val sideX = -sn * 3.2f
        val sideZ = cs * 3.2f
        dynMatteBatch.addOrientedBox(x + sideX + lxOff, 6.0f, z + sideZ + lzOff, yaw, 2.5f, 6.0f, 2.2f, 0.14f, 0.16f, 0.22f)
        dynMatteBatch.addOrientedBox(x - sideX - lxOff, 6.0f, z - sideZ - lzOff, yaw, 2.5f, 6.0f, 2.2f, 0.14f, 0.16f, 0.22f)
        // Torso
        dynMatteBatch.addOrientedBox(x, 15.5f, z, yaw, 3.6f, 5.2f, 5.6f, shirtR, shirtG, shirtB)
        // Head
        dynMatteBatch.addOrientedBox(x, 23.8f, z, yaw, 3.2f, 3.4f, 3.2f, 0.85f, 0.65f, 0.45f)
        // Visor/accent cap stripe facing forward
        dynEmissiveBatch.addOrientedBox(x + cs * 3.0f, 24.4f, z + sn * 3.0f, yaw, 1.0f, 1.0f, 3.0f, accentR, accentG, accentB)
    }

    private fun drawStaticBuffer(buf: FloatBuffer, vertCount: Int, material: Float) {
        if (vertCount <= 0) return
        GLES20.glUniform1f(wMatLoc, material)
        buf.position(0)
        GLES20.glEnableVertexAttribArray(wPosLoc)
        GLES20.glVertexAttribPointer(wPosLoc, 3, GLES20.GL_FLOAT, false, VERTEX_STRIDE_BYTES, buf)
        buf.position(3)
        GLES20.glEnableVertexAttribArray(wNormLoc)
        GLES20.glVertexAttribPointer(wNormLoc, 3, GLES20.GL_FLOAT, false, VERTEX_STRIDE_BYTES, buf)
        buf.position(6)
        GLES20.glEnableVertexAttribArray(wColLoc)
        GLES20.glVertexAttribPointer(wColLoc, 4, GLES20.GL_FLOAT, false, VERTEX_STRIDE_BYTES, buf)
        buf.position(10)
        GLES20.glEnableVertexAttribArray(wUvLoc)
        GLES20.glVertexAttribPointer(wUvLoc, 2, GLES20.GL_FLOAT, false, VERTEX_STRIDE_BYTES, buf)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertCount)
    }

    private fun drawDynamicBatch(batch: MeshBatch, material: Float) {
        val verts = batch.copyInto(dynBuffer)
        if (verts <= 0) return
        drawStaticBuffer(dynBuffer, verts, material)
    }

    private fun buildProgram(vertSrc: String, fragSrc: String): Int {
        val v = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val f = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, v)
        GLES20.glAttachShader(p, f)
        GLES20.glLinkProgram(p)
        val linked = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, linked, 0)
        if (linked[0] == 0) {
            android.util.Log.e("SolSantos3D", "Program link failed: ${GLES20.glGetProgramInfoLog(p)}")
        }
        return p
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            android.util.Log.e("SolSantos3D", "Shader compile failed ($type): ${GLES20.glGetShaderInfoLog(s)}")
        }
        return s
    }

    private fun normalizeAngle(a: Float): Float {
        var r = a
        val twoPi = (2.0 * PI).toFloat()
        while (r > PI) r -= twoPi
        while (r < -PI) r += twoPi
        return r
    }
}
