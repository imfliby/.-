package com.imfliby.luauui

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import org.luaj.vm2.LuaTable
import org.luaj.vm2.LuaValue
import org.luaj.vm2.Varargs
import java.net.HttpURLConnection
import java.net.URL

class DdEntry(val title: String, val desc: String, val raw: LuaValue, val divider: Boolean)

class WindUIBridge(private val activity: Activity) {

    val ctx = activity
    val handler = Handler(Looper.getMainLooper())
    val root = FrameLayout(ctx)

    var retryAction: (() -> Unit)? = null

    private val overlay = FrameLayout(ctx)
    private var windowLayer: FrameLayout? = null
    private var content: FrameLayout? = null
    private var chipsRow: LinearLayout? = null
    private var tagsRow: LinearLayout? = null
    private var openButton: TextView? = null
    var windowCreated = false
        private set
    private val tabs = ArrayList<TabHost>()
    private var currentTab: TabHost? = null

    init {
        root.setBackgroundColor(WindTheme.BG)
        root.addView(overlay, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    fun windUI(): LuaTable = LuaObj()
        .field("Version", LuaValue.valueOf("1.0.0-android"))
        .method("CreateWindow") { a -> createWindow(Cfg(a.tableArg(2))) }
        .method("Notify") { a -> notify(Cfg(a.tableArg(2))); LuaValue.NIL }
        .method("Popup") { a -> showCardDialog(Cfg(a.tableArg(2))); LuaValue.NIL }
        .method("Dialog") { a -> showCardDialog(Cfg(a.tableArg(2))); LuaValue.NIL }
        .method("SetTheme") { a -> LuaValue.NIL }
        .method("cloneref") { a -> a.arg1() }
        .field("Creator", LuaStub.make())
        .table

    private fun createWindow(cfg: Cfg): LuaValue {
        windowCreated = true
        val layer = FrameLayout(ctx)
        val panel = LinearLayout(ctx)
        panel.orientation = LinearLayout.VERTICAL
        panel.background = roundRect(ctx, WindTheme.PANEL, 18, WindTheme.STROKE, 1)
        panel.elevation = dp(ctx, 6).toFloat()
        panel.isClickable = true

        val topbar = LinearLayout(ctx)
        topbar.orientation = LinearLayout.HORIZONTAL
        topbar.gravity = Gravity.CENTER_VERTICAL
        topbar.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 10), dp(ctx, 12))
        topbar.addView(label(ctx, cfg.str("Title", ".-"), 16, WindTheme.TEXT, true))
        val tags = LinearLayout(ctx)
        tags.orientation = LinearLayout.HORIZONTAL
        tags.setPadding(dp(ctx, 8), 0, 0, 0)
        topbar.addView(tags, LP(0, WRAP, 1f))
        for (s in listOf("–", "×")) {
            val b = label(ctx, s, 15, WindTheme.DIM, true)
            b.setPadding(dp(ctx, 10), dp(ctx, 2), dp(ctx, 10), dp(ctx, 2))
            b.setOnClickListener {
                layer.visibility = View.GONE
                openButton?.text = "OPEN"
            }
            topbar.addView(b)
        }
        panel.addView(topbar, LP(MATCH, WRAP))
        tagsRow = tags

        val chipsScroll = HorizontalScrollView(ctx)
        chipsScroll.isHorizontalScrollBarEnabled = false
        chipsScroll.setPadding(dp(ctx, 10), 0, dp(ctx, 10), 0)
        val chips = LinearLayout(ctx)
        chips.orientation = LinearLayout.HORIZONTAL
        chipsScroll.addView(chips, LP(WRAP, WRAP))
        panel.addView(chipsScroll, LP(MATCH, WRAP))
        chipsRow = chips

        val contentFrame = FrameLayout(ctx)
        contentFrame.setBackgroundColor(WindTheme.BG)
        panel.addView(contentFrame, LP(MATCH, 0, 1f))
        content = contentFrame

        layer.addView(panel, FrameLayout.LayoutParams(MATCH, MATCH).apply {
            setMargins(dp(ctx, 10), dp(ctx, 14), dp(ctx, 10), dp(ctx, 16))
        })
        makeDraggable(topbar, layer)

        panel.scaleX = 0.96f
        panel.scaleY = 0.96f
        panel.animate().scaleX(1f).scaleY(1f).setDuration(160).start()

        root.addView(layer, 0, FrameLayout.LayoutParams(MATCH, MATCH))
        windowLayer = layer
        showOpenButton()
        openButton?.text = "CLOSE"
        return windowLua()
    }

    private fun windowLua(): LuaTable {
        val o = LuaObj()
        o.method("Tab") { a -> addTab(Cfg(a.tableArg(2)), false).lua }
        o.method("Section") { a -> addTab(Cfg(a.tableArg(2)), true).lua }
        o.method("Tag") { a -> addTag(Cfg(a.tableArg(2))); LuaValue.NIL }
        o.method("Destroy") { a ->
            windowLayer?.let { root.removeView(it) }
            LuaValue.NIL
        }
        o.method("SelectTab") { a ->
            val target = a.arg(2)
            tabs.firstOrNull { it.lua === target }?.let { selectTab(it) }
            LuaValue.NIL
        }
        o.method("Dialog") { a -> showCardDialog(Cfg(a.tableArg(2))); LuaValue.NIL }
        o.method("SetToggleKey") { a -> LuaValue.NIL }
        o.method("SetPanelBackground") { a -> LuaValue.NIL }
        o.method("SetUIScale") { a -> LuaValue.NIL }
        o.method("Notify") { a -> notify(Cfg(a.tableArg(2))); LuaValue.NIL }
        o.field("ConfigManager", configManagerLua())
        o.field("HidePanelBackground", LuaValue.FALSE)
        return o.table
    }

