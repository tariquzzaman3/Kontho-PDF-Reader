// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.widget.EditText

object SleepTimer {
    private val handler = Handler(Looper.getMainLooper())
    private var pending: Runnable? = null
    private var endsAt = 0L
    private var unitsLeft = 0
    private var unitIsChapter = false

    fun start(minutes: Int, onFire: () -> Unit) {
        cancel()
        if (minutes <= 0) return
        endsAt = System.currentTimeMillis() + minutes * 60_000L
        val run = Runnable {
            pending = null
            endsAt = 0L
            onFire()
        }
        pending = run
        handler.postDelayed(run, minutes * 60_000L)
    }

    fun startUnits(count: Int, chapters: Boolean) {
        cancel()
        if (count <= 0) return
        unitsLeft = count
        unitIsChapter = chapters
    }

    fun unitFinished(): Boolean {
        if (unitsLeft <= 0) return false
        unitsLeft--
        return unitsLeft == 0
    }

    fun cancel() {
        pending?.let { handler.removeCallbacks(it) }
        pending = null
        endsAt = 0L
        unitsLeft = 0
    }

    fun active(): Boolean = pending != null || unitsLeft > 0

    fun remainingMinutes(now: Long = System.currentTimeMillis()): Int =
        if (pending == null) 0 else ((endsAt - now + 59_999L) / 60_000L).toInt().coerceAtLeast(1)

    fun remainingUnits(): Int = unitsLeft

    fun showDialog(activity: Activity, chapters: Boolean, onFire: () -> Unit, onClosed: () -> Unit = {}) {
        val bn = Ui.isBangla(activity)
        val presets = intArrayOf(10, 15, 30, 45, 60, 90)
        val remaining = remainingMinutes()
        val left = remainingUnits()
        val unitWord = if (chapters) (if (bn) "অধ্যায়" else "chapter(s)") else (if (bn) "পৃষ্ঠা" else "page(s)")
        val labels = ArrayList<String>()
        labels += if (bn) "বন্ধ" else "Off"
        presets.forEach { labels += if (bn) "$it মিনিট" else "$it minutes" }
        labels += if (bn) "নিজে সময় লিখুন…" else "Type minutes…"
        labels += if (bn) "$unitWord শেষ হলে বন্ধ…" else "After a number of $unitWord…"
        val checked = when {
            remaining > 0 -> presets.indexOfFirst { it >= remaining }.let { if (it < 0) 0 else it + 1 }
            else -> 0
        }
        val title = when {
            remaining > 0 -> if (bn) "স্লিপ টাইমার (বাকি $remaining মিনিট)" else "Sleep timer ($remaining min left)"
            left > 0 -> if (bn) "স্লিপ টাইমার (বাকি $left $unitWord)" else "Sleep timer ($left $unitWord left)"
            else -> if (bn) "স্লিপ টাইমার" else "Sleep timer"
        }
        KDialog(activity)
            .setTitle(title)
            .setMessage(if (bn) "সময় বা $unitWord শেষ হলে পড়া শোনানো নিজে থেকে বন্ধ হবে।" else "Reading aloud stops by itself when the time or count is reached.")
            .setSingleChoiceItems(labels.toTypedArray(), checked) { dialog, which ->
                dialog.dismiss()
                when {
                    which == 0 -> {
                        cancel()
                        onClosed()
                    }
                    which <= presets.size -> {
                        start(presets[which - 1], onFire)
                        onClosed()
                    }
                    which == presets.size + 1 -> askNumber(
                        activity, if (bn) "কত মিনিট?" else "How many minutes?", 1, 600, onClosed
                    ) { start(it, onFire) }
                    else -> askNumber(
                        activity,
                        if (bn) "কয়টি $unitWord শেষ হলে বন্ধ হবে?" else "Stop after how many $unitWord?",
                        1, 500, onClosed
                    ) { startUnits(it, chapters) }
                }
            }
            .setOnCancelListener { onClosed() }
            .setNegativeButton(if (bn) "বন্ধ" else "Close") { _, _ -> onClosed() }
            .show()
    }

    private fun askNumber(activity: Activity, title: String, min: Int, max: Int, onClosed: () -> Unit, onValue: (Int) -> Unit) {
        val bn = Ui.isBangla(activity)
        val palette = Ui.palette(activity)
        val input = EditText(activity).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setSingleLine(true)
            setTextColor(palette.text)
            hint = "$min–$max"
            setHintTextColor(palette.textMuted)
        }
        KDialog(activity)
            .setTitle(title)
            .setView(input)
            .setPositiveButton(if (bn) "চালু করুন" else "Start") { _, _ ->
                val value = input.text.toString().trim().toIntOrNull()?.coerceIn(min, max)
                if (value != null) onValue(value)
                onClosed()
            }
            .setNegativeButton(if (bn) "বাতিল" else "Cancel") { _, _ -> onClosed() }
            .setOnCancelListener { onClosed() }
            .show()
    }
}
