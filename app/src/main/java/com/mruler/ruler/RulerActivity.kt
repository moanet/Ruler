package com.mruler.ruler

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout

class RulerActivity : Activity() {

    companion object {
        private const val REQ_CAL = 1001
    }

    private lateinit var root: FrameLayout
    private lateinit var ruler: RulerView
    private var sheet: SettingsSheet? = null
    private lateinit var cfg: RulerConfig

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        cfg = RulerStore.load(this)

        root = FrameLayout(this)
        ruler = RulerView(this)
        ruler.cfg = cfg
        ruler.onOpenSettings = { showSheet() }
        root.addView(
            ruler,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        setContentView(root)
        immersive()

        if (!cfg.calibrated) {
            startActivityForResult(Intent(this, CalibrationActivity::class.java), REQ_CAL)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_CAL) {
            cfg = RulerStore.load(this)
            ruler.cfg = cfg
        }
    }

    private fun showSheet() {
        if (sheet != null) return
        val s = SettingsSheet(this)
        s.cfg = cfg
        s.onChange = {
            RulerStore.save(this, cfg)
            ruler.invalidate()
        }
        s.onRecalibrate = {
            hideSheet()
            startActivityForResult(Intent(this, CalibrationActivity::class.java), REQ_CAL)
        }
        s.onClose = { hideSheet() }
        root.addView(
            s,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        sheet = s
    }

    private fun hideSheet() {
        val s = sheet ?: return
        sheet = null
        // 延后一帧移除，避免当前手势的后续事件漏给下面的标尺
        root.post { root.removeView(s) }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (sheet != null) {
            hideSheet()
            return
        }
        @Suppress("DEPRECATION")
        super.onBackPressed()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
    }

    private fun immersive() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                )
        }
    }
}
