// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo
import helium314.keyboard.latin.common.ComposedData
import helium314.keyboard.latin.dictionary.Dictionary
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Averigua la palabra por el sitio en que han caído los dedos y no solo por las letras que han salido: una tecla vecina
 * cuesta poco, dos letras cambiadas de orden, una de más o una de menos cuestan algo más, y a eso se le suma lo raro que
 * es que la palabra venga detrás de las de delante. Todo se mide en bits, así que se puede comparar.
 */
class Dedos(private val f: Frases) {
    // --- el árbol de todas las palabras, sin tildes; los hijos de cada nudo van seguidos ---
    private val letra: ByteArray
    private val hijos: IntArray
    private val suyas: IntArray
    private val palabras: IntArray
    /** La rareza de la palabra más corriente que hay de aquí para abajo. */
    private val menor: ByteArray

    init {
        val n = f.cuantas
        val lista = ArrayList<Pair<String, Int>>(n)
        for (i in 2 until n) {
            val p = f.minuscula(i)
            if (p.length <= MAS_LARGA && p.all { it.isLetter() }) lista.add(pliega(p) to i)
        }
        lista.sortBy { it.first }
        var let = ByteArray(1 shl 16); var hij = IntArray(1 shl 16); var suy = IntArray(1 shl 16); var men = ByteArray(1 shl 16)
        palabras = IntArray(lista.size)
        var np = 0
        // por niveles, y así los hijos quedan seguidos
        var ini = IntArray(1) { 0 }; var fin = IntArray(1) { lista.size }
        var nudos = 1
        var primero = 0
        var hondo = 0
        while (primero < nudos) {
            val nuevosIni = ArrayList<Int>(); val nuevosFin = ArrayList<Int>()
            var total = nudos
            for (k in primero until nudos) {
                var a = ini[k - primero]
                val z = fin[k - primero]
                suy[k] = np
                while (a < z && lista[a].first.length == hondo) palabras[np++] = lista[a++].second
                hij[k] = total
                while (a < z) {
                    val c = lista[a].first[hondo]
                    var b = a + 1
                    while (b < z && lista[b].first[hondo] == c) b++
                    if (total + 2 >= let.size) {
                        let = let.copyOf(total * 2); hij = hij.copyOf(total * 2); suy = suy.copyOf(total * 2); men = men.copyOf(total * 2)
                    }
                    let[total++] = indice(c).toByte()
                    nuevosIni.add(a); nuevosFin.add(b)
                    a = b
                }
            }
            primero = nudos
            nudos = total
            ini = nuevosIni.toIntArray(); fin = nuevosFin.toIntArray()
            hondo++
        }
        hij[nudos] = nudos; suy[nudos] = np
        for (k in nudos - 1 downTo 0) {
            var m = 255
            for (j in suy[k] until suy[k + 1]) m = min(m, f.suelta(palabras[j]))
            for (h in hij[k] until hij[k + 1]) m = min(m, men[h].toInt() and 255)
            men[k] = m.toByte()
        }
        letra = let.copyOf(nudos); hijos = hij.copyOf(nudos + 1); suyas = suy.copyOf(nudos + 1); menor = men.copyOf(nudos)
    }

    /** Dónde está cada letra en este teclado. */
    private class Teclas(k: Keyboard) {
        val x = FloatArray(LETRAS) { Float.NaN }
        val y = FloatArray(LETRAS)
        val ancho: Float
        val alto: Float
        val hay: Boolean
        val espacio = k.sortedKeys.firstOrNull { it.code == ' '.code }
        init {
            var an = 0f; var al = 0f; var n = 0
            for (t in k.sortedKeys) {
                val c = t.code
                if (c <= 0 || c > 0xffff || !c.toChar().isLetter()) continue
                val i = indice(c.toChar().lowercaseChar())
                if (i == OTRA || !x[i].isNaN()) continue
                x[i] = t.x + t.width / 2f; y[i] = t.y + t.height / 2f
                an += t.width; al += t.height; n++
            }
            ancho = if (n > 0) an / n else 1f; alto = if (n > 0) al / n else 1f
            hay = n >= 26
        }
    }
    private var teclas: Teclas? = null
    private var deTeclado: Keyboard? = null
    private var conLetras = false

