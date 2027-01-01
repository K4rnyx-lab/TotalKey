// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import android.content.Context
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.common.ComposedData
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.utils.Log
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.Locale
import java.util.PriorityQueue

/**
 * Qué palabras van juntas. El motor de HeliBoard elige por el parecido de las letras y por lo corriente que es cada palabra;
 * esto añade las dos palabras de delante: «que» o «qué», «está» o «esta», y qué suele venir después.
 *
 * El archivo (lo hace herramientas/frases/empaqueta.cpp) lleva palabras, parejas y tríos con su probabilidad en
 * doceavos de bit, y lo que se pierde al pasar de trío a pareja y de pareja a palabra suelta.
 */
class Frases(private val b: ByteBuffer) {
    private val voc: Int
    private val textoEn: Int; private val texto: Int
    private val uni: Int; private val pasa1: Int
    private val desde: Int; private val pareja: Int; private val pPareja: Int; private val pasa2: Int
    private val cuantos: Int; private val bloque: Int; private val trio: Int; private val pTrio: Int
    private val corrientes: IntArray

    init {
        b.order(ByteOrder.LITTLE_ENDIAN)
        require(b.getInt(0) == 0x31434B54) { "no es un archivo de frases" }
        voc = b.getInt(4)
        val bi = b.getInt(8)
        val tri = b.getInt(12)
        val largo = b.getInt(16)
        fun al(x: Int) = (x + 3) and 3.inv()
        textoEn = 20
        texto = textoEn + 4 * (voc + 1)
        uni = al(texto + largo)
        pasa1 = al(uni + voc)
        desde = al(pasa1 + voc)
        pareja = desde + 4 * (voc + 1)
        pPareja = al(pareja + 3 * bi)
        pasa2 = al(pPareja + bi)
        cuantos = al(pasa2 + bi)
        bloque = al(cuantos + bi)
        trio = bloque + 4 * ((bi + 31) / 32)
        pTrio = al(trio + 3 * tri)
        // las más corrientes, por si detrás de una palabra no se sabe nada
        val porUso = PriorityQueue<Int>(65, compareByDescending { u8(uni + it) })
        for (i in 2 until voc) if (u8(uni + i) < 120) { porUso.add(i); if (porUso.size > 60) porUso.poll() }
        corrientes = porUso.toIntArray()
    }

    private fun u8(p: Int) = b.get(p).toInt() and 255
    private fun u24(p: Int) = u8(p) or (u8(p + 1) shl 8) or (u8(p + 2) shl 16)

    /** El número de una palabra en minúsculas; [NADA] si no está. */
    fun numero(palabra: String): Int {
        val w = palabra.toByteArray()
        var lo = 2
        var hi = voc - 1
        while (lo <= hi) {
            val m = (lo + hi) ushr 1
            val c = compara(m, w)
            if (c == 0) return m
            if (c < 0) lo = m + 1 else hi = m - 1
        }
        return NADA
    }

    private fun compara(i: Int, w: ByteArray): Int {
        var p = texto + b.getInt(textoEn + 4 * i)
        val fin = texto + b.getInt(textoEn + 4 * i + 4)
        for (x in w) {
            val c = if (p < fin) u8(p) else TAB
            if (c == TAB) return -1
            val d = c - (x.toInt() and 255)
            if (d != 0) return d
            p++
        }
        return if (p < fin && u8(p) != TAB) 1 else 0
    }

    val cuantas get() = voc

    fun minuscula(i: Int): String {
        val p = b.getInt(textoEn + 4 * i)
        val s = ByteArray(b.getInt(textoEn + 4 * i + 4) - p) { b.get(texto + p + it) }
        return String(s).substringBefore('\t')
    }

    /** Se prepara aparte, que tarda; mientras tanto se corrige sin él. */
    @Volatile var dedos: Dedos? = null
        private set
    fun preparaDedos(): Dedos = synchronized(this) { dedos ?: Dedos(this).also { dedos = it } }

    /** Cómo se escribe: «Zaragoza», «PDF». */
    fun escrita(i: Int): String {
        val p = b.getInt(textoEn + 4 * i)
        val s = ByteArray(b.getInt(textoEn + 4 * i + 4) - p) { b.get(texto + p + it) }
        return String(s).substringAfter('\t')
    }

    private fun busca(tabla: Int, desde: Int, hasta: Int, x: Int): Int {
        var lo = desde
        var hi = hasta - 1
        while (lo <= hi) {
            val m = (lo + hi) ushr 1
            val c = u24(tabla + 3 * m)
            if (c == x) return m
            if (c < x) lo = m + 1 else hi = m - 1
        }
        return -1
    }

