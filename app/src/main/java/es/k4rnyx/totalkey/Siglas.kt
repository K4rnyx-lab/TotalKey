// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import android.content.Context
import helium314.keyboard.latin.utils.Log

/**
 * Siglas que se escriben en minúsculas y salen en mayúsculas. El archivo (lo hace herramientas/siglas/haz.py) lleva una por línea;
 * con «?» delante, las que también son una palabra corriente («ave», «once»): se ofrecen, pero no se cambian solas;
 * con «=», las de la jerga («npi»), que se dejan como se escriban, en mayúsculas o en minúsculas.
 */
object Siglas {
    private var todas: Map<String, Boolean> = emptyMap()
    private var jerga: Set<String> = emptySet()

    fun jerga(p: String) = p.uppercase() in jerga

    /** Cierto: se cambia sola. Falso: solo se ofrece. Nulo: no es una sigla. */
    fun sola(p: String): Boolean? = todas[p]

    fun pon(lineas: Sequence<String>) {
        val (j, s) = lineas.filter { it.isNotBlank() }.partition { it.startsWith("=") }
        jerga = j.map { it.drop(1) }.toSet()
        todas = s.associate { it.removePrefix("?") to !it.startsWith("?") }
    }

    fun carga(ctx: Context) = try {
        ctx.assets.open("frases/siglas.txt").bufferedReader().useLines { pon(it) }
    } catch (e: Exception) { Log.e("Siglas", "no se pueden cargar", e) }
}
