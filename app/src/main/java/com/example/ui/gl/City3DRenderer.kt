package com.example.ui.gl

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import androidx.compose.ui.graphics.Color
import com.example.game.Building
import com.example.game.BuildingStyle
import com.example.game.GameEngine
import com.example.game.MissionCatalog
import com.example.game.PickupKind
import com.example.game.Vec2
import com.example.game.VehicleClass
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

private const val MAX_DYN_FLOATS = 320_000

/**
 * Hardware-accelerated OpenGL ES 2.0 Photorealistic-Style 3D Open-World Renderer for Sol Santos.
 * Features seamless mipmapped textures, ACES filmic tone mapping, wet-asphalt Fresnel reflections,
 * GTA 5-inspired Vinecrest Hills villas & Grove South homes with pitched terracotta roofs,
 * garages, driveways, balconies & infinity pools, sculpted cars, traffic signals, harbor cranes,
 * and coastal mountains under a golden-hour sunset sky dome.
 */
class City3DRenderer(private val engine: GameEngine) : GLSurfaceView.Renderer {

    private var skyProgram = 0
    private var worldProgram = 0
    private lateinit var textures: ProceduralTextures.TextureSet

    // Sky uniforms/attribs
    private var skyPosLoc = 0
    private var skyYawLoc = 0
    private var skyTimeLoc = 0
    private var skySnowLoc = 0
    private lateinit var skyQuadBuffer: FloatBuffer

    // World uniforms/attribs
    private var wMvpLoc = 0
    private var wTexLoc = 0
    private var wUseTexLoc = 0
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

    // Static world buffers split by texture/material batch
    private lateinit var oceanBuf: FloatBuffer
    private var oceanVerts = 0

    private lateinit var terrainBuf: FloatBuffer
    private var terrainVerts = 0

    private lateinit var sidewalkBuf: FloatBuffer
    private var sidewalkVerts = 0

    private lateinit var roadBuf: FloatBuffer
    private var roadVerts = 0

    private lateinit var markingsBuf: FloatBuffer
    private var markingsVerts = 0

    private lateinit var skyscraperBuf: FloatBuffer
    private var skyscraperVerts = 0

    private lateinit var houseWallBuf: FloatBuffer
    private var houseWallVerts = 0

    private lateinit var roofTileBuf: FloatBuffer
    private var roofTileVerts = 0

    private lateinit var industrialBuf: FloatBuffer
    private var industrialVerts = 0

    private lateinit var propsBuf: FloatBuffer
    private var propsVerts = 0

    private lateinit var lampGlowBuf: FloatBuffer
    private var lampGlowVerts = 0

    // Reusable dynamic per-frame batches
    private val dynCarBatch = MeshBatch(64_000)
    private val dynMatteBatch = MeshBatch(56_000)
    private val dynEmissiveBatch = MeshBatch(72_000)
    private val dynBuffer: FloatBuffer = ByteBuffer.allocateDirect(MAX_DYN_FLOATS * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    // Matrices
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)