    private fun configManagerLua(): LuaTable {
        val config = LuaObj()
            .method("Save") { a -> LuaValue.TRUE }
            .method("Load") { a -> LuaValue.TRUE }
            .method("Delete") { a -> LuaValue.TRUE }
            .method("SetAutoLoad") { a -> LuaValue.NIL }
            .method("GetAutoLoad") { a -> LuaValue.FALSE }
        return LuaObj()
            .method("AllConfigs") { a -> LuaValue.tableOf() }
            .method("Config") { a -> config.table }
            .method("CreateConfig") { a -> config.table }
            .method("GetConfig") { a -> config.table }
            .method("GetAutoLoadConfigs") { a -> LuaValue.valueOf("{}") }
            .table
    }

    private fun showOpenButton() {
        if (openButton != null) return
        val ob = label(ctx, "OPEN", 12, WindTheme.TEXT, true)
        ob.background = roundRect(ctx, WindTheme.SURFACE2, 22, WindTheme.STROKE, 1)
        ob.setPadding(dp(ctx, 20), dp(ctx, 10), dp(ctx, 20), dp(ctx, 10))
        val lp = FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
        lp.setMargins(0, 0, 0, dp(ctx, 18))
        makeDraggable(ob, ob) { togglePanel() }
        root.addView(ob, lp)
        openButton = ob
    }

    private fun togglePanel() {
        val w = windowLayer ?: return
        val visible = w.visibility == View.VISIBLE
        w.visibility = if (visible) View.GONE else View.VISIBLE
        openButton?.text = if (visible) "OPEN" else "CLOSE"
    }

