package com.imfliby.luauui

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

fun LP(w: Int, h: Int): LinearLayout.LayoutParams = LinearLayout.LayoutParams(w, h)
fun LP(w: Int, h: Int, weight: Float): LinearLayout.LayoutParams = LinearLayout.LayoutParams(w, h, weight)

object WindTheme {
    val BG = 0xFF141414.toInt()
    val PANEL = 0xFF1D1D1D.toInt()
    val SURFACE = 0xFF262626.toInt()
    val SURFACE2 = 0xFF303030.toInt()
    val STROKE = 0xFF3D3D3D.toInt()
    val TEXT = 0xFFE6E6E6.toInt()
    val DIM = 0xFF9B9B9B.toInt()
    val ACCENT = 0xFFBFBFBF.toInt()
    val ACTIVE = 0xFF4A4A4A.toInt()
}

fun dp(context: Context, value: Int): Int =
    (value * context.resources.displayMetrics.density + 0.5f).toInt()

fun roundRect(
    context: Context,
    fillColor: Int,
    radiusDp: Int,
    strokeColor: Int = 0,
    strokeDp: Int = 0
): GradientDrawable {
    val d = GradientDrawable()
    d.setColor(fillColor)
    d.cornerRadius = dp(context, radiusDp).toFloat()
    if (strokeDp > 0) d.setStroke(dp(context, strokeDp), strokeColor)
    return d
}

fun label(context: Context, text: String, sizeSp: Int, color: Int, bold: Boolean = false): TextView {
    val tv = TextView(context)
    tv.text = text
    tv.textSize = sizeSp.toFloat()
    tv.setTextColor(color)
    if (bold) tv.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    return tv
}
