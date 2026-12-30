// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.KeyEvent
import android.widget.TextView
import androidx.core.content.edit
import androidx.core.graphics.ColorUtils
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.Key.KeyParams
import helium314.keyboard.keyboard.KeyboardId
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyData
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyLabel
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyType
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.TextKeyData
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Colors
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.utils.prefs

/** Las teclas que tiene un teclado de ordenador y le faltan a uno de móvil. Se enseñan y se esconden con el botón «PC». */
object TeclasPC {
    enum class Modo {
        NINGUNO,
        /** De pie: tres filas más encima de los números. */
        TRES_FILAS,
        /** Tumbado en un móvil: Esc, F1-F12, Insert y Supr en el sitio de los números, y el resto junto al espacio. */
        EN_LUGAR_DE_NUMEROS,
        /** Tumbado en una tableta: sobra altura, así que los números se quedan. */
        UNA_FILA,
    }

    /** Alto de una fila de PC respecto a una normal. */
    const val ALTO_FILA = 0.82f

    private val codigos = setOf(
        KeyCode.ESCAPE, KeyCode.TAB, KeyCode.CTRL, KeyCode.ALT, KeyCode.INSERT, KeyCode.FORWARD_DELETE,
        KeyCode.MOVE_START_OF_LINE, KeyCode.MOVE_END_OF_LINE, KeyCode.PAGE_UP, KeyCode.PAGE_DOWN,
        KeyCode.ARROW_LEFT, KeyCode.ARROW_UP, KeyCode.ARROW_DOWN, KeyCode.ARROW_RIGHT,
    ) + (KeyCode.F12..KeyCode.F1)

    private fun esTableta(res: Resources) = res.configuration.smallestScreenWidthDp >= 600

    private fun modo(res: Resources) = when {
        res.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE -> Modo.TRES_FILAS
        esTableta(res) -> Modo.UNA_FILA
        else -> Modo.EN_LUGAR_DE_NUMEROS
    }

    fun modo(id: KeyboardId, res: Resources) = if (id.pcKeysEnabled) modo(res) else Modo.NINGUNO

    /** Cuánto más alto ha de ser el teclado para que las demás teclas no encojan. */
    fun factorDeAlto(ajustes: SettingsValues, res: Resources): Float {
        if (!ajustes.mShowsPcKeys) return 1f
        val normales = if (ajustes.mShowsNumberRow) 5f else 4f
        val filas = when (modo(res)) {
            Modo.TRES_FILAS -> 3
            Modo.UNA_FILA -> 1
            else -> if (ajustes.mShowsNumberRow) 0 else 1
        }
        return (normales + filas * ALTO_FILA) / normales
    }

    fun mueveElCursor(codigo: Int) = when (codigo) {
        KeyCode.ARROW_LEFT, KeyCode.ARROW_UP, KeyCode.ARROW_DOWN, KeyCode.ARROW_RIGHT,
        KeyCode.MOVE_START_OF_LINE, KeyCode.MOVE_END_OF_LINE, KeyCode.PAGE_UP, KeyCode.PAGE_DOWN -> true
        else -> false
    }

    /** Verdadero desde que se pulsa Mayús + flecha hasta que se pulsa otra cosa. */
    @JvmField var seleccionando = false

    fun esMovimiento(teclaAndroid: Int) = when (teclaAndroid) {
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_MOVE_HOME, KeyEvent.KEYCODE_MOVE_END, KeyEvent.KEYCODE_PAGE_UP, KeyEvent.KEYCODE_PAGE_DOWN -> true
        else -> false
    }

    fun alterna(ctx: Context) {
        val prefs = ctx.prefs()
        val nuevo = !prefs.getBoolean(Settings.PREF_SHOW_PC_KEYS, Defaults.PREF_SHOW_PC_KEYS)
        prefs.edit { putBoolean(Settings.PREF_SHOW_PC_KEYS, nuevo) }
        val switcher = KeyboardSwitcher.getInstance()
        switcher.cierraHerramientas()
        switcher.reloadKeyboard()
    }

    // --- filas ---

