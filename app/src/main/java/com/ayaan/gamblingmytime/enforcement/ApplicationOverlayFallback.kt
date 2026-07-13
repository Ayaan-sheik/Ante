package com.ayaan.gamblingmytime.enforcement

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.ayaan.gamblingmytime.MainActivity
import com.ayaan.gamblingmytime.ui.theme.AnteThemeMode

/** Real TYPE_APPLICATION_OVERLAY fallback used when Accessibility protection is unavailable. */
class ApplicationOverlayFallback(private val context: Context) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var view: View? = null

    fun showRepair(missing: List<String>, theme: AnteThemeMode) {
        if (!Settings.canDrawOverlays(context)) return
        val background = when (theme) {
            AnteThemeMode.CAPPUCCINO -> "#FFF8F0"
            AnteThemeMode.MOCHA -> "#17110E"
            AnteThemeMode.OLED -> "#000000"
        }
        val foreground = if (theme == AnteThemeMode.CAPPUCCINO) "#2C211B" else "#FFF3E8"
        val root = (view as? LinearLayout) ?: LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(64, 64, 64, 64)
            addView(TextView(context).apply { tag = TITLE_TAG; textSize = 28f; gravity = Gravity.CENTER })
            addView(TextView(context).apply { tag = BODY_TAG; textSize = 16f; gravity = Gravity.CENTER; setPadding(0, 24, 0, 32) })
            addView(Button(context).apply {
                text = "Repair protection"
                setOnClickListener {
                    context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            })
            runCatching { windowManager.addView(this, layoutParams()) }.onFailure { return }
            view = this
        }
        root.background = GradientDrawable().apply { setColor(Color.parseColor(background)) }
        root.findViewWithTag<TextView>(TITLE_TAG).apply {
            text = "Protection needs repair"
            setTextColor(Color.parseColor(foreground))
        }
        root.findViewWithTag<TextView>(BODY_TAG).apply {
            text = "Missing: ${missing.joinToString()}. Ante cannot confirm your boundary until this is restored."
            setTextColor(Color.parseColor(foreground))
        }
    }

    fun hide() {
        view?.let { runCatching { windowManager.removeView(it) } }
        view = null
    }

    private fun layoutParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START }

    companion object {
        private const val TITLE_TAG = "ante_overlay_title"
        private const val BODY_TAG = "ante_overlay_body"
    }
}
