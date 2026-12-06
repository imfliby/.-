package com.imfliby.luauui

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import org.luaj.vm2.LuaTable
import org.luaj.vm2.LuaValue
import org.luaj.vm2.Varargs
import java.util.Random

class ParticlesView(context: Context) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rnd = Random()
    private val parts = ArrayList<FloatArray>()

    var count = 36
        set(value) {
            field = value.coerceIn(0, 300)
            rebuild()
        }

    var speed = 1f

    init {
        paint.color = 0xFFBFBFBF.toInt()
    }

    private fun rebuild() {
        parts.clear()
        for (i in 0 until count) {
            parts.add(
                floatArrayOf(
                    rnd.nextFloat() * width,
                    rnd.nextFloat() * height,
                    (rnd.nextFloat() - 0.5f) * 1.2f,
                    -(0.4f + rnd.nextFloat() * 1.4f),
                    1.5f + rnd.nextFloat() * 3.5f,
                    0.2f + rnd.nextFloat() * 0.5f
                )
            )
        }
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        rebuild()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (parts.size != count && count > 0) rebuild()
        for (p in parts) {
            p[0] += p[2] * speed
            p[1] += p[3] * speed
            if (p[1] < -12f) {
                p[1] = h + 12f
                p[0] = rnd.nextFloat() * w
            }
            if (p[0] < -12f) p[0] = w + 12f
            if (p[0] > w + 12f) p[0] = -12f
            paint.alpha = (p[5] * 255).toInt()
            canvas.drawCircle(p[0], p[1], p[4], paint)
        }
        postInvalidateOnAnimation()
    }
}

class NeoBridge(private val activity: Activity, private val parent: FrameLayout) {

    val ctx = activity
    private val handler = Handler(Looper.getMainLooper())

    var used = false
        private set

    private lateinit var layer: FrameLayout
    private lateinit var particles: ParticlesView
    private lateinit var pageFrame: FrameLayout
    private lateinit var chips: LinearLayout
    private lateinit var notifyOverlay: FrameLayout
    private val pages = ArrayList<NeoPage>()
    private var currentPage: NeoPage? = null
    private var defaultPage: NeoPage? = null
    private var flashEnabled = true

    fun uiGlobal(): LuaTable {
        val o = LuaObj()
        o.method("create") { a ->
            used = true
            build(Cfg(pickTable(a)))
            appLua()
        }
        return o.table
    }

    private fun appLua(): LuaTable {
        val o = LuaObj()
        o.method("tab") { a ->
            val page = NeoPage(pickStr(a))
            containerLua { page.column }
        }
        o.method("particles") { a ->
            val n = if (a.arg(1).isnumber()) a.arg(1).optdouble(36.0) else a.arg(2).optdouble(36.0)
            particles.count = n.toInt()
            LuaValue.NIL
        }
        o.method("speed") { a ->
            val v = if (a.arg(1).isnumber()) a.arg(1).optdouble(1.0) else a.arg(2).optdouble(1.0)
            particles.speed = v.toFloat().coerceIn(0f, 5f)
            LuaValue.NIL
        }
        o.method("notify") { a ->
            showNotify(pickStr(a))
            LuaValue.NIL
        }
        o.method("flash") { a ->
            flash()
            LuaValue.NIL
        }
        o.method("shake") { a ->
            shake()
            LuaValue.NIL
        }
        o.method("setFlash") { a ->
            flashEnabled = a.arg(2).toboolean()
            LuaValue.NIL
        }
        o.method("show") { a -> LuaValue.NIL }
        o.method("exit") { a ->
            activity.finish()
            LuaValue.NIL
        }
        val container = containerLua { ensureDefaultPage().column }
        val it = container.keys()
        while (it.hasNext()) {
            val k = it.next()
            o.field(k.tojstring(), container.get(k))
        }
        return o.table
    }