    /** Lo que cuesta cada letra en cada toque. */
    private class Toques(val n: Int, val coste: Array<FloatArray>, val escritas: IntArray)

    private fun toques(d: ComposedData, k: Keyboard): Toques? {
        // en los teclados de números y símbolos se siguen mirando las letras del último que las tenía
        val t = synchronized(this) {
            if (deTeclado !== k) {
                val nuevas = Teclas(k)
                conLetras = nuevas.hay
                if (nuevas.hay || teclas == null) teclas = nuevas
                deTeclado = k
            }
            teclas!!
        }
        val suyo = conLetras
        if (!t.hay) return null
        val texto = d.mTypedWord.lowercase()
        val n = texto.length
        if (n > MAS_LARGA || !texto.all { it.isLetterOrDigit() }) return null
        val xs = d.mInputPointers.xCoordinates
        val ys = d.mInputPointers.yCoordinates
        val valen = d.mInputPointers.pointerSize >= n
        val escritas = IntArray(n) { indice(pliega(texto[it])) }
        val coste = Array(n) { i ->
            val e = escritas[i]
            var px = if (valen) xs[i].toFloat() else Float.NaN
            var py = if (valen) ys[i].toFloat() else 0f
            val suX: Float; val suY: Float
            if (e < LETRAS_DE_VERDAD) { suX = t.x[e]; suY = t.y[e] } else {
                val tecla = if (suyo) k.getKey(texto[i].code) else null
                suX = if (tecla == null) Float.NaN else tecla.x + tecla.width / 2f
                suY = if (tecla == null) 0f else tecla.y + tecla.height / 2f
            }
            // palabras retomadas, dictadas o pegadas: no hay toque que valga y se toma el centro de la tecla
            if (px.isNaN() || suX.isNaN() || abs(px - suX) > t.ancho * 1.3f || abs(py - suY) > t.alto * 1.3f) { px = suX; py = suY }
            FloatArray(LETRAS) { c ->
                var v = when {
                    px.isNaN() -> if (c == e) 0f else CUALQUIERA
                    c == ESPACIO -> t.espacio.let { s ->
                        if (s == null) CUALQUIERA else lejos(max(0f, max(s.x - px, px - s.x - s.width)) / t.ancho, (s.y + s.height / 2f - py) / t.alto)
                    }
                    c >= LETRAS_DE_VERDAD || t.x[c].isNaN() -> CUALQUIERA
                    else -> lejos((t.x[c] - px) / t.ancho, (t.y[c] - py) / t.alto)
                }
                if (e < LETRAS_DE_VERDAD && c < LETRAS_DE_VERDAD && SUENAN[e] != 0 && SUENAN[e] == SUENAN[c]) v = min(v, SUENA_IGUAL)
                min(v, CUALQUIERA)
            }
        }
        return Toques(n, coste, escritas)
    }

    private fun lejos(dx: Float, dy: Float): Float {
        val d2 = dx * dx / (cerca * cerca) + dy * dy / (cercaY * cercaY)
        val g2 = (dx * dx + dy * dy) / (ANCHA * ANCHA)
        val p = (1 - torpes) * exp(-d2 / 2) + torpes * cerca * cercaY / (ANCHA * ANCHA) * exp(-g2 / 2)
        return if (p < 1e-9f) CUALQUIERA else -ln(p) / LN2
    }

    private fun falta(c: Int) = if (c == H) FALTA_H else FALTA
    private fun sobra(t: Toques, i: Int) = if (i > 0 && t.escritas[i] == t.escritas[i - 1]) SOBRA_IGUAL else SOBRA

    /** Los caminos del árbol que explican los primeros toques. */
    private class Nivel {
        var n = 0
        var nudo = IntArray(512)
        var coste = FloatArray(512)
        private val donde = HashMap<Int, Int>(1024)
        fun mete(k: Int, c: Float) {
            val i = donde[k]
            if (i != null) { if (c < coste[i]) coste[i] = c; return }
            if (n == nudo.size) { nudo = nudo.copyOf(n * 2); coste = coste.copyOf(n * 2) }
            donde[k] = n; nudo[n] = k; coste[n++] = c
        }
    }

    private fun raro(k: Int) = (menor[k].toInt() and 255) / 12f

