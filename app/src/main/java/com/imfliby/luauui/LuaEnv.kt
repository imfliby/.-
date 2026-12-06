package com.imfliby.luauui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import org.luaj.vm2.Globals
import org.luaj.vm2.LuaError
import org.luaj.vm2.LuaTable
import org.luaj.vm2.LuaValue
import org.luaj.vm2.Varargs
import org.luaj.vm2.lib.VarArgFunction
import org.luaj.vm2.lib.jse.JsePlatform
import java.io.File

class LuaStub private constructor() : LuaTable() {

    override fun get(key: LuaValue): LuaValue =
        if (key.tojstring() == "IsStudio") LuaValue.FALSE else this

    companion object {
        fun make(): LuaTable {
            val t = LuaStub()
            val meta = LuaTable()
            meta.set("__call", object : VarArgFunction() {
                override fun invoke(args: Varargs): LuaValue = t
            })
            t.setmetatable(meta)
            return t
        }
    }
}

object LuaEnv {

    val handler = Handler(Looper.getMainLooper())

    fun create(context: Context, bridge: WindUIBridge, neo: NeoBridge): Globals {
        val g = JsePlatform.standardGlobals()
        install(g, context)
        g.set("WindUI", bridge.windUI())
        g.set("UI", neo.uiGlobal())
        return g
    }

    fun safeCall(fn: LuaValue?, vararg args: LuaValue) {
        if (fn == null || fn.isnil() || !fn.isfunction()) return
        try {
            fn.invoke(LuaValue.varargsOf(args))
        } catch (e: Throwable) {
            Log.e("LuauUI", "lua callback error", e)
        }
    }

