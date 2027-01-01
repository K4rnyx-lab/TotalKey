// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import android.text.InputType
import android.view.inputmethod.EditorInfo
import helium314.keyboard.compat.AppWorkarounds
import helium314.keyboard.latin.utils.InputTypeUtils

/**
 * La tecla de aceptar donde la aplicación no la pide: lupa en los buscadores y flecha en las casillas de una línea.
 * En los mensajes, Intro cambia de línea y «enviar» sale al dejarla pulsada, salvo si la aplicación ya lleva su botón.
 * Lo que la aplicación pide se queda como está.
 */
object Aceptar {
    private const val VARIAS = InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_IME_MULTI_LINE
    private val BUSCA = Regex("""^\W*(b[uú]s[cq]|search|find\b|(re)?cherche|pesquis|procur|cerca\b|such)""", RegexOption.IGNORE_CASE)

    /** El teclado no ve los botones de la pantalla: aquí van las que llevan el suyo, y las notas, donde no hay nada que enviar. */
    private val CON_BOTON = listOf(
        "com.whatsapp", "org.telegram", "org.thunderdog.challegram", "org.thoughtcrime.securesms", "com.google.android.apps.messaging",
        "com.samsung.android.messaging", "com.android.mms", "com.anthropic.claude", "com.openai.chatgpt", "com.google.android.apps.bard",
        "com.google.android.apps.dynamite", "com.facebook.", "com.instagram.", "com.discord", "com.Slack", "com.skype", "com.snapchat", "com.twitter.",
        "com.zhiliaoapp.musically", "com.microsoft.teams", "com.microsoft.office.", "com.google.android.gm", "com.samsung.android.email",
        "com.google.android.keep", "com.samsung.android.app.notes", "com.google.android.apps.docs",
    )

    private fun conBoton(e: EditorInfo) = e.packageName?.let { p -> CON_BOTON.any { p.startsWith(it) } } == true
    private fun clase(e: EditorInfo) = e.inputType and InputType.TYPE_MASK_CLASS
    private fun variasLineas(e: EditorInfo) = clase(e) == InputType.TYPE_CLASS_TEXT && e.inputType and VARIAS != 0
    private fun opciones(e: EditorInfo) = AppWorkarounds.adjustImeOptions(e.imeOptions, e.packageName)
    private fun declarada(e: EditorInfo) = opciones(e) and EditorInfo.IME_MASK_ACTION
    private fun nada(accion: Int) = accion == EditorInfo.IME_ACTION_NONE || accion == EditorInfo.IME_ACTION_UNSPECIFIED

    private fun buscador(e: EditorInfo) = clase(e) == InputType.TYPE_CLASS_TEXT &&
        (e.inputType and InputType.TYPE_MASK_VARIATION == InputType.TYPE_TEXT_VARIATION_FILTER
            || listOf(e.hintText, e.label, e.fieldName).any { it != null && BUSCA.containsMatchIn(it) })

    /** Lo que enseña la tecla. */
    @JvmStatic fun tecla(e: EditorInfo): Int {
        val pedida = InputTypeUtils.getImeOptionsActionIdFromEditorInfo(e)
        if (!nada(pedida) || clase(e) == InputType.TYPE_NULL) return pedida
        val declarada = declarada(e)
        val tapada = opciones(e) and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0
        if (!tapada && !nada(declarada)) return pedida // en los mensajes, Intro cambia de línea
        if (declarada == EditorInfo.IME_ACTION_SEARCH || buscador(e)) return EditorInfo.IME_ACTION_SEARCH
        if (variasLineas(e) || conBoton(e)) return pedida
        return if (nada(declarada)) EditorInfo.IME_ACTION_GO else declarada
    }

    /** Lo que se le manda a la aplicación al pulsarla. */
    @JvmStatic fun accion(e: EditorInfo): Int {
        val pedida = InputTypeUtils.getImeOptionsActionIdFromEditorInfo(e)
        // si la aplicación no dice nada, tampoco se le cambia: espera eso mismo
        return if (pedida == EditorInfo.IME_ACTION_UNSPECIFIED) pedida else tecla(e)
    }

    /** Si «enviar» sale al dejar pulsado Intro. */
    @JvmStatic fun ofreceEnviar(e: EditorInfo) = variasLineas(e) && nada(tecla(e)) && !conBoton(e)

    @JvmStatic fun envio(e: EditorInfo) = declarada(e).let { if (nada(it)) EditorInfo.IME_ACTION_SEND else it }
}