    private fun build(cfg: Cfg) {
        layer = FrameLayout(ctx)
        particles = ParticlesView(ctx)
        particles.count = 36
        layer.addView(particles, FrameLayout.LayoutParams(MATCH, MATCH))

        notifyOverlay = FrameLayout(ctx)
        layer.addView(notifyOverlay, FrameLayout.LayoutParams(MATCH, MATCH))

        val scroll = ScrollView(ctx)
        scroll.isVerticalScrollBarEnabled = false
        val col = LinearLayout(ctx)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(ctx, 30), dp(ctx, 44), dp(ctx, 30), dp(ctx, 44))
        scroll.addView(col, FrameLayout.LayoutParams(MATCH, WRAP))

        val title = label(ctx, cfg.str("Title", "NEXUS"), 34, WindTheme.TEXT, true)
        title.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
        title.setShadowLayer(26f, 0f, 0f, 0x88BFBFBF.toInt())
        col.addView(title)
        val sub = cfg.str("Subtitle")
        if (sub.isNotEmpty()) {
            val s = label(ctx, sub, 13, WindTheme.DIM)
            s.setPadding(0, dp(ctx, 2), 0, 0)
            col.addView(s)
        }
        val va = ValueAnimator.ofFloat(0.7f, 1f)
        va.repeatCount = ValueAnimator.INFINITE
        va.repeatMode = ValueAnimator.REVERSE
        va.duration = 1400
        va.addUpdateListener { title.alpha = it.animatedValue as Float }
        va.start()

