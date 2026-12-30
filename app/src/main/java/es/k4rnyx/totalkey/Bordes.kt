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
        vista.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> ajusta(v) }
    }

    private fun ajusta(vista: View) {
        val marco = vista.findViewById<View>(R.id.main_keyboard_frame) ?: return
        val quita = ViewCompat.getRootWindowInsets(vista)
            ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        var izq = 0
        var der = 0
        if (quita != null && !Settings.getValues().mIsFloatingKeyboard) {
            // Android ya aparta parte según la versión: solo se añade lo que falte
            val sitio = IntArray(2).also { vista.getLocationInWindow(it) }
            izq = (quita.left - sitio[0]).coerceAtLeast(0)
            der = (quita.right - (vista.rootView.width - sitio[0] - vista.width)).coerceAtLeast(0)
        }
        if (marco.paddingLeft != izq || marco.paddingRight != der)
            marco.post { marco.setPadding(izq, marco.paddingTop, der, marco.paddingBottom) }
    }
}
