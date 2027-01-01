package app.lawnchair.dynamicwall

import android.graphics.Path
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

data class M3ShapeSpec(val id: Int, val name: String, val group: String)

object M3Shapes30 {
    const val SAMPLES = 128

    val all: List<M3ShapeSpec> = listOf(
        M3ShapeSpec(0, "Circle", "Core"),
        M3ShapeSpec(1, "Squircle", "Core"),
        M3ShapeSpec(2, "Soft Square", "Core"),
        M3ShapeSpec(3, "Tall Pill", "Core"),
        M3ShapeSpec(4, "Wide Pill", "Core"),
        M3ShapeSpec(5, "Arch", "Core"),
        M3ShapeSpec(6, "Diamond", "Geo"),
        M3ShapeSpec(7, "Hexagon", "Geo"),
        M3ShapeSpec(8, "Octagon", "Geo"),
        M3ShapeSpec(9, "Pentagon", "Geo"),
        M3ShapeSpec(10, "Shield", "Geo"),
        M3ShapeSpec(11, "Teardrop", "Geo"),
        M3ShapeSpec(12, "Cookie 4", "Scallop"),
        M3ShapeSpec(13, "Cookie 6", "Scallop"),
        M3ShapeSpec(14, "Cookie 8", "Scallop"),
        M3ShapeSpec(15, "Cookie 10", "Scallop"),
        M3ShapeSpec(16, "Cookie 12", "Scallop"),
        M3ShapeSpec(17, "Cookie 16", "Scallop"),
        M3ShapeSpec(18, "Clover 4", "Organic"),
        M3ShapeSpec(19, "Flower 5", "Organic"),
        M3ShapeSpec(20, "Flower 6", "Organic"),
        M3ShapeSpec(21, "Flower 8", "Organic"),
        M3ShapeSpec(22, "Pebble", "Organic"),
        M3ShapeSpec(23, "Cloud", "Organic"),
        M3ShapeSpec(24, "Star 5", "Express"),
        M3ShapeSpec(25, "Star 6", "Express"),
        M3ShapeSpec(26, "Burst 8", "Express"),
        M3ShapeSpec(27, "Burst 12", "Express"),
        M3ShapeSpec(28, "Heart", "Express"),
        M3ShapeSpec(29, "Gem", "Express")
    )

    private fun superellipse(a: Double, n: Double, sx: Double = 1.0, sy: Double = 1.0): Float {
        val ca = abs(cos(a) / sx).pow(n)
        val sa = abs(sin(a) / sy).pow(n)
        return (1.0 / (ca + sa).pow(1.0 / n)).toFloat()
    }

    private fun polygonR(a: Double, sides: Int, rot: Double = -PI / 2.0): Float {
        val sector = 2.0 * PI / sides
        val theta = ((a - rot) % sector + sector) % sector - sector / 2.0
        return (cos(PI / sides) / cos(theta)).toFloat().coerceAtMost(1.25f)
    }

    fun radii(shapeId: Int): FloatArray {
        val out = FloatArray(SAMPLES)
        for (i in 0 until SAMPLES) {
            val a = 2.0 * PI * i / SAMPLES
            out[i] = when (shapeId) {
                0 -> 0.94f
                1 -> superellipse(a, 4.0) * 0.92f
                2 -> superellipse(a, 6.5) * 0.92f
                3 -> superellipse(a, 3.2, 0.72, 1.05) * 0.92f
                4 -> superellipse(a, 3.2, 1.08, 0.74) * 0.92f
                5 -> {
                    val s = sin(a)
                    if (s < 0.0) 0.90f else superellipse(a, 7.0, 0.90, 0.98) * 0.92f
                }
                6 -> polygonR(a, 4, 0.0) * 0.88f
                7 -> polygonR(a, 6, PI / 6.0) * 0.92f
                8 -> polygonR(a, 8, PI / 8.0) * 0.94f
                9 -> polygonR(a, 5, -PI / 2.0) * 0.92f
                10 -> {
                    val top = sin(a) < 0.1
                    if (top) superellipse(a, 5.0, 0.92, 0.95) * 0.92f
                    else (0.94f - 0.14f * sin(a).toFloat().coerceAtLeast(0f) * abs(cos(a)).toFloat())
                }
                11 -> (0.86f + 0.14f * sin(a - PI / 2.0).toFloat() * (1f - abs(cos(a)).toFloat() * 0.3f))
                12 -> 0.86f + 0.11f * cos(4 * a).toFloat()
                13 -> 0.87f + 0.10f * cos(6 * a).toFloat()
                14 -> 0.88f + 0.09f * cos(8 * a).toFloat()
                15 -> 0.89f + 0.08f * cos(10 * a).toFloat()
                16 -> 0.90f + 0.07f * cos(12 * a).toFloat()
                17 -> 0.91f + 0.06f * cos(16 * a).toFloat()
                18 -> 0.80f + 0.18f * abs(cos(2 * a)).toFloat()
                19 -> 0.78f + 0.19f * cos(5 * a - PI / 2.0).toFloat()
                20 -> 0.80f + 0.17f * cos(6 * a).toFloat()
                21 -> 0.82f + 0.15f * cos(8 * a).toFloat()
                22 -> 0.88f + 0.08f * cos(3 * a + 0.5).toFloat() + 0.05f * sin(2 * a).toFloat()
                23 -> 0.85f + 0.10f * cos(5 * a + 0.2).toFloat() + 0.04f * cos(10 * a).toFloat()
                24 -> 0.72f + 0.25f * abs(cos(2.5 * a + PI / 4.0)).toFloat().pow(0.75f)
                25 -> 0.74f + 0.23f * abs(cos(3 * a)).toFloat().pow(0.75f)
                26 -> 0.76f + 0.21f * cos(8 * a).toFloat()
                27 -> 0.78f + 0.19f * cos(12 * a).toFloat()
                28 -> {
                    val s = sin(a)
                    val c = cos(a)
                    (0.78f + 0.20f * s.toFloat() - 0.16f * abs(c).toFloat() * (1f - s.toFloat() * 0.4f)).coerceIn(0.45f, 1.02f)
                }
                else -> 0.82f + 0.14f * cos(4 * a + PI / 4.0).toFloat() + 0.04f * cos(8 * a).toFloat()
            }
        }
        return out
    }

    fun buildMorphedPath(fromId: Int, toId: Int, t: Float, cx: Float, cy: Float, maxR: Float): Path {
        val rA = radii(fromId)
        val rB = radii(toId)
        val k = t.coerceIn(0f, 1f)
        val path = Path()
        for (i in 0 until SAMPLES) {
            val a = 2.0 * PI * i / SAMPLES
            val r = (rA[i] + (rB[i] - rA[i]) * k) * maxR
            val x = cx + r * cos(a).toFloat()
            val y = cy + r * sin(a).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }
}
