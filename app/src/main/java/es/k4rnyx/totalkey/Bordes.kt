// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings

/**
 * Tumbado, junto a la cámara quedaba una franja sin teclado. Aquí el fondo llega hasta el borde de la pantalla
 * y solo las teclas esquivan la cámara y la barra de Android.
 */
object Bordes {
    fun prepara(ventana: Window?, vista: View) {
        if (ventana == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        ventana.attributes = ventana.attributes.apply {
            layoutInDisplayCutoutMode =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        val marco = vista.findViewById<View>(R.id.main_keyboard_frame) ?: return
        ViewCompat.setOnApplyWindowInsetsListener(marco) { v, huecos ->
            // Android ya puede haber apartado parte (la barra, por ejemplo): aquí solo llega lo que falta
            val quita = huecos.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val flota = Settings.getValues().mIsFloatingKeyboard
            v.setPadding(if (flota) 0 else quita.left, v.paddingTop, if (flota) 0 else quita.right, v.paddingBottom)
            // las teclas también apartan los huecos por su cuenta: sin quitarlos de aquí, se descontarían dos veces
            huecos.inset(quita.left, 0, quita.right, 0)
        }
    }
}
