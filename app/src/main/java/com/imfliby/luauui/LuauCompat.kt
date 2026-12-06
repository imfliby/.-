package com.imfliby.luauui

object LuauCompat {

    fun luauToLua(src: String): String {
        val sb = StringBuilder(src.length + 64)
        for (line in src.lineSequence()) {
            sb.append(transform(line)).append('\n')
        }
        return sb.toString()
    }

    private fun transform(line: String): String {
        val trimmed = line.trimStart()
        if (trimmed.isEmpty() || trimmed.startsWith("--")) return line
        val m = Regex(
            """^(\s*)([A-Za-z_][A-Za-z0-9_.\[\]"']*)\s*(\.\.=|\+=|-=|\*=|/=|%=|\^=)\s*(.+)$"""
        ).find(line) ?: return line
        val indent = m.groupValues[1]
        val target = m.groupValues[2]
        val op = m.groupValues[3].dropLast(1)
        val rhs = m.groupValues[4]
        if (rhs.trimStart().startsWith("=")) return line
        return "$indent$target = $target $op $rhs"
    }
}