    private fun tecla(texto: String, codigo: Int, ancho: Float) =
        TextKeyData(type = KeyType.FUNCTION, code = codigo, label = texto, width = ancho,
            groupId = KeyData.GROUP_NO_DEFAULT_POPUP, labelFlags = Key.LABEL_FLAGS_DISABLE_HINT_LABEL or Key.LABEL_FLAGS_PRESERVE_CASE)

    private fun f(numero: Int, ancho: Float) = tecla("F$numero", KeyCode.F1 - (numero - 1), ancho)

    private fun flechas(ancho: Float) = listOf(
        tecla("←", KeyCode.ARROW_LEFT, ancho), tecla("↑", KeyCode.ARROW_UP, ancho),
        tecla("↓", KeyCode.ARROW_DOWN, ancho), tecla("→", KeyCode.ARROW_RIGHT, ancho),
    )

    private fun viaje(ctx: Context, ancho: Float) = listOf(
        tecla(ctx.getString(R.string.tk_inicio), KeyCode.MOVE_START_OF_LINE, ancho),
        tecla(ctx.getString(R.string.tk_fin), KeyCode.MOVE_END_OF_LINE, ancho),
        tecla(ctx.getString(R.string.tk_repag), KeyCode.PAGE_UP, ancho),
        tecla(ctx.getString(R.string.tk_avpag), KeyCode.PAGE_DOWN, ancho),
    )

    fun filasDeArriba(modo: Modo, ctx: Context): List<MutableList<KeyData>> {
        val esc = ctx.getString(R.string.tk_esc)
        val supr = ctx.getString(R.string.tk_supr)
        val insert = ctx.getString(R.string.tk_insert)
        return when (modo) {
            Modo.NINGUNO -> emptyList()
            Modo.TRES_FILAS -> {
                val w = 1f / 8
                listOf(
                    (listOf(tecla(esc, KeyCode.ESCAPE, w)) + (1..6).map { f(it, w) }
                            + tecla(supr, KeyCode.FORWARD_DELETE, w)).toMutableList(),
                    (listOf(tecla("Tab", KeyCode.TAB, w)) + (7..12).map { f(it, w) }
                            + tecla(insert, KeyCode.INSERT, w)).toMutableList(),
                    (listOf(tecla("Ctrl", KeyCode.CTRL, 0.1f), tecla("Alt", KeyCode.ALT, 0.1f))
                            + viaje(ctx, 0.1f) + flechas(0.1f)).toMutableList(),
                )
            }
            Modo.EN_LUGAR_DE_NUMEROS, Modo.UNA_FILA -> {
                val w = 1f / 15
                listOf((listOf(tecla(esc, KeyCode.ESCAPE, w)) + (1..12).map { f(it, w) }
                        + tecla(insert, KeyCode.INSERT, w) + tecla(supr, KeyCode.FORWARD_DELETE, w)).toMutableList())
            }
        }
    }

    fun filaDeAbajo(modo: Modo, ctx: Context, conIntro: Boolean): MutableList<KeyData>? {
        if (modo != Modo.EN_LUGAR_DE_NUMEROS && modo != Modo.UNA_FILA) return null
        val w = 0.055f
        val fila = mutableListOf<KeyData>(
            TextKeyData(label = KeyLabel.SYMBOL_ALPHA, width = 0.075f),
            tecla("Ctrl", KeyCode.CTRL, 0.06f), tecla("Alt", KeyCode.ALT, 0.06f), tecla("Tab", KeyCode.TAB, 0.06f),
            TextKeyData(label = KeyLabel.SPACE),
        )
        fila.addAll(viaje(ctx, w))
        fila.addAll(flechas(w))
        // en la disposición de tableta Intro está en otra fila
        if (conIntro)
            fila.add(TextKeyData(label = KeyLabel.ACTION, width = 0.08f, labelFlags = Key.LABEL_FLAGS_DISABLE_HINT_LABEL))
        return fila
    }

    fun marca(filas: List<List<KeyParams>>) = filas.forEach { fila ->
        fila.forEach { if (it.mCode in codigos) it.mBackgroundType = Key.BACKGROUND_TYPE_PC }
    }