    private fun camina(t: Toques): Nivel {
        val niveles = Array(t.n + 1) { Nivel() }
        niveles[0].mete(0, 0f)
        for (i in 0 until t.n) {
            val nv = niveles[i]
            faltas(nv)
            val tope = corte(nv)
            val c0 = t.coste[i]
            for (s in 0 until nv.n) {
                val k = nv.nudo[s]
                val c = nv.coste[s]
                if (c + GUIA * raro(k) > tope) continue
                niveles[i + 1].mete(k, c + sobra(t, i))
                for (h in hijos[k] until hijos[k + 1]) {
                    val l = letra[h].toInt()
                    niveles[i + 1].mete(h, c + c0[l])
                    if (i + 1 < t.n && t.escritas[i] != t.escritas[i + 1]) {
                        val antes = t.coste[i + 1][l]
                        if (antes < 6f) for (g in hijos[h] until hijos[h + 1]) {
                            val x = c0[letra[g].toInt()]
                            if (x < 6f) niveles[i + 2].mete(g, c + CAMBIADAS + antes + x)
                        }
                    }
                }
            }
        }
        faltas(niveles[t.n])
        return niveles[t.n]
    }

    /** Letras que no se han llegado a pulsar. */
    private fun faltas(nv: Nivel) {
        val tope = corte(nv)
        val hasta = nv.n
        for (s in 0 until hasta) {
            val k = nv.nudo[s]
            val c = nv.coste[s]
            if (c + GUIA * raro(k) > tope - FALTA_H) continue
            for (h in hijos[k] until hijos[k + 1]) nv.mete(h, c + falta(letra[h].toInt()))
        }
    }

    private fun corte(nv: Nivel): Float {
        val v = FloatArray(nv.n) { nv.coste[it] + GUIA * raro(nv.nudo[it]) }
        v.sort()
        return min(v[min(v.size - 1, ANCHO_DEL_HAZ)], v[0] + MARGEN_DEL_HAZ)
    }

    /** Lo que cuesta [p] con estos toques: entera, y si solo se ha empezado a escribir. */
    private fun cuesta(p: String, t: Toques): Pair<Float, Float> {
        val m = p.length
        val l = IntArray(m) { indice(pliega(p[it])) }
        var antes2 = FloatArray(m + 1)
        var antes = FloatArray(m + 1)
        for (j in 1..m) antes[j] = antes[j - 1] + if (l[j - 1] == ESPACIO) SIN_ESPACIO else falta(l[j - 1])
        for (i in 1..t.n) {
            val fila = FloatArray(m + 1)
            fila[0] = antes[0] + sobra(t, i - 1)
            for (j in 1..m) {
                var v = min(antes[j - 1] + t.coste[i - 1][l[j - 1]], antes[j] + sobra(t, i - 1))
                v = min(v, fila[j - 1] + if (l[j - 1] == ESPACIO) SIN_ESPACIO else falta(l[j - 1]))
                if (i > 1 && j > 1 && l[j - 1] != l[j - 2]) v = min(v, antes2[j - 2] + CAMBIADAS + t.coste[i - 1][l[j - 2]] + t.coste[i - 2][l[j - 1]])
                fila[j] = v
            }
            antes2 = antes; antes = fila
        }
        var empezada = Float.MAX_VALUE
        for (j in 1 until m) empezada = min(empezada, antes[j] + quedan(m - j))
        return antes[m] to empezada
    }

    /** Varias palabras escritas sin espacio: por dónde se va, lo que llevan de toques y de rareza, y las ya cerradas. */
    private class Tramo(val nudo: Int, val toques: Float, val rareza: Float, val antes: Tramo?, val palabra: Int, val del: Frases.Delante, val cuantas: Int)

