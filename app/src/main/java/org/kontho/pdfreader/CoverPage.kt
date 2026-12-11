// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils

object CoverPage {
    fun render(title: String, paragraphs: List<String>, width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val margin = width * 0.09f
        val contentWidth = (width - margin * 2).toInt().coerceAtLeast(10)
        var y = margin

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 60, 52)
            textSize = width / 12f
            isFakeBoldText = true
        }
        val titleLayout = StaticLayout.Builder.obtain(title, 0, title.length, titlePaint, contentWidth)
            .setMaxLines(4).setEllipsize(TextUtils.TruncateAt.END).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
        canvas.save()
        canvas.translate(margin, y)
        titleLayout.draw(canvas)
        canvas.restore()
        y += titleLayout.height + width * 0.05f

        val rule = Paint().apply { color = Color.rgb(20, 60, 52); strokeWidth = (width / 160f).coerceAtLeast(1f) }
        canvas.drawLine(margin, y, width - margin, y, rule)
        y += width * 0.05f

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(55, 62, 60)
            textSize = width / 24f
        }
        for (paragraph in paragraphs) {
            if (y >= height - margin) break
            val text = paragraph.take(600)
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, bodyPaint, contentWidth)
                .setMaxLines(((height - margin - y) / (bodyPaint.textSize * 1.3f)).toInt().coerceIn(1, 12))
                .setEllipsize(TextUtils.TruncateAt.END)
                .setLineSpacing(0f, 1.15f)
                .build()
            canvas.save()
            canvas.translate(margin, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + width * 0.035f
        }
        return bitmap
    }
}
