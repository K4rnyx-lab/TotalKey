// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import android.content.Context
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.text.TextUtils
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.AudioAndHapticFeedbackManager
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.RichInputMethodManager
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.createPrefKeyForBooleanSettings
import helium314.keyboard.latin.settings.findIndexOfDefaultSetting
import helium314.keyboard.latin.suggestions.SuggestionStripView
import helium314.keyboard.latin.utils.FoldableUtils
import helium314.keyboard.latin.utils.SubtypeLocaleUtils.displayName
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SettingsDestination
import kotlin.math.roundToInt

/** El panel de los cuadraditos: ocupa el sitio de las teclas y deja las sugerencias a la vista. */
class PanelHerramientas @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) : LinearLayout(ctx, attrs) {
    private enum class Pagina { PRINCIPAL, ORDEN, TEMA, TAMANO, POSICION, IDIOMA }

    private class Casilla(
        val texto: String,
        val icono: Int = 0,
        val dibujo: Drawable? = null,
        val grande: String? = null,
        val elegida: Boolean = false,
        /** solo el rótulo, o solo el signo grande: para las casillas bajas */
        val baja: Boolean = false,
        /** nombre con el que se guarda su sitio en el panel */
        val clave: String = "",
        val alPulsar: (() -> Unit)?,
    )

    private lateinit var ime: LatinIME
    private var pagina = Pagina.PRINCIPAL
    private var alto = 0

    private val colores get() = Settings.getValues().mColors
    private val prefs: SharedPreferences get() = context.prefs()
    private val dp get() = resources.displayMetrics.density
    private val tumbado get() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    private val teclado get() = KeyboardSwitcher.getInstance()

    init {
        orientation = VERTICAL
        isClickable = true // que los toques no lleguen a las teclas de debajo
        layoutDirection = LAYOUT_DIRECTION_LTR
    }

    fun abre(latinIME: LatinIME) {
        ime = latinIME
        muestra(Pagina.PRINCIPAL)
    }

    fun cierra() {
        reabrir = null
        if (!isVisible) return
        isVisible = false
        avisa(false)
        removeAllViews()
    }

    /** Se llama cada vez que cambia el teclado de debajo: el panel ha de medir lo mismo que él. */
    fun alCambiarElTeclado(latinIME: LatinIME, nuevoAlto: Int) {
        ime = latinIME
        alto = nuevoAlto
        val otra = reabrir
        if (otra != null) {
            // se acaba de cambiar el tema y el teclado se ha hecho de nuevo: se vuelve a donde estaba
            reabrir = null
            muestra(otra)
        } else if (isVisible && layoutParams.height != altoDe(pagina)) {
            layoutParams.height = altoDe(pagina)
            requestLayout()
        }
    }

    /** El de tamaño deja teclas a la vista, para ver cómo cambian. */
    private fun altoDe(cual: Pagina) = if (cual != Pagina.TAMANO) alto else {
        // hasta donde acaba una fila, para que no quede ninguna a medio tapar
        val filas = teclado.keyboard?.sortedKeys?.map { it.y }?.distinct().orEmpty()
        // tumbado son solo dos filas de casillas
        val hacenFalta = (if (tumbado) 70 else 140) * dp
        filas.filter { it >= hacenFalta }.minOrNull() ?: minOf(alto, (hacenFalta + 10 * dp).toInt())
    }