    /** «yalohe», «porfavorbavisa»: las mejores maneras de partir lo escrito en palabras que peguen entre sí y con lo de delante. */
    private fun separa(t: Toques, del: Frases.Delante): List<Triple<String, Float, Float>> {
        val niveles = Array(t.n + 1) { HashMap<Long, Tramo>() }
        fun total(x: Tramo) = x.toques + peso * (x.rareza + GUIA * raro(x.nudo))
        fun mete(i: Int, x: Tramo) {
            val clave = x.nudo.toLong() shl 32 or x.palabra.toLong()
            val ya = niveles[i][clave]
            if (ya == null || total(x) < total(ya)) niveles[i][clave] = x
        }
        /** Las palabras que pueden acabar aquí; con tilde y sin ella son varias. */
        fun cierra(x: Tramo): List<Pair<Int, Float>> {
            val a = suyas[x.nudo]; val z = suyas[x.nudo + 1]
            if (a == z) return emptyList()
            val l = (a until z).map { palabras[it] to x.del.rareza(palabras[it]) / 12f }.filter { (p, _) ->
                f.suelta(p) <= DE_TROZO && f.minuscula(p).let { (it.length > 1 || it[0] in "aeouy") && pliega(it) !in PEGADAS }
            }
            return if (l.size > 3) l.sortedBy { it.second }.take(3) else l
        }
        mete(0, Tramo(0, 0f, 0f, null, 0, del, 0))
        for (i in 0 until t.n) {
            val todos = niveles[i].values.map { total(it) to it }.sortedBy { it.first }
            if (todos.isEmpty()) return emptyList()
            val tope = todos[0].first + MARGEN_DE_TROZOS
            for ((v, x) in todos.take(ANCHO_DE_TROZOS)) {
                if (v > tope) break
                val salen = if (x.nudo != 0 && x.cuantas < MAS_TROZOS) cierra(x) else emptyList()
                // de la raíz a la raíz no: cada trozo ha de ser una palabra
                fun sigue(y: Tramo) {
                    for (h in hijos[y.nudo] until hijos[y.nudo + 1]) {
                        val l = letra[h].toInt()
                        val c = t.coste[i][l]
                        if (c < CUALQUIERA) mete(i + 1, Tramo(h, y.toques + c, y.rareza, y.antes, y.palabra, y.del, y.cuantas))
                        if (i + 1 < t.n && t.escritas[i] != t.escritas[i + 1] && t.coste[i + 1][l] < 6f) for (g in hijos[h] until hijos[h + 1]) {
                            val o = t.coste[i][letra[g].toInt()]
                            if (o < 6f) mete(i + 2, Tramo(g, y.toques + CAMBIADAS + t.coste[i + 1][l] + o, y.rareza, y.antes, y.palabra, y.del, y.cuantas))
                        }
                    }
                }
                sigue(x)
                if (x.nudo != 0) mete(i + 1, Tramo(x.nudo, x.toques + sobra(t, i), x.rareza, x.antes, x.palabra, x.del, x.cuantas))
                for ((p, r) in salen) {
                    val del2 = x.del.siguiente(p)
                    sigue(Tramo(0, x.toques + SIN_ESPACIO_DE_TROZO, x.rareza + r, x, p, del2, x.cuantas + 1))
                    // el dedo no ha llegado a la barra y ha dado en la tecla de encima
                    val e = t.coste[i][ESPACIO]
                    if (e < CUALQUIERA && i + 1 < t.n) mete(i + 1, Tramo(0, x.toques + e + 3f, x.rareza + r, x, p, del2, x.cuantas + 1))
                }
            }
        }
        val fin = ArrayList<Triple<String, Float, Float>>()
        for (x in niveles[t.n].values) if (x.cuantas > 0 && x.nudo != 0) for ((p, r) in cierra(x)) {
            val partes = ArrayList<String>()
            partes.add(f.escrita(p))
            var y: Tramo? = x
            while (y != null && y.cuantas > 0) { partes.add(f.escrita(y.palabra)); y = y.antes }
            fin.add(Triple(partes.asReversed().joinToString(" "), x.toques, x.rareza + r))
        }
        return fin.sortedBy { it.second + peso * it.third }.take(4)
    }

    private fun quedan(n: Int) = acabar + porLetra * n

    private class Opcion(val palabra: String, val bits: Float, val enteraBits: Float, val origen: SuggestedWordInfo?, val exacta: Boolean)

