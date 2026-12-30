// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import android.graphics.Paint
import helium314.keyboard.keyboard.KeyboardView
import helium314.keyboard.keyboard.PopupKeysKeyboardView
import helium314.keyboard.keyboard.emoji.EmojiPageKeyboardView
import helium314.keyboard.latin.common.isEmoji
import helium314.keyboard.latin.settings.Settings

/** Letras de las teclas más grandes y con más cuerpo. Vale para cualquier letra del sistema, tenga o no negrita propia. */
object Letra {
    const val TAMANO = 1.2f
    /** Cuánto engorda el trazo respecto al tamaño de la letra. */
    private const val GROSOR = .022f

    @JvmStatic fun esLetraSuelta(v: KeyboardView, rotulo: String) =
        v !is EmojiPageKeyboardView && v !is PopupKeysKeyboardView && rotulo.codePointCount(0, rotulo.length) == 1
            && rotulo[0].isLetterOrDigit()

    @JvmStatic fun engorda(p: Paint, rotulo: String, v: KeyboardView) {
        val g = Settings.getValues().mGrosorLetra
        if (g <= 0f || v is EmojiPageKeyboardView || isEmoji(rotulo)) return
        p.style = Paint.Style.FILL_AND_STROKE
        p.strokeJoin = Paint.Join.ROUND
        p.strokeWidth = p.textSize * GROSOR * g
    }

    @JvmStatic fun normal(p: Paint) {
        p.style = Paint.Style.FILL
        p.strokeWidth = 0f
    }
}
