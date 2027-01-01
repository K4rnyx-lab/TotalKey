// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Region
import android.graphics.Typeface
import helium314.keyboard.keyboard.KeyboardTypeface
import helium314.keyboard.keyboard.KeyboardView
import helium314.keyboard.keyboard.PopupKeysKeyboardView
import helium314.keyboard.keyboard.emoji.EmojiPageKeyboardView
import helium314.keyboard.latin.common.isEmoji
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import kotlin.math.abs
import kotlin.math.roundToInt

/** Letras de las teclas más grandes y con más cuerpo. Vale para cualquier letra del sistema, tenga o no negrita propia. */
object Letra {
    private const val TAMANO = 1.2f
    private const val TAMANO_TABLETA = 1.35f

    fun esTableta(res: Resources) = res.configuration.smallestScreenWidthDp >= 600
    @JvmStatic fun tamano(res: Resources) = if (esTableta(res)) TAMANO_TABLETA else TAMANO
    /** Borrar, Mayús e Intro miden lo mismo en todos los aparatos: en las teclas de una tableta se quedaban pequeños. */
    @JvmStatic fun escalaDeIconos(res: Resources) = if (esTableta(res)) 1.4f else 1f

    private val caja = Rect()

    /**
     * Cada letra del sistema pone los dibujos a su altura, y con algunas se salían por abajo. Los números se centran por
     * su dibujo, todos a la vez para que queden en línea; lo demás solo se sube si llega demasiado al borde de la tecla.
     */
    @JvmStatic fun colocaBase(v: KeyboardView, p: Paint, rotulo: String, alto: Int, base: Float): Float {
        if (v is EmojiPageKeyboardView || v is PopupKeysKeyboardView || rotulo.codePointCount(0, rotulo.length) != 1 || isEmoji(rotulo)) return base
        val c = rotulo[0]
        if (c in '0'..'9') {
            p.getTextBounds(NUMEROS, 0, NUMEROS.length, caja)
            val cabe = alto * 0.62f
            if (caja.height() > cabe) {
                p.textSize *= cabe / caja.height()
                p.getTextBounds(NUMEROS, 0, NUMEROS.length, caja)
            }
            return alto / 2f - caja.exactCenterY()
        }
        val juntas = when { c.isLowerCase() -> "bdfgjpqy"; c.isUpperCase() -> "GJPQY"; else -> rotulo }
        p.getTextBounds(juntas, 0, juntas.length, caja)
        if (!c.isLetter()) return minOf(base, alto * 0.86f - caja.bottom)
        val sube = minOf(base, alto * 0.94f - caja.bottom)
        // en una tecla baja puede no haber sitio para los rabos y los palos: entonces, repartido
        return if (sube + caja.top < alto * 0.06f) minOf(base, alto / 2f - caja.exactCenterY()) else sube
    }
    private const val NUMEROS = "0123456789"

    /** El símbolo de la esquina, pegado arriba y a la derecha por su dibujo: así puede ser grande sin pisar la letra. */
    @JvmStatic fun dibujaEsquina(c: Canvas, p: Paint, rotulo: String, ancho: Int, alto: Int): Boolean {
        if (rotulo.codePointCount(0, rotulo.length) != 1 || isEmoji(rotulo)) return false
        p.textAlign = Paint.Align.LEFT
        p.textSize *= aumento(ancho, alto)
        val sitio = esquina(p, rotulo, ancho, alto) ?: return false
        c.drawText(rotulo, 0, rotulo.length, sitio.left - caja.left, sitio.top - caja.top, p)
        return true
    }

    /** De fábrica, más grandes que en HeliBoard; en las teclas bajas y anchas (tumbado) sobra sitio a los lados. */
    private fun aumento(ancho: Int, alto: Int) = ESQUINA * if (ancho > alto * 1.5f) 1.3f else 1f

