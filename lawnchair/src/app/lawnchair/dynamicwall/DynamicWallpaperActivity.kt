package app.lawnchair.dynamicwall

import android.animation.ValueAnimator
import android.app.Activity
import android.app.WallpaperManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/**
 * Dynamic Wallpaper — Magic Portrait Engine for The Perfect Launcher3.
 * Pure flat 2D, 30 morphing Material 3 Expressive shapes, color picker,
 * bulky Google-style typography & head pop-out framing.
 */
class DynamicWallpaperActivity : Activity() {

    private var photo: Bitmap? = null
    private var cfg = MagicPortraitConfig()
    private lateinit var preview: ImageView
    private var animator: ValueAnimator? = null

    private val paletteSwatches = listOf(
        "#111318" to "#A8C7FA",
        "#0D1B2A" to "#D0BCFF",
        "#1A1B2E" to "#FF8A65",
        "#14211D" to "#9CD6B5",
        "#25141C" to "#FFB1C8",
        "#231F16" to "#F5C469",
        "#FFFFFF" to "#111318",
        "#E8EAF6" to "#0B57D0",
        "#F3E5F5" to "#6750A4",
        "#E0F2F1" to "#00695C"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0F1117"))
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 56, 36, 64)
        }
        root.addView(col)

        // Header
        col.addView(TextView(this).apply {
            text = "Dynamic Wallpaper"
            textSize = 26f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        })
        col.addView(TextView(this).apply {
            text = "Magic Portrait • 30 morphing M3 shapes • Head pop-out"
            textSize = 13f
            setTextColor(Color.parseColor("#A8C7FA"))
            setPadding(0, 6, 0, 24)
        })

        // Preview card
        preview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 980
            ).apply { bottomMargin = 24 }
            background = GradientDrawable().apply {
                cornerRadius = 48f
                setColor(Color.parseColor("#181B26"))
            }
            clipToOutline = true
        }
        col.addView(preview)

        // Pick photo button
        col.addView(pillButton("Pick Portrait Photo", "#A8C7FA", "#111318") {
            val pick = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }
            startActivityForResult(Intent.createChooser(pick, "Pick Portrait"), REQ_PICK)
        })

        // 30 Expressive Shapes row
        col.addView(sectionLabel("30 Expressive Shapes"))
        val shapeScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val shapeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        M3Shapes30.all.forEach { spec ->
            val chip = TextView(this).apply {
                text = spec.name
                textSize = 13f
                setTextColor(Color.WHITE)
                setPadding(32, 20, 32, 20)
                background = GradientDrawable().apply {
                    cornerRadius = 999f
                    setColor(Color.parseColor("#252836"))
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = 14 }
                setOnClickListener { morphToShape(spec.id) }
            }
            shapeRow.addView(chip)
        }
        shapeScroll.addView(shapeRow)
        col.addView(shapeScroll)

        // Color Palette Swatches
        col.addView(sectionLabel("Pick Color Combo"))
        val colScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val colRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        paletteSwatches.forEach { (bgHex, fgHex) ->
            val dot = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(86, 86).apply { rightMargin = 18 }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(fgHex))
                    setStroke(10, Color.parseColor(bgHex))
                }
                setOnClickListener {
                    cfg = cfg.copy(
                        bgColor = Color.parseColor(bgHex),
                        shapeColor = Color.parseColor(fgHex),
                        textColor = if (bgHex == "#FFFFFF" || bgHex.startsWith("#E") || bgHex.startsWith("#F"))
                            Color.parseColor("#111318") else Color.parseColor("#E8EAF6")
                    )
                    renderNow()
                }
            }
            colRow.addView(dot)
        }
        colScroll.addView(colRow)
        col.addView(colScroll)

        // Pop-out slider
        col.addView(sectionLabel("Head Pop-Out Height"))
        col.addView(SeekBar(this).apply {
            max = 100
            progress = (cfg.popOutAmount * 100).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    cfg = cfg.copy(popOutAmount = p / 100f)
                    renderNow()
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        })

        // Photo scale slider
        col.addView(sectionLabel("Portrait Zoom"))
        col.addView(SeekBar(this).apply {
            max = 120
            progress = ((cfg.photoScale - 0.7f) * 100).toInt().coerceIn(0, 120)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    cfg = cfg.copy(photoScale = 0.7f + p / 100f)
                    renderNow()
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        })

        // Bulky Google-style clock toggle
        val clkRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 20, 0, 24)
        }
        clkRow.addView(TextView(this).apply {
            text = "Bulky Expressive Clock"
            setTextColor(Color.WHITE)
            textSize = 15f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        clkRow.addView(Switch(this).apply {
            isChecked = cfg.showClockText
            setOnCheckedChangeListener { _, checked ->
                cfg = cfg.copy(showClockText = checked)
                renderNow()
            }
        })
        col.addView(clkRow)

        // Apply wallpaper button
        col.addView(pillButton("Set Dynamic Wallpaper", "#D0BCFF", "#111318") {
            applyWallpaper()
        })

        setContentView(root)
        renderNow()
    }

    private fun morphToShape(targetId: Int) {
        animator?.cancel()
        val from = cfg.toShape
        cfg = cfg.copy(fromShape = from, toShape = targetId, morphT = 0f)
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 460L
            interpolator = OvershootInterpolator(1.25f)
            addUpdateListener { va ->
                cfg = cfg.copy(morphT = va.animatedValue as Float)
                renderNow()
            }
            start()
        }
    }

    private fun renderNow() {
        preview.setImageBitmap(SubjectPopOutEngine.render(photo, cfg, 720, 1600))
    }

    private fun applyWallpaper() {
        try {
            val full = SubjectPopOutEngine.render(photo, cfg, 1080, 2400)
            WallpaperManager.getInstance(this).setBitmap(full)
            Toast.makeText(this, "Dynamic Wallpaper applied!", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    @Deprecated("Simple gallery picker")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PICK && resultCode == RESULT_OK) {
            val uri: Uri = data?.data ?: return
            contentResolver.openInputStream(uri)?.use { stream ->
                photo = BitmapFactory.decodeStream(stream)
                renderNow()
            }
        }
    }

    private fun sectionLabel(label: String): TextView = TextView(this).apply {
        text = label
        textSize = 14f
        setTextColor(Color.parseColor("#D0BCFF"))
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        setPadding(0, 28, 0, 12)
    }

    private fun pillButton(label: String, bgHex: String, fgHex: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 15f
            setTextColor(Color.parseColor(fgHex))
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            background = GradientDrawable().apply {
                cornerRadius = 999f
                setColor(Color.parseColor(bgHex))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 14; bottomMargin = 8 }
            setOnClickListener { onClick() }
        }

    companion object {
        private const val REQ_PICK = 9031
    }
}
