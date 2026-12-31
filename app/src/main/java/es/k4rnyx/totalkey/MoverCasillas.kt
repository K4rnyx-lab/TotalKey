// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View

/** Arrastrar las casillas del panel: las demás se apartan mientras se mueve una, y al soltarla se guarda el orden. */
@SuppressLint("ClickableViewAccessibility")
class MoverCasillas(private val vistas: List<View>, private val claves: List<String>, private val alSoltar: (List<String>) -> Unit) {
    /** Qué casilla hay en cada sitio. El sitio n es donde se dibujó la n. */
    private val orden = vistas.indices.toMutableList()
    private var cogida = -1
    private var x0 = 0f
    private var y0 = 0f

    // también en las filas: una casilla movida se sale de la suya, y Android ya no le daría los toques
    init { for (v in vistas + vistas.map { it.parent as View }.distinct()) v.setOnTouchListener { w, e -> toca(w, e) } }

    private fun x(i: Int) = vistas[i].left.toFloat()
    private fun y(i: Int) = ((vistas[i].parent as View).top + vistas[i].top).toFloat()

    /** La casilla que se ve ahora en ese punto. */
    private fun en(px: Float, py: Float): Int {
        val sitio = vistas.indices.firstOrNull { px >= x(it) && px < x(it) + vistas[it].width && py >= y(it) && py < y(it) + vistas[it].height } ?: return -1
        return orden[sitio]
    }

    private fun toca(w: View, e: MotionEvent): Boolean {
        val i = cogida
        val v = vistas.getOrNull(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (cogida >= 0) return true // con otro dedo ya se está moviendo una
                val deFila = w !in vistas
                val n = en(e.x + w.x - (if (deFila) w.x else 0f), e.y + if (deFila) w.top.toFloat() else (w.parent as View).top + w.y)
                if (n < 0) return true
                cogida = n
                val c = vistas[n]
                c.animate().cancel()
                // desde su sitio, aunque aún estuviera llegando a él
                val sitio = orden.indexOf(n)
                x0 = e.rawX - (x(sitio) - x(n))
                y0 = e.rawY - (y(sitio) - y(n))
                w.parent.requestDisallowInterceptTouchEvent(true)
                encima(c, true)
            }
            MotionEvent.ACTION_MOVE -> if (v != null) {
                v.translationX = e.rawX - x0
                v.translationY = e.rawY - y0
                val cx = x(i) + v.translationX
                val cy = y(i) + v.translationY
                val sitio = vistas.indices.minByOrNull { (x(it) - cx).let { d -> d * d } + (y(it) - cy).let { d -> d * d } }!!
                if (orden[sitio] != i) {
                    orden.remove(i)
                    orden.add(sitio, i)
                    coloca()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (v != null) {
                cogida = -1
                encima(v, false)
                coloca()
                alSoltar(orden.map { claves[it] })
            }
        }
        return true
    }

    private fun encima(v: View, si: Boolean) {
        v.translationZ = if (si) 12f else 0f
        (v.parent as View).translationZ = if (si) 12f else 0f
        v.alpha = if (si) 0.9f else 1f
    }

    private fun coloca() = orden.forEachIndexed { sitio, i ->
        if (i != cogida) vistas[i].animate().translationX(x(sitio) - x(i)).translationY(y(sitio) - y(i)).setDuration(150).start()
    }
}
