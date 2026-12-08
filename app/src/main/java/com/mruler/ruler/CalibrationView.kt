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

/**
 * 横屏校准向导。
 * 第一步：把银行卡横放，用长边 85.6 mm 反解 px/mm。
 * 第二步：给出 10 / 50 / 100 mm 三段实物比对条。
 */
class CalibrationView(context: Context) : View(context) {

    companion object {
        private const val CARD_LONG_MM = 85.6f
    }

    /** 银行卡长边在屏幕上的像素长度，是校准的唯一变量。 */
    var cardPx = CARD_LONG_MM * 6.3f

    var step = 0
    var onDone: ((Float) -> Unit)? = null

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

    private val minusBtn = RectF()
    private val plusBtn = RectF()
    private val primaryBtn = RectF()

    private val leftX = dp(40f)
    private var bandTop = 0f
    private var bandBottom = 0f
    private var dragging = false

    private val pxPerMm: Float get() = cardPx / CARD_LONG_MM

    init {
        txt.textSize = sp(13f)
        txtMid.textSize = sp(20f)
        stroke.strokeWidth = dp(1.2f)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        bandTop = h * 0.29f
        bandBottom = h * 0.60f

        val btnH = dp(46f)
        val btnTop = h - dp(10f) - btnH
        primaryBtn.set(w - dp(28f) - dp(250f), btnTop, w - dp(28f), btnTop + btnH)
        minusBtn.set(dp(28f), btnTop, dp(28f) + dp(178f), btnTop + btnH)
        plusBtn.set(dp(28f) + dp(188f), btnTop, dp(28f) + dp(188f) + dp(178f), btnTop + btnH)

        val maxCard = (w - leftX - dp(90f)).coerceAtLeast(dp(240f))
        if (cardPx > maxCard) cardPx = maxCard
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(cBg)
        if (step == 0) drawScaleStep(canvas) else drawCheckStep(canvas)
    }

    private fun drawHeader(canvas: Canvas, title: String, l1: String, l2: String) {
        txtMid.color = cFg
        txtMid.textSize = sp(20f)
        canvas.drawText(title, dp(30f), dp(40f), txtMid)

        txt.color = cSec
        txt.textSize = sp(13f)
        canvas.drawText(l1, dp(30f), dp(66f), txt)
        canvas.drawText(l2, dp(30f), dp(86f), txt)
    }

    // ---------------- 第一步 ----------------

    private fun drawScaleStep(canvas: Canvas) {
        drawHeader(
            canvas, "校准屏幕",
            "把银行卡横着平放在屏幕上，左端对齐左边那条固定线。",
            "拖动右边蓝色竖线，对齐到卡的右端。"
        )

        val rightX = leftX + cardPx

        // 对齐带
        fill.color = alpha(cAccent, 0.06f)
        canvas.drawRoundRect(RectF(leftX, bandTop, rightX, bandBottom), dp(10f), dp(10f), fill)

        stroke.color = alpha(cAccent, 0.85f)
        stroke.strokeWidth = dp(3f)
        canvas.drawLine(leftX, bandTop - dp(14f), leftX, bandBottom + dp(14f), stroke)
        canvas.drawLine(rightX, bandTop - dp(14f), rightX, bandBottom + dp(14f), stroke)
        stroke.strokeWidth = dp(1.2f)

        // 端部小横杠，方便对齐卡片角
        stroke.color = alpha(cAccent, 0.85f)
        stroke.strokeWidth = dp(2f)
        canvas.drawLine(leftX - dp(16f), bandTop, leftX + dp(16f), bandTop, stroke)
        canvas.drawLine(leftX - dp(16f), bandBottom, leftX + dp(16f), bandBottom, stroke)

        // 拖动手柄
        val gripCy = (bandTop + bandBottom) / 2f
        fill.color = cAccent
        canvas.drawRoundRect(
            RectF(rightX - dp(26f), gripCy - dp(46f), rightX + dp(26f), gripCy + dp(46f)),
            dp(13f), dp(13f), fill
        )
        txt.color = Color.WHITE
        txt.textAlign = Paint.Align.CENTER
        txt.textSize = sp(12f)
        canvas.drawText("拖动", rightX, gripCy + dp(4f), txt)
        txt.textAlign = Paint.Align.LEFT

        // 长度标注
        txt.color = alpha(cSec, 0.85f)
        txt.textAlign = Paint.Align.CENTER
        txt.textSize = sp(13f)
        canvas.drawText("85.6 mm", (leftX + rightX) / 2f, bandBottom + dp(40f), txt)
        txt.textAlign = Paint.Align.LEFT

        drawSecondary(canvas, minusBtn, "− 0.1 mm")
        drawSecondary(canvas, plusBtn, "+ 0.1 mm")
        drawPrimary(canvas, "下一步")
    }

