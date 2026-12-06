package com.imfliby.luauui

import org.luaj.vm2.LuaError
import org.luaj.vm2.LuaTable
import org.luaj.vm2.LuaValue
import org.luaj.vm2.Varargs
import org.luaj.vm2.lib.VarArgFunction

class LuaObj(val table: LuaTable = LuaTable()) {

    fun method(name: String, fn: (Varargs) -> LuaValue): LuaObj {
        table.set(name, object : VarArgFunction() {
            override fun invoke(args: Varargs): LuaValue {
                return try {
                    fn(args)
                } catch (e: LuaError) {
                    throw e
                } catch (e: Throwable) {
                    throw LuaError("WindUI: " + (e.message ?: e.toString()))
                }
            }
        })
        return this
    }

    fun field(name: String, value: LuaValue): LuaObj {
        table.set(name, value)
        return this
    }
}

fun Varargs.strArg(i: Int, def: String = ""): String =
    optvalue(i, LuaValue.valueOf(def)).tojstring()

fun Varargs.numArg(i: Int, def: Double = 0.0): Double =
    optvalue(i, LuaValue.valueOf(def)).optdouble(def)

fun Varargs.tableArg(i: Int): LuaTable {
    val v = arg(i)
    return if (v.istable()) v.checktable() else LuaTable()
}

class Cfg(val t: LuaTable) {

    fun raw(key: String): LuaValue = t.get(key)

    fun str(key: String, def: String = ""): String {
        val v = t.get(key)
        return if (v.isnil()) def else v.tojstring()
    }

    fun num(key: String, def: Double = 0.0): Double {
        val v = t.get(key)
        return if (v.isnil()) def else v.optdouble(def)
    }

    fun bool(key: String, def: Boolean = false): Boolean {
        val v = t.get(key)
        return if (v.isnil()) def else v.toboolean()
    }

    fun table(key: String): LuaTable {
        val v = t.get(key)
        return if (v.istable()) v.checktable() else LuaTable()
    }

    fun fn(key: String): LuaValue? {
        val v = t.get(key)
        return if (v.isfunction()) v else null
    }
}

fun mkTable(vararg pairs: Pair<String, LuaValue>): LuaTable {
    val t = LuaTable()
    for (p in pairs) t.set(p.first, p.second)
    return t
}

fun luaColor(r: Int, g: Int, b: Int): LuaTable {
    val rr = r.coerceIn(0, 255)
    val gg = g.coerceIn(0, 255)
    val bb = b.coerceIn(0, 255)
    val t = LuaTable()
    t.set("R", LuaValue.valueOf(rr))
    t.set("G", LuaValue.valueOf(gg))
    t.set("B", LuaValue.valueOf(bb))
    t.set("ToHex", object : VarArgFunction() {
        override fun invoke(args: Varargs): LuaValue =
            LuaValue.valueOf(String.format("#%02x%02x%02x", rr, gg, bb))
    })
    val meta = LuaTable()
    meta.set("__tostring", object : VarArgFunction() {
        override fun invoke(args: Varargs): LuaValue =
            LuaValue.valueOf(String.format("Color3 #%02x%02x%02x", rr, gg, bb))
    })
    t.setmetatable(meta)
    return t
}

fun colorFromLua(v: LuaValue): IntArray {
    if (v.istable()) {
        return intArrayOf(
            v.get("R").optint(128),
            v.get("G").optint(128),
            v.get("B").optint(128)
        )
    }
    return intArrayOf(128, 128, 128)
}

fun grayOf(r: Int, g: Int, b: Int): Int {
    val lum = (0.299 * r + 0.587 * g + 0.114 * b).toInt().coerceIn(40, 225)
    return 0xFF000000.toInt() or (lum shl 16) or (lum shl 8) or lum
}
