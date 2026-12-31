// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputConnection
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.KeyboardTypeface
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.AudioAndHapticFeedbackManager
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.databinding.ClipboardSuggestionBinding
import helium314.keyboard.latin.settings.Settings

/**
 * Las pastillas de borrar: manteniendo pulsada la tecla de borrar se ofrece «Borrar todo», y después de eso, o de pegar, «Deshacer».
 */
object Deshacer {
    private class Cambio(val puesto: String, val quitado: String)

    /** Más que esto no se le pide a la aplicación de una vez, ni se borra: lo borrado siempre se puede recuperar. */
    private const val MAXIMO = 100_000
    private const val TRAS_PEGAR = 8000L
    private const val TRAS_BORRAR = 6000L
    private const val FOTO = 20_000
    private const val VECES = 3

    private var cambio: Cambio? = null
    private val reloj = Handler(Looper.getMainLooper())

    /** Se está ofreciendo borrarlo todo. */
    private var ofrece = false
    /** Lo que había al empezar a pulsar la tecla de borrar: delante del cursor, elegido y detrás. */
    private var foto: String? = null

    val hay get() = cambio != null || ofrece

    /** Se ha pulsado la tecla de borrar; [vez], las que lleva repetidas sin soltarla. */
    fun alBorrar(ime: LatinIME, vez: Int) {
        if (vez == 0) {
            if (ofrece) olvida()
            foto = ime.currentInputConnection?.let { leeTodo(it, FOTO) }
        } else if (vez >= VECES) {
            if (vez == VECES) {
                olvida()
                ofrece = true
                ime.setNeutralSuggestionStrip()
            }
            reloj.removeCallbacksAndMessages(null)
            reloj.postDelayed({ if (ofrece) { olvida(); ime.removeExternalSuggestions() } }, TRAS_BORRAR)
        }
    }

    private fun leeTodo(c: InputConnection, cuanto: Int): String? {
        val antes = c.getTextBeforeCursor(cuanto, 0) ?: return null
        val detras = c.getTextAfterCursor(cuanto, 0) ?: return null
        return if (antes.length >= cuanto || detras.length >= cuanto) null else "$antes${c.getSelectedText(0) ?: ""}$detras"
    }

    fun olvida() {
        cambio = null
        ofrece = false
        reloj.removeCallbacksAndMessages(null)
    }

    /** Pega [texto] y deja la pastilla unos segundos. */
    @JvmStatic fun pega(ime: LatinIME, texto: String?) {
        olvida()
        val quitado = ime.currentInputConnection?.getSelectedText(0)?.toString().orEmpty()
        ime.onTextInput(texto)
        if (texto.isNullOrEmpty()) return
        cambio = Cambio(texto, quitado)
        ime.setNeutralSuggestionStrip()
        reloj.postDelayed({ if (hay) { olvida(); ime.removeExternalSuggestions() } }, TRAS_PEGAR)
    }

    fun hayAlgoEscrito(ime: LatinIME): Boolean = ime.currentInputConnection?.let {
        !it.getTextBeforeCursor(1, 0).isNullOrEmpty() || !it.getTextAfterCursor(1, 0).isNullOrEmpty() || !it.getSelectedText(0).isNullOrEmpty()
    } == true

    /** Vacía la casilla en la que se escribe. */
    fun borraTodo(ime: LatinIME) {
        val antesDeBorrar = foto // con las letras que se han ido mientras se mantenía la tecla
        foto = null
        olvida()
        ime.acabaLaPalabra()
        val c = ime.currentInputConnection ?: return
        val antes = c.getTextBeforeCursor(MAXIMO, 0)?.toString().orEmpty()
        val elegido = c.getSelectedText(0)?.toString().orEmpty()
        val detras = c.getTextAfterCursor(MAXIMO, 0)?.toString().orEmpty()
        if (antes.isEmpty() && elegido.isEmpty() && detras.isEmpty()) return
        c.enBloque {
            c.deleteSurroundingText(antes.length, detras.length)
            if (elegido.isNotEmpty()) c.commitText("", 1)
        }
        cambio = Cambio("", antesDeBorrar ?: (antes + elegido + detras))
        ime.setNeutralSuggestionStrip()
    }

    private fun deshaz(ime: LatinIME) {
        val que = cambio ?: return
        olvida()
        ime.acabaLaPalabra()
        val c = ime.currentInputConnection
        if (c != null) {
            val sigueIgual = if (que.puesto.isEmpty()) !hayAlgoEscrito(ime)
                else c.getTextBeforeCursor(que.puesto.length, 0)?.toString() == que.puesto
            if (sigueIgual) c.enBloque {
                c.deleteSurroundingText(que.puesto.length, 0)
                if (que.quitado.isNotEmpty()) c.commitText(que.quitado, 1)
            }
        }
        ime.removeExternalSuggestions()
    }

    private fun InputConnection.enBloque(hace: () -> Unit) { beginBatchEdit(); hace(); endBatchEdit() }

    /** Nulo: no hay nada que deshacer. */
    @JvmStatic fun pastilla(ime: LatinIME, franja: ViewGroup): View? {
        if (!hay || (ofrece && !hayAlgoEscrito(ime))) return null
        val borrar = ofrece
        val caja = ClipboardSuggestionBinding.inflate(LayoutInflater.from(ime), franja, false)
        val colores = Settings.getValues().mColors
        caja.clipboardSuggestionClose.isVisible = false
        caja.clipboardSuggestionText.apply {
            KeyboardTypeface.applyToTextView(this)
            setText(if (borrar) R.string.tk_borrar_todo else R.string.tk_deshacer)
            setTextColor(colores.get(ColorType.KEY_TEXT))
            val icono = ContextCompat.getDrawable(ime, if (borrar) R.drawable.tk_papelera else R.drawable.tk_deshacer)?.mutate()?.apply {
                setTint(colores.get(ColorType.KEY_TEXT))
                setBounds(0, 0, lineHeight, lineHeight)
            }
            setCompoundDrawablesRelative(icono, null, null, null)
        }
        val alTocar = View.OnClickListener {
            AudioAndHapticFeedbackManager.getInstance().performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, it, HapticEvent.KEY_PRESS)
            if (borrar) borraTodo(ime) else deshaz(ime)
        }
        caja.root.setOnClickListener(alTocar)
        caja.clipboardSuggestionText.setOnClickListener(alTocar)
        caja.root.background = InsetDrawable(GradientDrawable().apply {
            cornerRadius = 1000f
            setColor(colores.get(ColorType.CLIPBOARD_SUGGESTION_BACKGROUND))
        }, 0, (5 * ime.resources.displayMetrics.density).toInt(), 0, (5 * ime.resources.displayMetrics.density).toInt())
        return caja.root
    }
}
