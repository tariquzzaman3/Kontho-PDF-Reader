// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.widget.HorizontalScrollView

class ScrollIndicator(
    context: Context,
    private val scroller: HorizontalScrollView,
    private val trackColor: Int,
    private val thumbColor: Int
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    init {
        scroller.setOnScrollChangeListener { _, _, _, _, _ -> invalidate() }
        scroller.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> invalidate() }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val radius = h / 2f
        paint.color = trackColor
        rect.set(0f, 0f, w, h)
        canvas.drawRoundRect(rect, radius, radius, paint)
        val content = scroller.getChildAt(0)?.width?.toFloat() ?: 0f
        val visible = scroller.width.toFloat()
        val range = content - visible
        val thumb = if (content <= 0f || range <= 0f) w else (w * visible / content).coerceIn(h * 3f, w)
        val offset = if (range <= 0f) 0f else (w - thumb) * (scroller.scrollX / range).coerceIn(0f, 1f)
        paint.color = thumbColor
        rect.set(offset, 0f, offset + thumb, h)
        canvas.drawRoundRect(rect, radius, radius, paint)
    }
}