    // --- dibujo ---

    /** La coma que guarda los emoticonos los enseña encima, como el teclado de Google. */
    fun llevaCarita(tecla: Key) =
        tecla.code == ','.code && tecla.popupKeys?.any { it.mCode == KeyCode.EMOJI } == true

    fun color(colores: Colors) =
        ColorUtils.blendARGB(colores.get(ColorType.FUNCTIONAL_KEY_BACKGROUND), colores.get(ColorType.ACTION_KEY_BACKGROUND), 0.17f)

    fun fondo(colores: Colors, res: Resources): Drawable {
        val acento = colores.get(ColorType.ACTION_KEY_BACKGROUND)
        return GradientDrawable().apply {
            cornerRadius = 8 * res.displayMetrics.density
            setColor(ColorStateList(arrayOf(intArrayOf(android.R.attr.state_pressed), intArrayOf()), intArrayOf(acento, color(colores))))
        }
    }

    /** El fondo redondo de ?123 y ABC; solo en el estilo redondeado con bordes, que es el de fábrica. */
    fun fondoPastilla(colores: Colors): Drawable? {
        if (colores.themeStyle != KeyboardTheme.STYLE_ROUNDED || !colores.hasKeyBorders) return null
        return GradientDrawable().apply {
            cornerRadius = 1000f
            setColor(Color.WHITE)
            colores.setColor(this, ColorType.FUNCTIONAL_KEY_BACKGROUND)
        }
    }

    /** Texto de una tecla de PC; si no cabe en una línea y tiene un espacio («Re Pág»), en dos. */
    fun pintaTexto(lienzo: Canvas, pincel: Paint, texto: String, ancho: Int, alto: Int, letra: Typeface?, enganchada: Boolean, colores: Colors) {
        val flecha = texto.length == 1
        pincel.typeface = letra
        pincel.textAlign = Paint.Align.CENTER
        pincel.textScaleX = 1f
        pincel.clearShadowLayer()
        pincel.color = if (enganchada) colores.get(ColorType.ACTION_KEY_ICON) else colores.get(ColorType.FUNCTIONAL_KEY_TEXT)
        val hueco = ancho * 0.9f
        val normal = minOf(alto * if (flecha) 0.5f else 0.34f, ancho * if (flecha) 0.6f else 0.4f)
        pincel.textSize = normal
        var lineas = listOf(texto)
        if (pincel.measureText(texto) > hueco && ' ' in texto) lineas = texto.split(' ')
        val mayor = lineas.maxOf { pincel.measureText(it) }
        if (mayor > hueco) pincel.textSize = normal * hueco / mayor
        if (lineas.size > 1) pincel.textSize = minOf(pincel.textSize, alto * 0.32f)
        val paso = pincel.textSize * 1.05f
        val m = pincel.fontMetrics
        val centro = alto / 2f - (m.ascent + m.descent) / 2f
        lineas.forEachIndexed { i, linea ->
            lienzo.drawText(linea, ancho / 2f, centro + (i - (lineas.size - 1) / 2f) * paso, pincel)
        }
    }

    // --- botón «PC» ---

    fun preparaBoton(boton: TextView, alPulsar: () -> Unit) {
        val ajustes = Settings.getValues()
        val colores = ajustes.mColors
        val encendido = ajustes.mShowsPcKeys
        val texto = colores.get(ColorType.KEY_TEXT)
        boton.background = GradientDrawable().apply {
            cornerRadius = 1000f
            if (encendido) setColor(colores.get(ColorType.ACTION_KEY_BACKGROUND))
            else {
                setColor(Color.TRANSPARENT)
                setStroke((1.5f * boton.resources.displayMetrics.density).toInt(), ColorUtils.setAlphaComponent(texto, 200))
            }
        }
        boton.setTextColor(if (encendido) colores.get(ColorType.ACTION_KEY_ICON) else ColorUtils.setAlphaComponent(texto, 220))
        boton.isActivated = encendido
        boton.setOnClickListener { alPulsar() }
    }
}
