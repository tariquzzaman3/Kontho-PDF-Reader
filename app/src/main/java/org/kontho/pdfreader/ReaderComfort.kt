// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import java.util.Calendar

object ReaderComfort {
    const val KEY_ON = "comfort_warm_on"
    const val KEY_WARMTH = "comfort_warmth"
    const val KEY_DIM = "comfort_dim"
    const val KEY_SCHEDULE = "comfort_schedule"
    const val KEY_START = "comfort_start"
    const val KEY_END = "comfort_end"

    private fun prefs(context: Context) = context.getSharedPreferences(Ui.PREFS, Context.MODE_PRIVATE)

    fun on(context: Context) = prefs(context).getBoolean(KEY_ON, false)
    fun warmth(context: Context) = prefs(context).getInt(KEY_WARMTH, 40).coerceIn(0, 100)
    fun dim(context: Context) = prefs(context).getInt(KEY_DIM, 0).coerceIn(0, 80)
    fun scheduled(context: Context) = prefs(context).getBoolean(KEY_SCHEDULE, false)
    fun startMinutes(context: Context) = prefs(context).getInt(KEY_START, 20 * 60).coerceIn(0, 1439)
    fun endMinutes(context: Context) = prefs(context).getInt(KEY_END, 6 * 60).coerceIn(0, 1439)

    fun inWindow(nowMinutes: Int, start: Int, end: Int): Boolean =
        if (start == end) false
        else if (start < end) nowMinutes in start until end
        else nowMinutes >= start || nowMinutes < end

    fun active(context: Context, nowMinutes: Int = currentMinutes()): Boolean =
        on(context) || (scheduled(context) && inWindow(nowMinutes, startMinutes(context), endMinutes(context)))

    fun currentMinutes(): Int {
        val now = Calendar.getInstance()
        return now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
    }

    fun overlayColor(warmth: Int, dim: Int): Int {
        val a1 = warmth.coerceIn(0, 100) / 100f * 0.45f
        val a2 = dim.coerceIn(0, 80) / 100f
        val alpha = a1 + a2 - a1 * a2
        if (alpha <= 0f) return Color.TRANSPARENT
        val amberR = 255f
        val amberG = 140f
        val amberB = 30f
        val weight = a1 * (1f - a2)
        val r = (amberR * weight / alpha).toInt().coerceIn(0, 255)
        val g = (amberG * weight / alpha).toInt().coerceIn(0, 255)
        val b = (amberB * weight / alpha).toInt().coerceIn(0, 255)
        return Color.argb((alpha * 255f).toInt().coerceIn(0, 255), r, g, b)
    }

    fun formatTime(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

    fun install(activity: Activity) {
        val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        if (content.findViewWithTag<View>(OVERLAY_TAG) != null) {
            refresh(activity)
            return
        }
        val overlay = Overlay(activity).apply { tag = OVERLAY_TAG }
        content.addView(overlay, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        overlay.update()
    }

    fun refresh(activity: Activity) {
        (activity.findViewById<ViewGroup>(android.R.id.content)?.findViewWithTag<View>(OVERLAY_TAG) as? Overlay)?.update()
    }

    private const val OVERLAY_TAG = "kontho_comfort_overlay"

    private class Overlay(private val activity: Activity) : View(activity) {
        private val tick = object : Runnable {
            override fun run() {
                update()
                postDelayed(this, 60_000L)
            }
        }

        init {
            isClickable = false
            isFocusable = false
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        fun update() {
            if (active(activity)) {
                setBackgroundColor(overlayColor(warmth(activity), dim(activity)))
                visibility = VISIBLE
            } else {
                visibility = GONE
            }
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            postDelayed(tick, 60_000L)
        }

        override fun onDetachedFromWindow() {
            removeCallbacks(tick)
            super.onDetachedFromWindow()
        }
    }
}
