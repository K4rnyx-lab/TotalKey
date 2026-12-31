// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import androidx.core.content.edit
import helium314.keyboard.event.Event
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.CapsMode
import helium314.keyboard.latin.DictionaryFacilitatorImpl
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.Suggest
import helium314.keyboard.latin.SuggestedWords
import helium314.keyboard.latin.WordComposer
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import org.junit.Assume
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.util.Locale
import java.util.Random
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Mide las sugerencias con el teclado de verdad: escribe frases con dedos imprecisos y sin tildes y cuenta aciertos.
 * Necesita el motor compilado para el ordenador (MEDIR_LIB) y un archivo de frases por línea (MEDIR, varios con «:»).
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [helium314.keyboard.ShadowInputMethodService::class], qualifiers = TotalKeyTest.MOVIL)
class Medidor {
    private var azar = Random(5)
    /** Lo torpes que son los dedos: 1, normal; 1,6, sin mirar. */
    private var ruido = 1f
    private val salida = StringBuilder()
    /** Para afinar deprisa: solo cuenta lo que se pone al pulsar espacio. */
    private val soloFinal = System.getenv("MEDIR_FINAL") != null

    @Test fun mide() {
        val lib = System.getenv("MEDIR_LIB")
        Assume.assumeTrue(lib != null)
        System.load(lib)
        val ime = Robolectric.setupService(LatinIME::class.java)
        ime.prefs().edit { putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, false); putBoolean(Settings.PREF_MORE_AUTO_CORRECTION, true) }
        val sw = KeyboardSwitcher.getInstance()
        ime.setInputView(sw.onCreateInputView(ime, false))
        sw.reloadMainKeyboard()
        ShadowLooper.idleMainLooper()
        val teclado = sw.keyboard!!
        val dic = DictionaryFacilitatorImpl()
        dic.resetDictionaries(ime, Locale.forLanguageTag("es"), false, false, false, true, "", null)
        dic.waitForLoadingMainDictionaries(20, TimeUnit.SECONDS)
        for (i in 1..100) if (!dic.hasAtLeastOneInitializedMainDictionary()) { Thread.sleep(50); ShadowLooper.idleMainLooper() }
        assertTrue(dic.hasAtLeastOneInitializedMainDictionary())
        val suggest = Suggest(dic)
        suggest.setAutoCorrectionThreshold(Settings.getValues().mAutoCorrectionThreshold)
        val max = System.getenv("MEDIR_FRASES")?.toInt() ?: 300
        System.getenv("MEDIR_MODELO")?.let { Frases.pon(File(it)) }
        val t0 = System.nanoTime()
        if (System.getenv("MEDIR_VIEJO") == null) Frases.para(Locale.forLanguageTag("es"), ime)!!.preparaDedos()
        salida.append("preparar: ${(System.nanoTime() - t0) / 1_000_000} ms\n")
        // casos sueltos: «palabras de delante|lo tecleado», y qué haría la barra espaciadora
        System.getenv("MEDIR_CASOS")?.let { archivo ->
            for (l in File(archivo).readLines()) {
                val (antes, escrita) = l.split("|")
                var ctx = NgramContext.BEGINNING_OF_SENTENCE
                for (p in antes.split(" ").filter { it.isNotEmpty() }) ctx = ctx.getNextNgramContext(NgramContext.WordInfo(p))
                val wc = WordComposer()
                for (c in escrita) teclado.getKey(c.code)!!.let {
                    wc.applyProcessedEvent(wc.processEvent(Event.createSoftwareKeypressEvent(c.code, 0, it.x + it.width / 2, it.y + it.height / 2, false)))
                }
                wc.adviseCapitalizedModeBeforeFetchingSuggestions(CapsMode.OFF)
                val r = suggest.getSuggestedWords(wc, ctx, teclado, Settings.getValues().mSettingsValuesForSuggestion, true, SuggestedWords.INPUT_STYLE_TYPING, 0)
                salida.append("$antes [$escrita] -> ${if (r.mWillAutoCorrect) r.getWord(1) else escrita}   ")
                salida.append((0 until minOf(6, r.size())).joinToString { "${r.getWord(it)} ${r.getInfo(it).mScore / 1000}" }).append("\n")
            }
        }
        for (v in (System.getenv("MEDIR_VALORES") ?: "").split(";")) {
            val n = v.split(",").mapNotNull { it.toFloatOrNull() }
            for (par in v.split(",")) if ('=' in par) Dedos::class.java.getField(par.substringBefore('=')).setFloat(null, par.substringAfter('=').toFloat())
            if (n.size >= 4) {
                Frases.peso = n[0]; Frases.margenTilde = n[1].toInt() * 1000; Frases.margenOtra = n[2].toInt() * 1000
                suggest.setAutoCorrectionThreshold(n[3])
                if (n.size > 4) Frases.encaja = n[4].toInt() * 1000
            }
            salida.append("== $v (umbral ${Settings.getValues().mAutoCorrectionThreshold})\n")
            for (r in (System.getenv("MEDIR_RUIDO") ?: "1").split(",")) for (f in System.getenv("MEDIR")!!.split(":")) {
                ruido = r.toFloat(); azar = Random(5); suggest.clearNextWordSuggestionsCache(); salida.append("ruido $r "); mide(File(f), max, teclado, suggest)
            }
        }
        File(System.getenv("MEDIR_SALIDA") ?: "/dev/stdout").writeText(salida.toString())
    }

    /** Con el teclado entero: lo de «Sire», que se cambiaba por «Aire» una y otra vez. */
    @Test fun noInsiste() {
        val lib = System.getenv("MEDIR_LIB")
        Assume.assumeTrue(lib != null)
        System.load(lib)
        val ime = Robolectric.setupService(LatinIME::class.java)
        ime.prefs().edit { putBoolean(Settings.PREF_BACKSPACE_REVERTS_AUTOCORRECT, false) }
        val sw = KeyboardSwitcher.getInstance()
        helium314.keyboard.ShadowInputMethodService.reset()
        val info = android.view.inputmethod.EditorInfo().apply { inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE; imeOptions = android.view.inputmethod.EditorInfo.IME_FLAG_NO_ENTER_ACTION; packageName = ime.packageName }
        ime.setInputView(sw.onCreateInputView(ime, false))
        ime.onStartInput(info, false); ime.onStartInputView(info, false)
        ShadowLooper.idleMainLooper()
        Frases.para(Locale.forLanguageTag("es"), ime)!!.preparaDedos()
        for (i in 1..200) { Thread.sleep(20); ShadowLooper.idleMainLooper() }
        fun toca(c: Int) {
            if (c == '\n'.code) { ime.mKeyboardActionListener.onTextInput("\n"); return }
            val t = sw.keyboard!!.getKey(c)
            ime.mKeyboardActionListener.onCodeInput(c, t?.let { it.x + it.width / 2 } ?: -1, t?.let { it.y + it.height / 2 } ?: -1, false)
            repeat(12) { ShadowLooper.idleMainLooper(60, TimeUnit.MILLISECONDS); Thread.sleep(8) }
        }
        fun texto() = helium314.keyboard.ShadowInputMethodService.text
        for (c in "buenas noches kuego ") toca(c.code)
        println("A: " + texto())
        assertTrue(texto().endsWith("luego "), texto())
        repeat(6) { toca(helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode.DELETE) }
        println("B: " + texto())
        for (c in "kuego ") toca(c.code)
        println("C: " + texto())
        assertTrue(texto().endsWith("kuego "), texto())
        for (c in "y kuego ") toca(c.code)
        assertTrue(texto().endsWith("y kuego "), texto())
        for (c in "hola") toca(c.code)
        val v = generateSequence(sw.mainKeyboardView as android.view.View) { it.parent as? android.view.View }.last()
        fun textos(x: android.view.View): List<String> = if (x is android.view.ViewGroup) (0 until x.childCount).flatMap { textos(x.getChildAt(it)) }
            else listOfNotNull((x as? android.widget.TextView)?.text?.toString())
        println("D: " + textos(v.findViewById(helium314.keyboard.latin.R.id.suggestions_strip)))
        assertTrue("hola" in textos(v.findViewById(helium314.keyboard.latin.R.id.suggestions_strip)))
        // en el teclado de números, la palabra a medias tiene que seguir viéndose
        for (c in " fotos") toca(c.code)
        toca(helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode.NUMPAD)
        assertTrue(sw.keyboard!!.getKey('q'.code) == null)
        ime.mHandler.postUpdateSuggestionStrip(helium314.keyboard.latin.SuggestedWords.INPUT_STYLE_TYPING)
        repeat(20) { ShadowLooper.idleMainLooper(60, TimeUnit.MILLISECONDS); Thread.sleep(8) }
        println("E: " + textos(v.findViewById(helium314.keyboard.latin.R.id.suggestions_strip)))
        assertTrue("fotos" in textos(v.findViewById(helium314.keyboard.latin.R.id.suggestions_strip)))
        toca(helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode.ALPHA)
        // una frase repetida se puede escribir solo con la barra
        fun palabras() = textos(v.findViewById(helium314.keyboard.latin.R.id.suggestions_strip))
        fun palabrasConPuntos() = (LatinIME::class.java.getDeclaredField("mInputLogic").apply { isAccessible = true }.get(ime) as helium314.keyboard.latin.inputlogic.InputLogic).mSuggestedWords
            .let { w -> (0 until minOf(w.size(), 8)).map { w.getInfo(it).let { i -> i.mWord + "=" + i.mScore + "/" + i.mSourceDict.mDictType } } }
        fun elige(p: String) {
            val w = (LatinIME::class.java.getDeclaredField("mInputLogic").apply { isAccessible = true }.get(ime) as helium314.keyboard.latin.inputlogic.InputLogic).mSuggestedWords
            val i = (0 until w.size()).first { w.getWord(it).equals(p, true) }
            ime.pickSuggestionManually(w.getInfo(i))
            repeat(12) { ShadowLooper.idleMainLooper(60, TimeUnit.MILLISECONDS); Thread.sleep(8) }
        }
        toca('\n'.code)
        repeat(2) { for (c in "nos vemos el jueves en la plaza de toros\n") toca(c.code) }
        for (c in "nos ") toca(c.code)
        for (p in "vemos el jueves en la plaza de toros".split(' ')) { println("F: " + palabras() + palabrasConPuntos()); assertEquals(p, palabras()[1].lowercase()); elige(p) }
        println("G: [" + texto() + "]")
        assertTrue(texto().endsWith("nos vemos el jueves en la plaza de toros "), texto())
        // el signo va pegado a la palabra; el espacio no se dobla
        toca(','.code); assertTrue(texto().endsWith("toros, "), texto())
        toca(' '.code); assertTrue(texto().endsWith("toros, "), texto())
        // lo escrito en mayúsculas se vuelve a ofrecer así
        for (c in "HOLA hola") toca(c.code)
        println("H: " + palabras())
        assertTrue("HOLA" in palabras())
        // un fallo arreglado a mano sale el primero la vez siguiente
        for (c in " gvok") toca(c.code)
        println("I: " + palabras())
        repeat(4) { toca(helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode.DELETE) }
        for (c in "gvox gvok") toca(c.code)
        println("J: " + palabras())
        assertEquals("gvox", palabras()[1])
        // «salido» cambiado varias veces por «saludo»: desde entonces se cambia solo, menos donde va bien
        toca('\n'.code)
        repeat(3) { for (c in "te mando un salido") toca(c.code); println("K: " + palabras()); if (texto().endsWith("saludo")) return@repeat
            repeat(3) { toca(helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode.DELETE) }; for (c in "udo\n") toca(c.code) }
        for (c in "te mando un salido ") toca(c.code)
        println("L: [" + texto().takeLast(24) + "]")
        assertTrue(texto().endsWith("un saludo "), texto())
        for (c in "\nmi padre ha salido ") toca(c.code)
        println("M: [" + texto().takeLast(24) + "]")
        assertTrue(texto().endsWith("ha salido "), texto())
        // las palabras de siempre se acaban con el espacio
        for (c in "\nhoy hay ensayo\nmañana ensayo\nel ensayo\nahora ensa ") toca(c.code)
        println("N: [" + texto().takeLast(24) + "]")
        assertTrue(texto().endsWith("ahora ensayo "), texto())
        for (c in "\nviene Totalteca\ncon Totalteca\npara Totalteca\nsobre tota") toca(c.code)
        println("O: " + palabras() + palabrasConPuntos() + Memoria.de(ime).habitual(helium314.keyboard.latin.NgramContext.EMPTY_PREV_WORDS_INFO, "tota") + texto().takeLast(80).replace('\n', '|'))
        assertEquals("Totalteca", palabras()[1])
        // las siglas se ponen solas en mayúsculas; las que además son palabras, se ofrecen
        for (c in "\nel dni y la itv de la dgt ") toca(c.code)
        println("P: [" + texto().takeLast(28) + "]")
        assertTrue(texto().endsWith("DNI y la ITV de la DGT "), texto())
        for (c in "\nen el ave") toca(c.code)
        println("Q: " + palabras())
        assertTrue("AVE" in palabras().take(3))
    }

    private class Toque(val c: Char, val x: Int, val y: Int)

    /** Dónde caen los dedos al escribir [palabra], con errores normales. */
    private fun toques(palabra: String, k: Keyboard): List<Toque> {
        val letras = palabra.map { SIN[it] ?: it }.toMutableList()
        var i = 0
        while (i < letras.size) {
            val r = azar.nextFloat()
            if (letras.size > 3 && r < .006f && i > 0) { letras.removeAt(i); continue }
            if (letras.size > 3 && r < .012f && i + 1 < letras.size) { val t = letras[i]; letras[i] = letras[i + 1]; letras[i + 1] = t; i++ }
            else if (letras.size > 2 && r < .016f) { letras.add(i, letras[i]); i++ }
            i++
        }
        return letras.map { c ->
            val t = k.getKey(c.code) ?: error("sin tecla $c")
            val x = t.x + t.width / 2 + (azar.nextGaussian() * t.width * .23 * ruido).toInt()
            val y = t.y + t.height / 2 + (azar.nextGaussian() * t.height * .2 * ruido).toInt()
            val cae = k.getNearestKeys(x.coerceIn(0, k.mOccupiedWidth - 1), y.coerceIn(0, k.mOccupiedHeight - 1))
                .filter { it.code.toChar().isLetter() }
                .minByOrNull { it.squaredDistanceToEdge(x, y) } ?: t
            Toque(cae.code.toChar(), x, y)
        }
    }

    private fun mide(f: File, max: Int, k: Keyboard, s: Suggest) {
        var palabras = 0; var bien = 0; var malEscritas = 0; var arregladas = 0; var estropeadas = 0
        var tildes = 0; var tildesBien = 0; var siguiente = 0; var letras = 0; var pulsaciones = 0; var tres = 0; var nanos = 0L; var veces = 0
        val fallos = StringBuilder()
        fun pide(wc: WordComposer, ctx: NgramContext): SuggestedWords {
            val t = System.nanoTime()
            val r = s.getSuggestedWords(wc, ctx, k, Settings.getValues().mSettingsValuesForSuggestion, true, SuggestedWords.INPUT_STYLE_TYPING, 0)
            nanos += System.nanoTime() - t; veces++
            return r
        }
        // lo mismo que enseña la franja: la palabra escrita no ocupa sitio, salvo que vaya a corregirse
        fun franja(r: SuggestedWords) = (0 until r.size()).map { r.getWord(it).lowercase() }
            .let { if (r.isEmpty || r.isPrediction) it else it.drop(1) }.distinct().take(3)
        for (frase in f.readLines().take(max)) {
            var ctx = NgramContext.BEGINNING_OF_SENTENCE
            for (trozo in frase.split(Regex("\\s+"))) {
                val p = trozo.trim { !it.isLetterOrDigit() }.lowercase()
                if (p.isEmpty() || !p.all { it in 'a'..'z' || it in SIN || it == 'ñ' }) { ctx = NgramContext.EMPTY_PREV_WORDS_INFO; continue }
                palabras++
                letras += p.length + 1
                val wc = WordComposer()
                if (!soloFinal && franja(pide(wc, ctx)).contains(p)) { siguiente++; tres++; pulsaciones++ ; }
                val tq = toques(p, k)
                var r: SuggestedWords? = null
                var pillada = !soloFinal && franja(pide(wc, ctx)).contains(p)
                for ((n, t) in tq.withIndex()) {
                    wc.applyProcessedEvent(wc.processEvent(Event.createSoftwareKeypressEvent(t.c.code, 0, t.x, t.y, false)))
                    wc.adviseCapitalizedModeBeforeFetchingSuggestions(CapsMode.OFF)
                    if (soloFinal && n < tq.lastIndex) continue
                    r = pide(wc, ctx)
                    if (!pillada && franja(r).contains(p)) { pillada = true; tres++; pulsaciones += n + 2 }
                }
                val escrita = tq.joinToString("") { it.c.toString() }
                val puesta = (if (r!!.mWillAutoCorrect) r.getWord(SuggestedWords.INDEX_OF_AUTO_CORRECTION) else escrita).lowercase()
                if (!pillada) pulsaciones += p.length + 1
                val limpia = p.map { SIN[it] ?: it }.joinToString("")
                val ok = puesta == p
                if (ok) bien++ else fallos.append("$ctx".take(0)).append("$p\t$escrita\t$puesta\t${franja(r).joinToString(",")}\n")
                if (escrita != limpia) { malEscritas++; if (ok) arregladas++ }
                else if (limpia != p) { tildes++; if (ok) tildesBien++ }
                else if (!ok) estropeadas++
                ctx = if (trozo.last() in ".?!…:") NgramContext.BEGINNING_OF_SENTENCE else ctx.getNextNgramContext(NgramContext.WordInfo(p))
            }
        }
        fun pc(a: Int, b: Int) = "%.1f%%".format(100.0 * a / b)
        salida.append("${f.name}: $palabras palabras | al pulsar espacio ${pc(bien, palabras)} | erratas arregladas ${pc(arregladas, malEscritas)} de $malEscritas | " +
            "tildes puestas ${pc(tildesBien, tildes)} de $tildes | bien escritas y estropeadas ${pc(estropeadas, palabras - malEscritas - tildes)} | " +
            "siguiente adivinada ${pc(siguiente, palabras)} | sale entre las tres ${pc(tres, palabras)} | pulsaciones ahorradas ${pc(letras - pulsaciones, letras)} | " + "%.2f ms\n".format(nanos / 1e6 / veces))
        System.getenv("MEDIR_FALLOS")?.let { File(it, f.nameWithoutExtension + ".tsv").writeText(fallos.toString()) }
    }

    companion object {
        val SIN = mapOf('á' to 'a', 'é' to 'e', 'í' to 'i', 'ó' to 'o', 'ú' to 'u', 'ü' to 'u')
    }
}
