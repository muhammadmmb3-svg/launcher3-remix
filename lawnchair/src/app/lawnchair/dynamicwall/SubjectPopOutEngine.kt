package app.lawnchair.dynamicwall

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MagicPortraitConfig(
    val fromShape: Int = 0,
    val toShape: Int = 14,
    val morphT: Float = 1f,
    val bgColor: Int = Color.parseColor("#111318"),
    val shapeColor: Int = Color.parseColor("#A8C7FA"),
    val textColor: Int = Color.parseColor("#E8EAF6"),
    val popOutAmount: Float = 0.58f,   // How high above the shape rim the subject pops out
    val photoScale: Float = 1.05f,
    val photoOffsetY: Float = -0.04f,
    val showClockText: Boolean = true,
    val customLabel: String = ""
)

object SubjectPopOutEngine {

    /**
     * Renders a crisp, pure flat 2D Magic Portrait wallpaper:
     * 1) Solid user-picked backdrop color
     * 2) Bulky Google-style expressive clock / label layered behind the portrait
     * 3) Smoothly morphed Material 3 Expressive shape holding the photo background
     * 4) Dynamic upper pop-out layer so the subject's head breaks cleanly above the top rim
     */
    fun render(
        photo: Bitmap?,
        cfg: MagicPortraitConfig,
        width: Int = 1080,
        height: Int = 2400
    ): Bitmap {
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val w = width.toFloat()
        val h = height.toFloat()

        // 1. Solid backdrop
        c.drawColor(cfg.bgColor)

        val cx = w * 0.50f
        val cy = h * 0.57f
        val maxR = minOf(w * 0.43f, h * 0.25f)
        val shapePath = M3Shapes30.buildMorphedPath(cfg.fromShape, cfg.toShape, cfg.morphT, cx, cy, maxR)

        // 2. Bulky Google-style expressive typography behind the portrait
        if (cfg.showClockText) {
            val now = Date()
            val hh = SimpleDateFormat("HH", Locale.getDefault()).format(now)
            val mm = SimpleDateFormat("mm", Locale.getDefault()).format(now)
            val dow = if (cfg.customLabel.isNotBlank()) cfg.customLabel.uppercase(Locale.getDefault())
                      else SimpleDateFormat("EEEE • MMM dd", Locale.getDefault()).format(now).uppercase(Locale.getDefault())

            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = cfg.textColor
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            }
            tp.textSize = w * 0.044f
            tp.letterSpacing = 0.14f
            c.drawText(dow, cx, h * 0.13f, tp)

            tp.letterSpacing = -0.04f
            tp.textSize = w * 0.34f
            tp.alpha = 242
            c.drawText("$hh:$mm", cx, h * 0.305f, tp)
        }

        // 3. Shape base plate (solid tonal color)
        val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cfg.shapeColor
            style = Paint.Style.FILL
        }
        c.drawPath(shapePath, shapePaint)

        // 4. Photo inside shape + dynamic head pop-out above top rim
        if (photo != null) {
            val drawSize = maxR * 2.25f * cfg.photoScale
            val dstTop = cy - drawSize * 0.56f + cfg.photoOffsetY * h
            val dstRect = RectF(
                cx - drawSize * 0.50f,
                dstTop,
                cx + drawSize * 0.50f,
                dstTop + drawSize * (photo.height.toFloat() / photo.width.coerceAtLeast(1))
            )

            // 4a. Background cropped tightly inside the M3 shape
            c.save()
            c.clipPath(shapePath)
            val photoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            c.drawBitmap(photo, Rect(0, 0, photo.width, photo.height), dstRect, photoPaint)
            c.restore()

            // 4b. Pop-out crown layer: keeps the main upper focus (head/shoulders)
            // breaking cleanly OUTSIDE the top of the shape with a soft feathered edge
            if (cfg.popOutAmount > 0.02f) {
                val popLayer = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val pc = Canvas(popLayer)
                pc.drawBitmap(photo, Rect(0, 0, photo.width, photo.height), dstRect, photoPaint)

                // Soft oval focus mask centered on upper head zone extending above shape rim
                val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                    shader = LinearGradient(
                        cx, dstRect.top,
                        cx, cy - maxR * (0.28f - cfg.popOutAmount * 0.25f),
                        intArrayOf(
                            Color.BLACK,
                            Color.BLACK,
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.72f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                pc.drawRect(0f, 0f, w, h, maskPaint)

                // Trim sides into a clean tall head-and-shoulders ellipse so stray background corners vanish
                val sideMask = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                }
                val headOval = Path().apply {
                    addOval(
                        RectF(
                            cx - maxR * (0.58f + cfg.popOutAmount * 0.14f),
                            dstRect.top - maxR * 0.08f,
                            cx + maxR * (0.58f + cfg.popOutAmount * 0.14f),
                            cy + maxR * 0.22f
                        ),
                        Path.Direction.CW
                    )
                }
                pc.drawPath(headOval, sideMask)
                c.drawBitmap(popLayer, 0f, 0f, null)
                popLayer.recycle()
            }
        } else {
            // Crisp default placeholder glyph when no photo chosen yet
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = cfg.bgColor
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
                textSize = maxR * 0.34f
            }
            c.drawText("PICK PHOTO", cx, cy + maxR * 0.10f, tp)
        }

        return out
    }
}
