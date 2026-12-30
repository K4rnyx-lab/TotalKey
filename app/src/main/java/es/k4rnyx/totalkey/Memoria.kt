// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import android.content.Context
import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.utils.Log
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.ln

/**
 * Lo que uno suele escribir: qué palabra ha puesto detrás de cuáles. Se queda en un archivo privado del teléfono, sin copia
 * en la nube, y solo se apunta donde el teclado ya puede aprender (ni en contraseñas ni en el modo incógnito).
 */
class Memoria(private val archivo: File?) {
    /** Las palabras que han venido detrás y cuántas veces; la última, al final. */
    private class Detras {
        val veces = LinkedHashMap<String, Int>()
        var total = 0
    }

    class Prevista(val palabra: String, val veces: Int, val dos: Boolean)

    private val tras = HashMap<String, Detras>()
    private var lineas = ArrayDeque<String>()
    private var deMas = 0

    init {
        if (archivo?.exists() == true) try {
            val todas = archivo.readLines().filter { it.count { c -> c == '\t' } == 2 }
            deMas = (todas.size - MAXIMO).coerceAtLeast(0)
            for (l in todas.takeLast(MAXIMO)) { val (a, b, c) = l.split('\t'); cuenta(a, b, c); lineas.add(l) }
        } catch (e: Exception) { Log.e("Memoria", "no se puede leer", e) }
    }

    private fun cuenta(p2: String, p1: String, palabra: String) {
        fun mete(clave: String) = tras.getOrPut(clave) { Detras() }.let {
            it.veces[palabra] = (it.veces.remove(palabra) ?: 0) + 1
            it.total++
        }
        mete(p1)
        if (p2.isNotEmpty()) mete("$p2 $p1")
    }

    @Synchronized fun aprende(ctx: NgramContext, palabra: String) {
        val (p2, p1) = delante(ctx) ?: return
        if (palabra.length > 40 || !palabra.any { it.isLetter() } || palabra.any { it.isWhitespace() || it.isDigit() || it == '@' }) return
        cuenta(p2, p1, palabra)
        val l = "$p2\t$p1\t$palabra"
        lineas.add(l)
        if (lineas.size > MAXIMO) lineas.removeFirst() // las cuentas se rehacen al volver a arrancar
        val f = archivo ?: return
        if (++deMas > MAXIMO) { deMas = 0; val copia = lineas.toList(); disco.execute { escribe(f, copia) } }
        else disco.execute { runCatching { f.appendText(l + "\n") } }
    }

    private fun escribe(f: File, l: List<String>) = runCatching {
        val nuevo = File(f.path + ".tmp")
        nuevo.writeText(l.joinToString("") { it + "\n" })
        nuevo.renameTo(f)
    }

    /** Se ha deshecho una corrección: lo que se acaba de apuntar no se quería. */
    @Synchronized fun olvidaLoUltimo(palabra: String) {
        val l = lineas.lastOrNull()?.takeIf { it.substringAfterLast('\t').equals(palabra, true) } ?: return
        lineas.removeLast()
        val (p2, p1, p) = l.split('\t')
        for (clave in listOfNotNull(p1, if (p2.isEmpty()) null else "$p2 $p1")) tras[clave]?.let { d ->
            val n = (d.veces[p] ?: return@let) - 1
            if (n > 0) d.veces[p] = n else d.veces.remove(p)
            d.total--
        }
        val copia = lineas.toList()
        archivo?.let { f -> disco.execute { escribe(f, copia) } }
    }

    /** Quita una palabra y todo lo que la llevaba delante o detrás. */
    @Synchronized fun olvida(palabra: String) {
        val p = palabra.lowercase(LENGUA)
        val quedan = lineas.filter { l -> l.split('\t').none { it.lowercase(LENGUA) == p } }
        if (quedan.size == lineas.size) return
        lineas = ArrayDeque(quedan)
        tras.clear()
        for (l in quedan) { val (a, b, c) = l.split('\t'); cuenta(a, b, c) }
        archivo?.let { f -> disco.execute { escribe(f, quedan) } }
    }

    @Synchronized fun borraTodo() {
        lineas.clear(); tras.clear(); deMas = 0
        archivo?.let { f -> disco.execute { f.delete() } }
    }

    /** Lo que se suele poner detrás de lo ya escrito, empezando por lo más probable. */
    @Synchronized fun previstas(ctx: NgramContext, empieza: String = ""): List<Prevista> {
        val (p2, p1) = delante(ctx) ?: return emptyList()
        val e = empieza.lowercase(LENGUA)
        fun de(clave: String, dos: Boolean) = tras[clave]?.veces?.entries.orEmpty().reversed()
            .filter { e.isEmpty() || (it.key.length > e.length && it.key.lowercase(LENGUA).startsWith(e)) }
            .sortedByDescending { it.value }.map { Prevista(it.key, it.value, dos) }
        // con una sola palabra delante hace falta haberlo escrito más de una vez
        return ((if (p2.isEmpty()) emptyList() else de("$p2 $p1", true)) + de(p1, false).filter { it.veces >= 2 })
            .distinctBy { it.palabra.lowercase(LENGUA) }.take(8)
    }

    /** Como [Frases.Delante.rareza], según lo que se ha escrito otras veces. Nulo: nunca detrás de estas palabras. */
    @Synchronized fun rareza(ctx: NgramContext, palabra: String): Int? {
        val (p2, p1) = delante(ctx) ?: return null
        fun de(clave: String, duda: Double): Double? {
            val d = tras[clave] ?: return null
            val n = d.veces[palabra] ?: d.veces[palabra.lowercase(LENGUA)] ?: return null
            return -12 * ln(n / (d.total + duda)) / ln(2.0)
        }
        val dos = if (p2.isEmpty()) null else de("$p2 $p1", 2.0)
        val una = de(p1, 6.0)
        return listOfNotNull(dos, una).minOrNull()?.toInt()
    }

    private fun delante(ctx: NgramContext): Pair<String, String>? {
        fun n(i: Int): String? = when {
            i > ctx.prevWordCount -> null
            ctx.isNthPrevWordBeginningOfSentence(i) -> INICIO
            else -> ctx.getNthPrevWord(i)?.toString()?.lowercase(LENGUA)?.trim { !it.isLetterOrDigit() }?.takeIf { it.isNotEmpty() && '\t' !in it && ' ' !in it }
        }
        val p1 = n(1) ?: return null
        return (if (p1 == INICIO) "" else n(2).orEmpty()) to p1
    }

    companion object {
        private const val MAXIMO = 20_000
        private const val INICIO = "<"
        private val LENGUA = Locale.forLanguageTag("es")
        private val disco = Executors.newSingleThreadExecutor()
        private var una: Memoria? = null

        @JvmStatic @Synchronized fun de(ctx: Context): Memoria =
            una ?: Memoria(File(ctx.noBackupFilesDir, "memoria.tsv")).also { una = it }

        /** Para las pruebas: espera a que esté en el disco. */
        fun espera() { disco.submit {}.get() }
    }
}
