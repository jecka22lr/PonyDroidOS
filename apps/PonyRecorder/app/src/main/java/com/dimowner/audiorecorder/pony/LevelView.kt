/*
 * Copyright (C) 2026 PonyDroidOS
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * PonyDroidOS: added December 2026. Not part of upstream AudioRecorder.
 */

package com.dimowner.audiorecorder.pony

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

/** Rolling level bars in the accent colour. Cheap: one rect per bar, no allocations in onDraw. */
class LevelView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val levels = FloatArray(64)
    private var head = 0
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG)
    private val base = Paint(Paint.ANTI_ALIAS_FLAG)
    private val density = resources.displayMetrics.density
    var active = false
        set(v) { field = v; invalidate() }

    init {
        bar.color = PonyUi.accent(context)
        base.color = PonyUi.attrColor(context, android.R.attr.textColorSecondary)
        base.alpha = 90
    }

    /** [amp] is the raw recorder amplitude, 0 to 32767. */
    fun push(amp: Int) {
        // -45 dB (quiet room) to 0 dB (full scale) over the bar height.
        val db = if (amp <= 0) -90.0 else 20 * Math.log10(amp / 32767.0)
        val v = ((db + 45) / 45).toFloat()
        levels[head] = v.coerceIn(0f, 1f)
        head = (head + 1) % levels.size
        invalidate()
    }

    /** Forgets the levels. */
    fun clear() {
        levels.fill(0f); head = 0; invalidate()
    }

    /** Draws the last levels as bars. */
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val mid = h / 2f
        val n = levels.size
        val step = w / n
        val bw = (step * 0.6f).coerceAtLeast(1f)
        canvas.drawRect(0f, mid - density / 2f, w, mid + density / 2f, base)
        if (!active) return
        for (i in 0 until n) {
            val v = levels[(head + i) % n]
            if (v <= 0.02f) continue
            val bh = v * (h - 4 * density) / 2f + density
            val x = i * step + (step - bw) / 2f
            canvas.drawRoundRect(x, mid - bh, x + bw, mid + bh, bw / 2f, bw / 2f, bar)
        }
    }
}
