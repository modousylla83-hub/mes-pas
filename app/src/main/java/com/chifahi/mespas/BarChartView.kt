package com.chifahi.mespas

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View

/** Petit graphique en barres (pas par heure, ou pas par jour). */
class BarChartView(context: Context) : View(context) {

    private var values: IntArray = IntArray(0)
    private var labels: List<String> = emptyList()
    private var highlight: Int = -1

    private val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#66BB6A") }
    private val barHi = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2E7D32") }
    private val night = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#5C6BC0") }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.DKGRAY
        textAlign = Paint.Align.CENTER
        textSize = 26f
    }
    var nightColors = false

    fun setData(v: IntArray, l: List<String>, hi: Int = -1) {
        values = v; labels = l; highlight = hi
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, (resources.displayMetrics.density * 160).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (values.isEmpty()) return
        val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
        val labelH = 36f
        val h = height - labelH
        val slot = width.toFloat() / values.size
        val gap = slot * 0.2f
        for (i in values.indices) {
            val bh = h * values[i] / max
            val left = i * slot + gap / 2
            val p = when {
                i == highlight -> barHi
                nightColors && (i < 6 || i >= 22) -> night
                else -> bar
            }
            canvas.drawRect(left, h - bh, left + slot - gap, h, p)
            if (i < labels.size && labels[i].isNotEmpty()) {
                canvas.drawText(labels[i], i * slot + slot / 2, height - 6f, text)
            }
        }
    }
}
