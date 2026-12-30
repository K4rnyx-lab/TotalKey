// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

/** Lo que se escribe en un chat y no está en ningún diccionario: risas de cualquier largo y palabras alargadas. */
object Risas {
    private const val VOCALES = "aeiou"

    /** «jajsjaja» → «jajajaja». Nulo si no es una risa. */
    @JvmStatic fun de(escrito: String): String? {
        val t = escrito.lowercase()
        if (t.length == 3 && t[0] == 'j' && t[2] == 'j' && t[1] in VOCALES) return "j${t[1]}".repeat(3) // «jaj»: todavía a medias
        if (t.length < 4 || t.any { !it.isLetter() }) return null
        val jotas = t.count { it == 'j' }
        val vocal = VOCALES.maxByOrNull { v -> t.count { it == v } }!!
        val vocales = t.count { it == vocal }
        if (jotas < 2 || vocales < 2 || jotas + vocales < t.length - t.length / (if (t.length < 8) 6 else 4)) return null
        // «jajaja» va alternando: en una palabra normal con dos jotas no pasa
        val alternan = t.zipWithNext().count { (a, b) -> (a == 'j') != (b == 'j') }
        if (alternan < (t.length - 1) * 2 / 3) return null
        return "j$vocal".repeat((t.length + 1) / 2)
    }

    /** «holaaa», «siiii», «nooo»: se ha escrito aposta. */
    @JvmStatic fun alargada(escrito: String): Boolean {
        val t = escrito.lowercase()
        return (2 until t.length).any { t[it].isLetter() && t[it] == t[it - 1] && t[it] == t[it - 2] }
    }
}