    private fun muestra(cual: Pagina) {
        pagina = cual
        if (alto > 0) layoutParams.height = altoDe(cual)
        val fondo = colores.get(ColorType.MAIN_BACKGROUND)
        setBackgroundColor(fondo)
        removeAllViews()
        val (casillas, columnas) = when (cual) {
            Pagina.PRINCIPAL, Pagina.ORDEN -> ordenadas() to if (tumbado) 6 else 4
            Pagina.TEMA -> temas() to if (tumbado) 6 else 4
            Pagina.TAMANO -> tamanos() to if (tumbado) 8 else 4
            Pagina.POSICION -> posicion() to if (tumbado) 5 else 3
            Pagina.IDIOMA -> idiomas() to if (tumbado) 4 else 3
        }
        val borde = (3 * dp).toInt()
        setPadding(borde, borde, borde, borde + (4 * dp).toInt())
        val moviendo = cual == Pagina.ORDEN
        clipChildren = !moviendo
        val vistas = ArrayList<android.view.View>()
        if (moviendo || cual == Pagina.PRINCIPAL) addView(cabecera(moviendo), LayoutParams(LayoutParams.MATCH_PARENT, (34 * dp).toInt()))
        casillas.chunked(columnas).forEach { fila ->
            val caja = LinearLayout(context).apply { orientation = HORIZONTAL; clipChildren = !moviendo }
            fila.forEach { caja.addView(if (it.texto.isEmpty()) android.view.View(context) else vista(it).also(vistas::add), LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply { setMargins(borde, borde, borde, borde) }) }
            repeat(columnas - fila.size) {
                caja.addView(android.view.View(context), LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply { setMargins(borde, borde, borde, borde) })
            }
            addView(caja, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        }
        if (moviendo) MoverCasillas(vistas, casillas.map { it.clave }) { prefs.edit { putString(PREF_ORDEN, it.joinToString(",")) } }
        // con pocas casillas (dos idiomas, por ejemplo) no hace falta que sean enormes
        val filas = (casillas.size + columnas - 1) / columnas
        if (cual != Pagina.TAMANO) repeat((if (tumbado) 2 else 3) - filas) {
            addView(android.view.View(context), LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        }
        isVisible = true
        avisa(true)
        bringToFront()
    }

    private fun avisa(abierto: Boolean) {
        rootView.findViewById<SuggestionStripView>(R.id.suggestion_strip_view)?.panelAbierto = abierto
    }

    private fun vista(c: Casilla): LinearLayout {
        val acento = colores.get(ColorType.ACTION_KEY_BACKGROUND)
        val tecla = ColorUtils.setAlphaComponent(colores.get(ColorType.KEY_BACKGROUND), 255)
        val tinta = if (c.elegida) colores.get(ColorType.ACTION_KEY_ICON) else colores.get(ColorType.KEY_TEXT)
        return LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            val margen = (2 * dp).toInt()
            setPadding(margen, margen, margen, margen)
            background = GradientDrawable().apply {
                cornerRadius = 12 * dp
                val quieta = if (c.elegida) acento else tecla
                color = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_pressed), intArrayOf()),
                    intArrayOf(ColorUtils.blendARGB(quieta, acento, 0.5f), quieta))
            }
            contentDescription = c.texto
            if (c.baja && c.grande == null) Unit
            else if (c.grande != null) {
                addView(TextView(context).apply {
                    text = c.grande
                    setTextColor(tinta)
                    setTextSize(TypedValue.COMPLEX_UNIT_DIP, 22f)
                    gravity = Gravity.CENTER
                })
            } else {
                addView(ImageView(context).apply {
                    val lado = ((if (c.dibujo != null) 28 else 24) * dp).toInt()
                    layoutParams = LayoutParams(lado, lado)
                    if (c.dibujo != null) setImageDrawable(c.dibujo)
                    else setImageDrawable(ContextCompat.getDrawable(context, c.icono)?.mutate()?.apply { setTint(tinta) })
                })
            }
            if (!c.baja || c.grande == null) addView(TextView(context).apply {
                text = c.texto
                setTextColor(tinta)
                // en dp: este panel tiene un sitio fijo y con la letra del sistema muy grande se saldría
                setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f)
                gravity = Gravity.CENTER
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                typeface = Typeface.DEFAULT
                setPadding(0, (3 * dp).toInt(), 0, 0)
            })
            if (c.alPulsar != null) setOnClickListener {
                AudioAndHapticFeedbackManager.getInstance().performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, this, HapticEvent.KEY_PRESS)
                c.alPulsar.invoke()
            } else isEnabled = false
        }
    }

    private fun t(id: Int) = context.getString(id)

    private fun codigo(code: Int) =
        ime.mKeyboardActionListener.onCodeInput(code, Constants.SUGGESTION_STRIP_COORDINATE, Constants.SUGGESTION_STRIP_COORDINATE, false)

    private fun cierraY(code: Int) {
        cierra()
        codigo(code)
    }

    private fun volver() = Casilla(t(R.string.tk_volver), R.drawable.tk_volver) { muestra(Pagina.PRINCIPAL) }

    // --- páginas ---

    private fun principal() = listOf(
        Casilla(t(R.string.tk_ajustes), R.drawable.tk_ajustes, clave = "ajustes") { cierraY(KeyCode.SETTINGS) },
        Casilla(t(R.string.tk_portapapeles), R.drawable.tk_portapapeles, clave = "portapapeles") { cierraY(KeyCode.CLIPBOARD) },
        Casilla(t(R.string.tk_copiar_y_mover), R.drawable.tk_copiar, clave = "mover") { cierraY(KeyCode.DPAD) },
        Casilla(t(R.string.tk_emoticonos), R.drawable.tk_carita, clave = "emoticonos") { cierraY(KeyCode.EMOJI) },
        // estos dos no cierran: se suelen pulsar varias veces seguidas
        Casilla(t(R.string.tk_deshacer), R.drawable.tk_deshacer, clave = "deshacer") { codigo(KeyCode.UNDO) },
        Casilla(t(R.string.tk_rehacer), R.drawable.tk_rehacer, clave = "rehacer") { codigo(KeyCode.REDO) },
        Casilla(t(R.string.tk_dictar), R.drawable.tk_micro, clave = "dictar") { dicta() },
        Casilla(t(R.string.tk_diccionario), R.drawable.tk_libro, clave = "diccionario") { ajustesEn(SettingsDestination.PersonalDictionaries) },
        Casilla(t(R.string.tk_tema), R.drawable.tk_paleta, clave = "tema") { muestra(Pagina.TEMA) },
        Casilla(t(R.string.tk_tamano), R.drawable.tk_tamano, clave = "tamano") { muestra(Pagina.TAMANO) },
        Casilla(t(R.string.tk_idioma), R.drawable.tk_globo, clave = "idioma") { muestra(Pagina.IDIOMA) },
        Casilla(t(R.string.tk_posicion), R.drawable.tk_partido, clave = "posicion") { muestra(Pagina.POSICION) },
    )

    /** Las del panel, en el orden que haya elegido cada uno. */
    private fun ordenadas(): List<Casilla> {
        val todas = principal()
        val elegido = prefs.getString(PREF_ORDEN, "").orEmpty().split(',')
        // las que no estén apuntadas (de una versión más nueva) van al final
        return todas.sortedBy { c -> elegido.indexOf(c.clave).let { if (it < 0) elegido.size else it } }
    }

    private fun cabecera(moviendo: Boolean) = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(TextView(context).apply {
            text = t(if (moviendo) R.string.tk_orden_como else R.string.tk_herramientas_titulo)
            setTextColor(colores.get(ColorType.KEY_TEXT))
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding((8 * dp).toInt(), 0, 0, 0)
        }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        fun boton(icono: Int, texto: Int, alPulsar: () -> Unit) = addView(ImageView(context).apply {
            setImageDrawable(ContextCompat.getDrawable(context, icono)?.mutate()?.apply { setTint(colores.get(ColorType.KEY_TEXT)) })
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = t(texto)
            setOnClickListener {
                AudioAndHapticFeedbackManager.getInstance().performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, this, HapticEvent.KEY_PRESS)
                alPulsar()
            }
        }, LayoutParams((48 * dp).toInt(), LayoutParams.MATCH_PARENT))
        if (moviendo) {
            boton(R.drawable.tk_deshacer, R.string.tk_como_al_principio) { prefs.edit { remove(PREF_ORDEN) }; muestra(Pagina.ORDEN) }
            boton(R.drawable.tk_hecho, R.string.tk_orden_hecho) { muestra(Pagina.PRINCIPAL) }
        } else boton(R.drawable.tk_lapiz, R.string.tk_orden) { muestra(Pagina.ORDEN) }
    }

    private fun ajustesEn(destino: String) {
        cierra()
        ime.launchSettings(destino)
    }

    private fun dicta() {
        cierra()
        if (RichInputMethodManager.getInstance().isShortcutImeReady) codigo(KeyCode.VOICE_INPUT)
        else teclado.showToast(t(R.string.tk_sin_dictado), false)
    }

    private fun muestraDeColor(fondo: Int, tecla: Int, segundo: Int? = null): Drawable {
        fun circulo(c: Int, borde: Boolean) = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(c)
            if (borde) setStroke((1.5f * dp).toInt(), ColorUtils.setAlphaComponent(colores.get(ColorType.KEY_TEXT), 160))
        }
        val capas = LayerDrawable(arrayOf(
            if (segundo == null) circulo(fondo, true)
            else GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(fondo, fondo, segundo, segundo)).apply { shape = GradientDrawable.OVAL },
            circulo(tecla, false)))
        val dentro = (8 * dp).toInt()
        capas.setLayerInset(1, dentro, dentro, dentro, dentro)
        return capas
    }

    private fun temas(): List<Casilla> {
        val sistema = prefs.getBoolean(Settings.PREF_THEME_DAY_NIGHT, Defaults.PREF_THEME_DAY_NIGHT)
        val actual = prefs.getString(Settings.PREF_THEME_COLORS, Defaults.PREF_THEME_COLORS)
        fun tema(texto: Int, nombre: String, fondo: Long, tecla: Long) = Casilla(t(texto),
            dibujo = muestraDeColor(fondo.toInt(), tecla.toInt()), elegida = !sistema && actual == nombre) {
            ponTema { putBoolean(Settings.PREF_THEME_DAY_NIGHT, false); putString(Settings.PREF_THEME_COLORS, nombre) }
        }
        return listOf(
            volver(),
            Casilla(t(R.string.tk_tema_sistema), dibujo = muestraDeColor(0xFFE4E7EB.toInt(), 0xFF8A9099.toInt(), 0xFF292D31.toInt()), elegida = sistema) {
                ponTema {
                    putBoolean(Settings.PREF_THEME_DAY_NIGHT, true)
                    putString(Settings.PREF_THEME_COLORS, KeyboardTheme.THEME_LIGHT)
                    putString(Settings.PREF_THEME_COLORS_NIGHT, KeyboardTheme.THEME_DARK)
                }
            },
            tema(R.string.tk_tema_claro, KeyboardTheme.THEME_LIGHT, 0xFFE4E7EB, 0xFFFFFFFF),
            tema(R.string.tk_tema_oscuro, KeyboardTheme.THEME_DARK, 0xFF292D31, 0xFF6A6E71),
            tema(R.string.tk_tema_negro, KeyboardTheme.THEME_BLACK, 0xFF000000, 0xFF3A3D41),
            tema(R.string.tk_tema_azul, KeyboardTheme.THEME_OCEAN, 0xFF596D9B, 0xFF849DD4),
            tema(R.string.tk_tema_violeta, KeyboardTheme.THEME_VIOLETTE, 0xFF7070AE, 0xFF9696D8),
            tema(R.string.tk_tema_rosa, KeyboardTheme.THEME_PINK, 0xFFFCE4EC, 0xFFF8BBD0),
            tema(R.string.tk_tema_arena, KeyboardTheme.THEME_SAND, 0xFFF2E8DA, 0xFFEAD3B9),
            tema(R.string.tk_tema_bosque, KeyboardTheme.THEME_FOREST, 0xFFB57D58, 0xFFE4D4BF),
            tema(R.string.tk_tema_chocolate, KeyboardTheme.THEME_CHOCOLATE, 0xFF8C705E, 0xFFC1A392),
            Casilla(t(R.string.tk_tema_foto), R.drawable.tk_foto) { ajustesEn(SettingsDestination.Appearance) },
        )
    }

    private fun ponTema(cambio: SharedPreferences.Editor.() -> Unit) {
        prefs.edit { cambio() }
        reabrir = Pagina.TEMA
        teclado.cambiaDeTemaAqui()
    }

    private fun claveDeAlto(): Pair<String, Float> {
        val i = findIndexOfDefaultSetting(tumbado, FoldableUtils.isFolded)
        return createPrefKeyForBooleanSettings(Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX, i, 2) to Defaults.PREF_KEYBOARD_HEIGHT_SCALE[i]
    }

    private fun tamanos(): List<Casilla> {
        val (clave, fabrica) = claveDeAlto()
        val teclas = prefs.getFloat(clave, fabrica)
        val letra = prefs.getFloat(Settings.PREF_FONT_SCALE, Defaults.PREF_FONT_SCALE)
        val esquina = prefs.getFloat(Settings.PREF_HINT_FONT_SCALE, Defaults.PREF_HINT_FONT_SCALE)
        fun por(v: Float) = "${(v * 100).roundToInt()} %"
        fun pon(k: String, v: Float, min: Float, max: Float) {
            prefs.edit { putFloat(k, ((v * 20).roundToInt() / 20f).coerceIn(min, max)) }
            aplicaTamano()
        }
        fun signo(texto: Int, g: String, k: String, v: Float, max: Float = 1.5f) = Casilla(t(texto), grande = g, baja = true) { pon(k, v, 0.5f, max) }
        val grosor = prefs.getFloat(Settings.PREF_TK_GROSOR, Defaults.PREF_TK_GROSOR)
        val paso = Letra.pasoDeGrosor(grosor)
        fun grueso(texto: Int, g: String, n: Int) = Casilla(t(texto), grande = g, baja = true) {
            prefs.edit { putFloat(Settings.PREF_TK_GROSOR, Letra.grosorDePaso(n)) }
            aplicaTamano()
        }
        val volver = Casilla(t(R.string.tk_volver), baja = true) { muestra(Pagina.PRINCIPAL) }
        val deFabrica = Casilla(t(R.string.tk_de_fabrica), baja = true) {
            prefs.edit { remove(clave); remove(Settings.PREF_FONT_SCALE); remove(Settings.PREF_TK_GROSOR); remove(Settings.PREF_HINT_FONT_SCALE) }
            aplicaTamano()
        }
        val masAjustes = Casilla(t(R.string.tk_mas_ajustes), baja = true) { ajustesEn(SettingsDestination.Appearance) }
        val hueco = Casilla("", baja = true, alPulsar = null)
        val teclasDe = listOf(
            signo(R.string.tk_teclas_menos, "−", clave, teclas - 0.05f),
            Casilla(t(R.string.tk_teclas) + "  " + por(teclas), baja = true, alPulsar = null),
            signo(R.string.tk_teclas_mas, "+", clave, teclas + 0.05f),
        )
        val letraDe = listOf(
            signo(R.string.tk_letra_menos, "−", Settings.PREF_FONT_SCALE, letra - 0.05f),
            Casilla(t(R.string.tk_letra) + "  " + por(letra), baja = true, alPulsar = null),
            signo(R.string.tk_letra_mas, "+", Settings.PREF_FONT_SCALE, letra + 0.05f),
        )
        val grosorDe = listOf(
            grueso(R.string.tk_grosor_menos, "−", paso - 1),
            Casilla(t(R.string.tk_grosor_corto) + "  " + Letra.rotuloDeGrosor(grosor), baja = true, alPulsar = null),
            grueso(R.string.tk_grosor_mas, "+", paso + 1),
        )
        val simbolosDe = listOf(
            signo(R.string.tk_esquina_menos, "−", Settings.PREF_HINT_FONT_SCALE, esquina - 0.05f, Letra.ESQUINA_MAX),
            Casilla(t(R.string.tk_esquina) + "  " + por(esquina), baja = true, alPulsar = null),
            signo(R.string.tk_esquina_mas, "+", Settings.PREF_HINT_FONT_SCALE, esquina + 0.05f, Letra.ESQUINA_MAX),
        )
        return if (tumbado) listOf(volver, deFabrica) + teclasDe + letraDe + masAjustes + hueco + grosorDe + simbolosDe
            else listOf(volver) + teclasDe + deFabrica + letraDe + masAjustes + grosorDe + hueco + simbolosDe
    }

    private fun aplicaTamano() {
        teclado.reloadKeyboard()
        muestra(Pagina.TAMANO)
    }

    private fun posicion(): List<Casilla> {
        val v = Settings.getValues()
        val normal = !v.mOneHandedModeEnabled && !v.mIsSplitKeyboardEnabled && !v.mIsFloatingKeyboard
        return listOf(
            volver(),
            Casilla(t(R.string.tk_pos_normal), R.drawable.tk_teclado, elegida = normal) { cierra(); quitaPosiciones() },
            Casilla(t(R.string.tk_pos_una_mano), R.drawable.tk_una_mano, elegida = v.mOneHandedModeEnabled) {
                cierra()
                if (!v.mOneHandedModeEnabled) { quitaPosiciones(); codigo(KeyCode.TOGGLE_ONE_HANDED_MODE) }
            },
            Casilla(t(R.string.tk_pos_partido), R.drawable.tk_partido, elegida = v.mIsSplitKeyboardEnabled) {
                cierra()
                if (!v.mIsSplitKeyboardEnabled) { quitaPosiciones(); codigo(KeyCode.SPLIT_LAYOUT) }
            },
            Casilla(t(R.string.tk_pos_flotante), R.drawable.tk_flotante, elegida = v.mIsFloatingKeyboard) {
                cierra()
                if (!v.mIsFloatingKeyboard) { quitaPosiciones(); codigo(KeyCode.TOGGLE_FLOATING_WINDOW) }
            },
        )
    }

    private fun quitaPosiciones() {
        val v = Settings.getValues()
        if (v.mOneHandedModeEnabled) codigo(KeyCode.TOGGLE_ONE_HANDED_MODE)
        if (v.mIsSplitKeyboardEnabled) codigo(KeyCode.SPLIT_LAYOUT)
        if (v.mIsFloatingKeyboard) codigo(KeyCode.TOGGLE_FLOATING_WINDOW)
    }

    private fun idiomas(): List<Casilla> {
        val actual = RichInputMethodManager.getInstance().currentSubtype.rawSubtype
        val casillas = mutableListOf(volver())
        SubtypeSettings.getEnabledSubtypes(true).take(MAX_IDIOMAS).mapTo(casillas) { s ->
            Casilla(s.displayName(), R.drawable.tk_globo, elegida = s == actual) {
                cierra()
                teclado.switchToSubtype(s)
            }
        }
        casillas += Casilla(t(R.string.tk_mas_idiomas), R.drawable.tk_mas) { ajustesEn(SettingsDestination.Languages) }
        return casillas
    }

    companion object {
        private const val MAX_IDIOMAS = 7
        const val PREF_ORDEN = "tk_orden_del_panel"
        private var reabrir: Pagina? = null
    }
}