    /**
     * Cambia [lista], lo que propone el motor de HeliBoard, por lo que sale de los toques. Falso: no se puede (no hay letras
     * en este teclado, lo escrito lleva signos) y ha de seguirse con lo de siempre.
     */
    fun mejora(d: ComposedData, k: Keyboard, ctx: NgramContext, dic: Dictionary, lista: MutableList<SuggestedWordInfo>, memoria: Memoria?, prohibida: (String) -> Boolean): Boolean {
        val t = toques(d, k) ?: return false
        if (t.n == 0) return false
        val escrito = d.mTypedWord.lowercase()
        val plegado = pliega(escrito)
        val del = f.delante(ctx)
        val opciones = HashMap<String, Opcion>()
        // con una o dos letras, solo lo corriente («hola», «gracias»): lo raro de cada uno, desde la tercera
        fun aMano(p: String) = t.n > 2 || p.length <= t.n + 1 || f.numero(p.lowercase()).let { it != Frases.NADA && f.suelta(it) <= CORRIENTE }
        fun mete(p: String, entera: Float, empezada: Float, rareza: Float, origen: SuggestedWordInfo?) {
            if (!aMano(p)) return
            val r = peso * rareza
            val bits = min(entera, empezada) + r
            val exacta = pliega(p.lowercase()) == plegado
            if (!exacta && Frases.malsonante(p) && !p.lowercase().startsWith(escrito.take(4))) return
            val ya = opciones[p]
            opciones[p] = Opcion(p, min(bits, ya?.bits ?: bits), min(entera + r, ya?.enteraBits ?: Float.MAX_VALUE), origen ?: ya?.origen, exacta)
        }
        fun rareza(x: Int, p: String) = min(del.rareza(x), memoria?.rareza(ctx, p) ?: 999) / 12f

        val fin = camina(t)
        val tope = corte(fin)
        val buenos = (0 until fin.n).filter { fin.coste[it] + GUIA * raro(fin.nudo[it]) <= tope }
        for (s in buenos) for (j in suyas[fin.nudo[s]] until suyas[fin.nudo[s] + 1]) {
            val x = palabras[j]
            val p = f.escrita(x)
            mete(p, fin.coste[s], Float.MAX_VALUE, rareza(x, p), null)
        }
        // y cómo puede acabar lo que se ha empezado
        val cola = java.util.PriorityQueue<Triple<Float, Int, Int>>(64) { a, b -> a.first.compareTo(b.first) }
        val costes = HashMap<Int, Float>()
        for (s in buenos.sortedBy { fin.coste[it] + raro(fin.nudo[it]) }.take(24)) { cola.add(Triple(fin.coste[s] + peso * raro(fin.nudo[s]), fin.nudo[s], 0)); costes[fin.nudo[s]] = fin.coste[s] }
        var vistas = 0; var sacadas = 0
        while (sacadas < ACABADAS && vistas++ < 400) {
            val (_, n, mas) = cola.poll() ?: break
            val c = costes[n]!!
            if (mas > 0) for (j in suyas[n] until suyas[n + 1]) {
                val x = palabras[j]
                val p = f.escrita(x)
                mete(p, Float.MAX_VALUE / 4, c + quedan(mas), rareza(x, p), null)
                sacadas++
            }
            for (h in hijos[n] until hijos[n + 1]) if ((costes[h] ?: 1e9f) > c) {
                costes[h] = c
                cola.add(Triple(c + quedan(mas + 1) + peso * raro(h), h, mas + 1))
            }
        }
        // lo que aporta el motor: palabras tuyas, contactos, dos palabras pegadas
        val aparte = ArrayList<SuggestedWordInfo>()
        for (s in lista) {
            if (s.isKindOf(SuggestedWordInfo.KIND_WHITELIST) || s.isKindOf(SuggestedWordInfo.KIND_SHORTCUT) || s.mWord.none { it.isLetter() }) { aparte.add(s); continue }
            if (' ' in s.mWord && s.mWord.split(' ').any { pliega(it.lowercase()) in PEGADAS }) continue
            val (entera, empezada) = cuesta(s.mWord, t)
            var r = 0f
            var aqui = del
            for (p in s.mWord.split(' ')) {
                val x = f.numero(p.lowercase())
                val mia = if (' ' in s.mWord) null else memoria?.rareza(ctx, p)
                r += min(if (x == Frases.NADA) DE_OTROS else aqui.rareza(x), mia ?: 999) / 12f
                aqui = aqui.siguiente(x)
            }
            mete(s.mWord, entera, empezada, r, s)
        }
        if (t.n >= 4 && d.mTypedWord.drop(1).none { it.isUpperCase() }) {
            for ((p, toques, rareza) in separa(t, del)) mete(p, toques, Float.MAX_VALUE / 4, rareza, null)
            PEGADAS[escrito]?.let { if (it !in opciones) mete(it, SIN_ESPACIO_DE_TROZO, Float.MAX_VALUE / 4, 15f, null) }
        }
        for (m in memoria?.let { m -> m.previstas(ctx, escrito).take(3).map { it.palabra } + listOfNotNull(if (t.n < 2) null else m.habitual(ctx, escrito, ::aMano)) }.orEmpty().distinct()) {
            val (entera, empezada) = cuesta(m, t)
            mete(m, entera, empezada, (memoria?.rareza(ctx, m) ?: DE_OTROS) / 12f, null)
        }
        var orden = opciones.values.filter { !prohibida(it.palabra) }.sortedBy { it.bits }
        // lo que otras veces se tecleó igual de mal y se arregló a mano
        val arreglo = memoria?.arreglo(escrito)?.takeIf { !prohibida(it.first) }

        // ¿hay que cambiar lo escrito?
        val intocable = memoria?.respeta(escrito) == true || Siglas.jerga(escrito)
        // «alfinal»: aunque se haya escrito así otras veces, son palabras corrientes sin separar y no una palabra de uno
        val juntas = if (intocable || t.n < 6 || f.numero(escrito) != Frases.NADA) null else orden.firstOrNull { o ->
            ' ' in o.palabra && pliega(o.palabra.lowercase().replace(" ", "")) == plegado && o.palabra.split(' ').all { f.suelta(f.numero(it.lowercase())) <= CORRIENTE }
        }
        if (juntas != null) orden = orden.filter { it.palabra.lowercase() != escrito }
        val respeta = intocable || (juntas == null && f.numero(escrito) == Frases.NADA && memoria?.conocida(escrito) == true)
        var literal = 0f
        for (i in 0 until t.n) literal += t.coste[i][t.escritas[i]].let { if (t.escritas[i] >= LETRAS_DE_VERDAD) 0f else it }
        val propia = orden.firstOrNull { it.palabra.lowercase() == escrito }
        val suya = propia != null && (propia.palabra == propia.palabra.lowercase() || propia.enteraBits <= orden.minOf { it.enteraBits })
        val deLoEscrito = literal + if (suya) propia!!.enteraBits - literal else if (propia != null) peso * NO_EXISTE else peso * (NO_EXISTE + (if (t.n < 3) -6f * (3 - t.n) else POR_LETRA_RARA * (t.n - 3)))
        // «salido» existe, pero si casi siempre se ha cambiado por «saludo», es «saludo»; no donde le va mucho mejor («ha salido»)
        fun aqui(p: String) = min(f.numero(p.lowercase()).let { if (it == Frases.NADA) DE_OTROS else del.rareza(it) }, memoria?.rareza(ctx, p, true) ?: 999) / 12f
        val fallaMucho = arreglo != null && arreglo.second >= 3 && aqui(arreglo.first) < aqui(escrito) + 4f
        val sabido = if (arreglo == null || (propia != null && !fallaMucho)) null
            else (opciones[arreglo.first] ?: Opcion(arreglo.first, 0f, 0f, null, false)).let { Opcion(it.palabra, orden.firstOrNull()?.bits ?: 0f, it.enteraBits, it.origen, it.exacta) }
        if (sabido != null) orden = listOf(sabido) + orden.filter { it.palabra != sabido.palabra }
        // «porfavor», «alfinalnofuimos»: cuanto más largo lo que no existe, más claro que son varias palabras sin separar
        val pegada = PEGADAS[escrito]?.let { opciones[it] }?.takeIf { !prohibida(it.palabra) }
        // «dni», «itv», «xd»: escrito tal cual es esa sigla, no una errata de otra palabra
        val sigla = propia?.takeIf { d.mTypedWord == escrito && it.palabra.length > 1 && it.palabra.all { c -> c.isUpperCase() } }
        val mejor = sigla ?: pegada ?: orden.minByOrNull { it.enteraBits }
        // «zaragoza», «juan»: es esa palabra, pero lleva mayúscula
        // y las siglas («dni», «onu», «tv»), aunque sean cortas; «xd» se escribe de las dos maneras
        val conMayuscula = mejor != null && (t.n >= 4 || (t.n >= 2 && escrito != "xd" && mejor.palabra.all { it.isUpperCase() })) && d.mTypedWord == escrito && mejor.palabra != escrito && mejor.palabra.lowercase() == escrito
        val porLargo = if (mejor != null && propia == null && ' ' in mejor.palabra) max(0f, POR_LETRA_PEGADA * (t.n - 5) - MARGEN_PEGADA) else 0f
        val cambiaba = if (conMayuscula || (pegada != null && mejor === pegada)) !respeta else mejor != null && mejor.palabra.lowercase() != escrito && (mejor.exacta || !Frases.malsonante(mejor.palabra)) &&
            !respeta && memoria?.arreglo(mejor.palabra)?.first?.lowercase() != escrito &&
            mejor.enteraBits + (if (mejor.exacta) margenTilde else if (suya) margenPalabra else margen + exigencia) < deLoEscrito + porLargo
        val cambia = if (sabido == null) cambiaba else !respeta && (propia != null || cambiaba || arreglo!!.second >= 2)
        // «ens» y espacio: la palabra de siempre, si lo escrito no es nada
        val acabada = if (sabido != null || t.n < 2 || d.mTypedWord.drop(1).any { it.isUpperCase() } || memoria == null || respeta) null
            else memoria.habitual(ctx, escrito, ::aMano)?.let { opciones[it] }?.takeIf { h -> !prohibida(h.palabra) && (propia == null || h.bits + 8 < propia.enteraBits) &&
                (!cambiaba || mejor === propia || (!mejor!!.exacta && h.bits < mejor.enteraBits + (if (propia == null && t.n >= 3) 14 else 6))) }
        val elegida = acabada ?: if (cambia) sabido ?: mejor else null
        lista.clear()
        lista.addAll(aparte)
        var puesto = 0
        if (elegida != null) lista.add(info(elegida, 1_500_000, dic, CAMBIA))
        for (o in orden) {
            if (o === elegida) continue
            if (puesto++ >= CUANTAS && o !== propia) continue
            lista.add(info(o, (1_000_000 - 12_000 * o.bits).toInt().coerceAtLeast(1000 - puesto), dic, NO_CAMBIA))
        }
        // las que se suelen poner en mayúsculas, también así
        if (memoria != null) for (s in lista.sortedByDescending { it.mScore }.take(3)) memoria.enMayusculas(s.mWord)?.let { m ->
            if (lista.none { it.mWord == m }) lista.add(SuggestedWordInfo(m, s.mPrevWordsContext, s.mScore - 1, SuggestedWordInfo.KIND_CORRECTION,
                s.mSourceDict, SuggestedWordInfo.NOT_AN_INDEX, NO_CAMBIA))
        }
        // la palabra de siempre, desde la segunda letra y siempre a la vista
        if (memoria != null && t.n >= 2 && elegida == null) memoria.habitual(ctx, escrito, ::aMano)?.takeIf { !prohibida(it) }?.let { h ->
            val puntos = lista.filter { it.mWord != h && it.mWord.lowercase() != escrito }.map { it.mScore }.sortedDescending()
            val s = lista.firstOrNull { it.mWord == h }
            if (puntos.isNotEmpty() && (s == null || s.mScore <= puntos[0])) {
                lista.remove(s)
                lista.add(SuggestedWordInfo(h, "", puntos[0] + 1, SuggestedWordInfo.KIND_COMPLETION, dic, SuggestedWordInfo.NOT_AN_INDEX, NO_CAMBIA))
            }
        }
        return true
    }

