package com.customcursor.app.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.*
import android.graphics.*
import android.net.Uri
import android.os.Build
import android.view.*
import android.view.accessibility.AccessibilityEvent
import com.customcursor.app.model.CursorConfig
import com.customcursor.app.model.CursorShape
import com.customcursor.app.service.CursorOverlayService
import kotlin.math.*

class CursorAccessibilityService : AccessibilityService() {

    private lateinit var wm: WindowManager
    private var overlay: CursorOverlayView? = null
    private var cfg = CursorConfig()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, i: Intent) {
            if (i.action != CursorOverlayService.ACTION_UPDATE_CONFIG) return

            cfg = cfg.copy(
                shape = CursorShape.entries.find {
                    it.name == i.getStringExtra(
                        CursorOverlayService.EXTRA_CONFIG_SHAPE
                    )
                } ?: cfg.shape,

                sizeDp = i.getFloatExtra(
                    CursorOverlayService.EXTRA_CONFIG_SIZE, cfg.sizeDp
                ),

                fillColorArgb = i.getIntExtra(
                    CursorOverlayService.EXTRA_FILL_COLOR, cfg.fillColorArgb
                ),

                borderColorArgb = i.getIntExtra(
                    CursorOverlayService.EXTRA_BORDER_COLOR, cfg.borderColorArgb
                ),

                borderThicknessDp = i.getFloatExtra(
                    CursorOverlayService.EXTRA_BORDER_THICK, cfg.borderThicknessDp
                ),

                opacity = i.getFloatExtra(
                    CursorOverlayService.EXTRA_OPACITY, cfg.opacity
                ),

                customImageUri = i.getStringExtra("custom_image_uri")
            )

            overlay?.updateConfig(cfg)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()

        wm = getSystemService(WINDOW_SERVICE) as WindowManager

        val view = CursorOverlayView(this, cfg)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        wm.addView(view, params)
        overlay = view

        val filter = IntentFilter(CursorOverlayService.ACTION_UPDATE_CONFIG)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(receiver, filter)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {
        overlay?.let {
            runCatching { wm.removeView(it) }
        }
        overlay = null
    }

    override fun onDestroy() {
        onInterrupt()
        runCatching { unregisterReceiver(receiver) }
        super.onDestroy()
    }
}

class CursorOverlayView(
    ctx: Context,
    private var cfg: CursorConfig
) : View(ctx) {

    private var cx = -999f
    private var cy = -999f

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private var customBitmap: Bitmap? = null

    init {
        applyConfig()
    }

    fun updateConfig(config: CursorConfig) {
        cfg = config
        applyConfig()
        loadCustomImage()
        invalidate()
    }

    private fun applyConfig() {
        fillPaint.color = cfg.fillColorArgb
        fillPaint.alpha = (cfg.opacity * 255).toInt()

        borderPaint.color = cfg.borderColorArgb
        borderPaint.strokeWidth =
            cfg.borderThicknessDp * resources.displayMetrics.density

        imagePaint.alpha = (cfg.opacity * 255).toInt()
    }

    private fun loadCustomImage() {
        customBitmap = null

        val uriString = cfg.customImageUri ?: return

        try {
            val inputStream: java.io.InputStream? =
                context.contentResolver.openInputStream(Uri.parse(uriString))

            if (inputStream != null) {
                inputStream.use { stream: java.io.InputStream ->
                    customBitmap = BitmapFactory.decodeStream(stream)
                }
            }
        } catch (_: Exception) {
            customBitmap = null
        }
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.source and InputDevice.SOURCE_MOUSE != 0) {
            cx = event.x
            cy = event.y
            invalidate()
            return true
        }

        return super.onGenericMotionEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        if (cx < 0f || cy < 0f) return

        val density = resources.displayMetrics.density
        val size = cfg.sizeDp * density

        val bitmap = customBitmap

        if (bitmap != null) {
            val destination = RectF(
                cx,
                cy,
                cx + size,
                cy + size
            )
            canvas.drawBitmap(bitmap, null, destination, imagePaint)
            return
        }

        val s = size

        when (cfg.shape) {
            CursorShape.ARROW -> {
                val p = Path().apply {
                    moveTo(cx, cy)
                    lineTo(cx, cy + s * .75f)
                    lineTo(cx + s * .28f, cy + s * .55f)
                    lineTo(cx + s * .44f, cy + s * .92f)
                    lineTo(cx + s * .56f, cy + s * .88f)
                    lineTo(cx + s * .4f, cy + s * .5f)
                    lineTo(cx + s * .62f, cy + s * .5f)
                    close()
                }
                canvas.drawPath(p, fillPaint)
                canvas.drawPath(p, borderPaint)
            }

            CursorShape.CIRCLE -> {
                canvas.drawCircle(cx + s / 2, cy + s / 2, s / 2, fillPaint)
                canvas.drawCircle(cx + s / 2, cy + s / 2, s / 2, borderPaint)
            }

            CursorShape.CROSSHAIR -> {
                val g = s * .15f
                canvas.drawLine(cx - s / 2, cy, cx - g, cy, fillPaint)
                canvas.drawLine(cx + g, cy, cx + s / 2, cy, fillPaint)
                canvas.drawLine(cx, cy - s / 2, cx, cy - g, fillPaint)
                canvas.drawLine(cx, cy + g, cx, cy + s / 2, fillPaint)
                canvas.drawCircle(cx, cy, g, borderPaint)
            }

            CursorShape.DIAMOND -> {
                val p = Path().apply {
                    moveTo(cx + s / 2, cy)
                    lineTo(cx + s, cy + s / 2)
                    lineTo(cx + s / 2, cy + s)
                    lineTo(cx, cy + s / 2)
                    close()
                }
                canvas.drawPath(p, fillPaint)
                canvas.drawPath(p, borderPaint)
            }

            CursorShape.STAR -> {
                val p = Path()
                val centerX = cx + s / 2
                val centerY = cy + s / 2

                for (i in 0 until 10) {
                    val angle = Math.PI / 5 * i - Math.PI / 2
                    val radius = if (i % 2 == 0) s / 2 else s / 5

                    val x = centerX + radius * cos(angle).toFloat()
                    val y = centerY + radius * sin(angle).toFloat()

                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }

                p.close()
                canvas.drawPath(p, fillPaint)
                canvas.drawPath(p, borderPaint)
            }

            CursorShape.HAND -> {
                val p = Path().apply {
                    moveTo(cx + s * .3f, cy + s * .4f)
                    lineTo(cx + s * .3f, cy + s * .85f)
                    lineTo(cx + s * .7f, cy + s * .85f)
                    lineTo(cx + s * .7f, cy + s * .25f)
                    lineTo(cx + s * .62f, cy + s * .25f)
                    lineTo(cx + s * .62f, cy + s * .15f)
                    lineTo(cx + s * .52f, cy + s * .15f)
                    lineTo(cx + s * .52f, cy + s * .1f)
                    lineTo(cx + s * .42f, cy + s * .1f)
                    lineTo(cx + s * .42f, cy + s * .15f)
                    lineTo(cx + s * .38f, cy + s * .15f)
                    lineTo(cx + s * .38f, cy + s * .25f)
                    lineTo(cx + s * .3f, cy + s * .25f)
                    close()
                }
                canvas.drawPath(p, fillPaint)
                canvas.drawPath(p, borderPaint)
            }
        }
    }
}
