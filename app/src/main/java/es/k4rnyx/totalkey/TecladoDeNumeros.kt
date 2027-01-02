// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import helium314.keyboard.keyboard.KeyboardMode
import helium314.keyboard.keyboard.KeyboardSwitcher

/** En las casillas de números, fechas y horas, «ABC» pasa a las letras y «?123» vuelve a los números. */
object TecladoDeNumeros {
    /** Se ha pedido el de letras en la casilla de ahora. */
    @JvmStatic var letras = false

    /** La casilla de ahora es de números, de fecha o de hora. */
    val esDeNumeros get() = when (KeyboardSwitcher.getInstance().keyboard?.mId?.mode) {
        KeyboardMode.NUMBER, KeyboardMode.DATE, KeyboardMode.TIME, KeyboardMode.DATETIME -> true
        else -> false
    }

    /** Se hace al soltar la tecla: si se hiciera al pulsarla, al levantar el dedo se escribiría la que haya quedado debajo. */
    fun alterna() {
        letras = !letras
        KeyboardSwitcher.getInstance().run { reloadMainKeyboard(); resetKeyboardStateToAlphabet() }
    }
}
