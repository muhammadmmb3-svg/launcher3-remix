package app.lawnchair.dynamicwall

import android.animation.ValueAnimator
import android.app.Activity
import android.app.WallpaperManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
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
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class DynamicWallpaperActivity : Activity() {

    private var photo: Bitmap? = null
    private var cutout: Bitmap? = null
    private var cfg = MagicPortraitConfig()
    private lateinit var preview: ImageView
    private var statusView: TextView? = null
    private var animator: ValueAnimator? = null

    private val worker = Executors.newSingleThreadExecutor()
    private val uiHandler = Handler(Looper.getMainLooper())
    private val renderPending = AtomicBoolean(false)

    private var lastTouchX = 0f
    private var lastTouchY = 0f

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
            setPadding(36, 52, 36, 68)
        }
        root.addView(col)

        col.addView(TextView(this).apply {
            text = "Dynamic Wallpaper"
            textSize = 26f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        })
        statusView = TextView(this).apply {
            text = "Magic Portrait v2 • Drag preview to position subject"
            textSize = 13f
            setTextColor(Color.parseColor("#A8C7FA"))
            setPadding(0, 6, 0, 20)
        }
        col.addView(statusView)

        // Interactive drag-to-position preview card
        preview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 940
            ).apply { bottomMargin = 20 }
            background = GradientDrawable().apply {
                cornerRadius = 48f
                setColor(Color.parseColor("#181B26"))
            }
            clipToOutline = true
            setOnTouchListener { v, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        lastTouchX = ev.rawX
                        lastTouchY = ev.rawY
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (ev.rawX - lastTouchX) / v.width.coerceAtLeast(1)
                        val dy = (ev.rawY - lastTouchY) / v.height.coerceAtLeast(1)
                        lastTouchX = ev.rawX
                        lastTouchY = ev.rawY
                        cfg = cfg.copy(
                            photoOffsetX = (cfg.photoOffsetX + dx * 0.9f).coerceIn(-0.45f, 0.45f),
                            photoOffsetY = (cfg.photoOffsetY + dy * 0.9f).coerceIn(-0.45f, 0.45f)
                        )
                        scheduleRender()
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        true
                    }
                    else -> false
                }
            }
        }
        col.addView(preview)

        col.addView(pillButton("Pick Portrait Photo", "#A8C7FA", "#111318") {
            val pick = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }
            startActivityForResult(Intent.createChooser(pick, "Pick Portrait"), REQ_PICK)
        })

        // Mode selector chips
        col.addView(sectionLabel("Pop-Out Mode"))
        val modeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(
            "Auto Cutout" to PortraitMode.AUTO_CUTOUT,
            "Head Pop-Out" to PortraitMode.SOFT_POPOUT,
            "Clean Frame" to PortraitMode.FRAME_ONLY
        ).forEach { (label, m) ->
            modeRow.addView(chip(label) {
                cfg = cfg.copy(mode = m)
                scheduleRender()
            })
        }
        col.addView(modeRow)

        // 30 Expressive Morphing Shapes
        col.addView(sectionLabel("30 Expressive Shapes"))
        val shapeScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val shapeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        M3Shapes30.all.forEach { spec ->
            shapeRow.addView(chip(spec.name) { morphToShape(spec.id) })
        }
        shapeScroll.addView(shapeRow)
        col.addView(shapeScroll)

        // Color Palette Swatches
        col.addView(sectionLabel("Pick Color Combo"))
        val colScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val colRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        paletteSwatches.forEach { (bgHex, fgHex) ->
            val dot = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(84, 84).apply { rightMargin = 16 }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(fgHex))
                    setStroke(10, Color.parseColor(bgHex))
                }
                setOnClickListener {
                    val isLight = bgHex == "#FFFFFF" || bgHex.startsWith("#E") || bgHex.startsWith("#F")
                    cfg = cfg.copy(
                        bgColor = Color.parseColor(bgHex),
                        shapeColor = Color.parseColor(fgHex),
                        textColor = if (isLight) Color.parseColor("#111318") else Color.parseColor("#E8EAF6")
                    )
                    scheduleRender()
                }
            }
            colRow.addView(dot)
        }
        colScroll.addView(colRow)
        col.addView(colScroll)

        // Cutout sensitivity slider
        col.addView(sectionLabel("Cutout Sensitivity (Auto Cutout)"))
        col.addView(SeekBar(this).apply {
            max = 80
            progress = ((cfg.cutoutThreshold - 0.08f) * 100).toInt().coerceIn(0, 80)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    cfg = cfg.copy(cutoutThreshold = 0.08f + p / 100f)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    rebuildCutoutAsync()
                }
            })
        })

        // Portrait Zoom slider
        col.addView(sectionLabel("Portrait Zoom"))
        col.addView(SeekBar(this).apply {
            max = 150
            progress = ((cfg.photoScale - 0.7f) * 100).toInt().coerceIn(0, 150)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    cfg = cfg.copy(photoScale = 0.7f + p / 100f)
                    scheduleRender()
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        })

        // Bulky Google-style clock toggle
        col.addView(toggleRow("Bulky Expressive Clock", cfg.showClockText) { checked ->
            cfg = cfg.copy(showClockText = checked)
            scheduleRender()
        })
        col.addView(toggleRow("Depth Overlap (Head over Clock)", cfg.depthClockOverlap) { checked ->
            cfg = cfg.copy(depthClockOverlap = checked)
            scheduleRender()
        })

        // Apply buttons: Home & Lock / Lock Only
        col.addView(pillButton("Set Both (Home & Lock)", "#D0BCFF", "#111318") {
            applyWallpaper(0)
        })
        col.addView(pillButton("Set Lock Screen Only", "#252836", "#E8EAF6") {
            applyWallpaper(WallpaperManager.FLAG_LOCK)
        })

        setContentView(root)
        scheduleRender()
    }

    private fun morphToShape(targetId: Int) {
        animator?.cancel()
        val from = cfg.toShape
        cfg = cfg.copy(fromShape = from, toShape = targetId, morphT = 0f)
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 460L
            interpolator = OvershootInterpolator(1.22f)
            addUpdateListener { va ->
                cfg = cfg.copy(morphT = va.animatedValue as Float)
                scheduleRender()
            }
            start()
        }
    }

    private fun rebuildCutoutAsync() {
        val src = photo ?: return
        val thresh = cfg.cutoutThreshold
        statusView?.text = "Cutting out subject…"
        worker.execute {
            val res = SubjectPopOutEngine.buildCutout(src, thresh)
            uiHandler.post {
                cutout = res
                statusView?.text = "Magic Portrait v2 • Drag preview to position"
                scheduleRender()
            }
        }
    }

    private fun scheduleRender() {
        if (!renderPending.compareAndSet(false, true)) return
        worker.execute {
            renderPending.set(false)
            val snapCfg = cfg
            val snapPhoto = photo
            val snapCutout = cutout
            val bmp = SubjectPopOutEngine.render(snapPhoto, snapCutout, snapCfg, 540, 1200)
            uiHandler.post {
                if (!isFinishing && !isDestroyed) {
                    preview.setImageBitmap(bmp)
                }
            }
        }
    }

    private fun applyWallpaper(flag: Int) {
        statusView?.text = "Rendering full-HD wallpaper…"
        val snapCfg = cfg
        val snapPhoto = photo
        val snapCutout = cutout
        worker.execute {
            try {
                val full = SubjectPopOutEngine.render(snapPhoto, snapCutout, snapCfg, 1080, 2400)
                val wm = WallpaperManager.getInstance(this)
                if (flag == 0 || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
                    wm.setBitmap(full)
                } else {
                    wm.setBitmap(full, null, true, flag)
                }
                uiHandler.post {
                    statusView?.text = "Applied! Drag preview to tweak anytime"
                    Toast.makeText(this, "Magic Portrait applied!", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                uiHandler.post {
                    statusView?.text = "Error: ${e.message}"
                    Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    @Deprecated("Gallery picker")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PICK && resultCode == RESULT_OK) {
            val uri: Uri = data?.data ?: return
            statusView?.text = "Loading & cutting out photo…"
            worker.execute {
                val decoded = SubjectPopOutEngine.decodeOriented(this, uri, 1280)
                val seg = decoded?.let { SubjectPopOutEngine.buildCutout(it, cfg.cutoutThreshold) }
                uiHandler.post {
                    if (decoded != null) {
                        photo = decoded
                        cutout = seg
                        cfg = cfg.copy(photoOffsetX = 0f, photoOffsetY = -0.02f)
                        statusView?.text = "Magic Portrait ready • Drag to position"
                        scheduleRender()
                    } else {
                        statusView?.text = "Could not open image"
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        animator?.cancel()
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun chip(label: String, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label
        textSize = 13f
        setTextColor(Color.WHITE)
        setPadding(30, 18, 30, 18)
        background = GradientDrawable().apply {
            cornerRadius = 999f
            setColor(Color.parseColor("#252836"))
        }
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { rightMargin = 14 }
        setOnClickListener { onClick() }
    }

    private fun toggleRow(label: String, initial: Boolean, onChange: (Boolean) -> Unit): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 14, 0, 10)
        }
        row.addView(TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 15f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        row.addView(Switch(this).apply {
            isChecked = initial
            setOnCheckedChangeListener { _, checked -> onChange(checked) }
        })
        return row
    }

    private fun sectionLabel(label: String): TextView = TextView(this).apply {
        text = label
        textSize = 14f
        setTextColor(Color.parseColor("#D0BCFF"))
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        setPadding(0, 24, 0, 10)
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
            ).apply { topMargin = 12; bottomMargin = 6 }
            setOnClickListener { onClick() }
        }

    companion object {
        private const val REQ_PICK = 9031
    }
}
