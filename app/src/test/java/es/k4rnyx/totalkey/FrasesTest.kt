// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import android.text.InputType
import android.view.inputmethod.EditorInfo
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.checkVersionUpgrade
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.latin.NgramContext.WordInfo
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo
import helium314.keyboard.latin.dictionary.Dictionary
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.FileInputStream
import java.nio.channels.FileChannel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class FrasesTest {
    private val f = File("src/main/assets/frases/es.frases").let { a ->
        Frases(FileInputStream(a).use { it.channel.map(FileChannel.MapMode.READ_ONLY, 0, a.length()) })
    }

    /** Las palabras de delante, en el orden en que se escriben. */
    private fun tras(vararg p: String) = NgramContext(*p.reversed().map { WordInfo(it) }.toTypedArray())
    private fun propone(ctx: NgramContext) = ArrayList<SuggestedWordInfo>()
        .also { f.mejora("", ctx, Dictionary.DICTIONARY_USER_TYPED, it) }.map { it.mWord }

    @Test fun lasPalabrasDeChatEstan() {
        for (p in "jajaja jejeje porfa finde wasap whatsapp ok vale tablet pendrive q xq guitarrico".split(' '))
            assertTrue(f.numero(p) != Frases.NADA, "falta $p")
        assertEquals("WhatsApp", f.escrita(f.numero("whatsapp")))
        assertEquals("Zaragoza", f.escrita(f.numero("zaragoza")))
        assertEquals(Frases.NADA, f.numero("vmbiar"))
    }

    @Test fun proponeLoQueSueleVenir() {
        assertTrue("noches" in propone(tras("buenas")).take(3), propone(tras("buenas")).toString())
        assertTrue("favor" in propone(tras("por")).take(6), propone(tras("por")).toString())
        assertTrue("días" in propone(tras("buenos")).take(3), propone(tras("buenos")).toString())
        assertEquals(propone(tras("por")).size, propone(tras("por")).toSet().size)
        assertTrue(propone(NgramContext.BEGINNING_OF_SENTENCE).isNotEmpty())
        assertTrue(propone(NgramContext.EMPTY_PREV_WORDS_INFO).isNotEmpty())
        assertTrue(propone(tras("vmbiar")).isNotEmpty())
    }

    @Test fun lasTildesSegunLoDeDelante() {
        fun raro(p: String, vararg antes: String) = f.delante(tras(*antes)).rareza(f.numero(p))
        assertTrue(raro("está", "dónde") < raro("esta", "dónde"))
        assertTrue(raro("esta", "en") < raro("está", "en"))
        assertTrue(raro("él", "con") < raro("él", "todo"))
    }

    @Test fun recuerdaLoQueUnoEscribe() {
        val a = File.createTempFile("memoria", ".tsv").also { it.delete() }
        val m = Memoria(a)
        fun con(ctx: NgramContext, escrito: String, vararg lista: SuggestedWordInfo) = lista.toMutableList()
            .also { f.mejora(escrito, ctx, Dictionary.DICTIONARY_USER_TYPED, it, m) }.sortedByDescending { it.mScore }.map { it.mWord }
        assertTrue("guitarrico" !in con(tras("ensayo", "del"), ""))
        m.aprende(tras("ensayo", "del"), "guitarrico")
        assertTrue("guitarrico" in con(tras("ensayo", "del"), "").take(3)) // una vez ya basta con las dos palabras delante
        assertTrue("guitarrico" !in con(tras("salida", "del"), "").take(6))
        m.aprende(tras("ensayo", "del"), "guitarrico")
        assertEquals("guitarrico", con(tras("ensayo", "del"), "").first())
        assertTrue("guitarrico" in con(tras("salida", "del"), "").take(6))
        assertTrue("guitarrico" in con(tras("ensayo", "del"), "gui"))
        m.aprende(tras("mi"), "correo@example.org"); m.aprende(tras("mi"), "1234")
        assertTrue(m.previstas(tras("mi")).isEmpty())
        Memoria.espera()
        assertEquals(2, Memoria(a).previstas(tras("ensayo", "del")).first().veces) // sigue al volver a encender
        m.olvidaLoUltimo("guitarrico")
        assertEquals(1, m.previstas(tras("ensayo", "del")).first().veces)
        m.olvida("Guitarrico")
        assertTrue(m.previstas(tras("ensayo", "del")).isEmpty())
        Memoria.espera()
        assertTrue(Memoria(a).previstas(tras("ensayo", "del")).isEmpty())
        repeat(3) { m.aprende(NgramContext.BEGINNING_OF_SENTENCE, "buenas") }
        assertEquals("buenas", con(NgramContext.BEGINNING_OF_SENTENCE, "").first())
        m.borraTodo(); Memoria.espera()
        assertTrue(!a.exists())
    }

    @Test fun noInsisteEnUnaCorreccionRechazada() {
        val a = File.createTempFile("memoria", ".tsv").also { it.delete() }
        val m = Memoria(a)
        m.acabada("Sire", "Aire", false, true)
        assertTrue(!m.respeta("sire"))
        m.aprende(tras("buenas", "noches"), "aire")
        m.olvidaLoUltimo("Aire") // se borra
        assertTrue(m.previstas(tras("buenas", "noches")).isEmpty()) // y no se aprende lo que no se quería
        assertTrue(m.respeta("Sire"))
        m.acabada("Sire", "Sire", false, true)
        assertTrue(m.respeta("sire"))
        m.acabada("cssa", "casa", false, true)
        m.olvidaLoUltimo("casa") // para poner «casas»: no hay que quedarse con «cssa»
        m.acabada("casas", "casas", false, true)
        assertTrue(!m.respeta("cssa"))
        m.acabada("ghge", "ghge", true, true) // elegida en la barra en vez de la corrección
        m.acabada("xire", "aire", false, true); m.olvidaLoUltimo("aire", true)
        Memoria.espera()
        Memoria(a).let { assertTrue(it.respeta("sire") && it.respeta("ghge") && it.respeta("xire")) }
        m.olvida("sire")
        assertTrue(!m.respeta("sire"))
    }

    @Test fun recuerdaLosFallosDeSiempre() {
        val a = File.createTempFile("memoria", ".tsv").also { it.delete() }
        val m = Memoria(a)
        m.acabada("hpla", "hola", false, true, true) // elegida en la barra
        assertEquals("hola" to 2, m.arreglo("Hpla"))
        m.empiezaABorrar("ensauo"); m.empiezaABorrar("ensa") // borrada letra a letra y arreglada
        m.acabada("ensayo", "ensayo", false, true)
        assertEquals("ensayo" to 1, m.arreglo("ensauo"))
        m.empiezaABorrar("mañana"); m.acabada("pasado", "pasado", false, true) // otra palabra, no un fallo
        assertEquals(null, m.arreglo("mañana"))
        m.acabada("marcia", "Marcial", false, true, true) // solo estaba sin acabar
        assertEquals(null, m.arreglo("marcia"))
        m.acabada("TOTALKEY", "TOTALKEY", false, true)
        Memoria.espera()
        Memoria(a).let { assertEquals("hola" to 2, it.arreglo("hpla")); assertEquals("TOTALKEY", it.enMayusculas("totalkey")) }
        m.acabada("totalkey", "totalkey", false, true)
        assertEquals(null, m.enMayusculas("totalkey"))
        m.olvida("hola")
        assertEquals(null, m.arreglo("hpla"))
    }

    @Test fun lasPalabrasDeSiempre() {
        val m = Memoria(null)
        fun ctx(vararg p: String) = helium314.keyboard.latin.NgramContext(*p.map { helium314.keyboard.latin.NgramContext.WordInfo(it) }.toTypedArray())
        val nada = ctx("nunca")
        assertEquals(null, m.rareza(nada, "Goku"))
        for (p in listOf("con", "de", "para")) m.aprende(ctx(p), "Goku")
        assertTrue(m.rareza(nada, "goku")!! < 120)
        assertEquals("Goku", m.habitual(nada, "gok"))
        repeat(2) { m.aprende(ctx("y"), "goku") }
        assertEquals("Goku", m.previstas(ctx("y")).single().palabra.replaceFirstChar { it.uppercase() })
        assertEquals("Goku", m.habitual(nada, "gok"))
        repeat(4) { m.aprende(ctx("y"), "gokart") }
        assertEquals(null, m.habitual(nada, "gok")) // hay dos que podrían ser
        repeat(2) { m.aprende(ctx("y"), "gok") }
        assertEquals(null, m.habitual(nada, "goku"))
        m.olvida("Goku")
        assertEquals(null, m.rareza(nada, "Goku"))
    }

    @Test fun unFalloMuyRepetidoNoSeOlvidaPorUnaVez() {
        val m = Memoria(null)
        repeat(3) { m.acabada("salido", "saludo", false, true, true) }
        assertEquals(6, m.arreglo("salido")!!.second)
        m.acabada("salido", "salido", true, true, true)
        assertEquals("saludo" to 4, m.arreglo("salido"))
        assertTrue(!m.respeta("salido"))
        m.acabada("salido", "salido", true, true, true)
        assertTrue(m.respeta("salido"))
    }

    @Test fun soloCorrigeLoParecido() {
        assertTrue(Frases.cerca("vmbiar", "cambiar"))
        assertTrue(Frases.cerca("ocmo", "cómo"))
        assertTrue(Frases.cerca("alser", "al ser"))
        assertTrue(!Frases.cerca("pendrive", "pendejos"))
        assertTrue(!Frases.cerca("preec", "preexista"))
    }

    @Test fun alActualizarSeConservanLosAjustes() {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        val p = c.prefs()
        p.edit().clear().putInt(Settings.PREF_VERSION_CODE, 1).putFloat(Settings.PREF_FONT_SCALE, 1.2f).putBoolean(Settings.PREF_SHOW_NUMBER_ROW, true).commit()
        val antes = p.all.toMap()
        checkVersionUpgrade(c)
        assertEquals(antes + (Settings.PREF_VERSION_CODE to helium314.keyboard.latin.BuildConfig.VERSION_CODE), p.all.toMap())
    }

    /** Los buscadores piden al teclado que no sugiera; como Gboard, se propone igual, pero sin cambiar nada solo. */
    @Test fun enLosBuscadoresSeProponeSinCorregir() {
        val c = org.robolectric.RuntimeEnvironment.getApplication()
        fun con(tipo: Int, accion: Int = 0) = SettingsValues(c, c.prefs(), c.resources,
            InputAttributes(EditorInfo().apply { inputType = tipo; imeOptions = accion; packageName = "prueba" }, false, c.packageName))
        val texto = InputType.TYPE_CLASS_TEXT
        con(texto or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS).let { assertTrue(it.mSuggestionsEnabled && it.needsToLookupSuggestions() && !it.mAutoCorrectEnabled) }
        con(texto).let { assertTrue(it.mSuggestionsEnabled && it.mAutoCorrectEnabled) }
        con(texto, EditorInfo.IME_ACTION_SEARCH).let { assertTrue(it.mSuggestionsEnabled && !it.mAutoCorrectEnabled) }
        con(texto or InputType.TYPE_TEXT_VARIATION_PASSWORD).let { assertTrue(!it.mSuggestionsEnabled && !it.needsToLookupSuggestions() && !it.mAutoCorrectEnabled) }
    }

    @Test fun numerosColados() {
        val es = java.util.Locale.forLanguageTag("es")
        Frases.pon(File("src/main/assets/frases/es.frases"))
        assertTrue(Frases.numeroColado(es, "suger3ncia", "sugerencia"))
        assertTrue(Frases.numeroColado(es, "cent4l", "central"))
        assertTrue(Frases.numeroColado(es, "v0y", "voy"))
        for ((a, b) in listOf("a55" to "art", "mp3" to "me", "10h" to "voy", "h2o" to "ho", "covid19" to "covid"))
            assertTrue(!Frases.numeroColado(es, a, b), a)
    }

    @Test fun risas() {
        assertEquals("jajaja", Risas.de("jajaja"))
        assertEquals("jajaja", Risas.de("jajaj"))
        assertEquals("jajaja", Risas.de("jaj"))
        assertEquals("jejeje", Risas.de("jejeje"))
        assertEquals("jajajajaja", Risas.de("jajajajaja"))
        assertEquals("jajajaja", Risas.de("jajsjsja"))
        assertEquals("jajajaja", Risas.de("jajsjaja"))
        assertEquals("jejejeje", Risas.de("Jejejeje"))
        for (p in listOf("jaja" to "jaja", "baja" to null, "trabajaja" to null, "jarja" to null, "hola" to null, "juanjo" to null))
            assertEquals(p.second, Risas.de(p.first), p.first)
        assertTrue(Risas.alargada("holaaa")); assertTrue(Risas.alargada("siiii")); assertTrue(!Risas.alargada("leer"))
        assertNull(Risas.de(""))
    }
}
