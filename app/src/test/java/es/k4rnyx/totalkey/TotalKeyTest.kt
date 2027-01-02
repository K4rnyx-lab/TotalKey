// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.edit
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.SuggestedWords
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.suggestions.SuggestionStripView
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Con CAPTURAS=/carpeta guarda además cómo se ve. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(shadows = [ShadowInputMethodService::class], qualifiers = TotalKeyTest.MOVIL)
class TotalKeyTest {
    private val switcher = KeyboardSwitcher.getInstance()
    private lateinit var ime: LatinIME
    private lateinit var vista: View

    private fun abre(tema: String = KeyboardTheme.THEME_DARK) {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app).grantPermissions(app.packageName + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION") // Android 6 en Robolectric
        ime = Robolectric.setupService(LatinIME::class.java)
        ime.prefs().edit { remove(Settings.PREF_SHOW_PC_KEYS); remove(Settings.PREF_FONT_SCALE); putString(Settings.PREF_THEME_COLORS, tema) }
        switcher.setThemeNeedsReload()
        vista = switcher.onCreateInputView(ime, false)
        ime.setInputView(vista)
        switcher.reloadMainKeyboard()
        ShadowLooper.idleMainLooper()
        coloca()
    }

    private fun coloca() {
        fun todas(v: View) { // fuera de una ventana de verdad los avisos de recolocar no suben solos
            v.forceLayout()
            if (v is ViewGroup) for (i in 0 until v.childCount) todas(v.getChildAt(i))
        }
        todas(vista)
        val dm = ime.resources.displayMetrics
        vista.measure(View.MeasureSpec.makeMeasureSpec(dm.widthPixels, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(dm.heightPixels, View.MeasureSpec.AT_MOST))
        vista.layout(0, 0, vista.measuredWidth, vista.measuredHeight)
    }

    private fun captura(nombre: String) {
        coloca()
        val dir = System.getenv("CAPTURAS") ?: return
        val b = Bitmap.createBitmap(vista.width, vista.height, Bitmap.Config.ARGB_8888)
        textos(vista).forEach { it.onPreDraw() } // en una ventana de verdad lo hace Android: centra los textos de una línea
        vista.draw(Canvas(b))
        File(dir, "$nombre.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun pon(code: Int) {
        ime.mKeyboardActionListener.onCodeInput(code, -2, -2, false)
        ShadowLooper.idleMainLooper()
    }

    private var reloj = 0L

    private fun toca(code: Int) {
        reloj += 200 // más cerca, el teclado lo toma por un rebote del dedo
        val k = switcher.keyboard!!.getKey(code)!!
        for (a in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP))
            switcher.mainKeyboardView.onTouchEvent(MotionEvent.obtain(reloj, reloj, a, k.x + k.width / 2f, k.y + k.height / 2f, 0))
    }

    private fun filas() = switcher.keyboard!!.sortedKeys.groupBy { it.y }.toSortedMap().values.toList()
    private fun boton() = vista.findViewById<TextView>(R.id.tk_boton_pc)
    private fun panel() = vista.findViewById<PanelHerramientas>(R.id.tk_herramientas)

    private fun textos(v: View): List<TextView> =
        if (v is ViewGroup) (0 until v.childCount).flatMap { textos(v.getChildAt(it)) } else listOfNotNull(v as? TextView)

    /** Los «+» y «−», por su descripción. */
    private fun signo(texto: Int): View {
        fun busca(v: View): View? = if (v.contentDescription == ime.getString(texto)) v
            else (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { busca(g.getChildAt(it)) } }
        return busca(panel())!!
    }
    private fun casilla(texto: Int) = textos(panel()).first { it.text == ime.getString(texto) }.parent as View

    @Config(qualifiers = MOVIL) @Test fun movilDePie() = repasa("movil-v", 3)
    @Config(qualifiers = MOVIL_TUMBADO) @Test fun movilTumbado() = repasa("movil-h", 0)
    @Config(qualifiers = TABLETA) @Test fun tabletaDePie() = repasa("tableta-v", 3)
    @Config(qualifiers = TABLETA_TUMBADA) @Test fun tabletaTumbada() = repasa("tableta-h", 1)
    @Config(qualifiers = MOVIL, sdk = [23]) @Test fun android5() = repasa("android5", 3)

    private fun repasa(nombre: String, filasDeMas: Int) {
        abre()
        assertEquals(5, filas().size)
        assertNull(switcher.keyboard!!.getKey(KeyCode.ESCAPE))
        val altoDeQ = switcher.keyboard!!.getKey('q'.code)!!.height
        assertTrue(boton().isShown || boton().visibility == View.VISIBLE)
        captura("$nombre-1")
        boton().performClick()
        ShadowLooper.idleMainLooper()
        assertEquals(5 + filasDeMas, filas().size)
        val pc = listOf(KeyCode.ESCAPE, KeyCode.TAB, KeyCode.CTRL, KeyCode.ALT, KeyCode.INSERT, KeyCode.FORWARD_DELETE,
            KeyCode.MOVE_START_OF_LINE, KeyCode.MOVE_END_OF_LINE, KeyCode.PAGE_UP, KeyCode.PAGE_DOWN, KeyCode.ARROW_LEFT,
            KeyCode.ARROW_RIGHT, KeyCode.ARROW_UP, KeyCode.ARROW_DOWN) + (KeyCode.F12..KeyCode.F1)
        for (c in pc) assertEquals(Key.BACKGROUND_TYPE_PC, assertNotNull(switcher.keyboard!!.getKey(c), "falta $c").backgroundType)
        // ninguna tecla se sale ni se pisa con la de al lado
        filas().forEach { f ->
            assertTrue(f.last().x + f.last().width <= switcher.keyboard!!.mOccupiedWidth + 1)
            f.zipWithNext { a, b -> assertTrue(a.x + a.width <= b.x + 1, "se pisan ${a.label} y ${b.label}") }
        }
        assertTrue(abs(switcher.keyboard!!.getKey('q'.code)!!.height - altoDeQ) <= altoDeQ / 8, "las letras cambian de alto")
        assertNotNull(switcher.keyboard!!.sortedKeys.firstOrNull { it.backgroundType == Key.BACKGROUND_TYPE_ACTION }, "falta Intro")
        captura("$nombre-2")
        pon(KeyCode.CTRL)
        assertTrue(switcher.keyboard!!.getKey(KeyCode.CTRL)!!.isLockedKey)
        captura("$nombre-3")
        pon(KeyCode.CTRL)
        pon(KeyCode.SYMBOL)
        captura("$nombre-4")
        toca(KeyCode.SHIFT)
        assertEquals(KeyboardElement.SYMBOLS_SHIFTED, switcher.keyboard!!.mId.element)
        captura("$nombre-4b")
        pon(KeyCode.ALPHA)
        assertTrue(switcher.keyboard!!.mId.element.isAlphabet)
        boton().performClick()
        ShadowLooper.idleMainLooper()
        assertEquals(5, filas().size)
        switcher.alternaHerramientas()
        assertEquals(View.VISIBLE, panel().visibility)
        captura("$nombre-5")
        // ningún rótulo del panel se corta
        textos(panel()).forEach { t -> assertTrue(t.layout.lineCount <= 2 && t.layout.getEllipsisCount(t.layout.lineCount - 1) == 0, "no cabe ${t.text}") }
        assertEquals(switcher.keyboard!!.mOccupiedHeight, panel().height)
        for ((i, p) in listOf(R.string.tk_tema, R.string.tk_tamano, R.string.tk_posicion, R.string.tk_idioma).withIndex()) {
            casilla(p).performClick()
            captura("$nombre-${6 + i}")
            casilla(R.string.tk_volver).performClick()
        }
        switcher.alternaHerramientas()
        assertEquals(View.GONE, panel().visibility)
    }

    /** Tumbado, con la cámara a un lado y la barra de Android al otro, las teclas han de caber enteras entre las dos. */
    @Config(qualifiers = MOVIL_TUMBADO, sdk = [35]) @Test fun juntoALaCamara() {
        abre()
        val izq = 89; val der = 126; val abajo = 40
        vista.dispatchApplyWindowInsets(android.view.WindowInsets.Builder()
            .setInsets(android.view.WindowInsets.Type.displayCutout(), android.graphics.Insets.of(izq, 0, 0, 0))
            .setInsets(android.view.WindowInsets.Type.navigationBars(), android.graphics.Insets.of(0, 0, der, abajo)).build())
        coloca()
        val marco = vista.findViewById<View>(R.id.main_keyboard_frame)
        assertEquals(izq to der, marco.paddingLeft to marco.paddingRight)
        val teclas = switcher.mainKeyboardView
        assertEquals(0 to 0, teclas.paddingLeft to teclas.paddingRight)
        assertEquals(abajo, teclas.paddingBottom)
        captura("camara")
    }

    @Test fun portapapelesDePie() = portapapeles("v")
    @Config(qualifiers = MOVIL_TUMBADO) @Test fun portapapelesTumbado() = portapapeles("h")

    /** Abrir, elegir varios, fijar, borrar (preguntando antes), apagar y volver. */
    private fun portapapeles(n: String) {
        abre()
        ime.prefs().edit { remove(Settings.PREF_ENABLE_CLIPBOARD_HISTORY) }
        val dao = helium314.keyboard.latin.database.ClipboardDao.getInstance(ime)!!
        dao.clear(); assertEquals(0, dao.count()) // lo que hayan copiado otras pruebas
        listOf("Calle Mayor, 12", "Ensayo el jueves a las ocho en el local", "https://www.example.org").forEachIndexed { i, t -> dao.addClip(System.currentTimeMillis() + i, false, t) }
        fun cabecera() = vista.findViewById<ViewGroup>(R.id.clipboard_strip).getChildAt(0) as ViewGroup
        fun boton(t: Int) = (0 until cabecera().childCount).map { cabecera().getChildAt(it) }
            .first { it.contentDescription == ime.getString(t) || (it as? TextView)?.text == ime.getString(t) }
        val lista = vista.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.clipboard_list)
        fun entrada(i: Int): View { coloca(); return lista.findViewHolderForAdapterPosition(i)!!.itemView }
        pon(KeyCode.CLIPBOARD)
        captura("porta-$n-1")
        assertEquals(3, lista.adapter!!.itemCount)
        boton(R.string.tk_elegir).performClick()
        entrada(0).performClick()
        entrada(1).performClick()
        captura("porta-$n-2")
        boton(R.string.tk_fijar).performClick()
        assertEquals(2, dao.getAll().count { it.isPinned })
        boton(R.string.tk_elegir).performClick()
        entrada(2).performClick()
        boton(R.string.tk_borrar).performClick()
        captura("porta-$n-3")
        assertEquals(3, dao.count()) // todavía pregunta
        boton(R.string.tk_cancelar).performClick()
        assertEquals(3, dao.count())
        boton(R.string.tk_borrar).performClick()
        boton(R.string.tk_borrar).performClick()
        assertEquals(2, dao.count())
        captura("porta-$n-4")
        boton(R.string.tk_porta_encendido).performClick()
        assertEquals(2, dao.count())
        boton(R.string.tk_volver).performClick()
        ShadowLooper.idleMainLooper()
        assertTrue(!switcher.isShowingClipboardHistory)
        ShadowLooper.idleMainLooper()
        pon(KeyCode.CLIPBOARD) // apagado también se abre, para poder encenderlo
        assertNotNull(boton(R.string.tk_porta_apagado))
        boton(R.string.tk_elegir).performClick()
        boton(R.string.tk_elegir_todos).performClick()
        boton(R.string.tk_borrar).performClick()
        boton(R.string.tk_borrar).performClick()
        assertEquals(0, dao.count())
        captura("porta-$n-5")
    }

