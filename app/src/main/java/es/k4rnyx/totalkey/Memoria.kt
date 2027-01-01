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

    /** Cuántas veces se ha escrito cada palabra, venga detrás de lo que venga, y de qué formas (Ana, ana). */
    private class Uso(val plegada: String) {
        val formas = LinkedHashMap<String, Int>()
        val veces get() = formas.values.sum()
        val mejor get() = formas.maxBy { it.value }.key
    }
    private val usos = HashMap<String, Uso>()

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
        usos.getOrPut(palabra.lowercase(LENGUA)) { Uso(pliega(palabra)) }.formas.let { it[palabra] = (it[palabra] ?: 0) + 1 }
        fun mete(clave: String) = tras.getOrPut(clave) { Detras() }.let {
            it.veces[palabra] = (it.veces.remove(palabra) ?: 0) + 1
            it.total++
        }
        mete(p1)
        if (p2.isNotEmpty()) mete("$p2 $p1")
    }

    @Synchronized fun aprende(ctx: NgramContext, palabra: String) {
        val (p2, p1) = delante(ctx) ?: return
        if (palabra.length > 40 || '\t' in palabra || !palabra.any { it.isLetter() } || palabra.any { it.isWhitespace() || it == '@' }) return
        if (palabra.count { it.isDigit() } > 4) return // «A55», sí; un teléfono o una cuenta, no
        cuenta(p2, p1, palabra)
        cambios++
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

    /** Palabras que se han dejado escritas a pesar de la corrección: no se vuelven a cambiar. */
    private val mias = HashSet<String>()
    /** Lo último que se ha corregido solo y lo que había escrito el dedo. */
    private var corregida: Pair<String, String>? = null
    /** Se acaba de borrar su corrección: si se vuelve a escribir igual, es que se quería así. */
    private var dudosa: String? = null
    private val archivoMias = archivo?.let { File(it.path + ".mias") }

    /** Lo que se teclea mal siempre igual, por qué se cambia a mano y cuántas veces ya. */
    private val fallos = HashMap<String, Pair<String, Int>>()
    /** Lo que había escrito cuando se empezó a borrar. */
    private var borrada: String? = null
    /** Las que se han escrito enteras en mayúsculas las últimas veces. */
    private val mayusculas = HashMap<String, Int>()
    private val archivoFallos = archivo?.let { File(it.path + ".fallos") }
    private val archivoMayusculas = archivo?.let { File(it.path + ".mayusculas") }

    init {
        fun lee(f: File?, n: Int, mete: (List<String>) -> Unit) {
            if (f?.exists() == true) runCatching { f.forEachLine { l -> l.split('\t').takeIf { it.size == n }?.let(mete) } }
        }
        lee(archivoFallos, 3) { (t, p, n) -> fallos[t] = p to (n.toIntOrNull() ?: 1) }
        lee(archivoMayusculas, 2) { (p, n) -> mayusculas[p] = n.toIntOrNull() ?: 1 }
    }

    /** Por qué se cambió otras veces a mano lo que se acaba de teclear. */
    @Synchronized fun arreglo(tecleada: String): Pair<String, Int>? = fallos[tecleada.lowercase(LENGUA)]

    @Synchronized fun enMayusculas(palabra: String): String? =
        if ((mayusculas[palabra.lowercase(LENGUA)] ?: 0) > 0) palabra.uppercase(LENGUA) else null

    /** Se empieza a borrar una palabra a medias: si luego se acaba de otra manera, lo de ahora era un fallo. */
    @Synchronized fun empiezaABorrar(tecleada: String) {
        if (borrada == null && tecleada.length > 2) borrada = tecleada.lowercase(LENGUA)
    }

    /** Esta vez no era un fallo. Si lo ha sido muchas veces, se sigue corrigiendo; si no, se deja en paz para siempre. */
    private fun seQueriaAsi(t: String) {
        val f = fallos[t]
        if (f != null && f.second > 4) fallos[t] = f.first to f.second - 2
        else {
            fallos.remove(t)
            if (mias.add(t)) guardaMias()
        }
        if (f != null) guardaFallos()
    }
    /** Se acaba de deshacer su corrección: por ahora no se repite. */
    private var perdonada: String? = null

    private fun apuntaFallo(mal: String, bien: String, cuanto: Int) {
        if (mal.length < 2 || !mal.all { it.isLetter() } || mal == bien.lowercase(LENGUA) || bien.lowercase(LENGUA).startsWith(mal) || bien.any { it.isWhitespace() }) return
        if (fallos.size > 2000 && mal !in fallos) return
        fallos[mal] = bien to (if (fallos[mal]?.first == bien) fallos[mal]!!.second + cuanto else cuanto)
        if (mias.remove(mal)) guardaMias()
        guardaFallos()
    }

    private fun guardaFallos() {
        val copia = fallos.map { (t, p) -> t + "\t" + p.first + "\t" + p.second }
        archivoFallos?.let { f -> disco.execute { escribe(f, copia) } }
    }

    private fun apuntaMayusculas(puesta: String) {
        val p = puesta.lowercase(LENGUA)
        if (puesta.length > 1 && puesta != p && puesta.all { it.isUpperCase() }) mayusculas[p] = ((mayusculas[p] ?: 0) + 1).coerceAtMost(3)
        else if (p in mayusculas) { if (mayusculas[p]!! > 1) mayusculas[p] = mayusculas[p]!! - 1 else mayusculas.remove(p) }
        else return
        guardaMayusculas()
    }

    private fun guardaMayusculas() {
        val copia = mayusculas.map { it.key + "\t" + it.value }
        archivoMayusculas?.let { f -> disco.execute { escribe(f, copia) } }
    }

    init { archivoMias?.takeIf { it.exists() }?.let { f -> runCatching { mias.addAll(f.readLines().filter { it.isNotBlank() }) } } }

    @Synchronized fun respeta(palabra: String) = palabra.lowercase(LENGUA).let { it in mias || it == dudosa || it == perdonada }

    /** Al dar por acabada una palabra: lo que se tecleó y lo que se ha puesto.
     *  [aProposito]: se ha elegido lo tecleado en vez de la corrección. [elegida]: se ha tocado en la barra. */
    @Synchronized fun acabada(tecleada: String, puesta: String, aProposito: Boolean, aprender: Boolean, elegida: Boolean = false) {
        val t = tecleada.lowercase(LENGUA)
        val p = puesta.lowercase(LENGUA)
        if (aprender && tecleada == puesta && (aProposito || t == dudosa) && t.length > 1) {
            seQueriaAsi(t)
        }
        perdonada = null
        val b = borrada
        borrada = null
        if (aprender) {
            // de «Hola» al empezar la frase se aprende «hola»
            val bien = if (tecleada.firstOrNull()?.isUpperCase() == true) p else puesta
            if (elegida && t != p) apuntaFallo(t, bien, 2)
            if (b != null && b != p && b != t.takeIf { elegida } && seParecen(b, p)) apuntaFallo(b, bien, 1)
            apuntaMayusculas(puesta)
        }
        dudosa = null
        corregida = if (tecleada != puesta) t to p else null
    }

    private fun guardaMias() {
        val copia = mias.toList()
        archivoMias?.let { f -> disco.execute { escribe(f, copia) } }
    }

    /** Se ha borrado o deshecho lo que se acaba de poner: no era lo que se quería. */
    @Synchronized fun olvidaLoUltimo(palabra: String, deshecha: Boolean = false) {
        if (!deshecha && borrada == null) borrada = corregida?.takeIf { it.second == palabra.lowercase(LENGUA) }?.first ?: palabra.lowercase(LENGUA)
        corregida?.takeIf { it.second == palabra.lowercase(LENGUA) }?.let {
            corregida = null
            if (!deshecha) dudosa = it.first
            else { seQueriaAsi(it.first); perdonada = it.first }
        }
        val l = lineas.lastOrNull()?.takeIf { it.substringAfterLast('\t').equals(palabra, true) } ?: return
        lineas.removeLast()
        cambios++
        val (p2, p1, p) = l.split('\t')
        for (clave in listOfNotNull(p1, if (p2.isEmpty()) null else "$p2 $p1")) tras[clave]?.let { d ->
            val n = (d.veces[p] ?: return@let) - 1
            if (n > 0) d.veces[p] = n else d.veces.remove(p)
            d.total--
        }
        usos[p.lowercase(LENGUA)]?.let { u ->
            val n = (u.formas[p] ?: 0) - 1
            if (n > 0) u.formas[p] = n else u.formas.remove(p)
            if (u.formas.isEmpty()) usos.remove(p.lowercase(LENGUA))
        }
        val copia = lineas.toList()
        archivo?.let { f -> disco.execute { escribe(f, copia) } }
    }

    /** Quita una palabra y todo lo que la llevaba delante o detrás. */
    @Synchronized fun olvida(palabra: String) {
        val p = palabra.lowercase(LENGUA)
        cambios++
        dudosa = null
        if (mias.remove(p)) guardaMias()
        if (fallos.entries.removeAll { it.key == p || it.value.first.lowercase(LENGUA) == p }) guardaFallos()
        if (mayusculas.remove(p) != null) guardaMayusculas()
        val quedan = lineas.filter { l -> l.split('\t').none { it.lowercase(LENGUA) == p } }
        if (quedan.size == lineas.size) return
        lineas = ArrayDeque(quedan)
        tras.clear(); usos.clear()
        for (l in quedan) { val (a, b, c) = l.split('\t'); cuenta(a, b, c) }
        archivo?.let { f -> disco.execute { escribe(f, quedan) } }
    }

    @Synchronized fun borraTodo() {
        cambios++
        lineas.clear(); tras.clear(); usos.clear(); deMas = 0
        mias.clear(); dudosa = null; corregida = null
        fallos.clear(); mayusculas.clear(); borrada = null
        for (f in listOfNotNull(archivoMias, archivoFallos, archivoMayusculas)) disco.execute { f.delete() }
        archivo?.let { f -> disco.execute { f.delete() } }
    }

    /** Lo que se suele poner detrás de lo ya escrito, empezando por lo más probable. */
    @Synchronized fun previstas(ctx: NgramContext, empieza: String = ""): List<Prevista> {
        val (p2, p1) = delante(ctx) ?: return emptyList()
        val e = empieza.lowercase(LENGUA)
        // «Ana» y «ana» son la misma: cuentan juntas y se propone la forma más usada
        fun de(clave: String, dos: Boolean) = tras[clave]?.veces?.entries.orEmpty().reversed()
            .groupBy { it.key.lowercase(LENGUA) }.values.map { g -> java.util.AbstractMap.SimpleEntry(g.maxBy { it.value }.key, g.sumOf { it.value }) }
            .filter { e.isEmpty() || (it.key.length > e.length && it.key.lowercase(LENGUA).startsWith(e)) }
            .sortedByDescending { it.value }.map { Prevista(it.key, it.value, dos) }
        // con una sola palabra delante hace falta haberlo escrito más de una vez
        return ((if (p2.isEmpty()) emptyList() else de("$p2 $p1", true)) + de(p1, false).filter { it.veces >= 2 })
            .distinctBy { it.palabra.lowercase(LENGUA) }.take(8)
    }

    /** Como [Frases.Delante.rareza], según lo que se ha escrito otras veces. Nulo: nunca detrás de estas palabras. */
    @Synchronized fun rareza(ctx: NgramContext, palabra: String, soloAqui: Boolean = false): Int? {
        val min = palabra.lowercase(LENGUA)
        val formas = setOf(palabra, min, palabra.replaceFirstChar { it.uppercase(LENGUA) })
        // lo que se escribe a menudo es probable en cualquier sitio, aunque no haya venido nunca detrás de estas palabras
        val sola = usos[min]?.veces?.takeIf { it >= 3 && !soloAqui && min !in fallos }?.let { -12 * ln(it / (lineas.size + 1500.0)) / ln(2.0) }
        val (p2, p1) = delante(ctx) ?: return sola?.toInt()
        fun de(clave: String, duda: Double): Double? {
            val d = tras[clave] ?: return null
            val n = formas.sumOf { d.veces[it] ?: 0 }
            if (n == 0) return null
            return -12 * ln(n / (d.total + duda)) / ln(2.0)
        }
        val dos = if (p2.isEmpty()) null else de("$p2 $p1", 2.0)
        val una = de(p1, 6.0)
        return listOfNotNull(dos, una, sola).minOrNull()?.toInt()
    }

    /** La palabra de siempre que empieza por [empieza], si no hay otra que se le acerque. */
    @Synchronized fun habitual(ctx: NgramContext, empieza: String, vale: (String) -> Boolean = { true }): String? {
        val e = pliega(empieza)
        if ((usos[empieza.lowercase(LENGUA)]?.veces ?: 0) >= 2) return null // también se escribe así, tal cual
        previstas(ctx, empieza).firstOrNull { vale(it.palabra) }?.takeIf { it.dos && it.veces >= 2 }?.let { return it.palabra }
        var una: Uso? = null
        var n = 0; var otra = 0
        for ((p, u) in usos) if (u.plegada.length > e.length && u.plegada.startsWith(e) && p !in fallos && vale(p)) {
            val v = u.veces
            if (v > n) { otra = n; n = v; una = u } else if (v > otra) otra = v
        }
        // con dos letras hay que estar más seguro
        return if (if (e.length < 3) n >= 3 && n >= 2 * otra else n >= 2 && 2 * n >= 3 * otra) una!!.mejor else null
    }

    @Synchronized fun usada(palabra: String) = palabra.lowercase(LENGUA) in usos

    /** Ya se ha escrito así otras veces y se ha dejado, aunque no esté en el diccionario. */
    @Synchronized fun conocida(palabra: String) = palabra.lowercase(LENGUA).let { it !in fallos && (usos[it]?.veces ?: 0) >= 2 }

    /** «cuñiiiaaa»: cómo se ha alargado otras veces esa misma palabra, y cuántas. */
    @Synchronized fun alargada(escrito: String): Pair<String, Int>? {
        if (!Risas.alargada(escrito)) return null
        val e = Frases.sinDobles(escrito)
        return usos.entries.filter { (p, _) -> Risas.alargada(p) && Frases.sinDobles(p) == e }.maxByOrNull { it.value.veces }?.let { it.key to it.value.veces }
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
        /** Sube cada vez que se aprende o se olvida algo. */
        @JvmStatic @Volatile var cambios = 0
            private set

        private fun pliega(p: String) = String(CharArray(p.length) { i -> when (val c = p[i].lowercaseChar()) {
            'á' -> 'a'; 'é' -> 'e'; 'í' -> 'i'; 'ó' -> 'o'; 'ú', 'ü' -> 'u'; else -> c } })

        /** Si una puede ser la otra mal tecleada: pocas letras cambiadas, de más, de menos o en otro orden. */
        private fun seParecen(a: String, b: String): Boolean {
            val m = Array(a.length + 1) { i -> IntArray(b.length + 1) { j -> if (i == 0) j else if (j == 0) i else 0 } }
            for (i in 1..a.length) for (j in 1..b.length) {
                m[i][j] = minOf(m[i - 1][j] + 1, m[i][j - 1] + 1, m[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) m[i][j] = minOf(m[i][j], m[i - 2][j - 2] + 1)
            }
            return m[a.length][b.length] <= maxOf(1, minOf(a.length, b.length) / 3)
        }

        @JvmStatic @Synchronized fun de(ctx: Context): Memoria =
            una ?: Memoria(File(ctx.noBackupFilesDir, "memoria.tsv")).also { una = it }

        private val COPIA = Regex("aprendido/memoria\\.tsv(\\.mias|\\.fallos|\\.mayusculas)?")
        fun esDeLaCopia(entrada: String) = COPIA.matches(entrada)

        /** Lo aprendido, para la copia de seguridad: nombre dentro de la copia y archivo. */
        fun paraLaCopia(ctx: Context): List<Pair<String, File>> {
            espera() // lo que aún se estuviera apuntando
            return ctx.noBackupFilesDir.listFiles().orEmpty().map { "aprendido/" + it.name to it }.filter { esDeLaCopia(it.first) }
        }

        /** Cambia lo aprendido por lo de una copia, que viene entera en [carpeta]. */
        @Synchronized fun restaura(ctx: Context, carpeta: File) {
            disco.submit {
                paraBorrar(ctx).forEach { it.delete() }
                carpeta.listFiles()?.forEach { it.copyTo(File(ctx.noBackupFilesDir, it.name), true) }
            }.get()
            una = null
            cambios++
        }
        private fun paraBorrar(ctx: Context) = ctx.noBackupFilesDir.listFiles().orEmpty().filter { esDeLaCopia("aprendido/" + it.name) }

        /** Para las pruebas: espera a que esté en el disco. */
        fun espera() { disco.submit {}.get() }
    }
}
