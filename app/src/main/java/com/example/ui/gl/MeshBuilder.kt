package com.example.ui.gl

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Stride = 12 floats per vertex: pos(3), normal(3), color(4), uv(2)
 */
const val VERTEX_STRIDE_FLOATS = 12
const val VERTEX_STRIDE_BYTES = VERTEX_STRIDE_FLOATS * 4

class MeshBatch(initialFloats: Int = 12000) {
    private var data = FloatArray(initialFloats)
    var floatCount = 0
        private set

    fun clear() {
        floatCount = 0
    }

    private fun ensureCapacity(extraFloats: Int) {
        if (floatCount + extraFloats > data.size) {
            var newSize = data.size * 2
            while (newSize < floatCount + extraFloats) newSize *= 2
            data = data.copyOf(newSize)
        }
    }

    fun vertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        u: Float = 0f, v: Float = 0f
    ) {
        ensureCapacity(VERTEX_STRIDE_FLOATS)
        val i = floatCount
        data[i] = x
        data[i + 1] = y
        data[i + 2] = z
        data[i + 3] = nx
        data[i + 4] = ny
        data[i + 5] = nz
        data[i + 6] = r
        data[i + 7] = g
        data[i + 8] = b
        data[i + 9] = a
        data[i + 10] = u
        data[i + 11] = v
        floatCount = i + VERTEX_STRIDE_FLOATS
    }

    fun quad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        u1: Float = 0f, v1: Float = 0f,
        u2: Float = 1f, v2: Float = 1f
    ) {
        vertex(x1, y1, z1, nx, ny, nz, r, g, b, a, u1, v1)
        vertex(x2, y2, z2, nx, ny, nz, r, g, b, a, u2, v1)
        vertex(x3, y3, z3, nx, ny, nz, r, g, b, a, u2, v2)

        vertex(x1, y1, z1, nx, ny, nz, r, g, b, a, u1, v1)
        vertex(x3, y3, z3, nx, ny, nz, r, g, b, a, u2, v2)
        vertex(x4, y4, z4, nx, ny, nz, r, g, b, a, u1, v2)
    }

    fun tri(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        vertex(x1, y1, z1, nx, ny, nz, r, g, b, a, 0f, 0f)
        vertex(x2, y2, z2, nx, ny, nz, r, g, b, a, 1f, 0f)
        vertex(x3, y3, z3, nx, ny, nz, r, g, b, a, 0.5f, 1f)
    }

    fun addGroundRect(
        minX: Float, minZ: Float, maxX: Float, maxZ: Float, y: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        uvScale: Float = 0.02f
    ) {
        val u1 = minX * uvScale
        val u2 = maxX * uvScale
        val v1 = minZ * uvScale
        val v2 = maxZ * uvScale
        quad(
            minX, y, minZ,
            minX, y, maxZ,
            maxX, y, maxZ,
            maxX, y, minZ,
            0f, 1f, 0f,
            r, g, b, a,
            u1, v1, u2, v2
        )
    }

    /**
     * Adds an axis-aligned 3D box from (minX, minY, minZ) to (maxX, maxY, maxZ).
     * uvScale controls procedural window density for skyscrapers.
     */
    fun addBox(
        minX: Float, minY: Float, minZ: Float,
        maxX: Float, maxY: Float, maxZ: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        roofR: Float = r * 1.12f, roofG: Float = g * 1.12f, roofB: Float = b * 1.12f,
        uvScaleX: Float = 1f, uvScaleY: Float = 1f,
        drawBottom: Boolean = false
    ) {
        val dx = maxX - minX
        val dy = maxY - minY
        val dz = maxZ - minZ

        // Front (+Z)
        quad(
            minX, minY, maxZ, maxX, minY, maxZ, maxX, maxY, maxZ, minX, maxY, maxZ,
            0f, 0f, 1f, r, g, b, a, 0f, 0f, dx * uvScaleX, dy * uvScaleY
        )
        // Back (-Z)
        quad(
            maxX, minY, minZ, minX, minY, minZ, minX, maxY, minZ, maxX, maxY, minZ,
            0f, 0f, -1f, r, g, b, a, 0f, 0f, dx * uvScaleX, dy * uvScaleY
        )
        // Right (+X)
        quad(
            maxX, minY, maxZ, maxX, minY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ,
            1f, 0f, 0f, r * 0.94f, g * 0.94f, b * 0.94f, a, 0f, 0f, dz * uvScaleX, dy * uvScaleY
        )
        // Left (-X)
        quad(
            minX, minY, minZ, minX, minY, maxZ, minX, maxY, maxZ, minX, maxY, minZ,
            -1f, 0f, 0f, r * 0.90f, g * 0.90f, b * 0.90f, a, 0f, 0f, dz * uvScaleX, dy * uvScaleY
        )
        // Top (+Y)
        quad(
            minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ, minX, maxY, minZ,
            0f, 1f, 0f,
            roofR.coerceIn(0f, 1f), roofG.coerceIn(0f, 1f), roofB.coerceIn(0f, 1f), a,
            0f, 0f, dx * uvScaleX, dz * uvScaleX
        )
        if (drawBottom) {
            quad(
                minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ, minX, minY, maxZ,
                0f, -1f, 0f, r * 0.6f, g * 0.6f, b * 0.6f, a, 0f, 0f, 1f, 1f
            )
        }
    }

    /**
     * Adds an oriented local box rotated around Y by yaw radians (+X forward, +Z right).
     */
    fun addOrientedBox(
        cx: Float, cy: Float, cz: Float,
        yaw: Float,
        hx: Float, hy: Float, hz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        topBright: Float = 1.15f
    ) {
        val cs = cos(yaw)
        val sn = sin(yaw)

        fun tx(lx: Float, lz: Float) = cx + lx * cs - lz * sn
        fun tz(lx: Float, lz: Float) = cz + lx * sn + lz * cs

        val y0 = cy - hy
        val y1 = cy + hy

        // Front (+X)
        quad(
            tx(hx, -hz), y0, tz(hx, -hz), tx(hx, hz), y0, tz(hx, hz),
            tx(hx, hz), y1, tz(hx, hz), tx(hx, -hz), y1, tz(hx, -hz),
            cs, 0f, sn, r, g, b, a
        )
        // Rear (-X)
        quad(
            tx(-hx, hz), y0, tz(-hx, hz), tx(-hx, -hz), y0, tz(-hx, -hz),
            tx(-hx, -hz), y1, tz(-hx, -hz), tx(-hx, hz), y1, tz(-hx, hz),
            -cs, 0f, -sn, r * 0.9f, g * 0.9f, b * 0.9f, a
        )
        // Right (+Z)
        quad(
            tx(hx, hz), y0, tz(hx, hz), tx(-hx, hz), y0, tz(-hx, hz),
            tx(-hx, hz), y1, tz(-hx, hz), tx(hx, hz), y1, tz(hx, hz),
            -sn, 0f, cs, r * 0.92f, g * 0.92f, b * 0.92f, a
        )
        // Left (-Z)
        quad(
            tx(-hx, -hz), y0, tz(-hx, -hz), tx(hx, -hz), y0, tz(hx, -hz),
            tx(hx, -hz), y1, tz(hx, -hz), tx(-hx, -hz), y1, tz(-hx, -hz),
            sn, 0f, -cs, r * 0.88f, g * 0.88f, b * 0.88f, a
        )
        // Top (+Y)
        quad(
            tx(-hx, -hz), y1, tz(-hx, -hz), tx(hx, -hz), y1, tz(hx, -hz),
            tx(hx, hz), y1, tz(hx, hz), tx(-hx, hz), y1, tz(-hx, hz),
            0f, 1f, 0f,
            (r * topBright).coerceIn(0f, 1f),
            (g * topBright).coerceIn(0f, 1f),
            (b * topBright).coerceIn(0f, 1f),
            a
        )
    }

    /**
     * Vertical cylinder/pillar used for tree trunks, light poles, and tall mission sky-beacons.
     */
    fun addCylinder(
        cx: Float, cz: Float,
        yBottom: Float, yTop: Float,
        radiusBottom: Float, radiusTop: Float,
        segments: Int,
        r: Float, g: Float, b: Float,
        aBottom: Float = 1f, aTop: Float = 1f
    ) {
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val nx = cos((a0 + a1) * 0.5f)
            val nz = sin((a0 + a1) * 0.5f)
            vertex(cx + c0 * radiusBottom, yBottom, cz + s0 * radiusBottom, nx, 0f, nz, r, g, b, aBottom, 0f, 0f)
            vertex(cx + c1 * radiusBottom, yBottom, cz + s1 * radiusBottom, nx, 0f, nz, r, g, b, aBottom, 1f, 0f)
            vertex(cx + c1 * radiusTop, yTop, cz + s1 * radiusTop, nx, 0f, nz, r, g, b, aTop, 1f, 1f)

            vertex(cx + c0 * radiusBottom, yBottom, cz + s0 * radiusBottom, nx, 0f, nz, r, g, b, aBottom, 0f, 0f)
            vertex(cx + c1 * radiusTop, yTop, cz + s1 * radiusTop, nx, 0f, nz, r, g, b, aTop, 1f, 1f)
            vertex(cx + c0 * radiusTop, yTop, cz + s0 * radiusTop, nx, 0f, nz, r, g, b, aTop, 0f, 1f)
        }
    }

    /**
     * Real 3D palm tree with gently curving segmented trunk and 8 drooping fronds.
     */
    fun addPalmTree(x: Float, z: Float, scale: Float, seed: Float) {
        val trunkH = 44f * scale
        val leanX = sin(seed) * 7f * scale
        val leanZ = cos(seed * 1.3f) * 7f * scale
        val segs = 4
        var prevX = x
        var prevZ = z
        var prevY = 0f
        var prevR = 3.2f * scale
        for (s in 1..segs) {
            val t = s / segs.toFloat()
            val curX = x + leanX * t * t
            val curZ = z + leanZ * t * t
            val curY = trunkH * t
            val curR = (3.2f - 1.5f * t) * scale
            // Simple 5-sided trunk ring
            val sides = 5
            for (k in 0 until sides) {
                val a0 = k * (2f * PI.toFloat() / sides)
                val a1 = (k + 1) * (2f * PI.toFloat() / sides)
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val shade = 0.85f + 0.15f * (s % 2)
                quad(
                    prevX + c0 * prevR, prevY, prevZ + s0 * prevR,
                    prevX + c1 * prevR, prevY, prevZ + s1 * prevR,
                    curX + c1 * curR, curY, curZ + s1 * curR,
                    curX + c0 * curR, curY, curZ + s0 * curR,
                    c0, 0.1f, s0,
                    0.38f * shade, 0.25f * shade, 0.16f * shade, 1f
                )
            }
            prevX = curX; prevZ = curZ; prevY = curY; prevR = curR
        }

        // 8 arched drooping palm fronds
        val frondCount = 8
        for (f in 0 until frondCount) {
            val ang = f * (2f * PI.toFloat() / frondCount) + seed * 0.4f
            val dirX = cos(ang)
            val dirZ = sin(ang)
            val perpX = -dirZ
            val perpZ = dirX
            val len = (24f + (f % 2) * 5f) * scale
            val midX = prevX + dirX * len * 0.52f
            val midZ = prevZ + dirZ * len * 0.52f
            val midY = prevY + 7f * scale
            val tipX = prevX + dirX * len
            val tipZ = prevZ + dirZ * len
            val tipY = prevY - 5f * scale
            val w = 3.8f * scale
            val gTone = 0.44f + (f % 3) * 0.08f
            // Inner rising frond segment
            quad(
                prevX - perpX * w * 0.4f, prevY, prevZ - perpZ * w * 0.4f,
                prevX + perpX * w * 0.4f, prevY, prevZ + perpZ * w * 0.4f,
                midX + perpX * w, midY, midZ + perpZ * w,
                midX - perpX * w, midY, midZ - perpZ * w,
                0f, 1f, 0f,
                0.15f, gTone, 0.18f, 1f
            )
            // Outer drooping tip
            tri(
                midX - perpX * w, midY, midZ - perpZ * w,
                midX + perpX * w, midY, midZ + perpZ * w,
                tipX, tipY, tipZ,
                dirX * 0.35f, 0.85f, dirZ * 0.35f,
                0.12f, gTone * 0.85f, 0.14f, 1f
            )
        }
    }

    fun addHorizontalDisc(
        cx: Float, y: Float, cz: Float,
        innerR: Float, outerR: Float,
        segments: Int,
        r: Float, g: Float, b: Float, a: Float
    ) {
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            if (innerR <= 0.01f) {
                tri(
                    cx, y, cz,
                    cx + c0 * outerR, y, cz + s0 * outerR,
                    cx + c1 * outerR, y, cz + s1 * outerR,
                    0f, 1f, 0f, r, g, b, a
                )
            } else {
                quad(
                    cx + c0 * innerR, y, cz + s0 * innerR,
                    cx + c0 * outerR, y, cz + s0 * outerR,
                    cx + c1 * outerR, y, cz + s1 * outerR,
                    cx + c1 * innerR, y, cz + s1 * innerR,
                    0f, 1f, 0f, r, g, b, a
                )
            }
        }
    }

    fun toFloatBuffer(): FloatBuffer {
        val buf = ByteBuffer.allocateDirect(floatCount * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        buf.put(data, 0, floatCount)
        buf.position(0)
        return buf
    }

    fun copyInto(target: FloatBuffer): Int {
        if (target.capacity() < floatCount) return 0
        target.clear()
        target.put(data, 0, floatCount)
        target.position(0)
        return floatCount / VERTEX_STRIDE_FLOATS
    }

    val vertexCount: Int get() = floatCount / VERTEX_STRIDE_FLOATS
}