    @Test fun partidoMovil() = partido("movil")
    @Config(qualifiers = MOVIL_TUMBADO) @Test fun partidoMovilTumbado() = partido("movil-h")
    @Config(qualifiers = TABLETA_TUMBADA) @Test fun partidoTableta() = partido("tableta-h")

    private fun partido(n: String) {
        abre()
        fun hueco() = switcher.keyboard!!.run { getKey('y'.code)!!.x - getKey('t'.code)!!.let { it.x + it.width } }
        val antes = hueco()
        fun elige(p: Int) {
            switcher.alternaHerramientas(); casilla(R.string.tk_posicion).performClick(); casilla(p).performClick()
            ShadowLooper.idleMainLooper()
        }
        elige(R.string.tk_pos_partido)
        captura("partido-$n")
        assertTrue(hueco() > antes + switcher.keyboard!!.mOccupiedWidth / 12, "no se parte: $antes ${hueco()}")
        boton().performClick(); ShadowLooper.idleMainLooper()
        captura("partido-$n-pc")
        boton().performClick(); ShadowLooper.idleMainLooper()
        elige(R.string.tk_pos_normal)
        assertEquals(antes, hueco())
    }

    @Test fun ordenDelPanel() = ordenDelPanel("orden-v")
    @Config(qualifiers = MOVIL_TUMBADO) @Test fun ordenDelPanelTumbado() = ordenDelPanel("orden-h")

    private fun ordenDelPanel(n: String) {
        abre()
        ime.prefs().edit { remove(PanelHerramientas.PREF_ORDEN) }
        fun conNombre(id: Int): View {
            fun busca(v: View): View? = if (v.contentDescription == ime.getString(id)) v
                else (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { busca(g.getChildAt(it)) } }
            return assertNotNull(busca(panel()))
        }
        fun rotulos() = textos(panel()).map { it.text.toString() }.drop(1)
        switcher.alternaHerramientas()
        captura("$n-1")
        val antes = rotulos()
        assertEquals(12, antes.size)
        conNombre(R.string.tk_orden).performClick()
        captura("$n-2")
        // el tema, al primer sitio
        val v = casilla(R.string.tk_tema); val a = casilla(R.string.tk_ajustes)
        fun sitio(w: View) = w.left.toFloat() to ((w.parent as View).top + w.top).toFloat()
        val (x1, y1) = sitio(v); val (x2, y2) = sitio(a)
        fun dedo(que: Int, x: Float, y: Float) = android.view.MotionEvent.obtain(0, 0, que, x, y, 0).let { (v.parent.parent as View).dispatchTouchEvent(it); it.recycle() }
        dedo(android.view.MotionEvent.ACTION_DOWN, x1 + 20, y1 + 20)
        dedo(android.view.MotionEvent.ACTION_MOVE, x2 + 20, y2 + 20)
        ShadowLooper.idleMainLooper()
        captura("$n-3")
        dedo(android.view.MotionEvent.ACTION_UP, x2 + 20, y2 + 20)
        ShadowLooper.idleMainLooper(400, java.util.concurrent.TimeUnit.MILLISECONDS)
        // sin aceptar, se puede seguir moviendo: el mismo, desde donde se ve ahora, y vuelta
        val rejilla = v.parent.parent as ViewGroup
        fun enRejilla(que: Int, x: Float, y: Float) = android.view.MotionEvent.obtain(0, 0, que, x, y, 0).let { rejilla.dispatchTouchEvent(it); it.recycle() }
        val fila = (a.parent as View)
        val cx = fila.left + a.left + a.width / 2f; val cy = fila.top + a.top + a.height / 2f
        val ancho = a.width + 2f * a.left
        for ((de, hasta) in listOf(cx to cx + 2 * ancho, cx + 2 * ancho to cx)) {
            enRejilla(android.view.MotionEvent.ACTION_DOWN, de, cy)
            enRejilla(android.view.MotionEvent.ACTION_MOVE, hasta, cy)
            enRejilla(android.view.MotionEvent.ACTION_UP, hasta, cy)
            ShadowLooper.idleMainLooper(400, java.util.concurrent.TimeUnit.MILLISECONDS)
            val primero = ime.prefs().getString(PanelHerramientas.PREF_ORDEN, "")!!.split(',').indexOf("tema")
            assertEquals(if (hasta == cx) 0 else 2, primero)
        }
        conNombre(R.string.tk_orden_hecho).performClick()
        val tema = ime.getString(R.string.tk_tema)
        assertEquals(listOf(tema) + (antes - tema), rotulos())
        switcher.cierraHerramientas(); switcher.alternaHerramientas()
        assertEquals(tema, rotulos().first())
        captura("$n-4")
        conNombre(R.string.tk_orden).performClick()
        conNombre(R.string.tk_como_al_principio).performClick()
        conNombre(R.string.tk_orden_hecho).performClick()
        assertEquals(antes, rotulos())
        casilla(R.string.tk_tamano).performClick() // y los iconos siguen haciendo lo suyo
        assertNotNull(conNombre(R.string.tk_teclas_mas))
    }

    @Test fun elTamanoSeVeEnLasTeclas() {
        abre()
        val alto = switcher.keyboard!!.mOccupiedHeight
        switcher.alternaHerramientas()
        casilla(R.string.tk_tamano).performClick()
        captura("tamano-1")
        assertTrue(panel().height < switcher.mainKeyboardView.height * 2 / 3)
        val mas = (0 until 2).map { (panel().getChildAt(it) as ViewGroup).getChildAt(3) }
        mas[0].performClick()
        ShadowLooper.idleMainLooper()
        assertTrue(switcher.keyboard!!.mOccupiedHeight > alto)
        repeat(5) { (panel().getChildAt(1) as ViewGroup).getChildAt(3).performClick() }
        captura("tamano-2")
    }

