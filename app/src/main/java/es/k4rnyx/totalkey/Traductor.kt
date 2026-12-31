// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.utils.Log

/**
 * El teclado no sale a internet: lo seleccionado se le pasa a la aplicación Traductor de Google o, si no está, al navegador.
 * Si allí se copia la traducción, a la vuelta se pone en lugar de lo que estaba seleccionado.
 */
object Traductor {
    private const val PAQUETE = "com.google.android.apps.translate"
    private const val ESPERA = 5 * 60 * 1000L

    /** Lo que se ha mandado a traducir, desde qué aplicación y cuándo. */
    private class Encargo(val texto: String, val aplicacion: String?, val hora: Long) { var traducido: String? = null }
    private var encargo: Encargo? = null

    private fun web(texto: String, de: String): Intent {
        val a = if (de == "en") "es" else "en"
        return Intent(Intent.ACTION_VIEW, Uri.parse("https://translate.google.com/").buildUpon().appendQueryParameter("sl", de)
            .appendQueryParameter("tl", a).appendQueryParameter("op", "translate").appendQueryParameter("text", texto).build())
    }

    /** Las maneras de abrirlo, de mejor a peor. Sin conexión, la ventanita no traduce, y con la dirección web la aplicación se abre vacía. */
    fun intentos(texto: String, conexion: Boolean, lengua: String): List<Intent> {
        val ventanita = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) null else Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain")
            .putExtra(Intent.EXTRA_PROCESS_TEXT, texto).putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
        val entera = web(texto, lengua)
        val enviar = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto)
        return ((if (conexion) listOf(ventanita, entera, enviar) else listOf(enviar, entera, ventanita)).filterNotNull().map { it.setPackage(PAQUETE) } +
            web(texto, "auto")).map { it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    }

    @Suppress("DEPRECATION")
    private fun hayConexion(ctx: Context) = try {
        (ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).activeNetworkInfo?.isConnected == true
    } catch (e: Exception) { true }

    /** Falso: no hay ni traductor ni navegador. */
    fun abre(ime: LatinIME, texto: String, lengua: String): Boolean {
        val abierto = intentos(texto, hayConexion(ime), lengua).any { i ->
            try { ime.startActivity(i); true } catch (e: Exception) { Log.w("Traductor", "no se abre: " + e.message); false }
        }
        encargo = if (abierto) Encargo(texto, ime.currentInputEditorInfo?.packageName, System.currentTimeMillis()) else null
        return abierto
    }

    /** Se ha copiado algo mientras se traducía. */
    fun copiado(texto: String?) {
        encargo?.let { if (!texto.isNullOrBlank() && texto.trim() != it.texto.trim()) it.traducido = texto }
    }

    fun olvida() { encargo = null }

    /** De vuelta en la aplicación: si lo seleccionado sigue estándolo, se cambia por la traducción. */
    fun alVolver(ime: LatinIME, aplicacion: String?) {
        val e = encargo ?: return
        if (aplicacion != e.aplicacion) return
        encargo = null
        val nuevo = e.traducido ?: return
        if (System.currentTimeMillis() - e.hora > ESPERA) return
        // la selección puede tardar un poco en volver
        val reloj = Handler(Looper.getMainLooper())
        fun mira(veces: Int) {
            if (ime.currentInputEditorInfo?.packageName != aplicacion) return
            if (ime.currentInputConnection?.getSelectedText(0)?.toString() == e.texto) {
                // lo que se ha seleccionado con espacios o saltos de línea a los lados, los conserva
                val delante = e.texto.takeWhile { it.isWhitespace() }
                val detras = if (e.texto.isBlank()) "" else e.texto.takeLastWhile { it.isWhitespace() }
                ime.yaEstaPegado()
                Deshacer.pega(ime, delante + nuevo.trim() + detras)
            } else if (veces > 0) reloj.postDelayed({ mira(veces - 1) }, 150)
        }
        reloj.postDelayed({ mira(5) }, 100)
    }
}
