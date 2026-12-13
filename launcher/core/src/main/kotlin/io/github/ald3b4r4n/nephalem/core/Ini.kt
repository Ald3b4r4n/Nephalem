package io.github.ald3b4r4n.nephalem.core

import java.io.File

/**
 * Leitor/gravador de INI que preserva a ordem, comentários e chaves desconhecidas.
 * Usado para editar o diablo.ini do motor sem perder nada que o jogo gravou.
 */
class IniFile private constructor(private val lines: MutableList<String>) {

    fun get(section: String, key: String): String? {
        var current = ""
        for (line in lines) {
            val t = line.trim()
            if (t.startsWith("[") && t.endsWith("]")) {
                current = t.substring(1, t.length - 1)
                continue
            }
            if (!current.equals(section, true)) continue
            val eq = t.indexOf('=')
            if (eq > 0 && t.substring(0, eq).trim().equals(key, true)) return t.substring(eq + 1).trim()
        }
        return null
    }

    fun getInt(section: String, key: String): Int? = get(section, key)?.toIntOrNull()
    fun getBool(section: String, key: String): Boolean? = get(section, key)?.let { it == "1" || it.equals("true", true) }

    fun set(section: String, key: String, value: String) {
        var current = ""
        var sectionEnd = -1
        for ((i, line) in lines.withIndex()) {
            val t = line.trim()
            if (t.startsWith("[") && t.endsWith("]")) {
                if (current.equals(section, true)) break
                current = t.substring(1, t.length - 1)
                if (current.equals(section, true)) sectionEnd = i + 1
                continue
            }
            if (!current.equals(section, true)) continue
            if (t.isNotEmpty()) sectionEnd = i + 1
            val eq = t.indexOf('=')
            if (eq > 0 && t.substring(0, eq).trim().equals(key, true)) {
                lines[i] = "$key=$value"
                return
            }
        }
        if (sectionEnd < 0) {
            if (lines.isNotEmpty() && lines.last().isNotBlank()) lines += ""
            lines += "[$section]"
            lines += "$key=$value"
        } else {
            lines.add(sectionEnd, "$key=$value")
        }
    }

    fun set(section: String, key: String, value: Int) = set(section, key, value.toString())
    fun set(section: String, key: String, value: Boolean) = set(section, key, if (value) "1" else "0")

    fun save(file: File) {
        file.parentFile?.mkdirs()
        file.writeText(lines.joinToString("\n", postfix = "\n"), Charsets.UTF_8)
    }

    override fun toString(): String = lines.joinToString("\n")

    companion object {
        fun parse(text: String) = IniFile(text.lines().dropLastWhile { it.isBlank() }.toMutableList())
        fun load(file: File) = if (file.isFile) parse(file.readText(Charsets.UTF_8)) else IniFile(mutableListOf())
    }
}