    /** Dónde cae el dibujo del símbolo; en [caja] quedan sus medidas. */
    private fun esquina(p: Paint, rotulo: String, ancho: Int, alto: Int): RectF? {
        p.getTextBounds(ALTOS, 0, ALTOS.length, caja)
        val sube = caja.top
        val mide = caja.height()
        p.getTextBounds(rotulo, 0, rotulo.length, caja)
        if (caja.isEmpty) return null
        val margen = minOf(ancho, alto) * .07f
        // el guion bajo caía encima de la letra
        val y = margen - sube - if (rotulo == "_") mide * .3f else 0f
        val x = ancho - margen - caja.right
        return RectF(x + caja.left, y + caja.top, x + caja.right, y + caja.bottom)
    }

    /** Lo que se echa a la izquierda una letra alta («d», «f») para que no la toque el símbolo de su tecla. */
    @JvmStatic fun aparta(p: Paint, letra: String, base: Float, rotulo: String, tamano: Float, ancho: Int, alto: Int): Float {
        if (rotulo.codePointCount(0, rotulo.length) != 1 || isEmoji(rotulo)) return 0f
        otra.textSize = tamano * aumento(ancho, alto)
        otra.typeface = KeyboardTypeface.resolve(rotulo, Typeface.DEFAULT_BOLD)
        val s = esquina(otra, rotulo, ancho, alto) ?: return 0f
        // solo la parte de la letra que está a la altura del símbolo
        p.getTextPath(letra, 0, letra.length, 0f, base, trazo)
        val franja = Region(-ancho, -alto, 2 * ancho, (s.bottom + alto * .02f).toInt())
        if (!trozo.setPath(trazo, franja)) return 0f
        val derecha = (ancho - p.measureText(letra)) / 2f + trozo.bounds.right
        return (derecha + ancho * .03f - s.left).coerceIn(0f, ancho * .13f)
    }
    private val otra = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trazo = Path()
    private val trozo = Region()
    private const val ESQUINA = 1.4f
    /** Más grandes pisan la letra. */
    const val ESQUINA_MAX = 1.3f
    private const val ALTOS = "&#%?"

    /** Cuánto engorda el trazo respecto al tamaño de la letra. */
    private const val GROSOR = .022f

    @JvmStatic fun esLetraSuelta(v: KeyboardView, rotulo: String) =
        v !is EmojiPageKeyboardView && v !is PopupKeysKeyboardView && rotulo.codePointCount(0, rotulo.length) == 1
            && rotulo[0].isLetterOrDigit()

    const val GROSOR_MIN = -1f
    const val GROSOR_MAX = 4f
    /** De lo que se guarda a lo que se enseña: 0 es lo de fábrica, y va de -5 a +5. */
    fun pasoDeGrosor(v: Float) = ((v - Defaults.PREF_TK_GROSOR) * 2f).roundToInt()
    fun grosorDePaso(n: Int) = (Defaults.PREF_TK_GROSOR + n / 2f).coerceIn(GROSOR_MIN, GROSOR_MAX)
    fun rotuloDeGrosor(v: Float) = pasoDeGrosor(v).let { if (it > 0) "+$it" else if (it < 0) "−${-it}" else "0" }

    private val muerde = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)

    /** Con más grosor se repasa el borde de la letra; con menos, se le quita. */
    @JvmStatic fun dibuja(c: Canvas, p: Paint, rotulo: String, x: Float, y: Float, v: KeyboardView) {
        val g = Settings.getValues().mGrosorLetra
        if (g == 0f || v is EmojiPageKeyboardView || isEmoji(rotulo)) return c.drawText(rotulo, 0, rotulo.length, x, y, p)
        p.strokeJoin = Paint.Join.ROUND
        p.strokeWidth = p.textSize * GROSOR * abs(g)
        if (g > 0f) {
            p.style = Paint.Style.FILL_AND_STROKE
            c.drawText(rotulo, 0, rotulo.length, x, y, p)
        } else {
            val color = p.color
            c.saveLayer(null, null)
            c.drawText(rotulo, 0, rotulo.length, x, y, p)
            p.clearShadowLayer()
            p.color = Color.BLACK
            p.style = Paint.Style.STROKE
            p.xfermode = muerde
            c.drawText(rotulo, 0, rotulo.length, x, y, p)
            p.xfermode = null
            c.restore()
            p.color = color
        }
        p.style = Paint.Style.FILL
        p.strokeWidth = 0f
    }
}