        chips = LinearLayout(ctx)
        chips.orientation = LinearLayout.HORIZONTAL
        col.addView(chips, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 18) })

        pageFrame = FrameLayout(ctx)
        pageFrame.background = roundRect(ctx, WindTheme.PANEL, 20, WindTheme.STROKE, 1)
        pageFrame.clipToOutline = true
        pageFrame.setPadding(dp(ctx, 6), dp(ctx, 6), dp(ctx, 6), dp(ctx, 6))
        col.addView(pageFrame, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 14) })

        layer.addView(scroll, FrameLayout.LayoutParams(MATCH, MATCH))
        parent.addView(layer, 0, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    private fun ensureDefaultPage(): NeoPage {
        if (defaultPage == null) defaultPage = NeoPage("Accueil")
        return defaultPage!!
    }

    inner class NeoPage(val title: String) {
        val column = LinearLayout(ctx)
        val chip: TextView

        init {
            column.orientation = LinearLayout.VERTICAL
            column.setPadding(dp(ctx, 14), dp(ctx, 14), dp(ctx, 14), dp(ctx, 18))
            column.visibility = View.GONE
            pageFrame.addView(column, FrameLayout.LayoutParams(MATCH, WRAP))
            chip = label(ctx, title, 13, WindTheme.DIM)
            chip.setPadding(dp(ctx, 16), dp(ctx, 8), dp(ctx, 16), dp(ctx, 8))
            chip.setOnClickListener { select(this@NeoPage) }
            chips.addView(chip, LP(WRAP, WRAP).apply { marginEnd = dp(ctx, 8) })
            pages.add(this)
            if (currentPage == null) select(this)
        }
    }

    private fun select(page: NeoPage) {
        currentPage?.let {
            it.column.visibility = View.GONE
            it.chip.setTextColor(WindTheme.DIM)
            it.chip.background = roundRect(ctx, WindTheme.SURFACE, 12)
        }
        currentPage = page
        page.column.visibility = View.VISIBLE
        page.chip.setTextColor(WindTheme.TEXT)
        page.chip.background = roundRect(ctx, WindTheme.ACTIVE, 12, WindTheme.ACCENT, 1)
    }

    private fun containerLua(colSupplier: () -> LinearLayout): LuaTable {
        val o = LuaObj()
        o.method("label") { a ->
            val text = pickStr(a)
            val size = if (a.arg(1).isstring()) a.arg(2).optdouble(15.0) else a.arg(3).optdouble(15.0)
            colSupplier().addView(
                label(ctx, text, size.toInt().coerceIn(9, 48), WindTheme.TEXT),
                LP(MATCH, WRAP).apply { topMargin = dp(ctx, 12) }
            )
            LuaValue.NIL
        }
        o.method("button") { a ->
            button(colSupplier(), Cfg(pickTable(a)))
            LuaValue.NIL
        }
        o.method("toggle") { a ->
            toggle(colSupplier(), Cfg(pickTable(a)))
            LuaValue.NIL
        }
        o.method("slider") { a ->
            slider(colSupplier(), Cfg(pickTable(a)))
            LuaValue.NIL
        }
        o.method("panel") { a -> panel(colSupplier(), Cfg(pickTable(a))) }
        o.method("divider") { a ->
            val v = View(ctx)
            v.setBackgroundColor(WindTheme.STROKE)
            colSupplier().addView(v, LP(MATCH, dp(ctx, 1)).apply { topMargin = dp(ctx, 14) })
            LuaValue.NIL
        }
        o.method("space") { a ->
            val raw = if (a.arg(1).isnumber()) a.arg(1).optdouble(1.0) else a.arg(2).optdouble(1.0)
            val h = (raw * 12).toInt().coerceAtLeast(6)
            colSupplier().addView(View(ctx), LP(MATCH, dp(ctx, h)))
            LuaValue.NIL
        }
        return o.table
    }

    private fun button(container: LinearLayout, cfg: Cfg) {
        val b = LinearLayout(ctx)
        b.orientation = LinearLayout.HORIZONTAL
        b.gravity = Gravity.CENTER_VERTICAL
        b.background = roundRect(ctx, WindTheme.SURFACE2, 16, WindTheme.STROKE, 1)
        b.setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 16), dp(ctx, 12))
        val glyph = cfg.str("Glyph")
        if (glyph.isNotEmpty()) {
            val g = label(ctx, glyph, 16, WindTheme.ACCENT, true)
            g.setPadding(0, 0, dp(ctx, 10), 0)
            b.addView(g)
        }
        b.addView(label(ctx, cfg.str("Text", "Button"), 15, WindTheme.TEXT, true), LP(0, WRAP, 1f))
        b.addView(label(ctx, "›", 16, WindTheme.DIM, true))
        b.setOnClickListener {
            tapScale(b)
            if (flashEnabled) flash()
            LuaEnv.safeCall(cfg.fn("Callback"))
        }
        container.addView(b, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 10) })
    }

    private fun toggle(container: LinearLayout, cfg: Cfg) {
        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.background = roundRect(ctx, WindTheme.SURFACE, 16, WindTheme.STROKE, 1)
        row.setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 16), dp(ctx, 12))
        row.addView(label(ctx, cfg.str("Text", "Toggle"), 15, WindTheme.TEXT, true), LP(0, WRAP, 1f))
        val sw = Switch(ctx)
        sw.thumbTintList = ColorStateList.valueOf(WindTheme.ACCENT)
        sw.trackTintList = ColorStateList.valueOf(WindTheme.STROKE)
        sw.isChecked = cfg.bool("Value")
        sw.setOnCheckedChangeListener { _, checked ->
            LuaEnv.safeCall(cfg.fn("Callback"), LuaValue.valueOf(checked))
        }
        row.addView(sw)
        container.addView(row, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 10) })
    }

    private fun slider(container: LinearLayout, cfg: Cfg) {
        val card = LinearLayout(ctx)
        card.orientation = LinearLayout.VERTICAL
        card.background = roundRect(ctx, WindTheme.SURFACE, 16, WindTheme.STROKE, 1)
        card.setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 16), dp(ctx, 12))
        val head = LinearLayout(ctx)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.addView(label(ctx, cfg.str("Text", "Slider"), 15, WindTheme.TEXT, true), LP(0, WRAP, 1f))
        val valueLabel = label(ctx, "", 13, WindTheme.ACCENT, true)
        head.addView(valueLabel)
        card.addView(head, LP(MATCH, WRAP))

        val min = cfg.num("Min", 0.0)
        val max = cfg.num("Max", 100.0)
        val def = cfg.num("Default", min)
        val step = if (cfg.num("Step", 1.0) <= 0.0) 1.0 else cfg.num("Step", 1.0)
        val cb = cfg.fn("Callback")
        val seek = SeekBar(ctx)
        seek.max = (((max - min) / step).toInt()).coerceAtLeast(1)
        seek.progress = (((def - min) / step).toInt()).coerceIn(0, seek.max)
        seek.progressTintList = ColorStateList.valueOf(WindTheme.ACCENT)
        seek.thumbTintList = ColorStateList.valueOf(WindTheme.ACCENT)
        valueLabel.text = fmt(min + seek.progress * step)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                valueLabel.text = fmt(min + p * step)
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}

            override fun onStopTrackingTouch(sb: SeekBar?) {
                LuaEnv.safeCall(cb, LuaValue.valueOf(min + seek.progress * step))
            }
        })
        card.addView(seek, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 6) })
        container.addView(card, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 10) })
    }

    private fun panel(container: LinearLayout, cfg: Cfg): LuaTable {
        val box = LinearLayout(ctx)
        box.orientation = LinearLayout.VERTICAL
        box.background = roundRect(ctx, WindTheme.PANEL, 18, WindTheme.STROKE, 1)
        box.setPadding(dp(ctx, 14), dp(ctx, 14), dp(ctx, 14), dp(ctx, 14))
        container.addView(box, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 12) })
        box.addView(label(ctx, cfg.str("Title", "Section"), 12, WindTheme.DIM, true))
        return containerLua { box }
    }

    private fun showNotify(text: String) {
        val banner = LinearLayout(ctx)
        banner.orientation = LinearLayout.HORIZONTAL
        banner.background = roundRect(ctx, WindTheme.SURFACE2, 16, WindTheme.STROKE, 1)
        banner.setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 16), dp(ctx, 12))
        banner.gravity = Gravity.CENTER_VERTICAL
        banner.addView(label(ctx, text, 14, WindTheme.TEXT, true), LP(0, WRAP, 1f))
        banner.addView(label(ctx, "✕", 14, WindTheme.DIM, true))
        banner.setOnClickListener { notifyOverlay.removeView(banner) }
        val lp = FrameLayout.LayoutParams(MATCH, WRAP, Gravity.TOP)
        lp.setMargins(dp(ctx, 16), dp(ctx, 16), dp(ctx, 16), 0)
        banner.translationY = -dp(ctx, 70).toFloat()
        notifyOverlay.addView(banner, lp)
        banner.animate().translationY(0f).setDuration(200).start()
        handler.postDelayed({
            banner.animate().translationY(-dp(ctx, 70).toFloat()).alpha(0f).setDuration(200)
                .withEndAction { notifyOverlay.removeView(banner) }.start()
        }, 2400)
    }

    private fun flash() {
        val v = View(ctx)
        v.setBackgroundColor(0x99E6E6E6.toInt())
        layer.addView(v, FrameLayout.LayoutParams(MATCH, MATCH))
        v.alpha = 0.6f
        v.animate().alpha(0f).setDuration(280).withEndAction { layer.removeView(v) }.start()
    }

    private fun shake() {
        val seq = floatArrayOf(14f, -12f, 9f, -7f, 4f, -2f, 0f)
        var i = 0
        fun step() {
            if (i >= seq.size) {
                layer.translationX = 0f
                layer.translationY = 0f
                return
            }
            val d = seq[i]
            i++
            layer.animate().translationX(d).translationY(d * 0.6f).setDuration(40)
                .withEndAction { step() }.start()
        }
        step()
    }

    private fun tapScale(v: View) {
        v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(60).withEndAction {
            v.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
        }.start()
    }

    private fun fmt(v: Double): String =
        if (v == Math.floor(v) && !v.isInfinite()) v.toLong().toString() else String.format("%.1f", v)

    private fun pickTable(a: Varargs): LuaTable =
        if (a.arg(2).istable()) a.checktable(2)
        else if (a.arg(1).istable()) a.checktable(1)
        else LuaTable()

    private fun pickStr(a: Varargs): String =
        if (a.arg(1).isstring()) a.strArg(1) else a.strArg(2)
}