    // ---------------- 第二步 ----------------

    private fun drawCheckStep(canvas: Canvas) {
        drawHeader(
            canvas, "对一下真尺",
            "拿把钢尺量一下下面三根条。",
            "长度都对得上，说明校准成功。"
        )

        val w = width.toFloat()
        val baseX = dp(40f)
        val thick = dp(16f)
        val items = floatArrayOf(10f, 50f, 100f)
        val ys = floatArrayOf(height * 0.31f, height * 0.50f, height * 0.71f)

        for (i in items.indices) {
            val mm = items[i]
            val lenPx = mm * pxPerMm
            val y = ys[i]
            val rect = RectF(baseX, y, baseX + lenPx, y + thick)

            fill.color = alpha(cAccent, 0.16f)
            canvas.drawRoundRect(rect, dp(4f), dp(4f), fill)
            fill.color = cAccent
            canvas.drawRoundRect(RectF(baseX, y, baseX + dp(3f), y + thick), dp(1.5f), dp(1.5f), fill)
            canvas.drawRoundRect(RectF(baseX + lenPx - dp(3f), y, baseX + lenPx, y + thick), dp(1.5f), dp(1.5f), fill)

            txt.color = cFg
            txt.textAlign = Paint.Align.LEFT
            txt.textSize = sp(13f)
            val label = "${mm.toInt()} mm"
            val lx = (baseX + lenPx + dp(14f)).coerceAtMost(w - dp(90f))
            canvas.drawText(label, lx, y + thick / 2f + dp(5f), txt)
        }

        drawPrimary(canvas, "完成")
    }

    // ---------------- 按钮 ----------------

    private fun drawPrimary(canvas: Canvas, label: String) {
        fill.color = cAccent
        canvas.drawRoundRect(primaryBtn, dp(15f), dp(15f), fill)
        txt.color = Color.WHITE
        txt.textAlign = Paint.Align.CENTER
        txt.textSize = sp(16f)
        canvas.drawText(label, primaryBtn.centerX(), primaryBtn.centerY() + dp(6f), txt)
        txt.textAlign = Paint.Align.LEFT
    }

    private fun drawSecondary(canvas: Canvas, r: RectF, label: String) {
        fill.color = cCard
        canvas.drawRoundRect(r, dp(13f), dp(13f), fill)
        stroke.color = alpha(cFg, 0.12f)
        canvas.drawRoundRect(r, dp(13f), dp(13f), stroke)
        txt.color = cFg
        txt.textAlign = Paint.Align.CENTER
        txt.textSize = sp(14f)
        canvas.drawText(label, r.centerX(), r.centerY() + dp(5f), txt)
        txt.textAlign = Paint.Align.LEFT
    }

    // ---------------- 触摸 ----------------

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y

        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            if (primaryBtn.contains(x, y)) {
                if (step == 0) {
                    step = 1
                    invalidate()
                } else {
                    onDone?.invoke(pxPerMm)
                }
                return true
            }
            if (step == 0) {
                if (minusBtn.contains(x, y)) {
                    cardPx -= 0.1f * pxPerMm
                    clampCard()
                    invalidate()
                    return true
                }
                if (plusBtn.contains(x, y)) {
                    cardPx += 0.1f * pxPerMm
                    clampCard()
                    invalidate()
                    return true
                }
                val rightX = leftX + cardPx
                if (x > leftX + dp(40f) && x < rightX + dp(60f) &&
                    y > bandTop - dp(30f) && y < bandBottom + dp(30f)
                ) {
                    dragging = true
                    return true
                }
            }
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (dragging && step == 0) {
                    cardPx = x - leftX
                    clampCard()
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> dragging = false
        }
        return true
    }

    private fun clampCard() {
        val maxCard = (width - leftX - dp(90f)).coerceAtLeast(dp(240f))
        cardPx = cardPx.coerceIn(dp(240f), maxCard)
    }
}
