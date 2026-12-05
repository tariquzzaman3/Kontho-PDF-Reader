// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.app.Activity
import android.os.Handler
import android.os.Looper

object SleepTimer {
    private val handler = Handler(Looper.getMainLooper())
    private var pending: Runnable? = null
    private var endsAt = 0L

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

    fun cancel() {
        pending?.let { handler.removeCallbacks(it) }
        pending = null
        endsAt = 0L
    }

    fun remainingMinutes(now: Long = System.currentTimeMillis()): Int =
        if (pending == null) 0 else ((endsAt - now + 59_999L) / 60_000L).toInt().coerceAtLeast(1)

    fun showDialog(activity: Activity, onFire: () -> Unit, onClosed: () -> Unit = {}) {
        val bn = Ui.isBangla(activity)
        val options = intArrayOf(0, 10, 15, 30, 45, 60, 90)
        val remaining = remainingMinutes()
        val labels = options.map {
            if (it == 0) (if (bn) "বন্ধ" else "Off")
            else if (bn) "$it মিনিট" else "$it minutes"
        }.toTypedArray()
        val checked = if (remaining == 0) 0 else options.indexOfFirst { it >= remaining }.coerceAtLeast(0)
        KDialog(activity)
            .setTitle(
                if (remaining > 0) (if (bn) "স্লিপ টাইমার (বাকি $remaining মিনিট)" else "Sleep timer ($remaining min left)")
                else if (bn) "স্লিপ টাইমার" else "Sleep timer"
            )
            .setMessage(if (bn) "সময় শেষে পড়া শোনানো নিজে থেকে বন্ধ হবে।" else "Reading aloud stops by itself when the time is up.")
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                if (options[which] == 0) cancel() else start(options[which], onFire)
                dialog.dismiss()
                onClosed()
            }
            .setOnCancelListener { onClosed() }
            .setNegativeButton(if (bn) "বন্ধ" else "Close") { _, _ -> onClosed() }
            .show()
    }
}
