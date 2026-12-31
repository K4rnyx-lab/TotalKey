// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import android.util.TypedValue
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.AudioAndHapticFeedbackManager
import helium314.keyboard.latin.R
import helium314.keyboard.latin.RichInputMethodManager
import helium314.keyboard.latin.SuggestedWords
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings

/** Los iconos que ocupan el sitio de las sugerencias mientras no se ha escrito nada. */
object Atajos {
    /** Solo sale con algo seleccionado. */
    const val TRADUCIR = -90_001

    fun tocan(palabras: SuggestedWords, campoVacio: Boolean, seleccion: Boolean = false) =
        seleccion || palabras.isEmpty || palabras.isPunctuationSuggestions || (campoVacio && palabras.isPrediction)

    fun pon(franja: ViewGroup, seleccion: Boolean, alPulsar: (Int) -> Unit) {
        franja.removeAllViews()
        for ((codigo, icono, texto) in listOfNotNull(
            Triple(KeyCode.SETTINGS, R.drawable.tk_ajustes, R.string.tk_ajustes),
            Triple(KeyCode.CLIPBOARD, R.drawable.tk_portapapeles, R.string.tk_portapapeles),
            if (seleccion) Triple(TRADUCIR, R.drawable.tk_traducir, R.string.tk_traducir) else null,
            Triple(KeyCode.VOICE_INPUT, R.drawable.tk_micro, R.string.tk_dictar),
        )) franja.addView(ImageView(franja.context).apply {
            val ctx = context
            scaleType = ImageView.ScaleType.CENTER
            setImageDrawable(ContextCompat.getDrawable(ctx, icono)?.mutate()?.apply {
                setTint(ColorUtils.setAlphaComponent(Settings.getValues().mColors.get(ColorType.KEY_TEXT), 190))
            })
            contentDescription = ctx.getString(texto)
            val fondo = TypedValue()
            if (ctx.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, fondo, true) && fondo.resourceId != 0)
                setBackgroundResource(fondo.resourceId)
            setOnClickListener {
                AudioAndHapticFeedbackManager.getInstance().performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, this, HapticEvent.KEY_PRESS)
                val teclado = KeyboardSwitcher.getInstance()
                teclado.cierraHerramientas()
                if (codigo == KeyCode.VOICE_INPUT && !RichInputMethodManager.getInstance().isShortcutImeReady)
                    teclado.showToast(ctx.getString(R.string.tk_sin_dictado), false)
                else alPulsar(codigo)
            }
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
    }
}