    @Test fun elGrosorSeVeEnLasTeclas() {
        abre()
        ime.prefs().edit { remove(Settings.PREF_TK_GROSOR) }
        fun tinta(n: Int): Int {
            ime.prefs().edit { putFloat(Settings.PREF_TK_GROSOR, Letra.grosorDePaso(n)) }
            switcher.reloadKeyboard(); ShadowLooper.idleMainLooper()
            captura("grosor$n")
            val v = switcher.mainKeyboardView
            val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(b))
            val p = IntArray(b.width * b.height); b.getPixels(p, 0, b.width, 0, 0, b.width, b.height)
            return p.count { android.graphics.Color.red(it) > 200 }
        }
        val t = listOf(-5, -2, 0, 3, 5).map { tinta(it) }
        assertEquals(t.sorted(), t)
        assertEquals(5, t.distinct().size)
        ime.prefs().edit { remove(Settings.PREF_TK_GROSOR) }
        switcher.reloadKeyboard()
        switcher.alternaHerramientas()
        casilla(R.string.tk_tamano).performClick()
        (panel().getChildAt(2) as ViewGroup).getChildAt(3).performClick(); ShadowLooper.idleMainLooper()
        assertEquals("+1", Letra.rotuloDeGrosor(ime.prefs().getFloat(Settings.PREF_TK_GROSOR, 0f)))
        assertEquals(2f, ime.prefs().getFloat(Settings.PREF_TK_GROSOR, 0f))
        captura("tamano-3")
        // los símbolos de las esquinas, también
        (panel().getChildAt(3) as ViewGroup).getChildAt(3).performClick(); ShadowLooper.idleMainLooper()
        assertEquals(1.05f, ime.prefs().getFloat(Settings.PREF_HINT_FONT_SCALE, 0f))
        casilla(R.string.tk_de_fabrica).performClick(); ShadowLooper.idleMainLooper()
        assertEquals(0f, ime.prefs().getFloat(Settings.PREF_HINT_FONT_SCALE, 0f))
        ime.prefs().edit { remove(Settings.PREF_TK_GROSOR) }
    }

    @Test fun primeroElSimboloDeLaEsquina() {
        abre()
        val lineas = ArrayList<String>()
        for (k in switcher.keyboard!!.sortedKeys) {
            val l = k.label ?: continue
            if (l.length != 1 || !l[0].isLetter()) continue
            val otros = k.popupKeys?.mapNotNull { it.mLabel }.orEmpty()
            lineas += "$l [${k.hintLabel}] ${otros.joinToString(" ")}"
            if (k.hintLabel != null) assertEquals(k.hintLabel, otros.first(), l)
        }
        System.getenv("CAPTURAS")?.let { File(it, "otros.txt").writeText(lineas.joinToString("\n")) }
        fun de(c: Char) = switcher.keyboard!!.sortedKeys.first { it.label?.lowercase() == c.toString() }.popupKeys!!.mapNotNull { it.mLabel?.lowercase() }
        assertEquals(listOf("@", "á", "ª"), de('a').take(3))
        assertEquals("é", de('e')[1])
        assertEquals(listOf("ú", "ü"), de('u').subList(1, 3))
    }

    @Test fun cambiarDeTemaNoEscondeElTeclado() {
        abre()
        switcher.alternaHerramientas()
        casilla(R.string.tk_tema).performClick()
        casilla(R.string.tk_tema_rosa).performClick()
        ShadowLooper.idleMainLooper()
        vista = generateSequence(switcher.mainKeyboardView as View) { it.parent as? View }.first { it is helium314.keyboard.latin.InputView }
        assertEquals(View.VISIBLE, panel().visibility)
        assertNotNull(casilla(R.string.tk_tema_rosa))
        captura("tema-en-el-sitio")
    }

    @Test fun numerosGrandes() {
        abre()
        switcher.alternaHerramientas(); switcher.cierraHerramientas()
        pon(KeyCode.NUMPAD)
        captura("numeros")
    }

    /** Un campo de texto de Android de los de verdad, que avisa de los cambios más tarde, como en el teléfono. */
    private fun campo(texto: String, cursor: Int): android.widget.EditText {
        val h = android.os.Handler(android.os.Looper.getMainLooper())
        val e = object : android.widget.EditText(ime) {
            var listo = false
            var a = 0; var b = 0
            override fun onSelectionChanged(ini: Int, fin: Int) {
                super.onSelectionChanged(ini, fin)
                if (!listo) return
                val (x, y) = a to b
                a = ini; b = fin
                val c = android.view.inputmethod.BaseInputConnection.getComposingSpanStart(editableText)
                val d = android.view.inputmethod.BaseInputConnection.getComposingSpanEnd(editableText)
                h.postDelayed({ ime.onUpdateSelection(x, y, ini, fin, c, d) }, 15)
            }
        }
        e.setText(texto); e.setSelection(cursor)
        e.a = cursor; e.b = cursor; e.listo = true
        val info = android.view.inputmethod.EditorInfo().apply { packageName = "com.ejemplo" }
        e.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        ShadowInputMethodService.deVerdad = e.onCreateInputConnection(info)
        info.initialSelStart = cursor; info.initialSelEnd = cursor
        ime.onStartInput(info, false); ime.onStartInputView(info, false)
        repeat(10) { ShadowLooper.idleMainLooper(60, java.util.concurrent.TimeUnit.MILLISECONDS) }
        return e
    }

    private fun pasa() = repeat(10) { ShadowLooper.idleMainLooper(60, java.util.concurrent.TimeUnit.MILLISECONDS) }

    @Test fun elEspacioSeVeEnUnCampoDeVerdad() {
        abre()
        fun elige(p: String) {
            ime.pickSuggestionManually(helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo(p, "", 100, helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo.KIND_CORRECTION,
                helium314.keyboard.latin.dictionary.Dictionary.DICTIONARY_USER_TYPED, 0, 0))
            pasa()
        }
        // al final, en una línea con otras debajo, delante de otra palabra y delante de un espacio
        for ((antes, detras) in listOf("" to "", "Hola " to "", "uno\n" to "\ntres", "uno " to "tres", "uno " to " tres", "uno " to ", tres")) {
            val e = campo(antes + detras, antes.length)
            for (c in "bue") { toca(c.code); pasa() }
            elige("buenas")
            println("ESPACIO [" + e.text + "] " + e.selectionStart)
            val esp = if (detras.firstOrNull() in listOf(' ', ',')) "" else " "
            assertEquals(antes + "buenas" + esp + detras, e.text.toString())
            assertEquals((antes + "buenas" + esp).length, e.selectionStart)
            if (esp.isEmpty()) continue
            elige("noches")
            assertEquals(antes + "buenas noches " + detras, e.text.toString())
            toca(','.code); pasa()
            assertEquals(antes + "buenas noches, " + detras, e.text.toString())
        }
        ShadowInputMethodService.deVerdad = null
    }

    @Test fun pegarYBorrarTodoSePuedenDeshacer() {
        abre()
        val tira = vista.findViewById<SuggestionStripView>(R.id.suggestion_strip_view)
        fun pastilla() = textos(tira.findViewById(R.id.suggestions_strip)).firstOrNull { it.text.toString() == ime.getString(R.string.tk_deshacer) }
        val e = campo("Hola, ", 6)
        Deshacer.pega(ime, "Calle Mayor, 12"); pasa()
        assertEquals("Hola, Calle Mayor, 12", e.text.toString())
        assertNotNull(pastilla())
        captura("deshacer")
        tira.findViewById<View>(R.id.tk_boton_esconder).let { b ->
                val r = android.graphics.Rect(0, 0, b.width, b.height)
                tira.offsetDescendantRectToMyCoords(b, r)
                assertTrue(b.visibility == View.VISIBLE && b.width > 0 && r.right <= tira.width, "esconder")
            }
        pastilla()!!.performClick(); pasa()
        assertEquals("Hola, ", e.text.toString())
        assertEquals(null, pastilla())
        assertEquals(View.VISIBLE, tira.findViewById<View>(R.id.tk_boton_esconder).visibility)
        // si se sigue escribiendo, se va
        Deshacer.pega(ime, "ya"); pasa()
        toca('x'.code); pasa()
        assertEquals(null, pastilla())
        // y se va sola
        Deshacer.pega(ime, "ya"); ShadowLooper.idleMainLooper(9, java.util.concurrent.TimeUnit.SECONDS)
        assertEquals(null, pastilla())

        e.setText("Un mensaje\nlargo del que me arrepiento"); e.setSelection(5); pasa()
        fun boton(id: Int) = textos(tira.findViewById(R.id.suggestions_strip)).firstOrNull { it.text.toString() == ime.getString(id) }
        fun borra(vez: Int) { ime.mKeyboardActionListener.onPressKey(KeyCode.DELETE, vez, 1, helium314.keyboard.event.HapticEvent.NO_HAPTICS); ime.mKeyboardActionListener.onCodeInput(KeyCode.DELETE, -1, -1, vez > 0); pasa() }
        borra(0)
        assertEquals("Un mnsaje\nlargo del que me arrepiento".length, e.text.length)
        assertEquals(null, boton(R.string.tk_borrar_todo)) // con un toque no sale
        for (i in 1..3) borra(i)
        assertNotNull(boton(R.string.tk_borrar_todo))
        captura("borrar-todo")
        assertTrue(e.text.isNotEmpty())
        boton(R.string.tk_borrar_todo)!!.performClick(); pasa()
        assertEquals("", e.text.toString())
        captura("borrado")
        ShadowLooper.idleMainLooper(20, java.util.concurrent.TimeUnit.SECONDS)
        pastilla()!!.performClick(); pasa()
        assertEquals("Un mensaje\nlargo del que me arrepiento", e.text.toString())
        // si no se toca, se va, y no se borra más
        for (i in 0..5) borra(i)
        val queda = e.text.toString()
        ShadowLooper.idleMainLooper(7, java.util.concurrent.TimeUnit.SECONDS)
        assertEquals(null, boton(R.string.tk_borrar_todo))
        assertEquals(queda, e.text.toString())
        // borrando hasta el final tampoco se queda
        e.setText("abcd"); e.setSelection(4); pasa()
        for (i in 0..6) borra(i)
        assertEquals(null, boton(R.string.tk_borrar_todo))
        ShadowInputMethodService.deVerdad = null
    }

    @Test fun conUnaPastillaSeVeElBotonDePc() {
        abre()
        val tira = vista.findViewById<SuggestionStripView>(R.id.suggestion_strip_view)
        val cb = ime.getSystemService(android.content.ClipboardManager::class.java)
        fun mira(n: String) {
            coloca()
            captura(n)
            tira.findViewById<View>(R.id.tk_boton_esconder).let { b ->
                val r = android.graphics.Rect(0, 0, b.width, b.height)
                tira.offsetDescendantRectToMyCoords(b, r)
                assertTrue(b.visibility == View.VISIBLE && b.width > 0 && r.right <= tira.width, n)
            }
            tira.findViewById<View>(R.id.tk_boton_pc).let { b ->
                val r = android.graphics.Rect(0, 0, b.width, b.height)
                tira.offsetDescendantRectToMyCoords(b, r)
                val f = android.graphics.Rect(0, 0, 0, 0).also { f -> tira.findViewById<View>(R.id.suggestions_strip).let { f.set(0, 0, it.width, it.height); tira.offsetDescendantRectToMyCoords(it, f) } }
                assertTrue(b.visibility == View.VISIBLE && b.width > 0 && r.right <= tira.width && f.right <= r.left, n)
            }
        }
        for ((n, t) in listOf("corta" to "hola", "larga" to "Mañana tenemos ensayo a las ocho en el local de siempre, no faltéis ninguno que es el último")) {
            cb.setPrimaryClip(android.content.ClipData.newPlainText("", t))
            ShadowLooper.idleMainLooper()
            assertTrue(ime.tryShowClipboardSuggestion())
            mira("pastilla-$n")
        }
        // las de contraseñas y códigos del sistema
        tira.setExternalSuggestionView(android.widget.HorizontalScrollView(ime).apply {
            addView(android.widget.TextView(ime).apply { text = "un código muy largo ".repeat(12) })
        }, true)
        ShadowLooper.idleMainLooper()
        coloca(); ShadowLooper.idleMainLooper()
        mira("pastilla-sistema")
    }

    @Test fun loCopiadoSeQuedaHastaEscribir() = loCopiado("copiado")
    @Config(qualifiers = TABLETA_TUMBADA, sdk = [23, 35]) @Test fun loCopiadoEnLaTableta() = loCopiado("copiado-tableta")

    private fun loCopiado(n: String) {
        abre()
        val franja = vista.findViewById<ViewGroup>(R.id.suggestions_strip)
        fun hay() = textos(franja).any { it.text.toString() == "Calle Mayor, 12" }
        ime.setNeutralSuggestionStrip()
        assertTrue(!hay())
        val porta = ime.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        porta.setPrimaryClip(android.content.ClipData.newPlainText("", "Calle Mayor, 12"))
        ime.setNeutralSuggestionStrip()
        assertTrue(hay())
        captura(n)
        ime.setNeutralSuggestionStrip()
        assertTrue(hay())
        toca('h'.code)
        ShadowLooper.idleMainLooper()
        ime.setNeutralSuggestionStrip()
        assertTrue(!hay())
    }

    @Test fun losNumerosNoSeCorrigen() {
        abre()
        ShadowInputMethodService.reset()
        for (c in "10h ") toca(c.code)
        ShadowLooper.idleMainLooper()
        assertEquals("10h ", ShadowInputMethodService.text)
    }

    @Test fun escribirDaTexto() {
        abre()
        ShadowInputMethodService.reset()
        toca('h'.code); toca('o'.code)
        assertEquals("ho", ShadowInputMethodService.text)
    }

    @Test fun losAtajosSeVanAlEscribir() {
        abre()
        val franja = vista.findViewById<ViewGroup>(R.id.suggestions_strip)
        val tira = vista.findViewById<SuggestionStripView>(R.id.suggestion_strip_view)
        fun rotulos() = (0 until franja.childCount).mapNotNull { franja.getChildAt(it).contentDescription?.toString() }
        val atajos = listOf("Ajustes", "Portapapeles", "Dictar")
        fun palabras(estilo: Int) = SuggestedWords(listOf("ho", "hola", "hora", "hoy").mapTo(ArrayList()) {
            SuggestedWords.SuggestedWordInfo(it, "", 1000, SuggestedWords.SuggestedWordInfo.KIND_CORRECTION, helium314.keyboard.latin.dictionary.Dictionary.DICTIONARY_USER_TYPED, 0, 0)
        }, null, null, false, false, false, estilo, 1)
        assertEquals(atajos, rotulos())
        tira.setSuggestions(palabras(SuggestedWords.INPUT_STYLE_BEGINNING_OF_SENTENCE_PREDICTION), false)
        assertEquals(atajos, rotulos()) // aún no se ha escrito nada
        captura("atajos")
        tira.campoVacio = false
        tira.setSuggestions(palabras(SuggestedWords.INPUT_STYLE_TYPING), false)
        assertTrue(textos(franja).any { it.text.toString() == "hola" })
        assertTrue(rotulos().none { it in atajos })
        captura("atajos2")
        tira.setSuggestions(SuggestedWords.getEmptyInstance(), false)
        assertEquals(atajos, rotulos())
    }

    @Test fun introCambiaDeLineaEnLosMensajes() {
        abre()
        val texto = android.text.InputType.TYPE_CLASS_TEXT
        val varias = texto or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
        fun accion(tipo: Int, opciones: Int, app: String = "com.ejemplo") = helium314.keyboard.latin.utils.InputTypeUtils.getImeOptionsActionIdFromEditorInfo(
            android.view.inputmethod.EditorInfo().apply { inputType = tipo; imeOptions = opciones; packageName = app })
        val nada = android.view.inputmethod.EditorInfo.IME_ACTION_NONE
        val enviar = android.view.inputmethod.EditorInfo.IME_ACTION_SEND
        val hecho = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
        val buscar = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
        assertEquals(nada, accion(varias, enviar))
        assertEquals(nada, accion(varias, hecho))
        assertEquals(buscar, accion(varias, buscar))
        assertEquals(enviar, accion(texto, enviar)) // en una sola línea no cabe otra
        assertEquals(nada, accion(texto, hecho, "com.whatsapp")) // el pie de foto
        assertEquals(buscar, accion(texto, buscar, "com.whatsapp"))
        val clave = texto or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        assertEquals(hecho, accion(clave, hecho, "com.whatsapp"))
        ime.prefs().edit { putBoolean(Settings.PREF_ENTER_NEW_LINE, false) }
        ShadowLooper.idleMainLooper()
        assertEquals(enviar, accion(varias, enviar))
        ime.prefs().edit { remove(Settings.PREF_ENTER_NEW_LINE) }
        ShadowLooper.idleMainLooper()
    }

    private fun sitio(tipo: Int, opciones: Int, app: String = "com.ejemplo", pista: String? = null) = android.view.inputmethod.EditorInfo().apply {
        inputType = tipo; imeOptions = opciones; packageName = app; hintText = pista
    }

    @Test fun laTeclaDeAceptarSaleAunqueNoLaPidan() {
        abre()
        val texto = android.text.InputType.TYPE_CLASS_TEXT
        val varias = texto or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
        val sin = android.view.inputmethod.EditorInfo.IME_FLAG_NO_ENTER_ACTION
        val (libre, nada, ir, buscar, enviar) = listOf(0, 1, 2, 3, 4)
        fun tecla(t: Int, o: Int, app: String = "com.ejemplo", pista: String? = null) = Aceptar.tecla(sitio(t, o, app, pista))
        fun accion(t: Int, o: Int, app: String = "com.ejemplo", pista: String? = null) = Aceptar.accion(sitio(t, o, app, pista))
        fun larga(t: Int, o: Int, app: String = "com.ejemplo", pista: String? = null) = Aceptar.ofreceEnviar(sitio(t, o, app, pista))
        // lo que pide la aplicación no se toca
        for (a in 2..7) { assertEquals(a, tecla(texto, a)); assertEquals(a, accion(texto, a)); assertTrue(!larga(texto, a)) }
        // una línea y nada pedido: flecha, o lupa si es un buscador
        assertEquals(ir, tecla(texto, libre)); assertEquals(libre, accion(texto, libre))
        assertEquals(ir, tecla(texto, nada)); assertEquals(ir, accion(texto, sin))
        assertEquals(ir, tecla(android.text.InputType.TYPE_CLASS_NUMBER, libre))
        assertEquals(enviar, tecla(texto, enviar or sin))
        for (p in listOf("Buscar", "Busca en ajustes", "Búsqueda", "🔍 Buscar…", "Search")) assertEquals(buscar, tecla(texto, libre, pista = p))
        for (p in listOf("Nombre", "Pregunta o busca", "Busto", "Mensaje")) assertEquals(ir, tecla(texto, libre, pista = p))
        assertEquals(buscar, tecla(varias, sin, pista = "Buscar")); assertEquals(buscar, accion(varias, sin, pista = "Buscar"))
        assertEquals(buscar, tecla(varias, buscar or sin))
        // mensajes: Intro cambia de línea, y enviar al dejarla pulsada si la aplicación no lleva botón
        for (o in listOf(sin, enviar, enviar or sin, libre)) {
            assertEquals(nada, accion(varias, o)); assertTrue(larga(varias, o))
            assertEquals(nada, accion(varias, o, "com.whatsapp")); assertTrue(!larga(varias, o, "com.whatsapp"))
        }
        assertEquals(enviar, Aceptar.envio(sitio(varias, sin)))
        assertEquals(nada, accion(texto, enviar, "com.whatsapp")) // el pie de foto
        // un terminal no es una casilla
        assertEquals(nada, tecla(0, nada)); assertTrue(!larga(0, nada))
        // el teclado se rehace al pasar de una casilla a otra que solo cambia en la pista
        assertTrue(!helium314.keyboard.keyboard.KeyboardId.equivalentEditorInfoForKeyboard(sitio(texto, libre), sitio(texto, libre, pista = "Buscar")))
        // y se ve en la tecla
        fun intro(e: android.view.inputmethod.EditorInfo, n: String): helium314.keyboard.keyboard.Key {
            switcher.reloadMainKeyboard(); ShadowLooper.idleMainLooper()
            switcher.loadKeyboard(e, helium314.keyboard.latin.settings.Settings.getValues(), 0, null, null); ShadowLooper.idleMainLooper()
            val k = switcher.keyboard!!.sortedKeys.first { it.code == '\n'.code }
            captura("aceptar-$n")
            return k
        }
        assertEquals("search_key", intro(sitio(texto, libre, pista = "Buscar"), "lupa").iconName)
        assertEquals("go_key", intro(sitio(texto, libre), "flecha").iconName)
        val m = intro(sitio(varias, sin), "mensaje")
        assertEquals("enter_key", m.iconName)
        assertEquals(KeyCode.ENVIAR, m.popupKeys!!.last().mCode); assertEquals("send_key", m.popupKeys!!.last().mIconName)
        val w = intro(sitio(varias, sin, "com.whatsapp"), "whatsapp")
        assertTrue(w.popupKeys!!.none { it.mCode == KeyCode.ENVIAR })
    }

    /** Con el dedo: tocar Intro baja de línea; dejarlo pulsado e ir hasta el avión, a la izquierda, envía; soltar sin moverse, no. */
    private fun dejaPulsadoIntro(n: String) {
        abre()
        val e = campo("Hola", 4)
        val llegado = ArrayList<Int>()
        ShadowInputMethodService.casilla = sitio(e.inputType, android.view.inputmethod.EditorInfo.IME_FLAG_NO_ENTER_ACTION)
        ShadowInputMethodService.casilla!!.let { it.initialSelStart = 4; it.initialSelEnd = 4; ime.onStartInput(it, false); ime.onStartInputView(it, false); pasa() }
        e.setOnEditorActionListener { _, que, _ -> llegado.add(que); true }
        fun intro() = switcher.keyboard!!.sortedKeys.first { it.code == '\n'.code }
        toca('\n'.code); pasa();
        assertEquals("Hola\n", e.text.toString()); assertTrue(llegado.isEmpty())
        val v = switcher.mainKeyboardView
        fun pulsa(): Pair<Float, Float> {
            reloj += 4000
            val k = intro(); val x = k.x + k.width / 2f; val y = k.y + k.height / 2f
            v.onTouchEvent(MotionEvent.obtain(reloj, reloj, MotionEvent.ACTION_DOWN, x, y, 0))
            ShadowLooper.idleMainLooper(900, java.util.concurrent.TimeUnit.MILLISECONDS)
            assertTrue(v.isShowingPopupKeysPanel)
            return x to y
        }
        fun mueve(que: Int, x: Float, y: Float, t: Long) = v.onTouchEvent(MotionEvent.obtain(reloj, reloj + t, que, x, y, 0))
        val (x, y) = pulsa()
        val placa = v.javaClass.getDeclaredField("mPopupKeysPanel").apply { isAccessible = true }.get(v) as helium314.keyboard.keyboard.PopupKeysKeyboardView
        val teclas = placa.keyboard!!.sortedKeys
        val avion = teclas.first { it.code == KeyCode.ENVIAR }
        assertEquals(teclas.minOf { it.x }, avion.x)
        val aQue = teclas.first { it === teclas.maxBy { k -> k.x } }.code
        System.getenv("CAPTURAS")?.let { dir ->
            coloca()
            val p = v.javaClass.getDeclaredField("mDrawingPreviewPlacerView").apply { isAccessible = true }.get(v) as ViewGroup
            val b = Bitmap.createBitmap(vista.width, vista.height, Bitmap.Config.ARGB_8888); val c = Canvas(b)
            vista.draw(c)
            p.measure(View.MeasureSpec.makeMeasureSpec(vista.width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(vista.height, View.MeasureSpec.EXACTLY))
            p.layout(0, 0, vista.width, vista.height)
            p.draw(c)
            File(dir, "aceptar-larga-$n.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        // hasta el avión, pasando de las coordenadas del teclado a las de la placa
        val dx = placa.translateX(0); val dy = placa.translateY(0)
        val ax = (avion.x + avion.width / 2 - dx).toFloat(); val ay = (avion.y + avion.height / 2 - dy).toFloat()
        for (p in 1..8) mueve(MotionEvent.ACTION_MOVE, x + (ax - x) * p / 8, y + (ay - y) * p / 8, 900L + p * 20)
        mueve(MotionEvent.ACTION_UP, ax, ay, 1100); pasa()
        assertEquals(listOf(android.view.inputmethod.EditorInfo.IME_ACTION_SEND), llegado)
        assertEquals("Hola\n", e.text.toString())
        // soltar sin moverse no envía
        assertTrue(aQue != KeyCode.ENVIAR)
        val (x2, y2) = pulsa()
        mueve(MotionEvent.ACTION_UP, x2, y2, 900); pasa()
        ShadowInputMethodService.casilla = null
        assertEquals(1, llegado.size)
    }
    @Config(qualifiers = MOVIL) @Test fun dejarPulsadoIntroMovil() = dejaPulsadoIntro("v")
    @Config(qualifiers = MOVIL_TUMBADO) @Test fun dejarPulsadoIntroTumbado() = dejaPulsadoIntro("h")
    @Config(qualifiers = TABLETA) @Test fun dejarPulsadoIntroTableta() = dejaPulsadoIntro("t")
    @Config(qualifiers = TABLETA_TUMBADA) @Test fun dejarPulsadoIntroTabletaTumbada() = dejaPulsadoIntro("th")

    /** En las casillas de números, fechas y horas: dos puntos, espacio y letras. */
    private fun casillaDeNumeros(n: String) {
        abre()
        val e = campo("", 0)
        // en estas casillas las cifras van como teclas, y el campo de la prueba no está en ninguna ventana que las reparta
        ShadowInputMethodService.deVerdad = object : android.view.inputmethod.InputConnectionWrapper(ShadowInputMethodService.deVerdad, false) {
            override fun sendKeyEvent(k: android.view.KeyEvent) =
                if (k.keyCode !in android.view.KeyEvent.KEYCODE_0..android.view.KeyEvent.KEYCODE_9) super.sendKeyEvent(k)
                else k.action != android.view.KeyEvent.ACTION_DOWN || commitText(('0' + (k.keyCode - android.view.KeyEvent.KEYCODE_0)).toString(), 1)
        }
        val clases = listOf(android.text.InputType.TYPE_CLASS_NUMBER, android.text.InputType.TYPE_CLASS_DATETIME,
            android.text.InputType.TYPE_CLASS_DATETIME or android.text.InputType.TYPE_DATETIME_VARIATION_DATE,
            android.text.InputType.TYPE_CLASS_DATETIME or android.text.InputType.TYPE_DATETIME_VARIATION_TIME)
        fun entra(tipo: Int, otra: Boolean) {
            val i = sitio(tipo, 5); ShadowInputMethodService.casilla = i
            i.initialSelStart = e.selectionStart; i.initialSelEnd = e.selectionEnd
            ime.onStartInput(i, otra); ime.onStartInputView(i, otra); pasa()
        }
        fun hay(c: Int) = switcher.keyboard!!.sortedKeys.any { it.code == c }
        fun elemento() = switcher.keyboard!!.mId.element
        for (tipo in clases) {
            e.setText(""); pasa(); entra(tipo, false)
            assertEquals(helium314.keyboard.keyboard.KeyboardElement.NUMBER, elemento())
            if (tipo == clases[1]) captura("numero-$n")
            for (c in "2:35 1/4-6.7,8") { toca(c.code); pasa() }
            assertEquals("2:35 1/4-6.7,8", e.text.toString())
            toca(KeyCode.SYMBOL_ALPHA); pasa()
            assertTrue(elemento().isAlphabet && hay('q'.code))
            entra(tipo, true) // la aplicación avisa otra vez de la misma casilla: no se pierden las letras
            assertTrue(elemento().isAlphabet)
            toca('h'.code); pasa(); toca(' '.code); pasa(); toca('m'.code); pasa()
            assertEquals("2:35 1/4-6.7,8h m", e.text.toString())
            toca(KeyCode.SYMBOL_ALPHA); pasa()
            assertEquals(helium314.keyboard.keyboard.KeyboardElement.NUMBER, elemento())
            toca('9'.code); pasa(); toca(' '.code); pasa()
            assertEquals(helium314.keyboard.keyboard.KeyboardElement.NUMBER, elemento())
            toca(KeyCode.SYMBOL_ALPHA); pasa(); assertTrue(elemento().isAlphabet)
            entra(tipo, false) // otra casilla: otra vez los números
            assertEquals(helium314.keyboard.keyboard.KeyboardElement.NUMBER, elemento())
        }
        // y el que se abre a mano
        entra(android.text.InputType.TYPE_CLASS_TEXT, false)
        pon(KeyCode.NUMPAD); captura("numpad-$n")
        assertTrue(hay(':'.code) && hay(' '.code) && hay(KeyCode.ALPHA))
        entra(android.text.InputType.TYPE_CLASS_PHONE, false); captura("telefono-$n"); assertTrue(hay(' '.code))
        ShadowInputMethodService.casilla = null
    }
    @Config(qualifiers = MOVIL) @Test fun casillaDeNumerosMovil() = casillaDeNumeros("v")
    @Config(qualifiers = MOVIL_TUMBADO) @Test fun casillaDeNumerosTumbado() = casillaDeNumeros("h")
    @Config(qualifiers = TABLETA) @Test fun casillaDeNumerosTableta() = casillaDeNumeros("t")

    @Test fun conAlgoSeleccionadoSePuedeTraducir() {
        abre()
        val tira = vista.findViewById<SuggestionStripView>(R.id.suggestion_strip_view)
        val franja = vista.findViewById<ViewGroup>(R.id.suggestions_strip)
        fun rotulos() = (0 until franja.childCount).mapNotNull { franja.getChildAt(it).contentDescription?.toString() }
        tira.setSuggestions(SuggestedWords.getEmptyInstance(), false)
        tira.cambiaSeleccion(true)
        assertEquals(listOf("Ajustes", "Portapapeles", "Traducir", "Dictar"), rotulos())
        coloca()
        captura("traducir")
        tira.cambiaSeleccion(false)
        assertEquals(listOf("Ajustes", "Portapapeles", "Dictar"), rotulos())
        val con = Traductor.intentos("hola y adiós", true, "es"); val sin = Traductor.intentos("hola y adiós", false, "es")
        for (l in listOf(con, sin)) {
            assertTrue(l.dropLast(1).all { it.`package` == "com.google.android.apps.translate" })
            assertEquals(null, l.last().`package`) // el navegador
        }
        assertEquals(android.content.Intent.ACTION_SEND to "hola y adiós", sin.first().let { it.action to it.getStringExtra(android.content.Intent.EXTRA_TEXT) })
        assertEquals("hola y adiós", sin[1].data!!.getQueryParameter("text"))
        assertEquals("es" to "en", sin[1].data!!.let { it.getQueryParameter("sl") to it.getQueryParameter("tl") })
        if (android.os.Build.VERSION.SDK_INT >= 23) assertEquals(android.content.Intent.ACTION_PROCESS_TEXT, con.first().action)
    }

    private fun copia(t: String) {
        (ime.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("", t))
        pasa()
    }

    @Test fun laTraduccionCopiadaSePoneSola() {
        abre()
        val e = campo("uno\nensayo\ntres", 0)
        fun vuelve() { e.selectAll().let { e.setSelection(4, 10) }; pasa(); val i = ime.currentInputEditorInfo; ime.onStartInput(i, false); ime.onStartInputView(i, false); pasa() }
        e.setSelection(4, 10); pasa()
        ime.traduceLoSeleccionado()
        copia("ensayo") // la de arriba, que es la misma
        vuelve()
        assertEquals("uno\nensayo\ntres", e.text.toString())
        ime.traduceLoSeleccionado()
        copia("rehearsal")
        vuelve()
        assertEquals("uno\nrehearsal\ntres", e.text.toString())
        val tira = vista.findViewById<ViewGroup>(R.id.suggestions_strip)
        textos(tira).first { it.text.toString() == ime.getString(R.string.tk_deshacer) }.performClick(); pasa()
        assertEquals("uno\nensayo\ntres", e.text.toString())
        // lo que se copie otro día no cambia nada
        copia("otra cosa"); vuelve()
        assertEquals("uno\nensayo\ntres", e.text.toString())
        ShadowInputMethodService.deVerdad = null
    }

    @Test fun loCopiadoVuelveSiNoSeHaPegado() {
        abre()
        val e = campo("", 0)
        val tira = vista.findViewById<ViewGroup>(R.id.suggestions_strip)
        fun hay() = textos(tira).any { it.text.toString() == "Calle Mayor, 12" }
        fun reabre() { val i = ime.currentInputEditorInfo; ime.onStartInput(i, false); ime.onStartInputView(i, false); pasa() }
        copia("Calle Mayor, 12"); ime.setNeutralSuggestionStrip(); pasa()
        assertTrue(hay())
        for (c in "ho") { toca(c.code); pasa() }
        assertTrue(!hay())
        reabre()
        assertTrue(hay()) // al volver a abrir el teclado
        toca('l'.code); pasa()
        assertTrue(!hay())
        while (e.text.isNotEmpty()) { ime.mKeyboardActionListener.onCodeInput(KeyCode.DELETE, -1, -1, false); pasa() }
        ime.mHandler.postUpdateSuggestionStrip(SuggestedWords.INPUT_STYLE_NONE); pasa()
        assertTrue(hay()) // al borrarlo todo
        e.setText("hola"); e.setSelection(4); pasa(); ime.setNeutralSuggestionStrip(); pasa()
        e.setSelection(0, 4); pasa()
        assertTrue(!hay()) // con algo seleccionado va Traducir
        assertTrue((0 until tira.childCount).any { tira.getChildAt(it).contentDescription == "Traducir" })
        e.setSelection(4); pasa(); ime.setNeutralSuggestionStrip(); pasa()
        assertTrue(hay())
        e.setText(""); pasa()
        textos(tira).first { it.text.toString() == "Calle Mayor, 12" }.performClick(); pasa()
        assertEquals("Calle Mayor, 12", e.text.toString())
        ShadowLooper.idleMainLooper(9, java.util.concurrent.TimeUnit.SECONDS)
        reabre()
        assertTrue(!hay()) // ya pegado, no
        ShadowInputMethodService.deVerdad = null
    }

    @Test fun lasTresSugerenciasSeVenConElPanelAbierto() {
        abre()
        val lista = listOf("cas", "casa", "casas", "caso").mapTo(ArrayList()) {
            SuggestedWords.SuggestedWordInfo(it, "", 1000, SuggestedWords.SuggestedWordInfo.KIND_CORRECTION, helium314.keyboard.latin.dictionary.Dictionary.DICTIONARY_USER_TYPED, 0, 0)
        }
        coloca()
        vista.findViewById<SuggestionStripView>(R.id.suggestion_strip_view)
            .setSuggestions(SuggestedWords(lista, null, lista[0], false, false, false, SuggestedWords.INPUT_STYLE_TYPING, 1), false)
        switcher.alternaHerramientas()
        captura("sugerencias")
        val vistas = textos(vista).filter { it.isShown || it.width > 0 }.map { it.text.toString() }
        for (p in listOf("casa", "casas", "caso")) assertTrue(p in vistas, "no se ve $p en $vistas")
        assertEquals(View.VISIBLE, panel().visibility)
    }

    @Test fun ctrlSeSueltaTrasLaTecla() {
        abre()
        boton().performClick()
        ShadowLooper.idleMainLooper()
        toca(KeyCode.CTRL)
        assertTrue(switcher.keyboard!!.getKey(KeyCode.CTRL)!!.isLockedKey)
        toca('c'.code)
        assertTrue(!switcher.keyboard!!.getKey(KeyCode.CTRL)!!.isLockedKey)
    }

    private fun teclasMandadas() = ShadowInputMethodService.teclas
        .map { (if (it.action == KeyEvent.ACTION_DOWN) "+" else "-") + it.keyCode + (if (it.isShiftPressed) "s" else "") + (if (it.isCtrlPressed) "c" else "") }
        .also { ShadowInputMethodService.teclas.clear() }

    @Test fun loQueMandanLasTeclasDePC() {
        abre()
        boton().performClick()
        ShadowLooper.idleMainLooper()
        teclasMandadas()
        val esperadas = mapOf(KeyCode.ESCAPE to KeyEvent.KEYCODE_ESCAPE, KeyCode.TAB to KeyEvent.KEYCODE_TAB, KeyCode.INSERT to KeyEvent.KEYCODE_INSERT, KeyCode.FORWARD_DELETE to KeyEvent.KEYCODE_FORWARD_DEL,
            KeyCode.MOVE_START_OF_LINE to KeyEvent.KEYCODE_MOVE_HOME, KeyCode.MOVE_END_OF_LINE to KeyEvent.KEYCODE_MOVE_END, KeyCode.PAGE_UP to KeyEvent.KEYCODE_PAGE_UP,
            KeyCode.PAGE_DOWN to KeyEvent.KEYCODE_PAGE_DOWN, KeyCode.ARROW_LEFT to KeyEvent.KEYCODE_DPAD_LEFT, KeyCode.ARROW_RIGHT to KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyCode.ARROW_UP to KeyEvent.KEYCODE_DPAD_UP, KeyCode.ARROW_DOWN to KeyEvent.KEYCODE_DPAD_DOWN) + (1..12).associate { (KeyCode.F1 - it + 1) to (KeyEvent.KEYCODE_F1 + it - 1) }
        for ((c, n) in esperadas) {
            pon(c)
            assertEquals(listOf("+$n", "-$n"), teclasMandadas())
        }
        toca(KeyCode.CTRL); toca('c'.code)
        assertEquals(KeyEvent.KEYCODE_C.let { listOf("+${it}c", "-${it}c") }, teclasMandadas())
    }

    @Test fun mayusYFlechasSeleccionan() {
        abre()
        boton().performClick()
        ShadowLooper.idleMainLooper()
        teclasMandadas()
        toca(KeyCode.SHIFT)
        val una = KeyEvent.KEYCODE_SHIFT_LEFT.let { m -> KeyEvent.KEYCODE_DPAD_RIGHT.let { d -> listOf("+${m}s", "+${d}s", "-${d}s", "-$m") } }
        repeat(3) {
            toca(KeyCode.ARROW_RIGHT)
            switcher.updateShiftState(0, null) // lo que pasa cuando la aplicación avisa de que el cursor se ha movido
            ShadowLooper.idleMainLooper()
            assertEquals(una, teclasMandadas(), "flecha ${it + 1}")
        }
    }

    @Test fun temas() {
        abre()
        for (t in listOf(KeyboardTheme.THEME_LIGHT, KeyboardTheme.THEME_BLACK, KeyboardTheme.THEME_OCEAN, KeyboardTheme.THEME_PINK,
                KeyboardTheme.THEME_FOREST, KeyboardTheme.THEME_VIOLETTE, KeyboardTheme.THEME_SAND, KeyboardTheme.THEME_CHOCOLATE)) {
            abre(t)
            boton().performClick()
            ShadowLooper.idleMainLooper()
            captura("tema-$t")
        }
    }

    companion object {
        const val MOVIL = "es-w411dp-h891dp-normal-long-notround-port-notnight-420dpi"
        const val MOVIL_TUMBADO = "es-w891dp-h411dp-normal-long-notround-land-notnight-420dpi"
        const val TABLETA = "es-w800dp-h1280dp-xlarge-notlong-notround-port-notnight-320dpi"
        const val TABLETA_TUMBADA = "es-w1280dp-h800dp-xlarge-notlong-notround-land-notnight-320dpi"
    }

    private fun esquinas(n: String) {
        abre()
        for (mano in listOf(false, true)) {
            val f = Settings.getCustomFontFile(ime)
            f.delete()
            if (mano) System.getenv("LETRA")?.let { File(it).copyTo(f, true) } ?: break
            for (e in listOf(.85f, 1f, 1.15f, 1.3f)) {
                ime.prefs().edit { putFloat(Settings.PREF_HINT_FONT_SCALE, e) }
                helium314.keyboard.keyboard.KeyboardTypeface.clearCache()
                switcher.setThemeNeedsReload(); switcher.reloadMainKeyboard(); ShadowLooper.idleMainLooper()
                captura("esquina-$n-${if (mano) "mano" else "normal"}-${(e * 100).toInt()}")
            }
            f.delete(); helium314.keyboard.keyboard.KeyboardTypeface.clearCache()
        }
        // en el panel: los símbolos y las letras, cada uno por su lado
        ime.prefs().edit { remove(Settings.PREF_HINT_FONT_SCALE); remove(Settings.PREF_FONT_SCALE) }
        switcher.setThemeNeedsReload(); switcher.reloadMainKeyboard(); ShadowLooper.idleMainLooper()
        switcher.alternaHerramientas()
        casilla(R.string.tk_tamano).performClick(); ShadowLooper.idleMainLooper()
        repeat(4) { signo(R.string.tk_esquina_mas).performClick(); ShadowLooper.idleMainLooper() }
        assertEquals(1.2f, Settings.getValues().mHintFontSizeMultiplier, .001f); assertEquals(1f, Settings.getValues().mFontSizeMultiplier, .001f)
        captura("esquina-panel-$n")
        signo(R.string.tk_letra_menos).performClick(); ShadowLooper.idleMainLooper()
        assertEquals(1.2f, Settings.getValues().mHintFontSizeMultiplier, .001f); assertEquals(.95f, Settings.getValues().mFontSizeMultiplier, .001f)
        repeat(8) { signo(R.string.tk_esquina_mas).performClick(); ShadowLooper.idleMainLooper() }
        assertEquals(Letra.ESQUINA_MAX, Settings.getValues().mHintFontSizeMultiplier, .001f)
        ime.prefs().edit { remove(Settings.PREF_HINT_FONT_SCALE); remove(Settings.PREF_FONT_SCALE) }
    }
    @Config(qualifiers = MOVIL) @Test fun esquinasMovil() = esquinas("v")
    @Config(qualifiers = MOVIL_TUMBADO) @Test fun esquinasTumbado() = esquinas("h")
    @Config(qualifiers = TABLETA) @Test fun esquinasTableta() = esquinas("t")

    /** El 0 de ahora es el +1 de antes de la 0.11.0 (1,5): ni más ni menos grueso. */
    @Config(qualifiers = MOVIL) @Test fun elGrosorDeFabricaEsElDeSiempre() {
        abre()
        fun pinta(): List<Int> {
            switcher.setThemeNeedsReload(); switcher.reloadMainKeyboard(); ShadowLooper.idleMainLooper()
            val v = switcher.mainKeyboardView
            val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(b))
            return IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }.toList()
        }
        for (l in listOf(null) + System.getenv("LETRAS").orEmpty().split(":").filter { it.isNotEmpty() }) {
            val f = Settings.getCustomFontFile(ime)
            f.delete(); if (l != null) File(l).copyTo(f, true)
            helium314.keyboard.keyboard.KeyboardTypeface.clearCache()
            ime.prefs().edit { remove(Settings.PREF_TK_GROSOR) }
            val fabrica = pinta(); captura("grueso-${l?.let { File(it).nameWithoutExtension } ?: "sistema"}")
            ime.prefs().edit { putFloat(Settings.PREF_TK_GROSOR, 1.5f) }
            assertTrue(fabrica == pinta())
            f.delete()
        }
        helium314.keyboard.keyboard.KeyboardTypeface.clearCache()
        ime.prefs().edit { remove(Settings.PREF_TK_GROSOR) }
    }

    /** Recién instalado, y cada tamaño sube y baja por su cuenta con «+» y «−». */
    private fun deFabrica(n: String) {
        abre()
        ime.prefs().edit { clear() }
        System.getenv("LETRA")?.let { File(it).copyTo(Settings.getCustomFontFile(ime), true) }
        helium314.keyboard.keyboard.KeyboardTypeface.clearCache()
        switcher.setThemeNeedsReload(); switcher.reloadMainKeyboard(); ShadowLooper.idleMainLooper()
        captura("fabrica-$n")
        switcher.alternaHerramientas()
        casilla(R.string.tk_tamano).performClick(); ShadowLooper.idleMainLooper()
        captura("fabrica-menu-$n")
        fun rotulos() = textos(panel()).map { it.text.toString() }.filter { t -> t.any { it.isDigit() } }
        val antes = rotulos()
        val botones = listOf(R.string.tk_teclas_menos to R.string.tk_teclas_mas, R.string.tk_letra_menos to R.string.tk_letra_mas,
            R.string.tk_grosor_menos to R.string.tk_grosor_mas, R.string.tk_esquina_menos to R.string.tk_esquina_mas)
        for ((menos, mas) in botones) {
            signo(menos).performClick(); ShadowLooper.idleMainLooper()
            val baja = rotulos()
            assertEquals(1, antes.indices.count { antes[it] != baja[it] }, "$antes $baja")
            signo(menos).performClick(); ShadowLooper.idleMainLooper()
            assertTrue(rotulos() != baja)
            repeat(2) { signo(mas).performClick(); ShadowLooper.idleMainLooper() }
            assertEquals(antes, rotulos())
        }
        repeat(3) { for ((menos, _) in botones) { signo(menos).performClick(); ShadowLooper.idleMainLooper() } }
        captura("fabrica-baja-$n"); println("BAJA " + rotulos())
        casilla(R.string.tk_de_fabrica).performClick(); ShadowLooper.idleMainLooper()
        assertEquals(antes, rotulos())
        Settings.getCustomFontFile(ime).delete(); helium314.keyboard.keyboard.KeyboardTypeface.clearCache()
    }
    @Config(qualifiers = MOVIL) @Test fun deFabricaMovil() = deFabrica("v")
    @Config(qualifiers = MOVIL_TUMBADO) @Test fun deFabricaTumbado() = deFabrica("h")

    /** Con el motor (MEDIR_LIB): palabras escritas sin el espacio. */
    @Test fun palabrasPegadas() {
        val lib = System.getenv("MEDIR_LIB")
        org.junit.Assume.assumeTrue(lib != null)
        System.load(lib)
        abre()
        val e = campo("", 0)
        Memoria.de(ime).borraTodo()
        Frases.para(java.util.Locale.forLanguageTag("es"), ime)!!.preparaDedos()
        repeat(200) { Thread.sleep(20); ShadowLooper.idleMainLooper() }
        val tira = vista.findViewById<ViewGroup>(R.id.suggestions_strip)
        fun escribe(t: String) = t.forEach { c ->
            if (c == '\n') ime.mKeyboardActionListener.onTextInput("\n")
            else {
                val k = switcher.keyboard!!.let { it.getKey(c.code) ?: it.getKey(c.uppercaseChar().code) }
                ime.mKeyboardActionListener.onCodeInput(k?.code ?: c.code, k?.let { it.x + it.width / 2 } ?: -1, k?.let { it.y + it.height / 2 } ?: -1, false)
            }
            repeat(12) { ShadowLooper.idleMainLooper(60, java.util.concurrent.TimeUnit.MILLISECONDS); Thread.sleep(8) }
        }
        fun linea() = e.text.toString().substringAfterLast('\n')
        val mal = ArrayList<String>()
        fun mira(bien: Boolean, que: String) { println((if (bien) "BIEN " else "MAL ") + que); if (!bien) mal.add(que) }
        val casos = listOf("porfavor" to "por favor", "aveces" to "a veces", "enserio" to "en serio", "osea" to "o sea", "alfinalnofuimos" to "al final no fuimos",
            "yalohevisto" to "ya lo he visto", "buenasnocheshastamañana" to "buenas noches hasta mañana", "tengosueñi" to "tengo sueño", "sobretodono" to "sobre todo no")
        for ((t, p) in casos) { escribe("\npues $t"); if (t == "alfinalnofuimos") captura("pegada"); escribe(" "); mira(linea().lowercase() == "pues $p ", "$t -> [${linea()}]") }
        // al empezar la frase, con mayúscula; y el signo, pegado
        escribe("\nPorfavor "); mira(linea() == "Por favor ", "Porfavor -> [${linea()}]")
        escribe(","); mira(linea() == "Por favor, ", "con coma -> [${linea()}]")
        // lo que el teclado había aprendido pegado también se separa; una palabra propia, no
        val el = helium314.keyboard.latin.NgramContext(helium314.keyboard.latin.NgramContext.WordInfo("el"))
        repeat(4) { for (p in listOf("yalohevisto", "Totalteca")) Memoria.de(ime).aprende(el, p) }
        escribe("\npues yalohevisto "); mira(linea().lowercase() == "pues ya lo he visto ", "aprendida pegada -> [${linea()}]")
        escribe("\npues totalteca "); mira(linea().lowercase() == "pues totalteca ", "propia -> [${linea()}]")
        // si se escoge lo escrito, se respeta
        Memoria.de(ime).acabada("porfavor", "porfavor", true, true)
        escribe("\npues porfavor "); mira(linea().lowercase() == "pues porfavor ", "a propósito -> [${linea()}]")
        // y lo de verdad no se parte
        for (p in "finde pasara contigo conmigo también además enseguida mediodía cumpleaños poderlo sinvergüenza asimismo".split(' ')) {
            escribe("\npues $p "); mira(' ' !in linea().trim().substringAfter("pues "), "entera $p -> [${linea()}]")
        }
        Memoria.de(ime).borraTodo()
        assertTrue(mal.isEmpty(), mal.toString())
    }

    /** Copia de seguridad, borrarlo todo y restaurarla: ajustes y lo aprendido. En Android 5 todo está en la misma carpeta. */
    @Config(sdk = [23, 35]) @Test fun laCopiaGuardaLoAprendido() {
        val app = RuntimeEnvironment.getApplication()
        val donde = helium314.keyboard.latin.NgramContext(helium314.keyboard.latin.NgramContext.WordInfo("el"))
        Memoria.de(app).borraTodo()
        repeat(3) { Memoria.de(app).aprende(donde, "guitarrico") }
        Memoria.de(app).acabada("npx", "npx", true, true)
        Memoria.de(app).acabada("salido", "saludo", false, true, true)
        Memoria.de(app).acabada("HOLA", "HOLA", false, true)
        app.prefs().edit { putFloat(Settings.PREF_TK_GROSOR, 2.5f) }
        val suyo = File(app.filesDir, "blacklists/es.txt").apply { parentFile!!.mkdirs(); writeText("fea") }
        val protegido = File(helium314.keyboard.latin.utils.DeviceProtectedUtils.getFilesDir(app), "blacklists/prot.txt").apply { parentFile!!.mkdirs(); writeText("otra") }
        val copia = java.io.ByteArrayOutputStream().also { helium314.keyboard.settings.preferences.writeBackup(app, it) }.toByteArray()
        fun lee(b: ByteArray, mal: Boolean = false): String? {
            var error: String? = null
            helium314.keyboard.settings.preferences.restoreBackup(app, { if (mal) object : java.io.InputStream() {
                val i = b.inputStream(); var n = 0
                override fun read(): Int { if (++n > b.size / 2) throw java.io.IOException("cortado"); return i.read() }
            } else b.inputStream() }) { error = it }
            return error
        }
        fun esta(n: String) {
            val m = Memoria.de(app)
            assertEquals("guitarrico", m.habitual(helium314.keyboard.latin.NgramContext.EMPTY_PREV_WORDS_INFO, "gui"), n)
            assertTrue(m.respeta("npx"), n); assertEquals("saludo", m.arreglo("salido")?.first, n); assertEquals("HOLA", m.enMayusculas("hola"), n)
            assertEquals(2.5f, app.prefs().getFloat(Settings.PREF_TK_GROSOR, 0f), n)
            assertEquals("fea", suyo.readText(), n); assertEquals("otra", protegido.readText(), n)
        }
        // una copia rota no estropea nada
        assertTrue(lee(copia, mal = true) != null); esta("copia rota")
        assertTrue(lee("nada".toByteArray()) != null); esta("no es una copia")
        // instalación limpia
        Memoria.de(app).borraTodo(); app.prefs().edit { clear() }; suyo.delete(); protegido.delete()
        assertNull(Memoria.de(app).habitual(helium314.keyboard.latin.NgramContext.EMPTY_PREV_WORDS_INFO, "gui"))
        assertEquals(null, lee(copia)); esta("restaurada")
        // y se sigue aprendiendo sobre lo restaurado
        repeat(3) { Memoria.de(app).aprende(donde, "Totalteca") }; Memoria.espera()
        assertEquals(6, File(app.noBackupFilesDir, "memoria.tsv").readLines().size)
        Memoria.de(app).borraTodo(); app.prefs().edit { clear() }
    }

    /** Con el motor compilado para el ordenador (MEDIR_LIB): siglas y palabras alargadas, escritas de punta a cabo. */
    @Test fun siglasYPalabrasAlargadas() {
        val lib = System.getenv("MEDIR_LIB")
        org.junit.Assume.assumeTrue(lib != null)
        System.load(lib)
        abre()
        val e = campo("", 0)
        Memoria.de(ime).borraTodo()
        Frases.para(java.util.Locale.forLanguageTag("es"), ime)!!.preparaDedos()
        repeat(200) { Thread.sleep(20); ShadowLooper.idleMainLooper() }
        val tira = vista.findViewById<ViewGroup>(R.id.suggestions_strip)
        fun escribe(t: String) = t.forEach { c ->
            if (c == '\n') ime.mKeyboardActionListener.onTextInput("\n")
            else {
                val k = switcher.keyboard!!.let { it.getKey(c.code) ?: it.getKey(c.uppercaseChar().code) }
                ime.mKeyboardActionListener.onCodeInput(k?.code ?: c.code, k?.let { it.x + it.width / 2 } ?: -1, k?.let { it.y + it.height / 2 } ?: -1, false)
            }
            repeat(12) { ShadowLooper.idleMainLooper(60, java.util.concurrent.TimeUnit.MILLISECONDS); Thread.sleep(8) }
        }
        fun ultima() = e.text.toString().trimEnd().substringAfterLast(' ').substringAfterLast('\n')
        fun barra() = textos(tira).map { it.text.toString() }.take(3)
        val mal = ArrayList<String>()
        fun mira(bien: Boolean, que: String) { println((if (bien) "BIEN " else "MAL ") + que); if (!bien) mal.add(que) }
        // al empezar y en medio de la frase
        for (p in "cia dni itv sepe uned".split(' ')) for (d in listOf("\n", "\nen la ")) {
            escribe("$d$p "); mira(ultima() == p.uppercase(), "$p -> ${ultima()}")
        }
        for (p in "Cia Dni Uned".split(' ')) { escribe("\n$p "); mira(ultima() == p.uppercase(), "$p -> ${ultima()}") }
        escribe("\nAve"); mira("AVE" in barra(), "Ave en la barra: ${barra()}"); captura("sigla-ave-al-empezar")
        escribe(" "); mira(ultima() == "Ave", "Ave sin cambiar -> ${ultima()}")
        for (p in "ave once".split(' ')) for (d in listOf("\n", "\nen el ")) {
            escribe(d + p); mira(p.uppercase() in barra(), "$p en la barra: ${barra()}")
            if (p == "ave" && d != "\n") captura("sigla-ave")
            escribe(" "); mira(ultima().lowercase() == p && ultima() != p.uppercase(), "$p sin cambiar -> ${ultima()}")
        }
        escribe("\ntrabaja en la cia"); captura("sigla-cia")
        // lo corriente sigue igual
        for (p in "que una con casa ser eso para".split(' ')) { escribe("\nmira $p "); mira(ultima().lowercase() == p, "$p -> ${ultima()}") }
        // «cuñiiiaaa»: a la tercera, con otras letras, sale como siempre
        escribe("\nhola cuñiiiaaa \nhola cuñiiiaaa "); mira(ultima() == "cuñiiiaaa", "la primera vez se respeta -> ${ultima()}")
        escribe("\nhola cuñiiiiiiaaaaa"); mira("cuñiiiaaa" in barra(), "alargada en la barra: ${barra()}"); captura("alargada")
        escribe(" "); mira(ultima() == "cuñiiiaaa", "alargada -> ${ultima()}")
        escribe("\nhola holaaaa "); mira(ultima() == "holaaaa", "holaaaa -> ${ultima()}")
        // la jerga se queda como se escriba
        for (p in "npi NPI hdp HDP tmb".split(' ')) { escribe("\nbua $p "); mira(ultima() == p, "$p -> ${ultima()}") }
        // lo que uno escribe aunque no esté en ningún sitio, también
        repeat(2) { Memoria.de(ime).aprende(helium314.keyboard.latin.NgramContext(helium314.keyboard.latin.NgramContext.WordInfo("el")), "grdo") }
        escribe("\nmira grdo "); mira(ultima() == "grdo", "grdo -> ${ultima()}")
        // los signos detrás de una corrección, como detrás de una sugerencia tocada
        fun linea() = e.text.toString().substringAfterLast('\n')
        for ((t, bien) in listOf("mira hpla," to "mira hola, ", "mira hpla, que" to "mira hola, que", "mira hpla ," to "mira hola, ", "mira hpla , " to "mira hola, ",
                "mira hpla ?" to "mira hola? ", "mira hpla )" to "mira hola) ", "mira hpla , que" to "mira hola, que", "mira hola ," to "mira hola ,", "mira hpla  " to "mira hola. ")) {
            escribe("\n$t"); println("SIGNOS [$t] -> [${linea()}]")
            if (t != "mira hpla,") mira(linea() == bien, "[$t] -> [${linea()}]")
        }
        escribe("\nmira gui")
        ime.pickSuggestionManually(helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo("guitarra", "", 100, helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo.KIND_CORRECTION,
            helium314.keyboard.latin.dictionary.Dictionary.DICTIONARY_USER_TYPED, 0, 0)); pasa()
        escribe(", que"); mira(linea() == "mira guitarra, que", "tocada, coma y espacio -> [${linea()}]")
        // con dos letras, las de uso diario; las raras de cada uno, desde la tercera
        Memoria.de(ime).borraTodo()
        val ctx = helium314.keyboard.latin.NgramContext(helium314.keyboard.latin.NgramContext.WordInfo("el"))
        repeat(5) { for (p in listOf("guitarrico", "Totalteca", "ensayo", "hola", "gracias", "bueno")) Memoria.de(ime).aprende(ctx, p) }
        for ((t, p) in listOf("ho" to "hola", "gr" to "gracias", "bu" to "bueno", "en" to "ensayo")) {
            escribe("\nmira $t"); mira(p in barra(), "$t en la barra: ${barra()}"); if (t == "gr") captura("dos-letras")
            escribe(" "); mira(ultima() == if (t == "en") "en" else p, "$t -> ${ultima()}")
        }
        for (t in listOf("mira gu", "el gu", "mira to")) { escribe("\n$t"); mira(barra().none { it == "guitarrico" || it == "Totalteca" }, "$t en la barra: ${barra()}"); escribe(" ") }
        escribe("\nmira gui"); mira("guitarrico" in barra(), "gui en la barra: ${barra()}"); captura("tres-letras"); escribe(" "); mira(ultima() == "guitarrico", "gui -> ${ultima()}")
        escribe("\nmira dni "); mira(ultima() == "DNI", "dni con habituales -> ${ultima()}")
        escribe("\nmira guit "); mira(ultima() == "guitarrico", "guit -> ${ultima()}")
        escribe("\nmira tot "); mira(ultima() == "Totalteca", "tot -> ${ultima()}")
        for (p in "de la en no si es tu mi ya lo que con por".split(' ')) { escribe("\nmira $p "); mira(ultima() == p, "corta $p -> ${ultima()}") }
        ShadowInputMethodService.deVerdad = null
        assertTrue(mal.isEmpty(), mal.joinToString("\n"))
    }
}
