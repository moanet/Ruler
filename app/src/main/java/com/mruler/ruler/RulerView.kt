package com.mruler.ruler

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 横屏直尺：测量轴是屏幕长边（横向），刻度沿下沿排，游标是一条竖线。
 */
class RulerView(context: Context) : View(context) {

    var cfg: RulerConfig = RulerConfig()
        set(value) {
            field = value
            invalidate()
        }

    var onOpenSettings: (() -> Unit)? = null

    private val d = resources.displayMetrics.density
    private fun dp(v: Float): Float = v * d
    private fun sp(v: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)

    private val cBg = Color.parseColor("#F7F7FA")
    private val cFg = Color.parseColor("#141418")
    private val cAccent = Color.parseColor("#0B8C7B")
    private val cSec = Color.parseColor("#6A6A75")
    private val cCard = Color.parseColor("#FFFFFF")

    private fun alpha(color: Int, a: Float): Int = Color.argb(
        (255 * a).toInt().coerceIn(0, 255),
        Color.red(color), Color.green(color), Color.blue(color)
    )

    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        fontFeatureSettings = "tnum"
    }
    private val cursorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val panelStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val bigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        fontFeatureSettings = "tnum"
    }
    private val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        fontFeatureSettings = "tnum"
    }
    private val btnFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val btnStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private var cursorX = -1f
    private var dragOffset = 0f
    private var dragging = false

    private val handleRect = RectF()
    private val plusRect = RectF()
    private val minusRect = RectF()
    private val gearRect = RectF()
    private val chipRect = RectF()

    private var zeroX = 0f
    private var pxPerMm = 6.3f

    private val handler = Handler(Looper.getMainLooper())
    private var repeatDir = 0
    private var repeatTicks = 0
    private val repeatRunnable = object : Runnable {
        override fun run() {
            if (repeatDir == 0) return
            val step = if (repeatTicks > 10) 2.0f else 0.5f
            nudge(repeatDir * step)
            repeatTicks++
            handler.postDelayed(this, if (repeatTicks > 10) 55L else 95L)
        }
    }

    init {
        labelPaint.textSize = sp(11f)
        bigPaint.textSize = sp(34f)
        unitPaint.textSize = sp(15f)
        subPaint.textSize = sp(12f)
        edgePaint.strokeWidth = dp(1.2f)
        edgePaint.pathEffect = DashPathEffect(floatArrayOf(dp(5f), dp(5f)), 0f)
        cursorPaint.strokeWidth = dp(2f)
        panelStroke.strokeWidth = dp(1f)
        btnStroke.strokeWidth = dp(1f)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (cursorX < 0f) cursorX = w * 0.42f
    }

    private fun compute() {
        pxPerMm = cfg.pxPerMm.coerceIn(1f, 80f)
        val off = cfg.effectiveOffsetMm * pxPerMm
        zeroX = if (cfg.zeroLeft) -off else width + off
    }

    fun readingMm(): Float = abs(cursorX - zeroX) / pxPerMm

    fun nudge(deltaMm: Float) {
        compute()
        cursorX = if (cfg.zeroLeft) {
            cursorX + deltaMm * pxPerMm
        } else {
            cursorX - deltaMm * pxPerMm
        }
        clampCursor()
        invalidate()
    }

    private fun clampCursor() {
        if (width <= 0) return
        cursorX = cursorX.coerceIn(dp(2f), width - dp(2f))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        compute()
        if (cursorX < 0f) cursorX = width * 0.42f
        canvas.drawColor(cBg)
        drawScale(canvas)
        drawCursor(canvas)
        drawReadout(canvas)
        drawControls(canvas)
    }

    // ---------------- 刻度 ----------------

    private fun tickX(mm: Float): Float =
        if (cfg.zeroLeft) zeroX + mm * pxPerMm else zeroX - mm * pxPerMm

    private fun drawScale(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val y0 = if (cfg.ticksBottom) h else 0f
        val dirY = if (cfg.ticksBottom) -1f else 1f

        // 机身外沿起算的虚线提示
        edgePaint.color = alpha(cAccent, 0.26f)
        val edgeY = if (cfg.ticksBottom) h - dp(0.5f) else dp(0.5f)
        canvas.drawLine(dp(4f), edgeY, w - dp(4f), edgeY, edgePaint)

        val span = w + cfg.effectiveOffsetMm * pxPerMm

        if (cfg.unit == RulerConfig.UNIT_IN) {
            val mmPerEighth = 25.4f / 8f
            val maxStep = (span / pxPerMm / mmPerEighth).toInt() + 2
            for (e in 0..maxStep) {
                val x = tickX(e * mmPerEighth)
                if (x < -dp(4f) || x > w + dp(4f)) continue
                val major = e % 8 == 0
                val semi = e % 4 == 0
                drawTick(canvas, x, y0, dirY, major, semi)
                if (major) drawLabel(canvas, x, y0, dirY, (e / 8).toString(), w)
            }
        } else {
            val maxK = (span / pxPerMm).toInt() + 2
            for (k in 0..maxK) {
                val x = tickX(k.toFloat())
                if (x < -dp(4f) || x > w + dp(4f)) continue
                val major = k % 10 == 0
                val semi = k % 5 == 0
                drawTick(canvas, x, y0, dirY, major, semi)
                if (major) {
                    val text = if (cfg.unit == RulerConfig.UNIT_MM) k.toString() else (k / 10).toString()
                    drawLabel(canvas, x, y0, dirY, text, w)
                }
            }
        }
    }

    private fun drawTick(canvas: Canvas, x: Float, y0: Float, dirY: Float, major: Boolean, semi: Boolean) {
        val len = when {
            major -> dp(15f)
            semi -> dp(9f)
            else -> dp(5f)
        }
        tickPaint.strokeWidth = when {
            major -> dp(1.8f)
            semi -> dp(1.2f)
            else -> dp(0.8f)
        }
        tickPaint.color = alpha(cFg, if (major) 1f else if (semi) 0.8f else 0.55f)
        canvas.drawLine(x, y0, x, y0 + dirY * len, tickPaint)
    }

    private fun drawLabel(
        canvas: Canvas, x: Float, y0: Float, dirY: Float, text: String, viewW: Float
    ) {
        labelPaint.textSize = sp(cfg.labelSp)
        labelPaint.color = alpha(cFg, 0.78f)
        labelPaint.textAlign = Paint.Align.CENTER
        val half = labelPaint.measureText(text) / 2f
        val tx = x.coerceIn(half + dp(2f), viewW - half - dp(2f))
        val ty = y0 + dirY * (dp(15f) + labelPaint.textSize * 0.80f + dp(3f))
        canvas.drawText(text, tx, ty, labelPaint)
    }

    // ---------------- 游标 ----------------

    private fun drawCursor(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()

        val handleW = dp(46f)
        val handleH = dp(84f)
        val sideOffset = if (cfg.zeroLeft) -dp(34f) else dp(34f)
        val minCx = handleW / 2 + dp(6f)
        val maxCx = w - handleW / 2 - dp(6f)
        var handleCx = cursorX + sideOffset
        // 贴边放不下时翻到另一侧，避免手柄压住游标线
        if (handleCx < minCx || handleCx > maxCx) handleCx = cursorX - sideOffset
        handleCx = handleCx.coerceIn(minCx, maxCx)

        val cy = h / 2f
        handleRect.set(handleCx - handleW / 2, cy - handleH / 2,
            handleCx + handleW / 2, cy + handleH / 2)

        // 连接短线
        cursorPaint.color = alpha(cAccent, 0.4f)
        cursorPaint.strokeWidth = dp(1.2f)
        val from = if (handleCx > cursorX) handleRect.left else handleRect.right
        canvas.drawLine(cursorX, cy, from, cy, cursorPaint)

        // 游标竖线
        cursorPaint.color = cAccent
        cursorPaint.strokeWidth = dp(2f)
        canvas.drawLine(cursorX, dp(1f), cursorX, h - dp(1f), cursorPaint)

        // 手柄
        handlePaint.color = cAccent
        canvas.drawRoundRect(handleRect, dp(14f), dp(14f), handlePaint)

        gripPaint.color = Color.WHITE
        gripPaint.strokeWidth = dp(2.2f)
        val gy = handleRect.top + dp(24f)
        val gx = handleRect.centerX()
        for (i in 0..2) {
            val y = gy + i * dp(11f)
            canvas.drawLine(gx - dp(8f), y, gx + dp(8f), y, gripPaint)
        }
    }

    // ---------------- 读数 ----------------

    private fun valueText(mm: Float): String = when (cfg.unit) {
        RulerConfig.UNIT_MM -> String.format(Locale.US, "%.1f", mm)
        RulerConfig.UNIT_IN -> String.format(Locale.US, "%.3f", mm / 25.4f)
        else -> String.format(Locale.US, "%.2f", mm / 10f)
    }

    private fun unitText(): String = when (cfg.unit) {
        RulerConfig.UNIT_MM -> "mm"
        RulerConfig.UNIT_IN -> "in"
        else -> "cm"
    }

    private fun subText(mm: Float): String = when (cfg.unit) {
        RulerConfig.UNIT_MM -> String.format(Locale.US, "%.2f cm", mm / 10f)
        RulerConfig.UNIT_IN -> String.format(Locale.US, "%.1f mm", mm)
        else -> String.format(Locale.US, "%.1f mm", mm)
    }

    /** 读数与控制按钮都放在刻度对侧，避免压住刻度。 */
    private fun controlEdgeTop(): Boolean = cfg.ticksBottom

    private fun drawReadout(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val mm = readingMm()

        val main = valueText(mm)
        val unit = unitText()
        val sub = subText(mm)

        val pad = dp(16f)
        val mainW = bigPaint.measureText(main)
        val unitW = unitPaint.measureText(unit)
        val subW = subPaint.measureText(sub)

        var chipW = max(pad * 2 + mainW + dp(7f) + unitW, pad * 2 + subW)
        chipW = chipW.coerceAtMost(w - dp(220f))
        val chipH = dp(66f)

        val top = if (controlEdgeTop()) dp(12f) else h - dp(12f) - chipH
        val bottom = top + chipH
        chipRect.set(dp(14f), top, dp(14f) + chipW, bottom)

        panelPaint.color = alpha(cCard, 0.97f)
        canvas.drawRoundRect(chipRect, dp(16f), dp(16f), panelPaint)
        panelStroke.color = alpha(cFg, 0.10f)
        canvas.drawRoundRect(chipRect, dp(16f), dp(16f), panelStroke)

        bigPaint.color = cFg
        unitPaint.color = cSec
        subPaint.color = cSec

        val base1 = top + dp(38f)
        canvas.drawText(main, chipRect.left + pad, base1, bigPaint)
        canvas.drawText(unit, chipRect.left + pad + mainW + dp(7f), base1, unitPaint)

        val base2 = top + dp(56f)
        canvas.drawText(sub, chipRect.left + pad, base2, subPaint)
    }

    // ---------------- 控件 ----------------

    private fun drawControls(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val r = dp(23f)
        val cy = if (controlEdgeTop()) dp(45f) else h - dp(45f)

        val gearSize = dp(40f)
        val gearRight = w - dp(14f)
        gearRect.set(gearRight - gearSize, cy - gearSize / 2, gearRight, cy + gearSize / 2)

        val plusCx = gearRect.left - dp(12f) - r
        val minusCx = plusCx - r * 2 - dp(10f)
        plusRect.set(plusCx - r, cy - r, plusCx + r, cy + r)
        minusRect.set(minusCx - r, cy - r, minusCx + r, cy + r)

        for (rect in arrayOf(plusRect, minusRect)) {
            btnFill.color = alpha(cCard, 0.94f)
            canvas.drawCircle(rect.centerX(), rect.centerY(), r, btnFill)
            btnStroke.color = alpha(cFg, 0.14f)
            canvas.drawCircle(rect.centerX(), rect.centerY(), r, btnStroke)
        }

        glyphPaint.color = cAccent
        glyphPaint.strokeWidth = dp(2f)
        val half = dp(7f)
        canvas.drawLine(plusRect.centerX() - half, plusRect.centerY(), plusRect.centerX() + half, plusRect.centerY(), glyphPaint)
        canvas.drawLine(plusRect.centerX(), plusRect.centerY() - half, plusRect.centerX(), plusRect.centerY() + half, glyphPaint)
        canvas.drawLine(minusRect.centerX() - half, minusRect.centerY(), minusRect.centerX() + half, minusRect.centerY(), glyphPaint)

        panelPaint.color = alpha(cFg, 0.06f)
        canvas.drawRoundRect(gearRect, dp(13f), dp(13f), panelPaint)
        glyphPaint.color = alpha(cFg, 0.55f)
        glyphPaint.strokeWidth = dp(1.8f)
        for (i in 0..2) {
            val y = gearRect.centerY() + (i - 1) * dp(5.5f)
            canvas.drawLine(gearRect.left + dp(12f), y, gearRect.right - dp(12f), y, glyphPaint)
        }
    }

    // ---------------- 触摸 ----------------

    private fun startRepeat(dir: Int) {
        handler.removeCallbacks(repeatRunnable)
        repeatDir = dir
        repeatTicks = 0
        nudge(dir * 0.5f)
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        handler.postDelayed(repeatRunnable, 350L)
    }

    private fun stopRepeat() {
        repeatDir = 0
        handler.removeCallbacks(repeatRunnable)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (gearRect.contains(x, y)) {
                    stopRepeat()
                    onOpenSettings?.invoke()
                    return true
                }
                if (plusRect.contains(x, y)) {
                    startRepeat(1)
                    return true
                }
                if (minusRect.contains(x, y)) {
                    startRepeat(-1)
                    return true
                }
                stopRepeat()
                if (handleRect.contains(x, y) || abs(x - cursorX) <= dp(24f)) {
                    dragOffset = x - cursorX
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                } else {
                    dragOffset = 0f
                    cursorX = x
                    clampCursor()
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
                dragging = true
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (dragging) {
                    cursorX = x - dragOffset
                    clampCursor()
                    if (cfg.snap) applySnap()
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
                stopRepeat()
                return true
            }
        }
        return true
    }

    private fun applySnap() {
        val mm = abs(cursorX - zeroX) / pxPerMm
        val nearest = mm.roundToInt().toFloat()
        if (abs(mm - nearest) <= 0.35f) {
            val px = if (cfg.zeroLeft) zeroX + nearest * pxPerMm else zeroX - nearest * pxPerMm
            cursorX = px.coerceIn(dp(2f), width - dp(2f))
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopRepeat()
    }
}
