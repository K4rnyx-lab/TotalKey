// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.graphics.ColorUtils
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.clipboard.ClipboardAdapter
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.AudioAndHapticFeedbackManager
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs

/** La barra de arriba del portapapeles: volver, encenderlo o apagarlo y elegir varios para fijarlos o borrarlos. */
@SuppressLint("ViewConstructor")
class CabeceraPortapapeles(ctx: Context, private val lista: ClipboardAdapter, private val volver: () -> Unit) : LinearLayout(ctx) {
    private val colores get() = Settings.getValues().mColors
    private val dp get() = resources.displayMetrics.density
    private val tinta get() = colores.get(ColorType.KEY_TEXT)
    private var preguntando = false

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutDirection = LAYOUT_DIRECTION_LTR
        lista.alElegir = { preguntando = false; pinta() }
        pinta()
    }

    /** Al abrir el portapapeles se empieza siempre sin nada elegido. */
    fun empieza() {
        lista.elegidos = null
        preguntando = false
        pinta()
    }

    private fun elige(ids: Set<Long>?) {
        lista.elegidos = ids
        preguntando = false
        pinta()
    }

    private fun pinta() {
        removeAllViews()
        val ids = lista.elegidos
        if (ids == null) {
            boton(R.drawable.tk_volver, R.string.tk_volver) { volver() }
            titulo(context.getString(R.string.tk_portapapeles))
            val prefs = context.prefs()
            val encendido = prefs.getBoolean(Settings.PREF_ENABLE_CLIPBOARD_HISTORY, Defaults.PREF_ENABLE_CLIPBOARD_HISTORY)
            boton(if (encendido) R.drawable.tk_encendido else R.drawable.tk_apagado,
                if (encendido) R.string.tk_porta_encendido else R.string.tk_porta_apagado, acento = encendido) {
                prefs.edit { putBoolean(Settings.PREF_ENABLE_CLIPBOARD_HISTORY, !encendido) }
                pinta()
                KeyboardSwitcher.getInstance().showToast(context.getString(
                    if (encendido) R.string.tk_porta_apagado else R.string.tk_porta_encendido), true)
            }
            boton(R.drawable.tk_lapiz, R.string.tk_elegir, vale = lista.itemCount > 0) { elige(emptySet()) }
        } else if (preguntando) {
            titulo(context.getString(R.string.tk_borrar_n, ids.size))
            texto(R.string.tk_cancelar, false) { preguntando = false; pinta() }
            texto(R.string.tk_borrar, true) {
                lista.clipboardHistoryManager?.borra(ids)
                elige(null)
            }
        } else {
            boton(R.drawable.tk_cerrar, R.string.tk_cerrar) { elige(null) }
            titulo(if (ids.isEmpty()) context.getString(R.string.tk_elige) else context.getString(R.string.tk_elegidos, ids.size))
            boton(R.drawable.tk_todo, R.string.tk_elegir_todos) { elige(lista.todos()) }
            boton(R.drawable.tk_chincheta, R.string.tk_fijar, vale = ids.isNotEmpty()) {
                lista.clipboardHistoryManager?.fija(ids)
                elige(null)
            }
            boton(R.drawable.tk_papelera, R.string.tk_borrar, vale = ids.isNotEmpty()) { preguntando = true; pinta() }
        }
    }

    private fun titulo(que: String) = addView(TextView(context).apply {
        text = que
        setTextColor(tinta)
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18f)
        typeface = Typeface.DEFAULT
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        setPadding((8 * dp).toInt(), 0, (4 * dp).toInt(), 0)
    }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

    private fun fondo(quieto: Int): ColorStateList {
        val acento = colores.get(ColorType.ACTION_KEY_BACKGROUND)
        return ColorStateList(arrayOf(intArrayOf(android.R.attr.state_pressed), intArrayOf()),
            intArrayOf(ColorUtils.blendARGB(quieto, acento, 0.5f), quieto))
    }

    private fun tecla() = ColorUtils.setAlphaComponent(colores.get(ColorType.KEY_BACKGROUND), 255)

    private fun View.alTocar(hace: () -> Unit) = setOnClickListener {
        AudioAndHapticFeedbackManager.getInstance().performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, this, HapticEvent.KEY_PRESS)
        hace()
    }

    private fun boton(icono: Int, texto: Int, acento: Boolean = false, vale: Boolean = true, hace: () -> Unit) {
        addView(ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER
            setImageDrawable(ContextCompat.getDrawable(context, icono)?.mutate()?.apply {
                setTint(if (acento) colores.get(ColorType.ACTION_KEY_BACKGROUND) else tinta)
            })
            // el redondel es pequeño, pero se puede tocar todo lo alto de la barra
            background = InsetDrawable(GradientDrawable().apply { cornerRadius = 40 * dp; color = fondo(tecla()) }, (2 * dp).toInt())
            contentDescription = context.getString(texto)
            isEnabled = vale
            alpha = if (vale) 1f else 0.35f
            alTocar(hace)
        }, LayoutParams((40 * dp).toInt(), LayoutParams.MATCH_PARENT).apply { marginStart = (5 * dp).toInt(); marginEnd = (5 * dp).toInt() })
    }

    private fun texto(que: Int, fuerte: Boolean, hace: () -> Unit) {
        addView(TextView(context).apply {
            setText(que)
            gravity = Gravity.CENTER
            setTextColor(if (fuerte) colores.get(ColorType.ACTION_KEY_ICON) else tinta)
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16f)
            typeface = Typeface.DEFAULT
            maxLines = 1
            background = InsetDrawable(GradientDrawable().apply {
                cornerRadius = 40 * dp
                color = fondo(if (fuerte) colores.get(ColorType.ACTION_KEY_BACKGROUND) else tecla())
            }, (2 * dp).toInt())
            setPadding((18 * dp).toInt(), 0, (18 * dp).toInt(), 0)
            alTocar(hace)
        }, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT).apply { marginStart = (4 * dp).toInt(); marginEnd = (4 * dp).toInt() })
    }
}