    // Smooth cinematic GTA 5 third-person chase camera state
    private var smoothYaw = (PI / 2.0).toFloat()
    private var smoothCamX = 2440f
    private var smoothCamY = 42f
    private var smoothCamZ = 1096f
    private var smoothLookX = 2440f
    private var smoothLookY = 18f
    private var smoothLookZ = 1360f
    private var camInitialized = false
    private var aspect = 16f / 9f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.14f, 0.10f, 0.16f, 1f)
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
        wTexLoc = GLES20.glGetUniformLocation(worldProgram, "uTex")
        wUseTexLoc = GLES20.glGetUniformLocation(worldProgram, "uUseTex")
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

        textures = ProceduralTextures.createAll()
        buildStaticCity()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspect = if (height > 0) width.toFloat() / height.toFloat() else 1.77f
    }

    private fun buildStaticCity() {
        val ocean = MeshBatch(512)
        ocean.addGroundRect(-3500f, -3500f, WorldMapData.OCEAN_WIDTH + 40f, 8000f, -3.2f, 0.05f, 0.28f, 0.45f, 1f, 0.01f)
        ocean.addGroundRect(-3500f, WorldMapData.WORLD_HEIGHT - 20f, 8500f, 8000f, -3.2f, 0.05f, 0.28f, 0.45f, 1f, 0.01f)
        ocean.addGroundRect(-3500f, -3500f, 8500f, 40f, -3.2f, 0.05f, 0.28f, 0.45f, 1f, 0.01f)
        oceanBuf = ocean.toFloatBuffer()
        oceanVerts = ocean.vertexCount

        val terrain = MeshBatch(6_000)
        val sidewalks = MeshBatch(8_000)
        val roads = MeshBatch(14_000)
        val marks = MeshBatch(22_000)
        val skyscrapers = MeshBatch(42_000)
        val houses = MeshBatch(32_000)
        val roofs = MeshBatch(16_000)
        val industrial = MeshBatch(24_000)
        val props = MeshBatch(64_000)
        val lamps = MeshBatch(18_000)

        // Base island pad
        terrain.addGroundRect(WorldMapData.OCEAN_WIDTH, -120f, WorldMapData.WORLD_WIDTH + 260f, WorldMapData.WORLD_HEIGHT + 160f, -0.5f, 0.26f, 0.28f, 0.30f, 1f, 0.018f)

        // Textured district terrain (grass hills, coastal beach sand, desert earth, urban slate)
        for (d in WorldMapData.districts) {
            terrain.addGroundRect(d.minX, d.minY, d.maxX, d.maxY, 0.0f, d.groundColor.red, d.groundColor.green, d.groundColor.blue, 1f, 0.016f)
        }
        // Timber boardwalk pier extending out over Pacific waves
        props.addBox(200f, -3.2f, 1480f, 1080f, 2.8f, 1600f, 0.42f, 0.30f, 0.20f, 1f, 0.50f, 0.36f, 0.24f)
        // Pier wooden guardrails + lamps
        for (px in 240..1040 step 90) {
            props.addBox(px.toFloat(), 2.8f, 1483f, px + 6f, 13f, 1489f, 0.32f, 0.24f, 0.18f)
            props.addBox(px.toFloat(), 2.8f, 1591f, px + 6f, 13f, 1597f, 0.32f, 0.24f, 0.18f)
            lamps.addBox(px.toFloat(), 13f, 1483f, px + 6f, 16f, 1489f, 1f, 0.85f, 0.55f, 0.9f)
        }
        // Concrete seawall barrier separating Pacific beach from coastal road
        sidewalks.addBox(WorldMapData.OCEAN_WIDTH - 24f, -3.2f, 0f, WorldMapData.OCEAN_WIDTH + 14f, 3.2f, WorldMapData.WORLD_HEIGHT, 0.62f, 0.59f, 0.54f, 1f, 0.68f, 0.66f, 0.60f, 0.03f, 0.03f)

        // Towering coastal mountain silhouettes (Vinewood / Mt. Chiliad horizon)
        addMountainRange(terrain, 1080f, -360f, 5200f, -360f, 16, 300f, 1.3f)
        addMountainRange(terrain, 5180f, -80f, 5180f, 3900f, 14, 270f, 4.9f)

        // Realistic Asphalt Roads, Concrete Sidewalk Slabs, Double Yellow Lines, Crosswalks & Curbs
        for (r in WorldMapData.roads) {
            val isVert = abs(r.x1 - r.x2) < 5f
            val hw = r.width * 0.5f
            val curbW = hw + 28f
            if (isVert) {
                val minZ = minOf(r.y1, r.y2) - 40f
                val maxZ = maxOf(r.y1, r.y2) + 40f
                sidewalks.addGroundRect(r.x1 - curbW, minZ, r.x1 + curbW, maxZ, 0.18f, 0.72f, 0.71f, 0.69f, 1f, 0.035f)
                roads.addGroundRect(r.x1 - hw, minZ, r.x1 + hw, maxZ, 0.44f, 0.34f, 0.35f, 0.38f, 1f, 0.018f)
                // White shoulder edge lines
                marks.addGroundRect(r.x1 - hw + 4f, minZ, r.x1 - hw + 6.5f, maxZ, 0.66f, 0.88f, 0.88f, 0.86f, 0.78f)
                marks.addGroundRect(r.x1 + hw - 6.5f, minZ, r.x1 + hw - 4f, maxZ, 0.66f, 0.88f, 0.88f, 0.86f, 0.78f)
                if (r.isHighway) {
                    marks.addGroundRect(r.x1 - 5.5f, minZ, r.x1 - 2f, maxZ, 0.68f, 0.96f, 0.72f, 0.16f)
                    marks.addGroundRect(r.x1 + 2f, minZ, r.x1 + 5.5f, maxZ, 0.68f, 0.96f, 0.72f, 0.16f)
                } else {
                    var z = minZ
                    while (z < maxZ - 30f) {
                        marks.addGroundRect(r.x1 - 2.4f, z, r.x1 + 2.4f, z + 38f, 0.68f, 0.96f, 0.76f, 0.28f)
                        z += 82f
                    }
                }
                var lz = minZ
                while (lz < maxZ - 26f) {
                    marks.addGroundRect(r.x1 - hw * 0.52f - 1.5f, lz, r.x1 - hw * 0.52f + 1.5f, lz + 26f, 0.67f, 0.90f, 0.92f, 0.94f, 0.74f)
                    marks.addGroundRect(r.x1 + hw * 0.52f - 1.5f, lz, r.x1 + hw * 0.52f + 1.5f, lz + 26f, 0.67f, 0.90f, 0.92f, 0.94f, 0.74f)
                    lz += 70f
                }
            } else {
                val minX = minOf(r.x1, r.x2) - 40f
                val maxX = maxOf(r.x1, r.x2) + 40f
                sidewalks.addGroundRect(minX, r.y1 - curbW, maxX, r.y1 + curbW, 0.20f, 0.72f, 0.71f, 0.69f, 1f, 0.035f)
                roads.addGroundRect(minX, r.y1 - hw, maxX, r.y1 + hw, 0.48f, 0.34f, 0.35f, 0.38f, 1f, 0.018f)
                marks.addGroundRect(minX, r.y1 - hw + 4f, maxX, r.y1 - hw + 6.5f, 0.70f, 0.88f, 0.88f, 0.86f, 0.78f)
                marks.addGroundRect(minX, r.y1 + hw - 6.5f, maxX, r.y1 + hw - 4f, 0.70f, 0.88f, 0.88f, 0.86f, 0.78f)
                if (r.isHighway) {
                    marks.addGroundRect(minX, r.y1 - 5.5f, maxX, r.y1 - 2f, 0.72f, 0.96f, 0.72f, 0.16f)
                    marks.addGroundRect(minX, r.y1 + 2f, maxX, r.y1 + 5.5f, 0.72f, 0.96f, 0.72f, 0.16f)
                } else {
                    var x = minX
                    while (x < maxX - 30f) {
                        marks.addGroundRect(x, r.y1 - 2.4f, x + 38f, r.y1 + 2.4f, 0.72f, 0.96f, 0.76f, 0.28f)
                        x += 82f
                    }
                }
                var lx = minX
                while (lx < maxX - 26f) {
                    marks.addGroundRect(lx, r.y1 - hw * 0.52f - 1.5f, lx + 26f, r.y1 - hw * 0.52f + 1.5f, 0.71f, 0.90f, 0.92f, 0.94f, 0.74f)
                    marks.addGroundRect(lx, r.y1 + hw * 0.52f - 1.5f, lx + 26f, r.y1 + hw * 0.52f + 1.5f, 0.71f, 0.90f, 0.92f, 0.94f, 0.74f)
                    lx += 70f
                }
            }
        }

        // Crosswalks + Overhead Traffic Signal Gantries at major intersections
        for (ix in WorldMapData.roadVerticalXs) {
            for (iy in WorldMapData.roadHorizontalYs) {
                for (s in -3..3) {
                    val off = s * 16f
                    marks.addGroundRect(ix + off - 4f, iy - 98f, ix + off + 4f, iy - 76f, 0.76f, 0.92f, 0.91f, 0.88f, 0.85f)
                    marks.addGroundRect(ix + off - 4f, iy + 76f, ix + off + 4f, iy + 98f, 0.76f, 0.92f, 0.91f, 0.88f, 0.85f)
                }
                // Sleek dark steel traffic signal pole + overhanging arm + glowing red/green lights
                if (ix <= 3840f && iy in 1120f..2460f) {
                    val px = ix - 86f
                    val pz = iy - 88f
                    props.addCylinder(px, pz, 0f, 44f, 1.8f, 1.2f, 6, 0.16f, 0.17f, 0.20f)
                    props.addBox(px, 40f, pz - 1.2f, px + 56f, 42.2f, pz + 1.2f, 0.18f, 0.20f, 0.23f)
                    // Dual signal head boxes
                    props.addBox(px + 28f, 36.5f, pz - 2.6f, px + 34f, 43.5f, pz + 2.6f, 0.10f, 0.11f, 0.12f)
                    props.addBox(px + 48f, 36.5f, pz - 2.6f, px + 54f, 43.5f, pz + 2.6f, 0.10f, 0.11f, 0.12f)
                    lamps.addBox(px + 29.2f, 37.8f, pz - 2.9f, px + 32.8f, 39.8f, pz + 2.9f, 0.18f, 0.96f, 0.36f, 1f)
                    lamps.addBox(px + 49.2f, 40.6f, pz - 2.9f, px + 52.8f, 42.6f, pz + 2.9f, 1.0f, 0.20f, 0.18f, 1f)
                }
            }
        }

        // Sandy Flats Airstrip Runway
        roads.addGroundRect(3240f, 340f, 4160f, 450f, 0.50f, 0.34f, 0.35f, 0.37f, 1f, 0.015f)
        var rx = 3280f
        while (rx < 4100f) {
            marks.addGroundRect(rx, 391f, rx + 44f, 399f, 0.74f, 0.98f, 0.85f, 0.18f)
            rx += 82f
        }

        // Build ALL buildings with genuine GTA 5 architectural character!
        for (b in WorldMapData.buildings) {
            when (b.style) {
                BuildingStyle.GLASS_TOWER, BuildingStyle.SKYSCRAPER -> buildSkyscraper(b, skyscrapers, sidewalks, props, lamps)
                BuildingStyle.BANK_VAULT -> buildGrandBank(b, skyscrapers, sidewalks, props, lamps)
                BuildingStyle.MANSION -> buildVinecrestVilla(b, houses, roofs, sidewalks, props, lamps)
                BuildingStyle.HOUSE -> buildGroveHouse(b, houses, roofs, sidewalks, props, lamps)
                BuildingStyle.DEALERSHIP, BuildingStyle.SHOP -> buildStorefront(b, houses, sidewalks, props, lamps)
                BuildingStyle.WAREHOUSE, BuildingStyle.HANGAR -> buildIndustrialBuilding(b, industrial, sidewalks, props, lamps)
            }
        }

        // Realistic curved California palm trees
        for (pt in WorldMapData.palmTrees) {
            props.addPalmTree(pt.x, pt.y, pt.scale * 1.15f, pt.seed)
        }

        // Warm sodium-vapor Streetlamps along main avenues
        for (rxRoad in WorldMapData.roadVerticalXs) {
            var z = 260f
            while (z < WorldMapData.WORLD_HEIGHT - 220f) {
                if (WorldMapData.roadHorizontalYs.none { abs(it - z) < 130f }) {
                    addStreetLamp(rxRoad - 88f, z, 1f, props, lamps)
                    addStreetLamp(rxRoad + 88f, z + 180f, -1f, props, lamps)
                }
                z += 420f
            }
        }

        // Roadside concrete Jersey barriers along the coastal highway
        var bz = 260f
        while (bz < 2200f) {
            if (abs(bz - 1540f) > 90f && WorldMapData.roadHorizontalYs.none { abs(it - bz) < 120f }) {
                sidewalks.addBox(988f, 0.2f, bz, 996f, 8.5f, bz + 58f, 0.62f, 0.62f, 0.60f, 1f, 0.72f, 0.72f, 0.70f, 0.04f, 0.04f)
            }
            bz += 120f
        }

        // Towering steel Harbor Cranes at Port Santos docks!
        addHarborCrane(1280f, 2550f, props, lamps)
        addHarborCrane(2040f, 2550f, props, lamps)

        terrainBuf = terrain.toFloatBuffer(); terrainVerts = terrain.vertexCount
        sidewalkBuf = sidewalks.toFloatBuffer(); sidewalkVerts = sidewalks.vertexCount
        roadBuf = roads.toFloatBuffer(); roadVerts = roads.vertexCount
        markingsBuf = marks.toFloatBuffer(); markingsVerts = marks.vertexCount
        skyscraperBuf = skyscrapers.toFloatBuffer(); skyscraperVerts = skyscrapers.vertexCount
        houseWallBuf = houses.toFloatBuffer(); houseWallVerts = houses.vertexCount
        roofTileBuf = roofs.toFloatBuffer(); roofTileVerts = roofs.vertexCount
        industrialBuf = industrial.toFloatBuffer(); industrialVerts = industrial.vertexCount
        propsBuf = props.toFloatBuffer(); propsVerts = props.vertexCount
        lampGlowBuf = lamps.toFloatBuffer(); lampGlowVerts = lamps.vertexCount
    }

    private fun buildSkyscraper(b: Building, skyscrapers: MeshBatch, sidewalks: MeshBatch, props: MeshBatch, lamps: MeshBatch) {
        val h3d = (b.height * if (b.style == BuildingStyle.GLASS_TOWER) 2.95f else 2.55f).coerceAtLeast(95f)
        // Concrete podium plaza + grand dark stone lobby base
        sidewalks.addBox(b.x - 16f, 0f, b.y - 16f, b.x + b.w + 16f, 2.0f, b.y + b.h + 16f, 0.62f, 0.63f, 0.66f, 1f, 0.70f, 0.70f, 0.73f, 0.04f, 0.04f)
        props.addBox(b.x - 4f, 2f, b.y - 4f, b.x + b.w + 4f, 28f, b.y + b.h + 4f, 0.16f, 0.18f, 0.22f)
        // Entrance illuminated awning facing nearest avenue
        lamps.addBox(b.x + b.w * 0.25f, 18f, b.y + b.h + 4f, b.x + b.w * 0.75f, 22f, b.y + b.h + 18f, 0.96f, 0.78f, 0.42f, 0.75f)
        // Main reflective glass curtain-wall shaft
        skyscrapers.addBox(
            b.x, 28f, b.y, b.x + b.w, h3d, b.y + b.h,
            0.82f, 0.88f, 0.96f, 1f,
            0.30f, 0.34f, 0.40f,
            uvScaleX = 0.011f, uvScaleY = 0.0085f
        )
        // Roof parapet lip + illuminated corporate crown trim
        props.addBox(b.x - 3f, h3d, b.y - 3f, b.x + b.w + 3f, h3d + 7f, b.y + b.h + 3f, 0.22f, 0.25f, 0.30f)
        if (b.accentColor != Color.Transparent) {
            lamps.addBox(
                b.x - 3.5f, h3d - 4.5f, b.y - 3.5f,
                b.x + b.w + 3.5f, h3d + 1.5f, b.y + b.h + 3.5f,
                b.accentColor.red, b.accentColor.green, b.accentColor.blue, 0.90f
            )
        }
        // Upper architectural setback tier + mechanical penthouse + helipad + spire!
        val padX = b.w * 0.18f
        val padZ = b.h * 0.18f
        val t2H = h3d + (if (b.style == BuildingStyle.GLASS_TOWER) h3d * 0.42f else 54f)
        skyscrapers.addBox(
            b.x + padX, h3d + 7f, b.y + padZ,
            b.x + b.w - padX, t2H, b.y + b.h - padZ,
            0.88f, 0.92f, 0.98f, 1f,
            0.32f, 0.35f, 0.40f,
            uvScaleX = 0.012f, uvScaleY = 0.009f
        )
        // Rooftop AC penthouse units
        props.addBox(b.center.x - 30f, t2H, b.center.y - 24f, b.center.x - 4f, t2H + 14f, b.center.y + 8f, 0.35f, 0.37f, 0.40f)
        if (b.style == BuildingStyle.GLASS_TOWER) {
            lamps.addHorizontalDisc(b.center.x, t2H + 1.4f, b.center.y, 26f, 35f, 18, 1f, 0.85f, 0.25f, 0.88f)
            props.addCylinder(b.center.x, b.center.y, t2H, t2H + 88f, 4.2f, 1.0f, 6, 0.65f, 0.68f, 0.72f)
            lamps.addBox(b.center.x - 5.5f, t2H + 86f, b.center.y - 5.5f, b.center.x + 5.5f, t2H + 97f, b.center.y + 5.5f, 1f, 0.14f, 0.18f, 1f)
        }
    }

    private fun buildGrandBank(b: Building, skyscrapers: MeshBatch, sidewalks: MeshBatch, props: MeshBatch, lamps: MeshBatch) {
        val h3d = (b.height * 2.0f).coerceAtLeast(95f)
        // Marble stepped podium
        sidewalks.addBox(b.x - 22f, 0f, b.y - 22f, b.x + b.w + 22f, 4.5f, b.y + b.h + 22f, 0.76f, 0.74f, 0.70f, 1f, 0.82f, 0.80f, 0.74f, 0.04f, 0.04f)
        skyscrapers.addBox(b.x, 4.5f, b.y, b.x + b.w, h3d, b.y + b.h, 0.78f, 0.76f, 0.72f, 1f, 0.42f, 0.40f, 0.36f, 0.008f, 0.011f)
        // Classical monumental colonnade pillars along front & rear facades
        val cols = 7
        for (c in 0 until cols) {
            val cx = b.x + 24f + c * ((b.w - 48f) / (cols - 1))
            props.addCylinder(cx, b.y - 12f, 4.5f, h3d * 0.76f, 8.5f, 7.2f, 10, 0.82f, 0.78f, 0.70f)
            props.addCylinder(cx, b.y + b.h + 12f, 4.5f, h3d * 0.76f, 8.5f, 7.2f, 10, 0.82f, 0.78f, 0.70f)
        }
        // Grand gold cornice band & stepped vault crown
        props.addBox(b.x - 16f, h3d * 0.76f, b.y - 20f, b.x + b.w + 16f, h3d * 0.76f + 12f, b.y + b.h + 20f, 0.76f, 0.72f, 0.64f)
        props.addBox(b.x + 12f, h3d, b.y + 12f, b.x + b.w - 12f, h3d + 16f, b.y + b.h - 12f, 0.86f, 0.72f, 0.34f)
        lamps.addBox(b.x - 4f, h3d - 3f, b.y - 4f, b.x + b.w + 4f, h3d + 2f, b.y + b.h + 4f, 1f, 0.82f, 0.30f, 0.88f)
    }

    /**
     * Authentic GTA 5 Vinecrest Hills (Vinewood Hills) Luxury Villa:
     * stucco walls + lit windows + sloped terracotta clay roof + double garage + driveway +
     * glass balcony + perimeter privacy wall + lush hedges + turquoise swimming pool!
     */
    private fun buildVinecrestVilla(b: Building, houses: MeshBatch, roofs: MeshBatch, sidewalks: MeshBatch, props: MeshBatch, lamps: MeshBatch) {
        val h1 = 28f
        val h2 = 54f
        // Estate lot paved patio & stone driveway leading out toward road
        sidewalks.addGroundRect(b.x - 28f, b.y - 28f, b.x + b.w + 28f, b.y + b.h + 95f, 0.30f, 0.72f, 0.69f, 0.64f, 1f, 0.045f)
        // Low Mediterranean stucco perimeter privacy wall + dark green hedge line
        props.addBox(b.x - 28f, 0.3f, b.y - 28f, b.x + b.w + 28f, 11f, b.y - 21f, 0.82f, 0.77f, 0.69f)
        props.addBox(b.x - 28f, 0.3f, b.y - 28f, b.x - 21f, 11f, b.y + b.h + 60f, 0.82f, 0.77f, 0.69f)
        props.addBox(b.x + b.w + 21f, 0.3f, b.y - 28f, b.x + b.w + 28f, 11f, b.y + b.h + 60f, 0.82f, 0.77f, 0.69f)
        props.addBox(b.x - 20f, 0.3f, b.y + b.h + 24f, b.x + b.w * 0.45f, 9f, b.y + b.h + 36f, 0.16f, 0.34f, 0.17f) // hedge

        // Main villa ground floor (warm cream stucco + recessed glowing windows!)
        houses.addBox(b.x, 0.4f, b.y, b.x + b.w * 0.76f, h1, b.y + b.h * 0.82f, 0.94f, 0.90f, 0.82f, 1f, 0.55f, 0.50f, 0.44f, 0.015f, 0.036f)
        // Attached 2-car garage wing on right side
        val gMinX = b.x + b.w * 0.76f
        houses.addBox(gMinX, 0.4f, b.y + b.h * 0.12f, b.x + b.w, h1 - 2f, b.y + b.h * 0.82f, 0.90f, 0.86f, 0.78f, 1f, 0.52f, 0.47f, 0.40f, 0.012f, 0.03f)
        // Dark ribbed double garage door facing street (+Z)
        props.addBox(gMinX + 8f, 0.8f, b.y + b.h * 0.82f, b.x + b.w - 8f, 19f, b.y + b.h * 0.82f + 2.5f, 0.24f, 0.20f, 0.17f)
        // Concrete driveway straight to road
        sidewalks.addGroundRect(gMinX + 2f, b.y + b.h * 0.82f, b.x + b.w - 2f, b.y + b.h + 110f, 0.42f, 0.64f, 0.64f, 0.62f, 1f, 0.05f)
        // Terracotta pitched roof over garage
        roofs.addHippedRoof(gMinX, b.y + b.h * 0.12f, b.x + b.w, b.y + b.h * 0.82f, h1 - 2f, 18f, 7f, 0.96f, 0.92f, 0.88f, 0.018f)

        // Second story luxury suite + overhanging cantilevered balcony + glass rail
        houses.addBox(b.x + 14f, h1, b.y + 8f, b.x + b.w * 0.68f, h2, b.y + b.h * 0.74f, 0.96f, 0.92f, 0.86f, 1f, 0.52f, 0.46f, 0.40f, 0.016f, 0.038f)
        // Balcony slab & tinted glass rail
        props.addBox(b.x + 12f, h1 - 1.5f, b.y + b.h * 0.74f, b.x + b.w * 0.68f, h1 + 1.5f, b.y + b.h * 0.94f, 0.84f, 0.80f, 0.74f)
        lamps.addBox(b.x + 14f, h1 + 1.5f, b.y + b.h * 0.92f, b.x + b.w * 0.66f, h1 + 9f, b.y + b.h * 0.94f, 0.65f, 0.82f, 0.94f, 0.45f)
        // Support columns under balcony veranda
        props.addCylinder(b.x + 22f, b.y + b.h * 0.90f, 0.4f, h1 - 1.5f, 2.8f, 2.6f, 8, 0.88f, 0.85f, 0.79f)
        props.addCylinder(b.x + b.w * 0.60f, b.y + b.h * 0.90f, 0.4f, h1 - 1.5f, 2.8f, 2.6f, 8, 0.88f, 0.85f, 0.79f)

        // Iconic sloped Spanish terracotta clay roof crowning the villa!
        roofs.addHippedRoof(b.x + 14f, b.y + 8f, b.x + b.w * 0.68f, b.y + b.h * 0.74f, h2, 24f, 10f, 1.0f, 0.96f, 0.92f, 0.016f)

        // Warm patio sconces flanking entrance
        lamps.addBox(b.x + 28f, 13f, b.y + b.h * 0.82f + 1f, b.x + 32f, 17f, b.y + b.h * 0.82f + 4f, 1f, 0.82f, 0.46f, 1f)
        lamps.addBox(b.x + b.w * 0.62f, 13f, b.y + b.h * 0.82f + 1f, b.x + b.w * 0.62f + 4f, 17f, b.y + b.h * 0.82f + 4f, 1f, 0.82f, 0.46f, 1f)

        // Glowing turquoise backyard/front-yard infinity pool!
        val pMinX = b.x + 14f
        val pMaxX = b.x + b.w * 0.62f
        val pMinZ = b.y + b.h + 38f
        val pMaxZ = b.y + b.h + 86f
        props.addBox(pMinX - 5f, 0.3f, pMinZ - 5f, pMaxX + 5f, 1.5f, pMaxZ + 5f, 0.80f, 0.77f, 0.71f)
        lamps.addGroundRect(pMinX, pMinZ, pMaxX, pMaxZ, 1.75f, 0.08f, 0.76f, 0.94f, 0.94f)
    }

    /**
     * Authentic GTA 5 Grove South (Chamberlain Hills / Franklin's hood) Houses:
     * warm painted stucco, covered front porch with columns, wood-framed pitched shingle/tile roof,
     * driveway, lawn fence & bushes!
     */
    private fun buildGroveHouse(b: Building, houses: MeshBatch, roofs: MeshBatch, sidewalks: MeshBatch, props: MeshBatch, lamps: MeshBatch) {
        val h1 = 26f
        val wallR = b.roofColor.red * 1.15f
        val wallG = b.roofColor.green * 1.15f
        val wallB = b.roofColor.blue * 1.15f

        // Yard concrete border + driveway
        sidewalks.addGroundRect(b.x - 16f, b.y - 16f, b.x + b.w + 16f, b.y + b.h + 38f, 0.25f, 0.54f, 0.56f, 0.50f, 1f, 0.04f)
        // Main house body
        houses.addBox(b.x, 0.3f, b.y, b.x + b.w, h1, b.y + b.h * 0.78f, wallR.coerceIn(0.45f, 0.95f), wallG.coerceIn(0.45f, 0.95f), wallB.coerceIn(0.45f, 0.95f), 1f, 0.42f, 0.38f, 0.35f, 0.014f, 0.038f)
        // Front porch slab + overhanging roof + wooden posts
        props.addBox(b.x + 12f, 0.3f, b.y + b.h * 0.78f, b.x + b.w * 0.65f, 3.0f, b.y + b.h * 0.96f, 0.58f, 0.55f, 0.50f)
        props.addBox(b.x + 10f, 19f, b.y + b.h * 0.78f, b.x + b.w * 0.67f, 22f, b.y + b.h * 0.98f, 0.28f, 0.24f, 0.21f)
        props.addBox(b.x + 16f, 3f, b.y + b.h * 0.93f, b.x + 20f, 19f, b.y + b.h * 0.97f, 0.78f, 0.74f, 0.68f)
        props.addBox(b.x + b.w * 0.60f, 3f, b.y + b.h * 0.93f, b.x + b.w * 0.60f + 4f, 19f, b.y + b.h * 0.97f, 0.78f, 0.74f, 0.68f)
        // Garage door + driveway strip
        props.addBox(b.x + b.w * 0.70f, 0.6f, b.y + b.h * 0.78f, b.x + b.w - 14f, 17f, b.y + b.h * 0.78f + 2.5f, 0.78f, 0.76f, 0.72f)
        sidewalks.addGroundRect(b.x + b.w * 0.68f, b.y + b.h * 0.78f, b.x + b.w - 10f, b.y + b.h + 50f, 0.36f, 0.56f, 0.56f, 0.54f, 1f, 0.05f)
        // Classic sloped hipped roof
        roofs.addHippedRoof(b.x, b.y, b.x + b.w, b.y + b.h * 0.78f, h1, 20f, 8f, 0.62f, 0.58f, 0.56f, 0.018f)
        // Warm porch light + chain-link/hedge accents
        lamps.addBox(b.x + b.w * 0.36f, 15f, b.y + b.h * 0.78f + 1f, b.x + b.w * 0.36f + 4f, 18f, b.y + b.h * 0.78f + 4f, 1f, 0.84f, 0.50f, 1f)
        props.addBox(b.x + 12f, 0.3f, b.y + b.h + 12f, b.x + b.w * 0.58f, 7.5f, b.y + b.h + 22f, 0.16f, 0.32f, 0.16f)
    }

    private fun buildStorefront(b: Building, houses: MeshBatch, sidewalks: MeshBatch, props: MeshBatch, lamps: MeshBatch) {
        val h3d = (b.height * 1.45f).coerceAtLeast(38f)
        sidewalks.addBox(b.x - 14f, 0f, b.y - 14f, b.x + b.w + 14f, 1.8f, b.y + b.h + 14f, 0.60f, 0.60f, 0.62f, 1f, 0.68f, 0.68f, 0.70f, 0.04f, 0.04f)
        houses.addBox(b.x, 1.8f, b.y, b.x + b.w, h3d, b.y + b.h, 0.82f, 0.82f, 0.84f, 1f, 0.30f, 0.32f, 0.36f, 0.012f, 0.028f)
        props.addBox(b.x - 3f, h3d, b.y - 3f, b.x + b.w + 3f, h3d + 6f, b.y + b.h + 3f, 0.22f, 0.24f, 0.28f)
        // Neon storefront signage band & awning
        val ac = if (b.accentColor != Color.Transparent) b.accentColor else Color(0xFFF5B72F)
        lamps.addBox(b.x + 8f, h3d - 9f, b.y + b.h + 0.5f, b.x + b.w - 8f, h3d - 1f, b.y + b.h + 4.5f, ac.red, ac.green, ac.blue, 0.96f)
        props.addBox(b.x + 12f, 16f, b.y + b.h, b.x + b.w - 12f, 20f, b.y + b.h + 14f, ac.red * 0.6f, ac.green * 0.6f, ac.blue * 0.6f)
    }

    private fun buildIndustrialBuilding(b: Building, industrial: MeshBatch, sidewalks: MeshBatch, props: MeshBatch, lamps: MeshBatch) {
        val h3d = (b.height * 1.35f).coerceAtLeast(40f)
        sidewalks.addBox(b.x - 16f, 0f, b.y - 16f, b.x + b.w + 16f, 1.6f, b.y + b.h + 16f, 0.46f, 0.47f, 0.50f, 1f, 0.54f, 0.55f, 0.58f, 0.04f, 0.04f)
        industrial.addBox(b.x, 1.6f, b.y, b.x + b.w, h3d, b.y + b.h, b.sideColor.red * 1.25f, b.sideColor.green * 1.25f, b.sideColor.blue * 1.25f, 1f, 0.36f, 0.38f, 0.40f, 0.015f, 0.015f)
        // Roll-up steel cargo bay doors
        props.addBox(b.x + 28f, 1.6f, b.y + b.h, b.x + 104f, 24f, b.y + b.h + 3f, 0.24f, 0.26f, 0.30f)
        props.addBox(b.x + b.w - 104f, 1.6f, b.y + b.h, b.x + b.w - 28f, 24f, b.y + b.h + 3f, 0.24f, 0.26f, 0.30f)
        // Stacked colorful corrugated shipping containers on roof/yard
        val cols = listOf(Triple(0.84f, 0.26f, 0.20f), Triple(0.18f, 0.44f, 0.72f), Triple(0.90f, 0.62f, 0.16f), Triple(0.16f, 0.58f, 0.38f))
        val c1 = cols[(b.id.hashCode().let { if (it < 0) -it else it }) % cols.size]
        val c2 = cols[((b.id.hashCode().let { if (it < 0) -it else it }) + 1) % cols.size]
        industrial.addBox(b.x + 18f, 1.6f, b.y - 34f, b.x + 110f, 20f, b.y - 8f, c1.first, c1.second, c1.third, 1f, c1.first * 0.9f, c1.second * 0.9f, c1.third * 0.9f, 0.025f, 0.04f)
        industrial.addBox(b.x + 120f, 1.6f, b.y - 34f, b.x + 210f, 20f, b.y - 8f, c2.first, c2.second, c2.third, 1f, c2.first * 0.9f, c2.second * 0.9f, c2.third * 0.9f, 0.025f, 0.04f)
        if (b.accentColor != Color.Transparent) {
            lamps.addBox(b.x + 24f, h3d - 4f, b.y + b.h + 0.5f, b.x + b.w - 24f, h3d, b.y + b.h + 3f, b.accentColor.red, b.accentColor.green, b.accentColor.blue, 0.85f)
        }
    }

    private fun addStreetLamp(x: Float, z: Float, armDir: Float, props: MeshBatch, lamps: MeshBatch) {
        props.addCylinder(x, z, 0f, 40f, 1.5f, 1.0f, 5, 0.20f, 0.22f, 0.25f)
        props.addBox(minOf(x, x + armDir * 15f), 38.5f, z - 1f, maxOf(x, x + armDir * 15f), 40.5f, z + 1f, 0.24f, 0.26f, 0.30f)
        val bx = x + armDir * 14f
        lamps.addBox(bx - 2.8f, 36.5f, z - 2.8f, bx + 2.8f, 38.8f, z + 2.8f, 1.0f, 0.86f, 0.56f, 1f)
        lamps.addHorizontalDisc(bx + armDir * 12f, 0.82f, z, 0f, 38f, 10, 1.0f, 0.74f, 0.34f, 0.14f)
    }

    private fun addHarborCrane(x: Float, z: Float, props: MeshBatch, lamps: MeshBatch) {
        // Massive orange-steel Port Santos gantry crane towering over cargo bay
        val colR = 0.86f; val colG = 0.38f; val colB = 0.16f
        props.addBox(x - 24f, 0f, z - 18f, x - 16f, 145f, z - 10f, colR, colG, colB)
        props.addBox(x + 16f, 0f, z - 18f, x + 24f, 145f, z - 10f, colR, colG, colB)
        props.addBox(x - 24f, 0f, z + 10f, x - 16f, 145f, z + 18f, colR, colG, colB)
        props.addBox(x + 16f, 0f, z + 10f, x + 24f, 145f, z + 18f, colR, colG, colB)
        // Crossboom extending over dock
        props.addBox(x - 110f, 130f, z - 14f, x + 130f, 142f, z + 14f, colR * 0.92f, colG * 0.92f, colB * 0.92f)
        lamps.addBox(x - 112f, 142f, z - 4f, x - 104f, 150f, z + 4f, 1f, 0.18f, 0.18f, 1f)
        lamps.addBox(x + 124f, 142f, z - 4f, x + 132f, 150f, z + 4f, 1f, 0.18f, 0.18f, 1f)
    }

    private fun addMountainRange(batch: MeshBatch, startX: Float, startZ: Float, endX: Float, endZ: Float, count: Int, baseH: Float, seed: Float) {
        val dx = (endX - startX) / count
        val dz = (endZ - startZ) / count
        for (i in 0 until count) {
            val x1 = startX + dx * i
            val z1 = startZ + dz * i
            val x2 = x1 + dx * 1.4f
            val z2 = z1 + dz * 1.4f
            val px = (x1 + x2) * 0.5f + sin(i * 1.7f + seed) * 140f
            val pz = (z1 + z2) * 0.5f + cos(i * 1.3f + seed) * 140f
            val peakH = baseH + sin(i * 2.1f + seed) * 140f + 100f
            val r = 0.24f + (i % 3) * 0.04f
            val g = 0.22f + (i % 3) * 0.03f
            val b = 0.28f + (i % 3) * 0.04f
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

        if (!camInitialized) {
            smoothYaw = pAngle
            smoothCamX = px - cos(pAngle) * 116f
            smoothCamZ = pz - sin(pAngle) * 116f
            smoothCamY = 38f
            smoothLookX = px + cos(pAngle) * 125f
            smoothLookZ = pz + sin(pAngle) * 125f
            smoothLookY = 18f
            camInitialized = true
        }

        val yawDiff = normalizeAngle(pAngle - smoothYaw)
        smoothYaw += yawDiff * (if (inVeh) 0.16f else 0.18f)

        // Heroic lower GTA 5 vehicle chase camera framing the car, street, houses & skyline!
        val distBack = if (inVeh) 108f + (speedAbs / 700f) * 38f else 78f
        val camHeight = if (inVeh) 36f + (speedAbs / 700f) * 12f else 31f
        val lookAhead = if (inVeh) 138f + (speedAbs / 700f) * 65f else 74f

        val targetCamX = px - cos(smoothYaw) * distBack
        val targetCamZ = pz - sin(smoothYaw) * distBack
        val targetCamY = camHeight

        val targetLookX = px + cos(smoothYaw) * lookAhead
        val targetLookZ = pz + sin(smoothYaw) * lookAhead
        val targetLookY = if (inVeh) 19f else 20f

        smoothCamX += (targetCamX - smoothCamX) * 0.24f
        smoothCamY += (targetCamY - smoothCamY) * 0.24f
        smoothCamZ += (targetCamZ - smoothCamZ) * 0.24f
        smoothLookX += (targetLookX - smoothLookX) * 0.28f
        smoothLookY += (targetLookY - smoothLookY) * 0.28f
        smoothLookZ += (targetLookZ - smoothLookZ) * 0.28f

        val shake = snap.shakeAmount * 0.52f
        val sx = if (shake > 0.1f) sin(time * 57f) * shake else 0f
        val sy = if (shake > 0.1f) cos(time * 63f) * shake * 0.55f else 0f

        val camX = smoothCamX + sx
        val camY = smoothCamY + sy
        val camZ = smoothCamZ

        val fov = if (inVeh) 60f + (speedAbs / 820f) * 12f else 57f
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 4f, 4800f)
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, smoothLookX, smoothLookY, smoothLookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // 1. Render Sunset Sky Dome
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

        // 2. Render Textured Lit 3D City World
        GLES20.glUseProgram(worldProgram)
        GLES20.glUniformMatrix4fv(wMvpLoc, 1, false, vpMatrix, 0)
        GLES20.glUniform1i(wTexLoc, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glUniform3f(wCamPosLoc, camX, camY, camZ)
        GLES20.glUniform3f(wSunDirLoc, -0.82f, 0.34f, -0.35f)
        if (isSnow > 0.5f) {
            GLES20.glUniform3f(wFogColLoc, 0.72f, 0.80f, 0.88f)
        } else {
            GLES20.glUniform3f(wFogColLoc, 0.78f, 0.44f, 0.32f)
        }
        GLES20.glUniform1f(wFogStartLoc, 580f)
        GLES20.glUniform1f(wFogEndLoc, 2600f)
        GLES20.glUniform1f(wTimeLoc, time)
        GLES20.glUniform1f(wSnowLoc, isSnow)

        drawTexturedBuffer(oceanBuf, oceanVerts, 3f, 0)
        drawTexturedBuffer(terrainBuf, terrainVerts, 5f, textures.terrain)
        drawTexturedBuffer(sidewalkBuf, sidewalkVerts, 5f, textures.sidewalk)
        drawTexturedBuffer(roadBuf, roadVerts, 2f, textures.asphalt)
        drawTexturedBuffer(markingsBuf, markingsVerts, 4f, 0)
        drawTexturedBuffer(skyscraperBuf, skyscraperVerts, 1f, textures.skyscraper)
        drawTexturedBuffer(houseWallBuf, houseWallVerts, 1f, textures.houseWall)
        drawTexturedBuffer(roofTileBuf, roofTileVerts, 5f, textures.roofTile)
        drawTexturedBuffer(industrialBuf, industrialVerts, 5f, textures.industrial)
        drawTexturedBuffer(propsBuf, propsVerts, 0f, 0)

        // 3. Build Dynamic Entities
        dynCarBatch.clear()
        dynMatteBatch.clear()
        dynEmissiveBatch.clear()

        for (sk in snap.skidMarks) {
            val ang = kotlin.math.atan2(sk.y2 - sk.y1, sk.x2 - sk.x1)
            val len = hypot(sk.x2 - sk.x1, sk.y2 - sk.y1).coerceAtLeast(1f) * 0.5f
            dynEmissiveBatch.addOrientedBox((sk.x1 + sk.x2) * 0.5f, 0.78f, (sk.y1 + sk.y2) * 0.5f, ang, len, 0.1f, 3.2f, 0.04f, 0.04f, 0.05f, sk.alpha)
        }

        for (pns in WorldMapData.payNSprays) {
            val pulse = 0.5f + 0.5f * sin(time * 3.5f)
            dynEmissiveBatch.addHorizontalDisc(pns.x, 0.95f, pns.y, 44f, 58f + pulse * 6f, 18, 0.18f, 0.85f, 0.44f, 0.65f)
            dynEmissiveBatch.addCylinder(pns.x, pns.y, 0f, 92f, 46f, 42f, 12, 0.18f, 0.85f, 0.44f, 0.22f, 0.0f)
        }

        if (!snap.inMission) {
            for (m in MissionCatalog.allMissions) {
                val loc = m.startLocation
                if (m.id in snap.completedMissionIds) continue
                val d = hypot(loc.x - camX, loc.y - camZ)
                if (d > 2200f) continue
                val col = WorldMapData.characters[m.lead]?.accent ?: Color(0xFFF5B72F)
                val pulse = 0.5f + 0.5f * sin(time * 4f + m.order)
                dynEmissiveBatch.addHorizontalDisc(loc.x, 1.0f, loc.y, 18f, 30f + pulse * 8f, 16, col.red, col.green, col.blue, 0.72f)
                dynEmissiveBatch.addCylinder(loc.x, loc.y, 1f, 220f, 15f, 7f, 10, col.red, col.green, col.blue, 0.34f, 0.0f)
            }
        }

        val wp = snap.waypoint
        if (wp != null) {
            val dx = wp.x - px
            val dz = wp.y - pz
            val dist = hypot(dx, dz)
            if (dist > 45f) {
                val steps = ((dist / 80f).toInt()).coerceIn(1, 14)
                val dirX = dx / dist
                val dirZ = dz / dist
                val ang = kotlin.math.atan2(dirZ, dirX)
                for (s in 1..steps) {
                    val shift = ((time * 1.8f + s * 0.45f) % 1f)
                    val cx = px + dirX * (s * 74f + shift * 20f)
                    val cz = pz + dirZ * (s * 74f + shift * 20f)
                    val bob = 2.6f + sin(time * 5f - s * 0.6f) * 1.0f
                    dynEmissiveBatch.addOrientedBox(cx, bob, cz, ang, 10f, 0.7f, 4.5f, 0.98f, 0.78f, 0.18f, 0.85f)
                }
            }
            val pulse = 0.5f + 0.5f * sin(time * 6f)
            dynEmissiveBatch.addHorizontalDisc(wp.x, 1.05f, wp.y, 26f, 44f + pulse * 10f, 18, 0.98f, 0.80f, 0.16f, 0.78f)
            dynEmissiveBatch.addCylinder(wp.x, wp.y, 1f, 340f, 26f, 10f, 12, 0.98f, 0.80f, 0.16f, 0.36f, 0.0f)
        }

        for (pk in snap.pickups) {
            val pColor = when (pk.kind) {
                PickupKind.CASH -> Triple(0.18f, 0.82f, 0.42f)
                PickupKind.HEALTH -> Triple(0.28f, 0.90f, 0.44f)
                PickupKind.ARMOR -> Triple(0.26f, 0.76f, 0.98f)
                PickupKind.MISSION_ITEM -> Triple(1.0f, 0.82f, 0.14f)
            }
            val bob = 13f + sin(pk.pulse * 1.4f) * 4.0f
            val rot = pk.pulse * 1.2f
            val sz = if (pk.kind == PickupKind.MISSION_ITEM) 9.5f else 6.8f
            dynEmissiveBatch.addOrientedBox(pk.x, bob, pk.y, rot, sz, sz * 0.75f, sz * 0.55f, pColor.first, pColor.second, pColor.third, 0.96f)
            if (pk.kind == PickupKind.MISSION_ITEM) {
                dynEmissiveBatch.addCylinder(pk.x, pk.y, 1f, 180f, 12f, 5f, 10, pColor.first, pColor.second, pColor.third, 0.36f, 0.0f)
            }
            dynEmissiveBatch.addHorizontalDisc(pk.x, 0.95f, pk.y, 0f, 16f, 12, pColor.first, pColor.second, pColor.third, 0.35f)
        }

        for (v in snap.vehicles) {
            val dist = hypot(v.x - camX, v.y - camZ)
            if (dist > 1900f) continue
            val spec = WorldMapData.vehicleSpecMap[v.specId] ?: continue
            drawSculptedVehicle(v, spec.vClass, spec.width, spec.length, spec.stripeColor, time, v.id == curVehId)
        }

        for (ped in snap.peds) {
            val dist = hypot(ped.x - camX, ped.y - camZ)
            if (dist > 1300f) continue
            drawRealisticCharacter(
                x = ped.x, z = ped.y,
                yaw = if (ped.vy >= 0f) (PI / 2).toFloat() else (-PI / 2).toFloat(),
                shirtR = ped.shirtColor.red, shirtG = ped.shirtColor.green, shirtB = ped.shirtColor.blue,
                accentR = if (ped.isGuard) 1f else 0.9f, accentG = if (ped.isGuard) 0.2f else 0.8f, accentB = if (ped.isGuard) 0.2f else 0.6f,
                stride = sin(ped.walkPhase) * 3.5f,
                isHostile = ped.isGuard || ped.isMissionTarget
            )
        }

        if (!inVeh) {
            val spec = WorldMapData.characters[snap.activeCharacter]
            val outfit = spec?.outfitColor ?: Color(0xFF1F7A4C)
            val accent = spec?.accent ?: Color(0xFF34D399)
            drawRealisticCharacter(
                x = px, z = pz,
                yaw = pAngle,
                shirtR = outfit.red, shirtG = outfit.green, shirtB = outfit.blue,
                accentR = accent.red, accentG = accent.green, accentB = accent.blue,
                stride = sin(snap.playerWalkPhase) * 4.5f,
                isHostile = false,
                specialAura = snap.specialActive
            )
        }

        for (pr in snap.projectiles) {
            val ang = kotlin.math.atan2(pr.vy, pr.vx)
            dynEmissiveBatch.addOrientedBox(pr.x, 12f, pr.y, ang, 10f, 1.3f, 1.3f, pr.color.red, pr.color.green, pr.color.blue, 1f)
        }

        for (p in snap.particles) {
            val ratio = (p.life / p.maxLife).coerceIn(0f, 1f)
            val sz = p.size * (0.4f + (1f - ratio) * 0.7f)
            val h = 3f + (1f - ratio) * 18f
            dynEmissiveBatch.addOrientedBox(p.x, h, p.y, time * 2f, sz * 0.65f, sz * 0.55f, sz * 0.65f, p.color.red, p.color.green, p.color.blue, ratio * 0.80f)
        }

        drawDynamicBatch(dynCarBatch, 6f)
        drawDynamicBatch(dynMatteBatch, 0f)

        GLES20.glDepthMask(false)
        drawTexturedBuffer(lampGlowBuf, lampGlowVerts, 4f, 0)
        drawDynamicBatch(dynEmissiveBatch, 4f)
        GLES20.glDepthMask(true)
    }

    /**
     * Sculpted multi-part vehicle with tapered hood, sloped windshield/fastback cabin,
     * metallic clearcoat body, alloy rims, twin exhausts, rear wing spoiler (sports/hypercars),
     * LED headlight/taillight bars, and detailed police lightbar + pushbar!
     */
    private fun drawSculptedVehicle(
        v: com.example.game.VehicleEntity,
        vClass: VehicleClass,
        width: Float,
        length: Float,
        stripeColor: Color?,
        worldTime: Float,
        isPlayerCar: Boolean
    ) {
        val x = v.x
        val z = v.y
        val yaw = v.angle
        val cs = cos(yaw); val sn = sin(yaw)
        val hx = length * 0.54f
        val hz = width * 0.54f
        val isTall = vClass == VehicleClass.SUV || vClass == VehicleClass.VAN || vClass == VehicleClass.ARMORED
        val bodyH = if (isTall) 14.5f else 11.2f
        val cabTopY = if (isTall) 27.5f else 21.8f

        // Soft wide contact shadow beneath chassis
        dynEmissiveBatch.addOrientedBox(x, 0.78f, z, yaw, hx * 1.16f, 0.1f, hz * 1.24f, 0.02f, 0.02f, 0.04f, 0.62f)

        // Lower dark aero skirt / front splitter / rear diffuser
        dynMatteBatch.addOrientedBox(x, 4.4f, z, yaw, hx * 1.02f, 1.5f, hz * 1.02f, 0.07f, 0.08f, 0.10f)

        // Sculpted main lower body with tapered hood & rear deck
        dynCarBatch.addOrientedTaperedBox(
            cx = x, y0 = 5.4f, y1 = 5.4f + bodyH * 0.72f, cz = z, yaw = yaw,
            botFrontX = hx, botRearX = hx, botHalfZ = hz,
            topFrontX = hx * 0.94f, topRearX = hx * 0.96f, topHalfZ = hz * 0.94f,
            r = v.color.red, g = v.color.green, b = v.color.blue,
            topBright = 1.18f, frontShade = 0.88f, rearShade = 0.90f
        )

        // Sloped windshield + fastback glass greenhouse
        val botCabF = if (isTall) hx * 0.58f else hx * 0.44f
        val botCabR = if (isTall) hx * 0.88f else hx * 0.66f
        val topCabF = if (isTall) hx * 0.34f else hx * 0.16f
        val topCabR = if (isTall) hx * 0.78f else hx * 0.44f
        dynCarBatch.addOrientedTaperedBox(
            cx = x, y0 = 5.4f + bodyH * 0.72f, y1 = cabTopY, cz = z, yaw = yaw,
            botFrontX = botCabF, botRearX = botCabR, botHalfZ = hz * 0.88f,
            topFrontX = topCabF, topRearX = topCabR, topHalfZ = hz * 0.76f,
            r = 0.06f, g = 0.10f, b = 0.15f,
            topBright = 1.35f, frontShade = 1.12f, rearShade = 0.95f
        )
        // Painted glossy roof cap
        val roofMid = (topCabF - topCabR) * 0.5f
        dynCarBatch.addOrientedBox(
            x + cs * roofMid, cabTopY + 0.5f, z + sn * roofMid, yaw,
            (topCabF + topCabR) * 0.48f, 0.7f, hz * 0.74f,
            v.color.red, v.color.green, v.color.blue, 1f, 1.24f
        )

        // Racing center stripe along hood & roof
        if (stripeColor != null) {
            dynCarBatch.addOrientedBox(x + cs * hx * 0.5f, 5.8f + bodyH * 0.72f, z + sn * hx * 0.5f, yaw, hx * 0.44f, 0.35f, hz * 0.24f, stripeColor.red, stripeColor.green, stripeColor.blue, 1f, 1.1f)
        }

        // Sport wing spoiler on coupes, muscle cars & hypercars
        if (vClass == VehicleClass.HYPERCAR || vClass == VehicleClass.COUPE || vClass == VehicleClass.MUSCLE) {
            val spX = x - cs * (hx * 0.86f)
            val spZ = z - sn * (hx * 0.86f)
            dynMatteBatch.addOrientedBox(spX, 5.4f + bodyH * 0.72f + 4.4f, spZ, yaw, 3.2f, 0.7f, hz * 0.90f, 0.08f, 0.09f, 0.11f)
            dynMatteBatch.addOrientedBox(spX - sn * hz * 0.55f, 5.4f + bodyH * 0.72f + 2.2f, spZ + cs * hz * 0.55f, yaw, 1.6f, 2.2f, 0.8f, 0.08f, 0.09f, 0.11f)
            dynMatteBatch.addOrientedBox(spX + sn * hz * 0.55f, 5.4f + bodyH * 0.72f + 2.2f, spZ - cs * hz * 0.55f, yaw, 1.6f, 2.2f, 0.8f, 0.08f, 0.09f, 0.11f)
        }

        // Deep-dish tires + bright metallic alloy wheel hubs
        val wOffX = hx * 0.62f
        val wOffZ = hz * 0.98f
        for (sx in listOf(-1f, 1f)) {
            for (sz in listOf(-1f, 1f)) {
                val wx = x + cs * (wOffX * sx) - sn * (wOffZ * sz)
                val wz = z + sn * (wOffX * sx) + cs * (wOffZ * sz)
                dynMatteBatch.addOrientedBox(wx, 4.6f, wz, yaw, 6.4f, 4.6f, 2.6f, 0.06f, 0.07f, 0.09f)
                val rx = wx - sn * (sz * 2.1f)
                val rz = wz + cs * (sz * 2.1f)
                dynCarBatch.addOrientedBox(rx, 4.6f, rz, yaw, 3.6f, 2.8f, 0.8f, 0.78f, 0.82f, 0.88f, 1f, 1.2f)
            }
        }

        // Twin rear chrome exhaust tips + glowing front LED headlights & wide ground beam
        for (sz in listOf(-0.62f, 0.62f)) {
            val lx = x + cs * (hx + 0.4f) - sn * (hz * sz)
            val lz = z + sn * (hx + 0.4f) + cs * (hz * sz)
            dynEmissiveBatch.addOrientedBox(lx, 9.6f, lz, yaw, 0.9f, 1.4f, 3.4f, 1.0f, 0.97f, 0.82f, 1f)
            if (isPlayerCar || v.isPolice || v.isMissionTarget) {
                val bx = x + cs * (hx + 56f) - sn * (hz * sz * 0.9f)
                val bz = z + sn * (hx + 56f) + cs * (hz * sz * 0.9f)
                dynEmissiveBatch.addOrientedBox(bx, 1.1f, bz, yaw, 54f, 0.14f, 10f, 1.0f, 0.92f, 0.64f, 0.18f)
            }
            val ex = x - cs * (hx + 0.8f) - sn * (hz * sz * 0.65f)
            val ez = z - sn * (hx + 0.8f) + cs * (hz * sz * 0.65f)
            dynCarBatch.addOrientedBox(ex, 5.2f, ez, yaw, 1.2f, 1.1f, 1.4f, 0.76f, 0.78f, 0.82f)
        }

        // Rear full-width modern LED brake taillight bar!
        val tailAlpha = if (v.brakeOn) 1.0f else 0.78f
        dynEmissiveBatch.addOrientedBox(
            x - cs * (hx + 0.5f), 10.6f, z - sn * (hx + 0.5f), yaw,
            0.9f, if (v.brakeOn) 1.6f else 1.1f, hz * 0.86f,
            1.0f, if (v.brakeOn) 0.08f else 0.06f, 0.12f, tailAlpha
        )
        if (v.brakeOn && isPlayerCar) {
            dynEmissiveBatch.addOrientedBox(
                x - cs * (hx + 22f), 1.05f, z - sn * (hx + 22f), yaw,
                20f, 0.14f, hz * 1.1f, 1.0f, 0.10f, 0.14f, 0.28f
            )
        }

        // Police Cruiser steel bullbar + flashing lightbar + ground reflection
        if (v.isPolice) {
            dynMatteBatch.addOrientedBox(x + cs * (hx + 1.8f), 7.6f, z + sn * (hx + 1.8f), yaw, 1.5f, 3.6f, hz * 0.55f, 0.10f, 0.11f, 0.13f)
            val redOn = sin(v.sirenPhase) > 0f
            val rX = x + cs * roofMid + sn * 5.6f
            val rZ = z + sn * roofMid - cs * 5.6f
            val bX = x + cs * roofMid - sn * 5.6f
            val bZ = z + sn * roofMid + cs * 5.6f
            dynEmissiveBatch.addOrientedBox(rX, cabTopY + 2.4f, rZ, yaw, 3.2f, 1.9f, 4.8f, if (redOn) 1f else 0.25f, 0.08f, 0.12f, 1f)
            dynEmissiveBatch.addOrientedBox(bX, cabTopY + 2.4f, bZ, yaw, 3.2f, 1.9f, 4.8f, 0.10f, if (!redOn) 0.55f else 0.12f, if (!redOn) 1f else 0.28f, 1f)
            dynEmissiveBatch.addHorizontalDisc(x, 1.0f, z, 0f, 68f, 14, if (redOn) 1f else 0.14f, if (redOn) 0.12f else 0.45f, if (redOn) 0.16f else 1f, 0.22f)
        }

        if (v.isMissionTarget) {
            val pulse = 0.5f + 0.5f * sin(worldTime * 7f)
            dynEmissiveBatch.addHorizontalDisc(x, 1.1f, z, hx + 8f, hx + 18f + pulse * 6f, 16, 1f, 0.22f, 0.26f, 0.72f)
            dynEmissiveBatch.addCylinder(x, z, 2f, 180f, 13f, 5f, 10, 1f, 0.22f, 0.26f, 0.34f, 0f)
        }
    }

    private fun drawRealisticCharacter(
        x: Float, z: Float, yaw: Float,
        shirtR: Float, shirtG: Float, shirtB: Float,
        accentR: Float, accentG: Float, accentB: Float,
        stride: Float,
        isHostile: Boolean,
        specialAura: Boolean = false
    ) {
        val cs = cos(yaw); val sn = sin(yaw)
        dynEmissiveBatch.addHorizontalDisc(x, 0.78f, z, 0f, 10f, 10, 0.02f, 0.02f, 0.04f, 0.55f)
        if (isHostile) {
            dynEmissiveBatch.addHorizontalDisc(x, 1.0f, z, 14f, 20f, 12, 1f, 0.2f, 0.25f, 0.75f)
            dynEmissiveBatch.addCylinder(x, z, 1f, 95f, 8f, 3.5f, 8, 1f, 0.2f, 0.25f, 0.26f, 0f)
        } else if (specialAura) {
            dynEmissiveBatch.addHorizontalDisc(x, 1.0f, z, 12f, 22f, 14, accentR, accentG, accentB, 0.65f)
        }
        val lxOff = cs * stride
        val lzOff = sn * stride
        val sideX = -sn * 2.8f
        val sideZ = cs * 2.8f
        // Denim/tactical pants + boots
        dynMatteBatch.addOrientedBox(x + sideX + lxOff, 6.2f, z + sideZ + lzOff, yaw, 2.2f, 5.8f, 2.0f, 0.14f, 0.16f, 0.20f)
        dynMatteBatch.addOrientedBox(x - sideX - lxOff, 6.2f, z - sideZ - lzOff, yaw, 2.2f, 5.8f, 2.0f, 0.14f, 0.16f, 0.20f)
        // Jacket torso + swinging arms
        dynMatteBatch.addOrientedBox(x, 15.6f, z, yaw, 3.2f, 5.0f, 4.8f, shirtR, shirtG, shirtB)
        dynMatteBatch.addOrientedBox(x + sideX * 2.0f - lxOff * 0.6f, 15.0f, z + sideZ * 2.0f - lzOff * 0.6f, yaw, 1.6f, 4.4f, 1.4f, shirtR * 0.85f, shirtG * 0.85f, shirtB * 0.85f)
        dynMatteBatch.addOrientedBox(x - sideX * 2.0f + lxOff * 0.6f, 15.0f, z - sideZ * 2.0f + lzOff * 0.6f, yaw, 1.6f, 4.4f, 1.4f, shirtR * 0.85f, shirtG * 0.85f, shirtB * 0.85f)
        // Head + dark hair + subtle sunglasses
        dynMatteBatch.addOrientedBox(x, 23.6f, z, yaw, 2.8f, 3.1f, 2.8f, 0.80f, 0.60f, 0.42f)
        dynMatteBatch.addOrientedBox(x, 26.2f, z, yaw, 2.9f, 1.0f, 2.9f, 0.12f, 0.11f, 0.10f)
        dynEmissiveBatch.addOrientedBox(x + cs * 2.6f, 23.8f, z + sn * 2.6f, yaw, 0.6f, 0.8f, 2.2f, accentR * 0.4f, accentG * 0.4f, accentB * 0.4f)
    }

    private fun drawTexturedBuffer(buf: FloatBuffer, vertCount: Int, material: Float, texId: Int) {
        if (vertCount <= 0) return
        GLES20.glUniform1f(wMatLoc, material)
        if (texId != 0) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
            GLES20.glUniform1f(wUseTexLoc, 1f)
        } else {
            GLES20.glUniform1f(wUseTexLoc, 0f)
        }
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
        drawTexturedBuffer(dynBuffer, verts, material, 0)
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
            Log.e("SolSantos3D", "Program link failed: ${GLES20.glGetProgramInfoLog(p)}")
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
            Log.e("SolSantos3D", "Shader compile failed ($type): ${GLES20.glGetShaderInfoLog(s)}")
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