    private fun primerTrio(k: Int): Int {
        var n = b.getInt(bloque + 4 * (k / 32))
        for (i in k / 32 * 32 until k) n += u8(cuantos + i)
        return n
    }

    /** Las dos palabras de delante, ya buscadas. */
    inner class Delante(private val p2: Int, private val p1: Int) {
        private val ini = b.getInt(desde + 4 * p1)
        private val fin = b.getInt(desde + 4 * p1 + 4)
        private val par = if (p2 == NADA || p1 == NADA) -1
            else busca(pareja, b.getInt(desde + 4 * p2), b.getInt(desde + 4 * p2 + 4), p1)
        private val t0 = if (par < 0) 0 else primerTrio(par)
        private val t1 = if (par < 0) 0 else t0 + u8(cuantos + par)
        private val pasaA2 = if (par < 0) 0 else u8(pasa2 + par)
        private val pasaA1 = if (p1 == NADA) 0 else u8(pasa1 + p1)

        fun siguiente(x: Int) = Delante(p1, x)

        /** Lo raro que es que venga la palabra [x], en doceavos de bit: 0 segurísimo, 250 rarísimo. */
        fun rareza(x: Int): Int {
            if (t1 > t0) busca(trio, t0, t1, x).let { if (it >= 0) return u8(pTrio + it) }
            if (p1 != NADA) busca(pareja, ini, fin, x).let { if (it >= 0) return pasaA2 + u8(pPareja + it) }
            return pasaA2 + pasaA1 + u8(uni + x)
        }

        /** Las [n] que más suelen venir, con su rareza. */
        fun probables(n: Int): List<Pair<Int, Int>> {
            val mejores = PriorityQueue<Long>(n + 1, compareByDescending { it }) // rareza por delante y palabra por detrás
            val vistas = HashSet<Int>()
            fun mete(x: Int, r: Int) {
                if (mejores.size == n && r >= (mejores.peek()!! shr 32).toInt()) return
                if (!vistas.add(x)) return
                mejores.add(r.toLong() shl 32 or x.toLong())
                if (mejores.size > n) mejores.poll()
            }
            for (i in t0 until t1) mete(u24(trio + 3 * i), u8(pTrio + i))
            if (p1 != NADA) for (i in ini until fin) {
                val r = pasaA2 + u8(pPareja + i)
                if (mejores.size < n || r < (mejores.peek()!! shr 32).toInt()) mete(u24(pareja + 3 * i), r)
            }
            for (x in corrientes) mete(x, pasaA2 + pasaA1 + u8(uni + x))
            return mejores.sorted().map { (it and 0xffffffffL).toInt() to (it shr 32).toInt() }
        }
    }

    fun delante(ctx: NgramContext): Delante {
        fun n(i: Int) = when {
            i > ctx.prevWordCount -> NADA
            ctx.isNthPrevWordBeginningOfSentence(i) -> PRINCIPIO
            else -> ctx.getNthPrevWord(i)?.let { numero(it.toString().lowercase(LENGUA).trim { c -> !c.isLetter() }) } ?: NADA
        }
        val p1 = n(1)
        return Delante(if (p1 == PRINCIPIO || p1 == NADA) NADA else n(2), p1)
    }

    fun suelta(x: Int) = u8(uni + x)

    private fun risas(escrito: String, dic: Dictionary, lista: MutableList<SuggestedWordInfo>) = Risas.de(escrito)?.let { risa ->
        for ((r, puntos) in listOf(risa to 1_900_000, risa + risa.take(2) to 990_000))
            lista.add(SuggestedWordInfo(r, "", puntos, SuggestedWordInfo.KIND_WHITELIST or
                SuggestedWordInfo.KIND_FLAG_APPROPRIATE_FOR_AUTO_CORRECTION, dic, SuggestedWordInfo.NOT_AN_INDEX,
                SuggestedWordInfo.NOT_A_CONFIDENCE))
    }