    private fun makeDraggable(handle: View, target: View, onTap: (() -> Unit)? = null) {
        var downX = 0f
        var downY = 0f
        var dx = 0f
        var dy = 0f
        var dragged = false
        handle.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX
                    downY = e.rawY
                    dx = target.x - e.rawX
                    dy = target.y - e.rawY
                    dragged = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (Math.abs(e.rawX - downX) > dp(ctx, 4) || Math.abs(e.rawY - downY) > dp(ctx, 4)) {
                        dragged = true
                    }
                    if (dragged) {
                        target.x = e.rawX + dx
                        target.y = e.rawY + dy
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragged) onTap?.invoke()
                    true
                }
                else -> false
            }
        }
    }

    private fun addTab(cfg: Cfg, allowSubTabs: Boolean): TabHost {
        val host = TabHost(cfg.str("Title", "Tab"), allowSubTabs)
        if (currentTab == null) selectTab(host)
        return host
    }

    private fun selectTab(host: TabHost) {
        currentTab?.let {
            it.page.visibility = View.GONE
            it.chip.setTextColor(WindTheme.DIM)
            it.chip.background = roundRect(ctx, WindTheme.SURFACE, 10)
        }
        currentTab = host
        host.page.visibility = View.VISIBLE
        host.chip.setTextColor(WindTheme.TEXT)
        host.chip.background = roundRect(ctx, WindTheme.ACTIVE, 10, WindTheme.ACCENT, 1)
        host.page.scrollTo(0, 0)
    }

    private fun addTag(cfg: Cfg) {
        val tag = label(ctx, cfg.str("Title"), 11, WindTheme.DIM)
        tag.background = roundRect(ctx, WindTheme.SURFACE2, 8, WindTheme.STROKE, 1)
        tag.setPadding(dp(ctx, 8), dp(ctx, 3), dp(ctx, 8), dp(ctx, 3))
        tagsRow?.addView(tag, LP(WRAP, WRAP).apply { marginEnd = dp(ctx, 6) })
    }

    private fun elementLua(container: LinearLayout, allowSubTabs: Boolean = false): LuaTable {
        val o = ElementFactory(container).luaObj()
        if (allowSubTabs) {
            o.method("Tab") { a -> addTab(Cfg(a.tableArg(2)), false).lua }
        }
        return o.table
    }

    inner class TabHost(val title: String, private val allowSubTabs: Boolean) {
        val page = ScrollView(ctx)
        val column = LinearLayout(ctx)
        val chip: TextView
        val lua: LuaTable by lazy { elementLua(column, allowSubTabs) }

        init {
            column.orientation = LinearLayout.VERTICAL
            column.setPadding(dp(ctx, 12), dp(ctx, 12), dp(ctx, 12), dp(ctx, 28))
            page.addView(column, FrameLayout.LayoutParams(MATCH, WRAP))
            page.visibility = View.GONE
            content?.addView(page, FrameLayout.LayoutParams(MATCH, MATCH))
            chip = label(ctx, title, 13, WindTheme.DIM)
            chip.setPadding(dp(ctx, 14), dp(ctx, 7), dp(ctx, 14), dp(ctx, 7))
            chip.setOnClickListener { selectTab(this@TabHost) }
            chipsRow?.addView(chip, LP(WRAP, WRAP).apply { marginEnd = dp(ctx, 6) })
            tabs.add(this)
        }
    }

    private fun onUi(block: () -> Unit) {
        activity.runOnUiThread(block)
    }

    fun notify(cfg: Cfg) {
        onUi { addNotify(cfg) }
    }

    fun scriptOk() {
        addNotify(
            Cfg(
                mkTable(
                    "Title" to LuaValue.valueOf("ui.lua"),
                    "Content" to LuaValue.valueOf("Script exécuté"),
                    "Duration" to LuaValue.valueOf(2.0)
                )
            )
        )
    }

    private fun addNotify(cfg: Cfg) {
        val banner = LinearLayout(ctx)
        banner.orientation = LinearLayout.HORIZONTAL
        banner.background = roundRect(ctx, WindTheme.SURFACE, 14, WindTheme.STROKE, 1)
        banner.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 10), dp(ctx, 12))
        banner.gravity = Gravity.CENTER_VERTICAL
        val dot = View(ctx)
        dot.background = roundRect(ctx, WindTheme.ACCENT, 8)
        banner.addView(dot, LP(dp(ctx, 8), dp(ctx, 8)).apply { marginEnd = dp(ctx, 10) })
        val col = LinearLayout(ctx)
        col.orientation = LinearLayout.VERTICAL
        col.addView(label(ctx, cfg.str("Title"), 14, WindTheme.TEXT, true))
        val content = if (cfg.str("Content").isNotEmpty()) cfg.str("Content") else cfg.str("Desc")
        if (content.isNotEmpty()) col.addView(label(ctx, content, 12, WindTheme.DIM))
        banner.addView(col, LP(0, WRAP, 1f))
        val canClose = cfg.raw("CanClose").isnil() || cfg.raw("CanClose").toboolean()
        if (canClose) {
            val close = label(ctx, "×", 16, WindTheme.DIM, true)
            close.setPadding(dp(ctx, 8), dp(ctx, 4), dp(ctx, 8), dp(ctx, 4))
            close.setOnClickListener { overlay.removeView(banner) }
            banner.addView(close)
        }
        val lp = FrameLayout.LayoutParams(MATCH, WRAP, Gravity.TOP)
        lp.setMargins(dp(ctx, 12), dp(ctx, 12), dp(ctx, 12), 0)
        banner.translationY = -dp(ctx, 60).toFloat()
        overlay.addView(banner, lp)
        banner.animate().translationY(0f).setDuration(180).start()
        val dur = (cfg.num("Duration", 5.0) * 1000).toLong().coerceAtLeast(800)
        handler.postDelayed({
            banner.animate().translationY(-dp(ctx, 60).toFloat()).alpha(0f).setDuration(180)
                .withEndAction { overlay.removeView(banner) }.start()
        }, dur)
    }

    private fun showCardDialog(cfg: Cfg) {
        val scrim = FrameLayout(ctx)
        scrim.setBackgroundColor(0xAA000000.toInt())
        val card = LinearLayout(ctx)
        card.orientation = LinearLayout.VERTICAL
        card.background = roundRect(ctx, WindTheme.PANEL, 18, WindTheme.STROKE, 1)
        card.setPadding(dp(ctx, 18), dp(ctx, 18), dp(ctx, 18), dp(ctx, 18))
        card.isClickable = true
        card.addView(label(ctx, cfg.str("Title"), 17, WindTheme.TEXT, true))
        val content = if (cfg.str("Content").isNotEmpty()) cfg.str("Content") else cfg.str("Desc")
        if (content.isNotEmpty()) {
            val c = label(ctx, content, 13, WindTheme.DIM)
            c.setPadding(0, dp(ctx, 8), 0, dp(ctx, 4))
            card.addView(c)
        }
        val buttons = cfg.table("Buttons")
        var i = 1
        while (i <= 64) {
            val v = buttons.get(LuaValue.valueOf(i))
            if (v.isnil() || !v.istable()) break
            val bc = Cfg(v.checktable())
            val b = label(ctx, bc.str("Title"), 14, WindTheme.TEXT, true)
            b.gravity = Gravity.CENTER
            b.background = roundRect(ctx, WindTheme.SURFACE2, 12, WindTheme.STROKE, 1)
            b.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10))
            b.setOnClickListener {
                root.removeView(scrim)
                LuaEnv.safeCall(bc.fn("Callback"))
            }
            card.addView(b, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 8) })
            i++
        }
        scrim.addView(card, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER).apply {
            setMargins(dp(ctx, 24), 0, dp(ctx, 24), 0)
        })
        scrim.setOnClickListener { root.removeView(scrim) }
        root.addView(scrim, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    fun showDropdownDialog(
        title: String,
        entries: List<DdEntry>,
        initial: Set<String>,
        multi: Boolean,
        allowNone: Boolean,
        onDone: (LinkedHashSet<String>) -> Unit
    ) {
        val sel = LinkedHashSet(initial)
        val scrim = FrameLayout(ctx)
        scrim.setBackgroundColor(0xAA000000.toInt())
        val card = LinearLayout(ctx)
        card.orientation = LinearLayout.VERTICAL
        card.background = roundRect(ctx, WindTheme.PANEL, 18, WindTheme.STROKE, 1)
        card.setPadding(dp(ctx, 16), dp(ctx, 16), dp(ctx, 16), dp(ctx, 16))
        card.isClickable = true
        card.addView(label(ctx, title, 15, WindTheme.TEXT, true))
        val list = ScrollView(ctx)
        val col = LinearLayout(ctx)
        col.orientation = LinearLayout.VERTICAL
        val marks = HashMap<String, TextView>()
        fun refreshMarks() {
            for ((t, m) in marks) m.text = if (sel.contains(t)) "✓" else ""
        }
        if (allowNone) {
            val row = label(ctx, "None", 14, WindTheme.DIM)
            row.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10))
            row.background = roundRect(ctx, WindTheme.SURFACE, 10)
            row.setOnClickListener {
                sel.clear()
                refreshMarks()
                if (!multi) {
                    root.removeView(scrim)
                    onDone(sel)
                }
            }
            col.addView(row, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 6) })
        }
        for (e in entries) {
            if (e.divider) {
                val d = View(ctx)
                d.setBackgroundColor(WindTheme.STROKE)
                col.addView(d, LP(MATCH, dp(ctx, 1)).apply { topMargin = dp(ctx, 8) })
                continue
            }
            val row = LinearLayout(ctx)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.background = roundRect(ctx, WindTheme.SURFACE, 10)
            row.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10))
            val txt = LinearLayout(ctx)
            txt.orientation = LinearLayout.VERTICAL
            txt.addView(label(ctx, e.title, 14, WindTheme.TEXT))
            if (e.desc.isNotEmpty()) txt.addView(label(ctx, e.desc, 11, WindTheme.DIM))
            row.addView(txt, LP(0, WRAP, 1f))
            val mark = label(ctx, if (sel.contains(e.title)) "✓" else "", 14, WindTheme.ACCENT, true)
            row.addView(mark)
            marks[e.title] = mark
            row.setOnClickListener {
                if (multi) {
                    if (sel.contains(e.title)) sel.remove(e.title) else sel.add(e.title)
                    mark.text = if (sel.contains(e.title)) "✓" else ""
                } else {
                    sel.clear()
                    sel.add(e.title)
                    root.removeView(scrim)
                    onDone(sel)
                }
            }
            col.addView(row, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 6) })
        }
        refreshMarks()
        list.addView(col, FrameLayout.LayoutParams(MATCH, WRAP))
        card.addView(list, LP(MATCH, 0, 1f))
        if (multi) {
            val done = label(ctx, "Valider", 14, WindTheme.TEXT, true)
            done.gravity = Gravity.CENTER
            done.background = roundRect(ctx, WindTheme.ACTIVE, 12, WindTheme.STROKE, 1)
            done.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10))
            done.setOnClickListener {
                root.removeView(scrim)
                onDone(sel)
            }
            card.addView(done, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 10) })
        }
        card.layoutParams = FrameLayout.LayoutParams(MATCH, dp(ctx, 380), Gravity.CENTER).apply {
            setMargins(dp(ctx, 20), 0, dp(ctx, 20), 0)
        }
        scrim.addView(card)
        scrim.setOnClickListener { root.removeView(scrim); onDone(sel) }
        root.addView(scrim, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    fun showKeybindDialog(current: String, onDone: (String) -> Unit) {
        val scrim = FrameLayout(ctx)
        scrim.setBackgroundColor(0xAA000000.toInt())
        val card = LinearLayout(ctx)
        card.orientation = LinearLayout.VERTICAL
        card.background = roundRect(ctx, WindTheme.PANEL, 18, WindTheme.STROKE, 1)
        card.setPadding(dp(ctx, 18), dp(ctx, 18), dp(ctx, 18), dp(ctx, 18))
        card.isClickable = true
        card.addView(label(ctx, "Keybind", 15, WindTheme.TEXT, true))
        val edit = EditText(ctx)
        edit.setText(current)
        edit.setSingleLine(true)
        edit.textSize = 14f
        edit.setTextColor(WindTheme.TEXT)
        edit.setHintTextColor(WindTheme.DIM)
        edit.background = roundRect(ctx, WindTheme.SURFACE2, 10, WindTheme.STROKE, 1)
        edit.setPadding(dp(ctx, 10), dp(ctx, 10), dp(ctx, 10), dp(ctx, 10))
        card.addView(edit, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 10) })
        val ok = label(ctx, "Valider", 14, WindTheme.TEXT, true)
        ok.gravity = Gravity.CENTER
        ok.background = roundRect(ctx, WindTheme.ACTIVE, 12, WindTheme.STROKE, 1)
        ok.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10))
        ok.setOnClickListener {
            val v = edit.text.toString().trim().ifEmpty { current }
            root.removeView(scrim)
            onDone(v)
        }
        card.addView(ok, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 10) })
        scrim.addView(card, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER).apply {
            setMargins(dp(ctx, 24), 0, dp(ctx, 24), 0)
        })
        scrim.setOnClickListener { root.removeView(scrim); onDone(current) }
        root.addView(scrim, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    fun showColorDialog(initial: IntArray, onDone: (Int, Int, Int) -> Unit) {
        val scrim = FrameLayout(ctx)
        scrim.setBackgroundColor(0xAA000000.toInt())
        val card = LinearLayout(ctx)
        card.orientation = LinearLayout.VERTICAL
        card.background = roundRect(ctx, WindTheme.PANEL, 18, WindTheme.STROKE, 1)
        card.setPadding(dp(ctx, 18), dp(ctx, 18), dp(ctx, 18), dp(ctx, 18))
        card.isClickable = true
        card.addView(label(ctx, "Colorpicker", 15, WindTheme.TEXT, true))
        val values = intArrayOf(initial[0], initial[1], initial[2])
        val names = listOf("R", "G", "B")
        for (i in 0 until 3) {
            val l = label(ctx, names[i] + "  " + values[i], 13, WindTheme.DIM)
            card.addView(l, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 10) })
            val sb = SeekBar(ctx)
            sb.max = 255
            sb.progress = values[i]
            sb.progressTintList = ColorStateList.valueOf(WindTheme.ACCENT)
            sb.thumbTintList = ColorStateList.valueOf(WindTheme.ACCENT)
            sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    values[i] = p
                    l.text = names[i] + "  " + p
                }

                override fun onStartTrackingTouch(s: SeekBar?) {}

                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
            card.addView(sb, LP(MATCH, WRAP))
        }
        val ok = label(ctx, "Valider", 14, WindTheme.TEXT, true)
        ok.gravity = Gravity.CENTER
        ok.background = roundRect(ctx, WindTheme.ACTIVE, 12, WindTheme.STROKE, 1)
        ok.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10))
        ok.setOnClickListener {
            root.removeView(scrim)
            onDone(values[0], values[1], values[2])
        }
        card.addView(ok, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 14) })
        scrim.addView(card, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER).apply {
            setMargins(dp(ctx, 24), 0, dp(ctx, 24), 0)
        })
        scrim.setOnClickListener {
            root.removeView(scrim)
            onDone(values[0], values[1], values[2])
        }
        root.addView(scrim, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    fun loadImage(url: String, iv: ImageView) {
        if (url.isEmpty()) return
        Thread {
            try {
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                conn.setRequestProperty("User-Agent", "LuauUI-Android")
                val bmp = BitmapFactory.decodeStream(conn.inputStream)
                onUi {
                    iv.setImageBitmap(bmp)
                    val matrix = ColorMatrix()
                    matrix.setSaturation(0f)
                    iv.colorFilter = ColorMatrixColorFilter(matrix)
                }
            } catch (e: Exception) {
            }
        }.start()
    }

    fun showError(title: String, message: String) {
        onUi {
            val scrim = FrameLayout(ctx)
            scrim.setBackgroundColor(0xF0141414.toInt())
            val card = LinearLayout(ctx)
            card.orientation = LinearLayout.VERTICAL
            card.background = roundRect(ctx, WindTheme.PANEL, 18, WindTheme.STROKE, 1)
            card.setPadding(dp(ctx, 20), dp(ctx, 20), dp(ctx, 20), dp(ctx, 20))
            card.gravity = Gravity.CENTER_HORIZONTAL
            card.addView(label(ctx, title, 18, WindTheme.TEXT, true))
            val msg = label(ctx, message, 13, WindTheme.DIM)
            msg.setPadding(0, dp(ctx, 10), 0, dp(ctx, 16))
            card.addView(msg)
            val retry = label(ctx, "Réessayer", 14, WindTheme.TEXT, true)
            retry.background = roundRect(ctx, WindTheme.ACTIVE, 12, WindTheme.STROKE, 1)
            retry.setPadding(dp(ctx, 24), dp(ctx, 10), dp(ctx, 24), dp(ctx, 10))
            retry.setOnClickListener {
                root.removeView(scrim)
                retryAction?.invoke()
            }
            card.addView(retry)
            scrim.addView(card, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER).apply {
                setMargins(dp(ctx, 24), 0, dp(ctx, 24), 0)
            })
            root.addView(scrim, FrameLayout.LayoutParams(MATCH, MATCH))
        }
    }

    private fun tapAnim(v: View) {
        v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(60).withEndAction {
            v.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
        }.start()
    }

    private fun pulseAnim(v: View) {
        v.animate().scaleX(1.03f).scaleY(1.03f).setDuration(140).withEndAction {
            v.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
        }.start()
    }

    private fun fmtNum(v: Double): String =
        if (v == Math.floor(v) && !v.isInfinite()) v.toLong().toString() else String.format("%.2f", v)

    private fun parseValues(t: LuaTable): List<DdEntry> {
        val out = ArrayList<DdEntry>()
        var i = 1
        while (i <= 512) {
            val v = t.get(LuaValue.valueOf(i))
            if (v.isnil()) break
            if (v.istable()) {
                if (v.get("Type").tojstring() == "Divider") {
                    out.add(DdEntry("", "", v, true))
                } else {
                    out.add(DdEntry(v.get("Title").tojstring(), v.get("Desc").tojstring(), v, false))
                }
            } else {
                out.add(DdEntry(v.tojstring(), "", v, false))
            }
            i++
        }
        return out
    }

    inner class ElementFactory(private val container: LinearLayout) {

        fun luaObj(): LuaObj = LuaObj()
            .method("Button") { a -> button(Cfg(a.tableArg(2))) }
            .method("Toggle") { a -> toggle(Cfg(a.tableArg(2))) }
            .method("Slider") { a -> slider(Cfg(a.tableArg(2))) }
            .method("Input") { a -> input(Cfg(a.tableArg(2))) }
            .method("Dropdown") { a -> dropdown(Cfg(a.tableArg(2))) }
            .method("Paragraph") { a -> paragraph(Cfg(a.tableArg(2))) }
            .method("Keybind") { a -> keybind(Cfg(a.tableArg(2))) }
            .method("Colorpicker") { a -> colorpicker(Cfg(a.tableArg(2))) }
            .method("ColorPicker") { a -> colorpicker(Cfg(a.tableArg(2))) }
            .method("Code") { a -> code(Cfg(a.tableArg(2))) }
            .method("Divider") { a -> divider(); LuaValue.NIL }
            .method("Space") { a -> space(Cfg(a.tableArg(2))); LuaValue.NIL }
            .method("Image") { a -> image(Cfg(a.tableArg(2))); LuaValue.NIL }
            .method("ProgressBar") { a -> progress(Cfg(a.tableArg(2))); LuaValue.NIL }
            .method("Section") { a -> section(Cfg(a.tableArg(2))) }
            .method("Group") { a -> group(Cfg(a.tableArg(2))) }

        private fun baseCard(): LinearLayout {
            val card = LinearLayout(ctx)
            card.orientation = LinearLayout.HORIZONTAL
            card.gravity = Gravity.CENTER_VERTICAL
            card.background = roundRect(ctx, WindTheme.SURFACE, 12, WindTheme.STROKE, 1)
            card.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
            container.addView(card, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 6) })
            return card
        }

        private fun textCol(parent: LinearLayout, cfg: Cfg) {
            val col = LinearLayout(ctx)
            col.orientation = LinearLayout.VERTICAL
            col.addView(label(ctx, cfg.str("Title"), 15, WindTheme.TEXT, true))
            val desc = cfg.str("Desc")
            if (desc.isNotEmpty()) col.addView(label(ctx, desc, 12, WindTheme.DIM))
            parent.addView(col, LP(0, WRAP, 1f))
        }

        private fun grayFromLua(v: LuaValue, fallback: Int): Int {
            if (v.istable()) {
                val rgb = colorFromLua(v)
                return grayOf(rgb[0], rgb[1], rgb[2])
            }
            return fallback
        }

        private fun button(cfg: Cfg): LuaValue {
            val card = baseCard()
            val locked = cfg.bool("Locked")
            val titleText =
                if (locked && cfg.str("LockedTitle").isNotEmpty()) cfg.str("LockedTitle") else cfg.str("Title")
            val col = LinearLayout(ctx)
            col.orientation = LinearLayout.VERTICAL
            if (cfg.str("Justify").equals("Center", true)) col.gravity = Gravity.CENTER_HORIZONTAL
            col.addView(label(ctx, titleText, 15, WindTheme.TEXT, true))
            val desc = cfg.str("Desc")
            if (desc.isNotEmpty()) col.addView(label(ctx, desc, 12, WindTheme.DIM))
            card.addView(col, LP(0, WRAP, 1f))
            val colorV = cfg.raw("Color")
            if (!colorV.isnil()) {
                card.background = roundRect(ctx, grayFromLua(colorV, WindTheme.SURFACE2), 12, WindTheme.STROKE, 1)
            }
            if (locked) {
                card.alpha = 0.45f
            } else {
                card.setOnClickListener {
                    tapAnim(card)
                    LuaEnv.safeCall(cfg.fn("Callback"))
                }
            }
            return LuaObj()
                .method("Highlight") { a -> pulseAnim(card); LuaValue.NIL }
                .method("Set") { a -> LuaValue.NIL }
                .table
        }

        private fun toggle(cfg: Cfg): LuaValue {
            val card = baseCard()
            textCol(card, cfg)
            val sw = Switch(ctx)
            sw.thumbTintList = ColorStateList.valueOf(WindTheme.ACCENT)
            sw.trackTintList = ColorStateList.valueOf(WindTheme.STROKE)
            sw.isChecked = cfg.bool("Value")
            if (cfg.bool("Locked")) {
                sw.isEnabled = false
                card.alpha = 0.45f
            } else {
                sw.setOnCheckedChangeListener { _, checked ->
                    LuaEnv.safeCall(cfg.fn("Callback"), LuaValue.valueOf(checked))
                }
            }
            card.addView(sw)
            return LuaObj()
                .method("Set") { a -> sw.isChecked = a.arg(2).toboolean(); LuaValue.NIL }
                .table
        }

        private fun slider(cfg: Cfg): LuaValue {
            val card = baseCard()
            card.orientation = LinearLayout.VERTICAL
            card.gravity = Gravity.TOP
            val head = LinearLayout(ctx)
            head.orientation = LinearLayout.HORIZONTAL
            head.gravity = Gravity.CENTER_VERTICAL
            val headCol = LinearLayout(ctx)
            headCol.orientation = LinearLayout.VERTICAL
            headCol.addView(label(ctx, cfg.str("Title"), 15, WindTheme.TEXT, true))
            val desc = cfg.str("Desc")
            if (desc.isNotEmpty()) headCol.addView(label(ctx, desc, 12, WindTheme.DIM))
            head.addView(headCol, LP(0, WRAP, 1f))
            val valueLabel = label(ctx, "", 13, WindTheme.ACCENT, true)
            head.addView(valueLabel)
            card.addView(head, LP(MATCH, WRAP))

            val vt = cfg.table("Value")
            val min = vt.get("Min").optdouble(0.0)
            val max = vt.get("Max").optdouble(100.0)
            val def = vt.get("Default").optdouble(min)
            val step = if (cfg.num("Step", 1.0) <= 0.0) 1.0 else cfg.num("Step", 1.0)
            val cb = cfg.fn("Callback")

            val seek = SeekBar(ctx)
            seek.max = (((max - min) / step).toInt()).coerceAtLeast(1)
            seek.progress = (((def - min) / step).toInt()).coerceIn(0, seek.max)
            seek.progressTintList = ColorStateList.valueOf(WindTheme.ACCENT)
            seek.thumbTintList = ColorStateList.valueOf(WindTheme.ACCENT)
            valueLabel.text = fmtNum(min + seek.progress * step)
            seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    valueLabel.text = fmtNum(min + progress * step)
                }

                override fun onStartTrackingTouch(sb: SeekBar?) {}

                override fun onStopTrackingTouch(sb: SeekBar?) {
                    LuaEnv.safeCall(cb, LuaValue.valueOf(min + seek.progress * step))
                }
            })
            card.addView(seek, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 8) })

            if (cfg.bool("IsTextbox", true)) {
                val box = EditText(ctx)
                box.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                box.setSingleLine(true)
                box.setText(fmtNum(def))
                box.textSize = 13f
                box.setTextColor(WindTheme.TEXT)
                box.setHintTextColor(WindTheme.DIM)
                box.background = roundRect(ctx, WindTheme.SURFACE2, 10, WindTheme.STROKE, 1)
                box.setPadding(dp(ctx, 10), dp(ctx, 8), dp(ctx, 10), dp(ctx, 8))
                box.setOnEditorActionListener { _, action, _ ->
                    if (action == EditorInfo.IME_ACTION_DONE) {
                        val v = box.text.toString().toDoubleOrNull()
                        if (v != null) {
                            val clamped = v.coerceIn(min, max)
                            seek.progress = (((clamped - min) / step).toInt()).coerceIn(0, seek.max)
                            LuaEnv.safeCall(cb, LuaValue.valueOf(clamped))
                        }
                        true
                    } else {
                        false
                    }
                }
                card.addView(box, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 8) })
            }

            return LuaObj()
                .method("Set") { a ->
                    val v = a.arg(2).optdouble(def)
                    seek.progress = (((v - min) / step).toInt()).coerceIn(0, seek.max)
                    LuaValue.NIL
                }
                .table
        }

        private fun input(cfg: Cfg): LuaValue {
            val card = baseCard()
            card.orientation = LinearLayout.VERTICAL
            card.gravity = Gravity.TOP
            textCol(card, cfg)
            val edit = EditText(ctx)
            val multiline = cfg.str("Type", "Input") == "Textarea"
            edit.setSingleLine(!multiline)
            if (multiline) {
                edit.minLines = 3
                edit.gravity = Gravity.TOP
            }
            edit.hint = cfg.str("Placeholder")
            edit.setText(cfg.str("Value"))
            edit.textSize = 13f
            edit.setTextColor(WindTheme.TEXT)
            edit.setHintTextColor(WindTheme.DIM)
            edit.background = roundRect(ctx, WindTheme.SURFACE2, 10, WindTheme.STROKE, 1)
            edit.setPadding(dp(ctx, 10), dp(ctx, 10), dp(ctx, 10), dp(ctx, 10))
            if (cfg.bool("Locked")) {
                edit.isEnabled = false
                card.alpha = 0.45f
            } else {
                val cb = cfg.fn("Callback")
                edit.setOnEditorActionListener { _, action, _ ->
                    if (action == EditorInfo.IME_ACTION_DONE) {
                        LuaEnv.safeCall(cb, LuaValue.valueOf(edit.text.toString()))
                        true
                    } else {
                        false
                    }
                }
                edit.onFocusChangeListener = View.OnFocusChangeListener { _, hasFocus ->
                    if (!hasFocus) LuaEnv.safeCall(cb, LuaValue.valueOf(edit.text.toString()))
                }
            }
            card.addView(edit, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 8) })
            return LuaObj()
                .method("Set") { a -> edit.setText(a.arg(2).tojstring()); LuaValue.NIL }
                .table
        }

        private fun dropdown(cfg: Cfg): LuaValue {
            val card = baseCard()
            val col = LinearLayout(ctx)
            col.orientation = LinearLayout.VERTICAL
            col.addView(label(ctx, cfg.str("Title"), 15, WindTheme.TEXT, true))
            val desc = cfg.str("Desc")
            if (desc.isNotEmpty()) col.addView(label(ctx, desc, 12, WindTheme.DIM))
            val valueLabel = label(ctx, "", 13, WindTheme.ACCENT, true)
            col.addView(valueLabel)
            card.addView(col, LP(0, WRAP, 1f))
            card.addView(label(ctx, "▾", 14, WindTheme.DIM))

            var entries = parseValues(cfg.table("Values"))
            val multi = cfg.bool("Multi")
            val allowNone = cfg.bool("AllowNone")
            val sel = LinkedHashSet<String>()
            val initV = cfg.raw("Value")
            if (initV.isnil()) {
                if (entries.isNotEmpty() && !allowNone) sel.add(entries[0].title)
            } else if (initV.isstring()) {
                sel.add(initV.tojstring())
            } else if (initV.istable()) {
                var i = 1
                while (true) {
                    val v = initV.get(LuaValue.valueOf(i))
                    if (v.isnil()) break
                    sel.add(v.tojstring())
                    i++
                }
            } else if (initV.isnumber()) {
                val idx = initV.toint()
                if (idx in 1..entries.size) sel.add(entries[idx - 1].title)
            }

            fun updateLabel() {
                valueLabel.text = if (sel.isEmpty()) "—" else sel.joinToString(", ")
            }
            updateLabel()

            card.setOnClickListener {
                showDropdownDialog(cfg.str("Title"), entries, sel, multi, allowNone) { newSel ->
                    sel.clear()
                    sel.addAll(newSel)
                    updateLabel()
                    val cb = cfg.fn("Callback") ?: return@showDropdownDialog
                    if (multi) {
                        val arr = LuaTable()
                        var i = 1
                        for (e in entries) {
                            if (sel.contains(e.title)) {
                                arr.set(LuaValue.valueOf(i), e.raw)
                                i++
                            }
                        }
                        LuaEnv.safeCall(cb, arr)
                    } else {
                        val chosen = entries.firstOrNull { it.title == sel.firstOrNull() }
                        LuaEnv.safeCall(cb, chosen?.raw ?: LuaValue.NIL)
                    }
                }
            }

            return LuaObj()
                .method("Refresh") { a ->
                    entries = parseValues(a.tableArg(2))
                    sel.clear()
                    if (entries.isNotEmpty() && !allowNone) sel.add(entries[0].title)
                    updateLabel()
                    LuaValue.NIL
                }
                .method("Select") { a ->
                    sel.clear()
                    val v = a.arg(2)
                    if (v.istable()) {
                        var i = 1
                        while (true) {
                            val x = v.get(LuaValue.valueOf(i))
                            if (x.isnil()) break
                            sel.add(x.tojstring())
                            i++
                        }
                    } else if (!v.isnil()) {
                        sel.add(v.tojstring())
                    }
                    updateLabel()
                    LuaValue.NIL
                }
                .table
        }

        private fun paragraph(cfg: Cfg): LuaValue {
            val card = baseCard()
            card.orientation = LinearLayout.VERTICAL
            card.gravity = Gravity.TOP
            if (cfg.str("Justify").equals("Center", true)) card.gravity = Gravity.CENTER_HORIZONTAL
            val ts = cfg.num("TextSize", 15.0).toInt().coerceIn(9, 40)
            card.addView(label(ctx, cfg.str("Title"), ts, WindTheme.TEXT, true))
            val desc = cfg.str("Desc")
            if (desc.isNotEmpty()) {
                card.addView(label(ctx, desc, (ts - 2).coerceAtLeast(11), WindTheme.DIM))
            }
            val thumb = cfg.str("Thumbnail")
            if (thumb.isNotEmpty()) {
                val iv = ImageView(ctx)
                iv.scaleType = ImageView.ScaleType.CENTER_CROP
                card.addView(iv, LP(MATCH, dp(ctx, 48)).apply { topMargin = dp(ctx, 8) })
                loadImage(thumb, iv)
            }
            val img = cfg.str("Image")
            if (img.isNotEmpty()) {
                val iv = ImageView(ctx)
                iv.scaleType = ImageView.ScaleType.CENTER_CROP
                card.addView(iv, LP(MATCH, dp(ctx, 140)).apply { topMargin = dp(ctx, 8) })
                loadImage(img, iv)
            }
            val buttons = cfg.table("Buttons")
            var i = 1
            while (i <= 32) {
                val v = buttons.get(LuaValue.valueOf(i))
                if (v.isnil() || !v.istable()) break
                val bc = Cfg(v.checktable())
                val b = label(ctx, bc.str("Title"), 13, WindTheme.TEXT, true)
                b.gravity = Gravity.CENTER
                b.background = roundRect(ctx, WindTheme.SURFACE2, 10, WindTheme.STROKE, 1)
                b.setPadding(dp(ctx, 12), dp(ctx, 8), dp(ctx, 12), dp(ctx, 8))
                b.setOnClickListener {
                    tapAnim(b)
                    LuaEnv.safeCall(bc.fn("Callback"))
                }
                card.addView(b, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 8) })
                i++
            }
            return LuaValue.NIL
        }

        private fun keybind(cfg: Cfg): LuaValue {
            val card = baseCard()
            textCol(card, cfg)
            val kb = label(ctx, cfg.str("Value", "None"), 13, WindTheme.ACCENT, true)
            kb.background = roundRect(ctx, WindTheme.SURFACE2, 10, WindTheme.STROKE, 1)
            kb.setPadding(dp(ctx, 14), dp(ctx, 8), dp(ctx, 14), dp(ctx, 8))
            card.addView(kb)
            kb.setOnClickListener {
                showKeybindDialog(kb.text.toString()) { key ->
                    kb.text = key
                    LuaEnv.safeCall(cfg.fn("Callback"), LuaValue.valueOf(key))
                }
            }
            return LuaObj()
                .method("Set") { a -> kb.text = a.arg(2).tojstring(); LuaValue.NIL }
                .table
        }

        private fun colorpicker(cfg: Cfg): LuaValue {
            val card = baseCard()
            textCol(card, cfg)
            val rgb = colorFromLua(cfg.raw("Default"))
            val swatch = View(ctx)
            swatch.background = roundRect(ctx, grayOf(rgb[0], rgb[1], rgb[2]), 14, WindTheme.STROKE, 1)
            card.addView(swatch, LP(dp(ctx, 30), dp(ctx, 30)))
            swatch.setOnClickListener {
                showColorDialog(rgb) { r, g, b ->
                    swatch.background = roundRect(ctx, grayOf(r, g, b), 14, WindTheme.STROKE, 1)
                    LuaEnv.safeCall(cfg.fn("Callback"), luaColor(r, g, b))
                }
            }
            return LuaObj()
                .method("Set") { a -> LuaValue.NIL }
                .table
        }

        private fun code(cfg: Cfg): LuaValue {
            val card = baseCard()
            card.orientation = LinearLayout.VERTICAL
            card.gravity = Gravity.TOP
            val t = cfg.str("Title")
            if (t.isNotEmpty()) card.addView(label(ctx, t, 14, WindTheme.TEXT, true))
            val c = label(ctx, cfg.str("Code"), 12, WindTheme.DIM)
            c.typeface = Typeface.MONOSPACE
            card.addView(c)
            return LuaValue.NIL
        }

        private fun divider() {
            val v = View(ctx)
            v.setBackgroundColor(WindTheme.STROKE)
            container.addView(v, LP(MATCH, dp(ctx, 1)).apply { topMargin = dp(ctx, 10) })
        }

        private fun space(cfg: Cfg) {
            val h = (cfg.num("Columns", 1.0) * 10).toInt().coerceAtLeast(4)
            container.addView(View(ctx), LP(MATCH, dp(ctx, h)))
        }

        private fun image(cfg: Cfg): LuaValue {
            val iv = ImageView(ctx)
            iv.scaleType = ImageView.ScaleType.CENTER_CROP
            iv.background = roundRect(ctx, WindTheme.SURFACE2, 10)
            container.addView(iv, LP(MATCH, dp(ctx, 140)).apply { topMargin = dp(ctx, 8) })
            loadImage(cfg.str("Image"), iv)
            return LuaValue.NIL
        }

        private fun progress(cfg: Cfg): LuaValue {
            val card = baseCard()
            card.orientation = LinearLayout.VERTICAL
            card.gravity = Gravity.TOP
            val t = cfg.str("Title")
            if (t.isNotEmpty()) card.addView(label(ctx, t, 15, WindTheme.TEXT, true))
            val vt = cfg.table("Value")
            val from = vt.get("From").optdouble(0.0)
            val to = vt.get("To").optdouble(100.0)
            val def = vt.get("Default").optdouble(from)
            val outer = FrameLayout(ctx)
            outer.background = roundRect(ctx, WindTheme.SURFACE2, 6)
            val bar = View(ctx)
            bar.background = roundRect(ctx, WindTheme.ACCENT, 6)
            outer.addView(bar, FrameLayout.LayoutParams(MATCH, MATCH))
            card.addView(outer, LP(MATCH, dp(ctx, 10)).apply { topMargin = dp(ctx, 8) })
            outer.post {
                val frac = if (to > from) ((def - from) / (to - from)).coerceIn(0.0, 1.0) else 0.0
                bar.layoutParams = FrameLayout.LayoutParams((outer.width * frac).toInt(), MATCH)
                bar.requestLayout()
            }
            return LuaValue.NIL
        }

        private fun section(cfg: Cfg): LuaValue {
            val box = cfg.bool("Box")
            val wrap = LinearLayout(ctx)
            wrap.orientation = LinearLayout.VERTICAL
            wrap.setPadding(dp(ctx, 12), dp(ctx, 12), dp(ctx, 12), dp(ctx, 12))
            if (box) wrap.background = roundRect(ctx, WindTheme.PANEL, 12, WindTheme.STROKE, 1)
            val header = LinearLayout(ctx)
            header.orientation = LinearLayout.VERTICAL
            header.addView(
                label(
                    ctx,
                    cfg.str("Title"),
                    cfg.num("TextSize", 16.0).toInt().coerceIn(9, 40),
                    WindTheme.TEXT,
                    true
                )
            )
            val desc = cfg.str("Desc")
            if (desc.isNotEmpty()) header.addView(label(ctx, desc, 12, WindTheme.DIM))
            container.addView(header, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 10) })
            container.addView(wrap, LP(MATCH, WRAP))
            val inner = LinearLayout(ctx)
            inner.orientation = LinearLayout.VERTICAL
            wrap.addView(inner, LP(MATCH, WRAP))
            if (box && !cfg.bool("Opened", true)) {
                inner.visibility = View.GONE
                header.setOnClickListener {
                    inner.visibility =
                        if (inner.visibility == View.GONE) View.VISIBLE else View.GONE
                }
            }
            return elementLua(inner)
        }

        private fun group(cfg: Cfg): LuaValue {
            val wrap = LinearLayout(ctx)
            wrap.orientation = LinearLayout.VERTICAL
            wrap.background = roundRect(ctx, WindTheme.PANEL, 12, WindTheme.STROKE, 1)
            wrap.setPadding(dp(ctx, 12), dp(ctx, 12), dp(ctx, 12), dp(ctx, 12))
            container.addView(wrap, LP(MATCH, WRAP).apply { topMargin = dp(ctx, 6) })
            val inner = LinearLayout(ctx)
            inner.orientation = LinearLayout.VERTICAL
            wrap.addView(inner, LP(MATCH, WRAP))
            return elementLua(inner)
        }
    }
}
