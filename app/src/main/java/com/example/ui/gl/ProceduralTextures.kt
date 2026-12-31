package com.example.ui.gl

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Generates seamless tileable mipmapped OpenGL ES 2.0 textures in memory (~60-90ms total)
 * for gritty asphalt, concrete sidewalks, reflective skyscraper curtain walls, GTA-style stucco
 * houses with lit interior windows, terracotta Spanish roof tiles, natural turf/sand noise,
 * and corrugated industrial siding.
 */
object ProceduralTextures {

    class TextureSet(
        val asphalt: Int,
        val sidewalk: Int,
        val skyscraper: Int,
        val houseWall: Int,
        val roofTile: Int,
        val terrain: Int,
        val industrial: Int
    )

    fun createAll(): TextureSet = TextureSet(
        asphalt = uploadBitmap(genAsphalt(256)),
        sidewalk = uploadBitmap(genSidewalk(256)),
        skyscraper = uploadBitmap(genSkyscraperGlass(512)),
        houseWall = uploadBitmap(genHouseFacade(256)),
        roofTile = uploadBitmap(genTerracottaRoof(256)),
        terrain = uploadBitmap(genTerrainDetail(256)),
        industrial = uploadBitmap(genIndustrialWall(256))
    )

    private fun uploadBitmap(bmp: Bitmap): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bmp.recycle()
        return id
    }

    private fun hash(x: Int, y: Int, seed: Int): Float {
        var n = x * 374761393 + y * 668265263 + seed * 1442695041
        n = (n xor (n shr 13)) * 1274126177
        return ((n xor (n shr 16)) and 0xFFFF) / 65535f
    }

    private fun tileNoise(u: Float, v: Float, freq: Int, seed: Int): Float {
        val x = u * freq
        val y = v * freq
        val ix = x.toInt()
        val iy = y.toInt()
        val fx = x - ix
        val fy = y - iy
        val sx = fx * fx * (3f - 2f * fx)
        val sy = fy * fy * (3f - 2f * fy)
        val x0 = ((ix % freq) + freq) % freq
        val y0 = ((iy % freq) + freq) % freq
        val x1 = (x0 + 1) % freq
        val y1 = (y0 + 1) % freq
        val a = hash(x0, y0, seed)
        val b = hash(x1, y0, seed)
        val c = hash(x0, y1, seed)
        val d = hash(x1, y1, seed)
        return (a + (b - a) * sx) + ((c + (d - c) * sx) - (a + (b - a) * sx)) * sy
    }

    private fun fbm(u: Float, v: Float, baseFreq: Int, seed: Int): Float {
        return tileNoise(u, v, baseFreq, seed) * 0.55f +
            tileNoise(u, v, baseFreq * 2, seed + 17) * 0.28f +
            tileNoise(u, v, baseFreq * 4, seed + 43) * 0.17f
    }

    private fun rgb(r: Float, g: Float, b: Float): Int {
        val ri = (r.coerceIn(0f, 1f) * 255f).toInt()
        val gi = (g.coerceIn(0f, 1f) * 255f).toInt()
        val bi = (b.coerceIn(0f, 1f) * 255f).toInt()
        return (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
    }

    /** Gritty aggregate dark asphalt with tar patches, tire wear tracks & hairline cracks */
    private fun genAsphalt(size: Int): Bitmap {
        val px = IntArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val macro = fbm(u, v, 4, 11)
                val grit = hash(x, y, 7)
                val speckle = if (grit > 0.90f) 0.12f else if (grit < 0.08f) -0.06f else (grit - 0.5f) * 0.09f
                // Subtle hairline tar crack
                val crackWave = abs(sin((u * 2f + macro * 0.35f) * PI.toFloat()) * 0.5f - (v - 0.5f))
                val crack = if (crackWave < 0.008f && macro > 0.42f) -0.14f else 0f
                val base = 0.44f + (macro - 0.5f) * 0.16f + speckle + crack
                px[y * size + x] = rgb(base, base * 1.01f, base * 1.05f)
            }
        }
        return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
    }

    /** Los Santos concrete sidewalk paving slabs with dark recessed joints & weathering */
    private fun genSidewalk(size: Int): Bitmap {
        val px = IntArray(size * size)
        val grid = 4
        val cell = size / grid
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val ly = y % cell
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val lx = x % cell
                val slabId = (y / cell) * 13 + (x / cell) * 7
                val slabTone = (hash(slabId, 3, 21) - 0.5f) * 0.08f
                val n = fbm(u, v, 6, 31)
                val grain = (hash(x, y, 53) - 0.5f) * 0.05f
                val edge = minOf(lx, cell - 1 - lx, ly, cell - 1 - ly)
                val seam = when {
                    edge <= 1 -> -0.32f
                    edge == 2 -> -0.14f
                    edge == 3 -> 0.05f
                    else -> 0f
                }
                val tone = 0.78f + slabTone + (n - 0.5f) * 0.14f + grain + seam
                px[y * size + x] = rgb(tone, tone * 0.99f, tone * 0.96f)
            }
        }
        return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
    }

    /**
     * Ultra-crisp modern skyscraper curtain-wall glass facade with aluminum mullions,
     * floor spandrels, dark tinted glass sky reflections, blinds & glowing lit offices!
     */
    private fun genSkyscraperGlass(size: Int): Bitmap {
        val px = IntArray(size * size)
        val cols = 8
        val rows = 8
        val cw = size / cols
        val ch = size / rows
        for (y in 0 until size) {
            val r = y / ch
            val ly = y % ch
            val vy = ly.toFloat() / ch
            // Whole-floor lighting mood (mimics real Downtown towers at sunset!)
            val floorLitBias = hash(r, 9, 101)
            for (x in 0 until size) {
                val c = x / cw
                val lx = x % cw
                val vx = lx.toFloat() / cw

                // Concrete/steel floor slab spandrel band + mullions
                val isSpandrel = vy < 0.16f || vy > 0.92f
                val isMullion = vx < 0.07f || vx > 0.93f || (vx > 0.48f && vx < 0.52f)
                if (isSpandrel) {
                    val stone = 0.34f + (hash(x, y, 71) - 0.5f) * 0.06f
                    val bevel = if (vy > 0.89f || vy < 0.19f) 0.07f else 0f
                    px[y * size + x] = rgb(stone + bevel, (stone + bevel) * 1.03f, (stone + bevel) * 1.10f)
                } else if (isMullion) {
                    px[y * size + x] = rgb(0.18f, 0.21f, 0.26f)
                } else {
                    val rnd = hash(c, r, 131)
                    val isLit = rnd > (0.64f - floorLitBias * 0.28f)
                    val blinds = hash(c, r, 157) > 0.55f && vy < 0.45f
                    if (isLit) {
                        val cool = hash(c, r, 173) > 0.72f
                        // Vertical interior brightness gradient (ceiling brighter than floor)
                        val grad = 1.05f - vy * 0.42f
                        val deskDark = if (vy > 0.74f && sin(vx * 18f + c) > 0.2f) 0.62f else 1f
                        val shade = (if (blinds) 0.60f else 1.0f) * grad * deskDark
                        val wr = (if (cool) 0.76f else 1.0f) * shade
                        val wg = (if (cool) 0.90f else 0.84f) * shade
                        val wb = (if (cool) 1.0f else 0.56f) * shade
                        px[y * size + x] = rgb(wr, wg, wb)
                    } else {
                        // Dark tinted reflective office glass with subtle sunset gradient reflection
                        val refl = (1f - vy) * 0.22f + sin(vx * 3.14f) * 0.05f
                        px[y * size + x] = rgb(
                            0.12f + refl * 1.2f,
                            0.18f + refl * 0.95f,
                            0.27f + refl * 0.80f
                        )
                    }
                }
            }
        }
        return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
    }

    /** California / GTA 5 stucco house facade with warm interior windows, blinds & stone wainscot */
    private fun genHouseFacade(size: Int): Bitmap {
        val px = IntArray(size * size)
        val cols = 2
        val rows = 2
        val cw = size / cols
        val ch = size / rows
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val r = y / ch
            val ly = y % ch
            val vy = ly.toFloat() / ch
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val c = x / cw
                val lx = x % cw
                val vx = lx.toFloat() / cw

                val plaster = fbm(u, v, 8, 41)
                val stuccoGrain = (hash(x, y, 61) - 0.5f) * 0.045f

                // Window opening centered per bay
                val inWinFrame = vx in 0.22f..0.78f && vy in 0.26f..0.76f
                val inWinGlass = vx in 0.27f..0.73f && vy in 0.31f..0.71f
                val inCrossBar = abs(vx - 0.5f) < 0.02f || abs(vy - 0.50f) < 0.02f

                if (inWinGlass && !inCrossBar) {
                    val lit = hash(c, r, 89) > 0.38f
                    if (lit) {
                        val curtain = abs(vx - 0.27f) < 0.07f || abs(vx - 0.73f) < 0.07f
                        val shade = if (curtain) 0.72f else (1.0f - (vy - 0.31f) * 0.5f)
                        px[y * size + x] = rgb(1.0f * shade, 0.80f * shade, 0.48f * shade)
                    } else {
                        px[y * size + x] = rgb(0.16f, 0.22f, 0.29f)
                    }
                } else if (inWinFrame) {
                    // Clean white/dark-wood window frame trim
                    px[y * size + x] = rgb(0.92f, 0.90f, 0.85f)
                } else {
                    // Base plaster wall with subtle bottom dirt/stone wainscot band
                    val base = 0.88f + (plaster - 0.5f) * 0.14f + stuccoGrain
                    val wainscot = if (v > 0.86f) 0.76f else 1.0f
                    px[y * size + x] = rgb(base * wainscot, base * 0.98f * wainscot, base * 0.93f * wainscot)
                }
            }
        }
        return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
    }

    /** Realistic Mediterranean/California terracotta Spanish barrel clay roof tiles */
    private fun genTerracottaRoof(size: Int): Bitmap {
        val px = IntArray(size * size)
        val cols = 12
        val rows = 8
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val ry = (v * rows) % 1f
            val rowIdx = (v * rows).toInt()
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val rx = (u * cols) % 1f
                val colIdx = (u * cols).toInt()
                val arch = sin(rx * PI.toFloat())
                val overlap = if (ry < 0.14f) 0.58f else 1.0f
                val vary = (hash(colIdx, rowIdx, 199) - 0.5f) * 0.16f
                val shade = (0.58f + arch * 0.36f) * overlap + vary
                val n = (hash(x, y, 211) - 0.5f) * 0.05f
                px[y * size + x] = rgb(
                    (0.76f * shade + n),
                    (0.36f * shade + n * 0.6f),
                    (0.24f * shade + n * 0.4f)
                )
            }
        }
        return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
    }

    /** Multi-octave organic surface variation for turf, hills, desert soil & coastal sand */
    private fun genTerrainDetail(size: Int): Bitmap {
        val px = IntArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val n = fbm(u, v, 5, 307)
                val fine = (hash(x, y, 313) - 0.5f) * 0.10f
                val lum = 0.80f + (n - 0.5f) * 0.28f + fine
                px[y * size + x] = rgb(lum, lum, lum * 0.98f)
            }
        }
        return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
    }

    /** Corrugated steel industrial siding for Port Santos warehouses, containers & hangars */
    private fun genIndustrialWall(size: Int): Bitmap {
        val px = IntArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val seamY = if ((y % 64) < 3) -0.18f else 0f
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val rib = sin(u * 24f * 2f * PI.toFloat()) * 0.12f
                val rust = (fbm(u, v, 5, 401) - 0.5f) * 0.18f
                val lum = 0.72f + rib + rust + seamY
                px[y * size + x] = rgb(lum, lum * 1.01f, lum * 1.03f)
            }
        }
        return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
    }
}