    private fun install(g: Globals, context: Context) {
        g.set("print", logFn("LuauUI"))
        g.set("warn", logFn("LuauUI-warn"))

        g.set("printidentity", object : VarArgFunction() {
            override fun invoke(args: Varargs): LuaValue = LuaValue.valueOf(0)
        })
        g.set("identifyexecutor", object : VarArgFunction() {
            override fun invoke(args: Varargs): LuaValue = LuaValue.valueOf("LuauUI (Android)")
        })

        val idFn = object : VarArgFunction() {
            override fun invoke(args: Varargs): LuaValue = args.arg1()
        }
        g.set("cloneref", idFn)
        g.set("clonereference", idFn)

        g.set("Enum", LuaStub.make())
        g.set("game", LuaStub.make())
        g.set("workspace", LuaStub.make())
        g.set("script", LuaStub.make())
        g.set("gethui", object : VarArgFunction() {
            override fun invoke(args: Varargs): LuaValue = LuaStub.make()
        })

        g.set("Color3", LuaObj()
            .method("new") { a -> luaColor(a.arg(1).optint(0), a.arg(2).optint(0), a.arg(3).optint(0)) }
            .method("fromRGB") { a -> luaColor(a.arg(1).optint(0), a.arg(2).optint(0), a.arg(3).optint(0)) }
            .method("fromHSV") { a -> luaColor(128, 128, 128) }
            .method("fromHex") { a ->
                val hex = a.strArg(1).removePrefix("#").removePrefix("0x")
                try {
                    val v = hex.toLong(16)
                    luaColor(
                        ((v shr 16) and 0xFF).toInt(),
                        ((v shr 8) and 0xFF).toInt(),
                        (v and 0xFF).toInt()
                    )
                } catch (e: Exception) {
                    luaColor(128, 128, 128)
                }
            }
            .table)

        g.set("ColorSequence", LuaObj()
            .method("new") { a -> a.arg(1) }
            .table)

        g.set("UDim2", LuaObj()
            .method("new") { a -> udim2(a.arg(3).optdouble(0.0), a.arg(5).optdouble(0.0)) }
            .method("fromOffset") { a -> udim2(a.arg(1).optdouble(0.0), a.arg(2).optdouble(0.0)) }
            .method("fromScale") { a -> udim2(a.arg(1).optdouble(0.0), a.arg(2).optdouble(0.0)) }
            .table)

        g.set("UDim", LuaObj()
            .method("new") { a ->
                mkTable(
                    "Scale" to LuaValue.valueOf(a.arg(1).optdouble(0.0)),
                    "Offset" to LuaValue.valueOf(a.arg(2).optdouble(0.0))
                )
            }
            .table)

        val spawnFn = object : VarArgFunction() {
            override fun invoke(args: Varargs): LuaValue {
                safeCall(args.arg1())
                return LuaValue.NIL
            }
        }
        val delayFn = object : VarArgFunction() {
            override fun invoke(args: Varargs): LuaValue {
                val d = args.arg(1).optdouble(0.0)
                val fn = args.arg(2)
                handler.postDelayed({ safeCall(fn) }, (d * 1000).toLong().coerceAtLeast(0))
                return LuaValue.NIL
            }
        }
        val waitFn = object : VarArgFunction() {
            override fun invoke(args: Varargs): LuaValue = LuaValue.valueOf(0.0)
        }

        g.set("task", LuaObj()
            .method("spawn") { a -> safeCall(a.arg1()); LuaValue.NIL }
            .method("defer") { a -> safeCall(a.arg1()); LuaValue.NIL }
            .method("delay") { a -> delayFn.invoke(a); LuaValue.NIL }
            .method("wait") { a -> waitFn.invoke(a) }
            .table)

        g.set("spawn", spawnFn)
        g.set("delay", delayFn)
        g.set("wait", waitFn)
        g.set("tick", object : VarArgFunction() {
            override fun invoke(args: Varargs): LuaValue =
                LuaValue.valueOf(System.currentTimeMillis() / 1000.0)
        })
        g.set("typeof", object : VarArgFunction() {
            override fun invoke(args: Varargs): LuaValue = LuaValue.valueOf(args.arg1().typename())
        })

        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        g.set("setclipboard", object : VarArgFunction() {
            override fun invoke(args: Varargs): LuaValue {
                cm.setPrimaryClip(ClipData.newPlainText("luau", args.arg1().tojstring()))
                return LuaValue.NIL
            }
        })

        g.set("writefile", object : VarArgFunction() {
            override fun invoke(args: Varargs): LuaValue {
                return try {
                    val f = safeFile(context, args.strArg(1))
                    f.parentFile?.mkdirs()
                    f.writeText(args.strArg(2))
                    LuaValue.NIL
                } catch (e: Exception) {
                    throw LuaError("writefile: " + e.toString())
                }
            }
        })
        g.set("readfile", object : VarArgFunction() {
            override fun invoke(args: Varargs): LuaValue {
                val f = safeFile(context, args.strArg(1))
                if (!f.isFile) throw LuaError("readfile: file not found: " + args.strArg(1))
                return LuaValue.valueOf(f.readText())
            }
        })
        g.set("isfile", object : VarArgFunction() {
            override fun invoke(args: Varargs): LuaValue =
                LuaValue.valueOf(safeFile(context, args.strArg(1)).isFile)
        })
        g.set("isfolder", object : VarArgFunction() {
            override fun invoke(args: Varargs): LuaValue =
                LuaValue.valueOf(safeFile(context, args.strArg(1)).isDirectory)
        })
        g.set("listfolder", object : VarArgFunction() {
            override fun invoke(args: Varargs): LuaValue {
                val dir = safeFile(context, args.strArg(1))
                val t = LuaTable()
                var i = 1
                if (dir.isDirectory) {
                    for (f in dir.listFiles() ?: emptyArray()) {
                        t.set(LuaValue.valueOf(i), LuaValue.valueOf(f.name))
                        i++
                    }
                }
                return t
            }
        })
    }

    private fun safeFile(context: Context, name: String): File {
        val cleaned = name.trimStart('/').replace("..", "_")
        return File(context.filesDir, cleaned)
    }

    private fun udim2(x: Double, y: Double): LuaTable = mkTable(
        "X" to LuaValue.valueOf(x),
        "Y" to LuaValue.valueOf(y),
        "Width" to LuaValue.valueOf(x),
        "Height" to LuaValue.valueOf(y)
    )

    private fun logFn(tag: String) = object : VarArgFunction() {
        override fun invoke(args: Varargs): LuaValue {
            val sb = StringBuilder()
            for (i in 1..args.narg()) {
                if (i > 1) sb.append('\t')
                sb.append(args.arg(i).tojstring())
            }
            Log.i(tag, sb.toString())
            return LuaValue.NIL
        }
    }
}
