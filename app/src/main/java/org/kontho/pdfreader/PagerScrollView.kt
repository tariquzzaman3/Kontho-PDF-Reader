// SPDX-License-Identifier: GPL-3.0-or-later
package org.kontho.pdfreader

import android.content.Context
import android.view.MotionEvent
import android.widget.HorizontalScrollView

class PagerScrollView(context: Context) : HorizontalScrollView(context) {
    var locked = false

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean = !locked && super.onInterceptTouchEvent(event)

    override fun onTouchEvent(event: MotionEvent): Boolean = !locked && super.onTouchEvent(event)
}
