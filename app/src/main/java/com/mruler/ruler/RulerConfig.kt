package com.mruler.ruler

import android.content.Context
import android.os.Build

/**
 * 尺子的全部可持久化状态。pxPerMm 与 offsetMm 是唯一的真相源，
 * 界面层只允许通过 pxPerMm 换算，不允许各自乘除。
 *
 * 横屏几何：测量轴是屏幕横向（长边），0 点在左或右，刻度沿下沿或上沿排。
 */
class RulerConfig {
    /** 每毫米对应多少物理像素。 */
    var pxPerMm: Float = 6.3f

    /** 屏幕边缘到机身外沿的补偿量（mm）。 */
    var offsetMm: Float = 0f

    var calibrated: Boolean = false

    var unit: Int = UNIT_CM
    var zeroLeft: Boolean = true
    var ticksBottom: Boolean = true
    var caseMode: Boolean = false
    var snap: Boolean = true

    /** 刻度数字档位：0 小 / 1 中 / 2 大，对应 13 / 16 / 20 sp。 */
    var labelSize: Int = 1

    /** 刻度数字实际字号（sp）。 */
    val labelSp: Float
        get() = when (labelSize) {
            0 -> 13f
            2 -> 20f
            else -> 16f
        }

    val effectiveOffsetMm: Float
        get() = offsetMm + if (caseMode) CASE_EXTRA_MM else 0f

    companion object {
        const val UNIT_MM = 0
        const val UNIT_CM = 1
        const val UNIT_IN = 2

        const val CASE_EXTRA_MM = 1.5f
    }
}

object RulerStore {

    private const val PREF = "ruler_v1"

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    private fun deviceKey(ctx: Context): String {
        val dm = ctx.resources.displayMetrics
        val model = (Build.MODEL ?: "device").replace(' ', '_')
        return model + "_" + dm.widthPixels + "x" + dm.heightPixels
    }

    /** 系统上报的物理密度只作默认值，不可信，必须允许用户校准覆盖。 */
    fun defaultPxPerMm(ctx: Context): Float {
        val dm = ctx.resources.displayMetrics
        if (dm.xdpi > 100f && dm.xdpi < 1000f) return dm.xdpi / 25.4f
        if (dm.ydpi > 100f && dm.ydpi < 1000f) return dm.ydpi / 25.4f
        val dpi = if (dm.densityDpi > 0) dm.densityDpi.toFloat() else 400f
        return dpi / 25.4f
    }

    fun load(ctx: Context): RulerConfig {
        val p = prefs(ctx)
        val key = deviceKey(ctx)
        val cfg = RulerConfig()
        cfg.pxPerMm = p.getFloat("pxmm2_" + key, defaultPxPerMm(ctx))
        cfg.offsetMm = p.getFloat("offset", 0f)
        cfg.calibrated = p.getBoolean("calibrated2", false)
        cfg.unit = p.getInt("unit", RulerConfig.UNIT_CM)
        cfg.zeroLeft = p.getBoolean("zero_left", true)
        cfg.ticksBottom = p.getBoolean("ticks_bottom", true)
        cfg.caseMode = p.getBoolean("case_mode", false)
        cfg.snap = p.getBoolean("snap", true)
        cfg.labelSize = p.getInt("label_size", 1)
        return cfg
    }

    fun save(ctx: Context, cfg: RulerConfig) {
        prefs(ctx).edit()
            .putFloat("pxmm2_" + deviceKey(ctx), cfg.pxPerMm)
            .putFloat("offset", cfg.offsetMm)
            .putBoolean("calibrated2", cfg.calibrated)
            .putInt("unit", cfg.unit)
            .putBoolean("zero_left", cfg.zeroLeft)
            .putBoolean("ticks_bottom", cfg.ticksBottom)
            .putBoolean("case_mode", cfg.caseMode)
            .putBoolean("snap", cfg.snap)
            .putInt("label_size", cfg.labelSize)
            .apply()
    }
}