    /** Las siglas y las palabras alargadas como uno las suele alargar. */
    private fun propias(escrito: String, ctx: NgramContext, dic: Dictionary, lista: MutableList<SuggestedWordInfo>, memoria: Memoria?, prohibida: (String) -> Boolean) {
        if (escrito.drop(1).any { it.isUpperCase() }) return
        val respeta = memoria?.respeta(escrito) == true
        fun pon(p: String, cambia: Boolean) {
            lista.removeAll { it.mWord == p }
            val puntos = lista.map { it.mScore }.sortedDescending()
            // las que se cambian solas, primero; las que solo se ofrecen, detrás de las dos primeras
            if (cambia) lista.add(SuggestedWordInfo(p, "", 1_950_000, SuggestedWordInfo.KIND_WHITELIST or
                SuggestedWordInfo.KIND_FLAG_APPROPRIATE_FOR_AUTO_CORRECTION, dic, SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE))
            else lista.add(SuggestedWordInfo(p, "", if (puntos.size > 1) puntos[1] - 1 else (puntos.lastOrNull() ?: 1000) - 1,
                SuggestedWordInfo.KIND_CORRECTION, dic, SuggestedWordInfo.NOT_AN_INDEX, Dedos.NO_CAMBIA))
        }
        val sigla = escrito.uppercase(LENGUA)
        val sola = Siglas.sola(sigla) ?: if (sigla.length > 2 && Siglas.jerga(sigla)) false else null
        // «gui»: si uno suele escribir otra palabra que empieza así y nunca la sigla, gana la suya
        val deOtra = sola == true && memoria != null && !memoria.usada(escrito) && memoria.habitual(ctx, escrito) { escrito.length > 2 } != null
        if (sola != null && !prohibida(sigla)) pon(sigla, sola && !respeta && !deOtra)
        memoria?.alargada(escrito)?.let { (p, veces) ->
            val mia = if (escrito[0].isUpperCase()) p.replaceFirstChar { it.uppercase(LENGUA) } else p
            // con dos veces ya es la de siempre; con una, se ofrece
            if (mia != escrito && !prohibida(p)) pon(mia, veces >= 2 && !respeta)
        }
    }

    /** Con el sitio de cada toque, si se puede; si no, solo con las letras. */
    fun mejora(d: ComposedData, k: Keyboard, ctx: NgramContext, dic: Dictionary?, lista: MutableList<SuggestedWordInfo>, memoria: Memoria?, prohibida: (String) -> Boolean) {
        if (d.mTypedWord.isEmpty() || dic == null || dedos?.mejora(d, k, ctx, dic, lista, memoria, prohibida) != true)
            mejora(d.mTypedWord, ctx, dic, lista, memoria)
        else risas(d.mTypedWord, dic, lista)
        if (dic != null && d.mTypedWord.isNotEmpty()) propias(d.mTypedWord, ctx, dic, lista, memoria, prohibida)
    }

    /** Reordena lo que propone el motor según las palabras de delante; sin nada escrito, propone la siguiente. */
    fun mejora(escrito: String, ctx: NgramContext, dic: Dictionary?, lista: MutableList<SuggestedWordInfo>, memoria: Memoria? = null) {
        val d = delante(ctx)
        if (escrito.isEmpty()) {
            if (dic == null) return
            // lo que uno ya ha escrito aquí otras veces va por delante de lo que suele escribir la gente
            memoria?.previstas(ctx)?.forEachIndexed { i, m ->
                val sitio = when { m.dos && m.veces >= 2 -> 600; m.dos -> 300; m.veces >= 3 -> 280; else -> 270 }
                if (!malsonante(m.palabra)) lista.add(SuggestedWordInfo(m.palabra, "", sitio - i, SuggestedWordInfo.KIND_PREDICTION, dic,
                    SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE))
            }
            for ((x, r) in d.probables(12)) if (!malsonante(escrita(x))) lista.add(SuggestedWordInfo(escrita(x), "", (255 - r * 8 / 12).coerceAtLeast(1),
                SuggestedWordInfo.KIND_PREDICTION, dic, SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE))
            return
        }
        if (dic != null) risas(escrito, dic, lista)
        val reparto = 1.1214f + .1f * escrito.codePointCount(0, escrito.length)
        val sinRepetir = sinDobles(escrito)
        val hayDobles = sinRepetir.length < escrito.length
        for (i in lista.indices) {
            val s = lista[i]
            if (s.mScore == Int.MAX_VALUE || s.isKindOf(SuggestedWordInfo.KIND_WHITELIST)) continue
            var antes = 0
            var ahora = 0
            var aqui = d
            for (p in s.mWord.split(' ')) {
                val x = numero(p.lowercase(LENGUA))
                val mia = if (' ' in s.mWord) null else memoria?.rareza(ctx, p)
                if (x == NADA) {
                    if (mia == null) { antes = 0; ahora = 0 } else { antes = DESCONOCIDA; ahora = minOf(DESCONOCIDA, mia) }
                    break
                }
                antes += suelta(x)
                ahora += aqui.rareza(x).let { if (mia == null) it else minOf(it, mia) }
                aqui = aqui.siguiente(x)
            }
            // «ttodos», «parraa»: una tecla que ha entrado dos veces es de las erratas más corrientes
            val doble = if (hayDobles && !s.isExactMatch && s.mWord.length < escrito.length && sinDobles(s.mWord) == sinRepetir) POR_DOBLE else 0
            if (antes == ahora && doble == 0) continue
            val puntos = (s.mScore + doble + peso * POR_BIT * (antes - ahora) / 12 / reparto).toLong().coerceIn(-2_000_000_000L, 2_000_000_000L).toInt()
            lista[i] = SuggestedWordInfo(s.mWord, s.mPrevWordsContext, puntos, s.mKindAndFlags, s.mSourceDict,
                s.mIndexOfTouchPointOfSecondWord, s.mAutoCommitFirstWordConfidence)
        }
        // lo empezado que ya se escribió otra vez detrás de estas palabras
        if (dic != null) memoria?.previstas(ctx, escrito)?.take(2)?.forEach { m ->
            if (!malsonante(m.palabra) && lista.none { it.mWord.equals(m.palabra, true) })
                lista.add(SuggestedWordInfo(m.palabra, "", 500_000 + 50_000 * m.veces.coerceAtMost(6), SuggestedWordInfo.KIND_COMPLETION, dic,
                    SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE))
        }
        // «mad» existe, como nombre (Mad), pero casi siempre es «más»: que no gane solo por tener las mismas letras
        val mejor = lista.filter { !it.isExactMatch && it.isAppropriateForAutoCorrection && !malsonante(it.mWord) && cerca(escrito, it.mWord) }
            .maxOfOrNull { it.mScore } ?: return
        for (i in lista.indices) {
            val s = lista[i]
            if (s.isExactMatch && s.mWord != escrito && s.mWord.equals(escrito, true) && mejor > s.mScore - EXACTA + margenOtra)
                lista[i] = SuggestedWordInfo(s.mWord, s.mPrevWordsContext, s.mScore - EXACTA, s.mKindAndFlags, s.mSourceDict,
                    s.mIndexOfTouchPointOfSecondWord, s.mAutoCommitFirstWordConfidence)
        }
    }

