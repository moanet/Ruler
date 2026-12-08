package com.mruler.ruler

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import java.util.Locale

/**
 * 横屏用的右侧设置抽屉。全自绘，零依赖。
 */
class SettingsSheet(context: Context) : View(context) {

    var cfg: RulerConfig = RulerConfig()
    var onChange: (() -> Unit)? = null
    var onRecalibrate: (() -> Unit)? = null
    var onClose: (() -> Unit)? = null

    private val d = resources.displayMetrics.density
    private fun dp(v: Float): Float = v * d
    private fun sp(v: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)

    private val cFg = Color.parseColor("#141418")
    private val cAccent = Color.parseColor("#0B8C7B")
    private val cSec = Color.parseColor("#6A6A75")
    private val cCard = Color.parseColor("#FFFFFF")

    private val keys = arrayOf("unit", "zero", "side", "label", "offset", "case", "snap", "cal")
    private val labels =
        arrayOf("单位", "0 端", "刻度边", "刻度字号", "边缘补偿", "带壳补偿", "吸附整毫米", "校准")

    private val rowRects = Array(keys.size) { RectF() }
    private val ctl = Array(keys.size) { Array(4) { RectF() } }

    private val closeRect = RectF()
    private var panelLeft = 0f
    private var panelWidth = 0f

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        fontFeatureSettings = "tnum"
    }
    private val txtMid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        fontFeatureSettings = "tnum"
    }

    init {
        txt.textSize = sp(13.5f)
        txtMid.textSize = sp(16f)
        stroke.strokeWidth = dp(1f)
    }

    private fun alpha(color: Int, a: Float): Int = Color.argb(
        (255 * a).toInt().coerceIn(0, 255),
        Color.red(color), Color.green(color), Color.blue(color)
    )

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutRows(w.toFloat(), h.toFloat())
    }

    private fun layoutRows(w: Float, h: Float) {
        val rowH = dp(40f)
        val headerH = dp(56f)

        panelWidth = dp(360f).coerceAtMost(w * 0.46f)
        panelLeft = w - panelWidth

        closeRect.set(w - dp(52f), dp(8f), w - dp(12f), dp(48f))

        for (i in keys.indices) {
            val top = headerH + rowH * i
            rowRects[i].set(panelLeft, top, w, top + rowH)

            when (keys[i]) {
                "unit" -> layoutSegment(top, rowH, i, 3, dp(168f))
                "zero", "side" -> layoutSegment(top, rowH, i, 2, dp(120f))
                "label" -> layoutSegment(top, rowH, i, 3, dp(150f))
                "offset" -> {
                    val r = dp(14f)
                    val cy = top + rowH / 2f
                    val right = w - dp(16f)
                    val plusL = right - r * 2
                    val valL = plusL - dp(64f)
                    val minusL = valL - r * 2
                    ctl[i][0].set(minusL, cy - r, minusL + r * 2, cy + r)
                    ctl[i][1].set(valL, cy - r, plusL, cy + r)
                    ctl[i][2].set(plusL, cy - r, right, cy + r)
                }
                else -> ctl[i][0].set(w - dp(80f), top, w - dp(16f), top + rowH)
            }
        }
    }

    private fun layoutSegment(top: Float, rowH: Float, i: Int, count: Int, totalW: Float) {
        val ch = dp(30f)
        val cx = width - dp(16f) - totalW
        val cy = top + (rowH - ch) / 2f
        val cellW = totalW / count
        for (k in 0 until count) {
            val x = cx + cellW * k
            ctl[i][k].set(x, cy, x + cellW, cy + ch)
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()

        fill.color = Color.argb(64, 0, 0, 0)
        canvas.drawRect(0f, 0f, w, h, fill)

        // 右侧面板
        fill.color = cCard
        canvas.drawRoundRect(panelLeft, 0f, w + dp(40f), dp(44f), dp(22f), dp(22f), fill)
        canvas.drawRect(panelLeft, dp(20f), w, h, fill)
        canvas.drawRect(panelLeft + panelWidth - dp(20f), 0f, w, h, fill)

        stroke.color = alpha(cFg, 0.08f)
        canvas.drawLine(panelLeft, 0f, panelLeft, h, stroke)

        txtMid.color = cFg
        txtMid.textSize = sp(16f)
        canvas.drawText("尺子设置", panelLeft + dp(22f), dp(34f), txtMid)

        txt.color = alpha(cFg, 0.45f)
        txt.textAlign = Paint.Align.CENTER
        canvas.drawText("×", closeRect.centerX(), closeRect.centerY() + dp(7f), txt)
        txt.textAlign = Paint.Align.LEFT

        for (i in keys.indices) {
            val r = rowRects[i]
            if (i > 0) {
                stroke.color = alpha(cFg, 0.07f)
                canvas.drawLine(panelLeft + dp(22f), r.top, w - dp(16f), r.top, stroke)
            }

            txt.color = cFg
            txt.textSize = sp(13.5f)
            txt.textAlign = Paint.Align.LEFT
            canvas.drawText(labels[i], panelLeft + dp(22f), r.centerY() + dp(5f), txt)

            when (keys[i]) {
                "unit" -> drawSegment(canvas, i, arrayOf("毫米", "厘米", "英寸"), cfg.unit)
                "zero" -> drawSegment(canvas, i, arrayOf("左侧", "右侧"), if (cfg.zeroLeft) 0 else 1)
                "side" -> drawSegment(canvas, i, arrayOf("下方", "上方"), if (cfg.ticksBottom) 0 else 1)
                "label" -> drawSegment(canvas, i, arrayOf("小", "中", "大"), cfg.labelSize)
                "offset" -> drawStep(canvas, i)
                "case" -> drawSwitch(canvas, i, cfg.caseMode)
                "snap" -> drawSwitch(canvas, i, cfg.snap)
                "cal" -> {
                    txt.color = cAccent
                    txt.textAlign = Paint.Align.RIGHT
                    canvas.drawText("重新校准 ›", w - dp(18f), r.centerY() + dp(5f), txt)
                    txt.textAlign = Paint.Align.LEFT
                }
            }
        }
    }

    private fun drawSegment(canvas: Canvas, row: Int, options: Array<String>, selected: Int) {
        val area = RectF(ctl[row][0])
        for (k in 1 until options.size) area.union(ctl[row][k])

        fill.color = alpha(cFg, 0.05f)
        canvas.drawRoundRect(area, dp(10f), dp(10f), fill)

        for (k in options.indices) {
            val cell = ctl[row][k]
            if (k == selected) {
                fill.color = cAccent
                canvas.drawRoundRect(
                    RectF(cell.left + dp(2.5f), cell.top + dp(2.5f), cell.right - dp(2.5f), cell.bottom - dp(2.5f)),
                    dp(8f), dp(8f), fill
                )
                txt.color = Color.WHITE
            } else {
                txt.color = alpha(cFg, 0.7f)
            }
            txt.textAlign = Paint.Align.CENTER
            txt.textSize = sp(12.5f)
            canvas.drawText(options[k], cell.centerX(), cell.centerY() + dp(4.5f), txt)
            txt.textAlign = Paint.Align.LEFT
        }
    }

    private fun drawStep(canvas: Canvas, row: Int) {
        val minus = ctl[row][0]
        val valueArea = ctl[row][1]
        val plus = ctl[row][2]

        for ((rect, sign) in arrayOf(minus to "-", plus to "+")) {
            fill.color = alpha(cFg, 0.05f)
            canvas.drawCircle(rect.centerX(), rect.centerY(), rect.width() / 2f, fill)
            txt.color = alpha(cFg, 0.75f)
            txt.textAlign = Paint.Align.CENTER
            txt.textSize = sp(15f)
            canvas.drawText(sign, rect.centerX(), rect.centerY() + dp(5f), txt)
            txt.textAlign = Paint.Align.LEFT
        }

        txt.color = cFg
        txt.textAlign = Paint.Align.CENTER
        txt.textSize = sp(13.5f)
        canvas.drawText(
            String.format(Locale.US, "%.1f mm", cfg.offsetMm),
            valueArea.centerX(), valueArea.centerY() + dp(5f), txt
        )
        txt.textAlign = Paint.Align.LEFT
    }

    private fun drawSwitch(canvas: Canvas, row: Int, on: Boolean) {
        val rowRect = rowRects[row]
        val sw = dp(42f)
        val sh = dp(24f)
        val right = width - dp(16f)
        val rect = RectF(right - sw, rowRect.centerY() - sh / 2f, right, rowRect.centerY() + sh / 2f)

        fill.color = if (on) cAccent else alpha(cFg, 0.16f)
        canvas.drawRoundRect(rect, sh / 2f, sh / 2f, fill)

        val knobR = dp(9f)
        val kx = if (on) rect.right - dp(4f) - knobR else rect.left + dp(4f) + knobR
        fill.color = Color.WHITE
        canvas.drawCircle(kx, rect.centerY(), knobR, fill)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked != MotionEvent.ACTION_DOWN) return true
        val x = event.x
        val y = event.y

        if (x < panelLeft || closeRect.contains(x, y)) {
            onClose?.invoke()
            return true
        }

        for (i in keys.indices) {
            if (!rowRects[i].contains(x, y)) continue
            when (keys[i]) {
                "unit" -> for (k in 0..2) if (ctl[i][k].contains(x, y)) {
                    cfg.unit = k
                    changed()
                    return true
                }
                "zero" -> for (k in 0..1) if (ctl[i][k].contains(x, y)) {
                    cfg.zeroLeft = k == 0
                    changed()
                    return true
                }
                "side" -> for (k in 0..1) if (ctl[i][k].contains(x, y)) {
                    cfg.ticksBottom = k == 0
                    changed()
                    return true
                }
                "label" -> for (k in 0..2) if (ctl[i][k].contains(x, y)) {
                    cfg.labelSize = k
                    changed()
                    return true
                }
                "offset" -> {
                    if (ctl[i][0].contains(x, y)) {
                        cfg.offsetMm = (cfg.offsetMm - 0.5f).coerceIn(-3f, 6f)
                        changed()
                        return true
                    }
                    if (ctl[i][2].contains(x, y)) {
                        cfg.offsetMm = (cfg.offsetMm + 0.5f).coerceIn(-3f, 6f)
                        changed()
                        return true
                    }
                }
                "case" -> {
                    cfg.caseMode = !cfg.caseMode
                    changed()
                    return true
                }
                "snap" -> {
                    cfg.snap = !cfg.snap
                    changed()
                    return true
                }
                "cal" -> {
                    onRecalibrate?.invoke()
                    return true
                }
            }
        }
        return true
    }

    private fun changed() {
        onChange?.invoke()
        invalidate()
    }
}