    private fun info(o: Opcion, puntos: Int, dic: Dictionary, que: Int): SuggestedWordInfo {
        val s = o.origen
        var clase = if (s != null) s.mKindAndFlags else if (o.enteraBits > o.bits + .01f) SuggestedWordInfo.KIND_COMPLETION else SuggestedWordInfo.KIND_CORRECTION
        if (que == CAMBIA) clase = clase or SuggestedWordInfo.KIND_FLAG_APPROPRIATE_FOR_AUTO_CORRECTION
        return SuggestedWordInfo(o.palabra, s?.mPrevWordsContext ?: "", puntos, clase, s?.mSourceDict ?: dic,
            s?.mIndexOfTouchPointOfSecondWord ?: SuggestedWordInfo.NOT_AN_INDEX, que)
    }

    companion object {
        /** Señales en las sugerencias: ya está decidido si se cambia lo escrito. */
        const val CAMBIA = -7001
        const val NO_CAMBIA = -7002

        private const val MAS_LARGA = 32
        private const val LETRAS_DE_VERDAD = 27
        private const val ESPACIO = 27
        private const val OTRA = 28
        private const val LETRAS = 29
        private const val H = 7
        private const val CUANTAS = 14
        private const val ACABADAS = 30
        private const val ANCHO_DEL_HAZ = 160
        private const val MARGEN_DEL_HAZ = 24f
        private const val GUIA = .8f
        /** Rareza suelta de las palabras de uso diario: llega a «finde» y a «WhatsApp», no a «gramática». */
        private const val CORRIENTE = 204
        private const val LN2 = .6931472f

        private const val ANCHA = .75f
        private const val CUALQUIERA = 13f
        private const val SUENA_IGUAL = 6f
        @JvmField var FALTA = 8.5f
        private const val FALTA_H = 4f
        @JvmField var SOBRA = 12f
        @JvmField var SOBRA_IGUAL = 6f
        @JvmField var CAMBIADAS = 6f
        private const val SIN_ESPACIO = 7f
        private const val DE_OTROS = 190
        private const val SIN_ESPACIO_DE_TROZO = 6f
        /** Las palabras más raras que esto no se usan para partir otra. */
        private const val DE_TROZO = 245
        private const val POR_LETRA_PEGADA = 2f
        private const val MARGEN_PEGADA = 4f
        /** Se escriben tanto así que el modelo las da por buenas, o existen pero nadie las usa («enserio», de enseriar). */
        private val PEGADAS = mapOf("porfavor" to "por favor", "aveces" to "a veces", "enserio" to "en serio", "osea" to "o sea", "encasa" to "en casa",
            "dela" to "de la", "melo" to "me lo", "sobretodo" to "sobre todo")
        private const val MAS_TROZOS = 7
        private const val ANCHO_DE_TROZOS = 60
        private const val MARGEN_DE_TROZOS = 22f

        // lo que se afina con herramientas de medida
        @JvmField var cerca = .30f
        @JvmField var cercaY = .28f
        @JvmField var torpes = .1f
        @JvmField var peso = 1.1f
        @JvmField var acabar = 2f
        @JvmField var porLetra = .5f
        @JvmField var NO_EXISTE = 26f
        @JvmField var POR_LETRA_RARA = 1f
        @JvmField var margen = 0f
        @JvmField var margenPalabra = 11f
        @JvmField var margenTilde = 1.5f
        /** Según lo que se haya puesto en los ajustes de corrección. */
        @JvmField @Volatile var exigencia = 0f

        /** De serie el umbral es .19; más bajo corrige más, más alto corrige menos. */
        @JvmStatic fun ponExigencia(umbral: Float) { exigencia = if (umbral > 1f) 0f else (umbral - .19f) * 30f }

        /** Letras que se confunden al escribir porque suenan igual. */
        private val SUENAN = IntArray(LETRAS).also { s ->
            for ((i, g) in listOf("bv", "scz", "gj", "ckq", "iy").withIndex()) for (c in g) if (s[c - 'a'] == 0) s[c - 'a'] = i + 1
        }

        private fun indice(c: Char) = when (c) { in 'a'..'z' -> c - 'a'; 'ñ' -> 26; ' ' -> ESPACIO; else -> OTRA }
        private fun pliega(c: Char) = when (c) { 'á', 'à', 'â', 'ä', 'ã' -> 'a'; 'é', 'è', 'ê', 'ë' -> 'e'; 'í', 'ì', 'î', 'ï' -> 'i'; 'ó', 'ò', 'ô', 'ö', 'õ' -> 'o'
            'ú', 'ù', 'û', 'ü' -> 'u'; 'ç' -> 'c'; else -> c }
        private fun pliega(p: String): String = if (p.all { it in 'a'..'z' }) p else String(CharArray(p.length) { pliega(p[it].lowercaseChar()) })
    }
}