    companion object {
        const val NADA = 0
        const val PRINCIPIO = 1
        private const val TAB = 9
        /** Rareza de una palabra que no está en el archivo. */
        private const val DESCONOCIDA = 210
        private val LENGUA = Locale.forLanguageTag("es")

        /** Lo que baja la puntuación del motor por cada bit de rareza, antes de repartirlo por el largo de lo escrito. */
        private const val POR_BIT = 1.1214f * 8 / 255 * 1_000_000
        private const val POR_DOBLE = 250_000

        internal fun sinDobles(p: String) = buildString {
            for (c in p) sinTilde(c.lowercaseChar()).let { if (isEmpty() || last() != it) append(it) }
        }

        /** Lo que suma el motor a una palabra escrita letra por letra, tilde aparte. */
        private const val EXACTA = 1_100_000
        @JvmField var peso = 1.1f
        @JvmField var margenTilde = 15_000
        @JvmField var margenOtra = 100_000

        @JvmField var encaja = 380_000
        @JvmField var rebaja = .26f

        /** Sabiendo las palabras de delante se puede corregir con menos parecido que sin saberlas. */
        @JvmStatic fun umbral(lengua: Locale, deSerie: Float) = if (cargado != null && lengua.language == "es") deSerie - rebaja else deSerie

        private val FEAS = Regex("(pendej|put[ao]|polla|coñ(o|az)|foll(a[rdn]|ó|ando)|jod|mierd|cabr[oó]n|gilipoll|maric|zorr|verg[ao]|cojon|chocho|subnormal|picha|cul[oa]|cag[ao])\\p{L}*")

        /** Se puede escribir, pero ni se pone en lugar de otra palabra ni se propone sin que se haya empezado. */
        fun malsonante(p: String) = p.lowercase(LENGUA).split(' ').any { FEAS.matches(it) }

        private fun sinTilde(c: Char) = when (c) { 'á' -> 'a'; 'é' -> 'e'; 'í' -> 'i'; 'ó' -> 'o'; 'ú', 'ü' -> 'u'; else -> c }

        /** Las letras que hay debajo de cada número: del 0 al 9. */
        private val DEBAJO = listOf("op", "q", "qw", "we", "er", "rt", "ty", "yu", "ui", "io")

        /** «suger3ncia»: el dedo ha dado en un número al ir a la letra de debajo. No lo es «a55», «mp3» ni «10h». */
        @JvmStatic fun numeroColado(lengua: Locale, escrito: String, palabra: String?): Boolean {
            if (cargado == null || lengua.language != "es" || palabra == null || palabra.any { it.isDigit() }) return false
            val numeros = escrito.count { it.isDigit() }
            if (numeros > 2 || escrito.length < 3 * numeros || !escrito.first().isLetter() || !escrito.last().isLetter()) return false
            var posibles = listOf("")
            for (c in escrito) posibles = if (c in '0'..'9') posibles.flatMap { p -> DEBAJO[c - '0'].map { p + it } } else posibles.map { it + c }
            return posibles.any { distancia(it, palabra) <= escrito.length / 5 }
        }

        /** Si lo escrito puede ser una errata de [palabra] y no solo su comienzo u otra palabra que no se conoce. */
        fun cerca(escrito: String, palabra: String) = distancia(escrito, palabra) <= 1 + escrito.length / 5

        private fun distancia(escrito: String, palabra: String): Int {
            val a = escrito.lowercase(LENGUA).map(::sinTilde)
            val b = palabra.lowercase(LENGUA).filter { it != ' ' }.map(::sinTilde)
            // distancia de edición con letras cambiadas de sitio
            var antes2 = IntArray(b.size + 1)
            var antes = IntArray(b.size + 1) { it }
            for (i in 1..a.size) {
                val fila = IntArray(b.size + 1)
                fila[0] = i
                for (j in 1..b.size) {
                    var v = minOf(antes[j] + 1, fila[j - 1] + 1, antes[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
                    if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) v = minOf(v, antes2[j - 2] + 1)
                    fila[j] = v
                }
                antes2 = antes
                antes = fila
            }
            return antes[b.size]
        }

        /** «holaaa»: con una letra tres veces o más, y sin repetirla es una palabra. «cooor» no lo es. */
        private fun aposta(texto: String) = Risas.alargada(texto) && cargado!!.numero(sinDobles(texto)) != NADA

        /** Si una palabra que existe ha de cambiarse por la primera propuesta. Nulo: no hay frases y decide HeliBoard. */
        @JvmStatic fun cambia(lengua: Locale, texto: String, escrita: SuggestedWordInfo?, propuesta: SuggestedWordInfo?): Boolean? {
            if (cargado == null || lengua.language != "es") return null
            if (Siglas.jerga(texto)) return false
            if (texto.isNotEmpty() && propuesta?.isKindOf(SuggestedWordInfo.KIND_WHITELIST) == true && Risas.alargada(texto) && Risas.de(texto) == null) return true
            if (texto.isEmpty() || aposta(texto) || Risas.de(texto) == texto.lowercase()) return false
            if (propuesta == null) return false
            if (propuesta.isKindOf(SuggestedWordInfo.KIND_WHITELIST)) return true
            if (propuesta.mAutoCommitFirstWordConfidence == Dedos.CAMBIA) return true
            if (propuesta.mAutoCommitFirstWordConfidence == Dedos.NO_CAMBIA) return false
            if (!propuesta.isExactMatch && (malsonante(propuesta.mWord) || !cerca(texto, propuesta.mWord))) return false
            if (escrita == null || escrita.mSourceDict.mDictType == Dictionary.TYPE_USER_TYPED)
                // no existe: si lo propuesto encaja bien con lo de delante basta; si no, decide el parecido
                return if (propuesta.isAppropriateForAutoCorrection && propuesta.mScore > encaja) true else null
            return if (propuesta.isExactMatch) propuesta.mScore - escrita.mScore > margenTilde
                else propuesta.isAppropriateForAutoCorrection && propuesta.mScore - (escrita.mScore - EXACTA) > margenOtra
        }

        /** Para las pruebas: usar este archivo. */
        fun pon(f: java.io.File) {
            cargado = Frases(FileInputStream(f).use { it.channel.map(FileChannel.MapMode.READ_ONLY, 0, f.length()) })
        }

        @Volatile private var cargado: Frases? = null
        @Volatile private var fallo = false

        fun para(lengua: Locale, context: Context): Frases? {
            if (lengua.language != "es" || fallo) return null
            cargado?.let { return it }
            synchronized(this) {
                cargado?.let { return it }
                try {
                    Siglas.carga(context)
                    val f = context.assets.openFd("frases/es.frases")
                    // sin comprimir en el APK: Android lo lee del disco según haga falta y no ocupa memoria
                    val m = FileInputStream(f.fileDescriptor).use { it.channel.map(FileChannel.MapMode.READ_ONLY, f.startOffset, f.length) }
                    f.close()
                    cargado = Frases(m).also { Thread({ it.preparaDedos() }, "dedos").apply { priority = Thread.MIN_PRIORITY }.start() }
                } catch (e: Exception) {
                    Log.e("Frases", "no se pueden cargar las frases", e)
                    fallo = true
                }
                return cargado
            }
        }
    }
}
