// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import android.content.Context
import android.content.Intent
import android.os.Build
import helium314.keyboard.latin.utils.Log

/** El teclado no sale a internet: lo seleccionado se le pasa a la aplicación Traductor de Google, si está. */
object Traductor {
    private const val PAQUETE = "com.google.android.apps.translate"

    fun intentos(texto: CharSequence): List<Intent> = listOfNotNull(
        // en una ventanita encima de lo que se está escribiendo
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) null else Intent(Intent.ACTION_PROCESS_TEXT)
            .putExtra(Intent.EXTRA_PROCESS_TEXT, texto.toString()).putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true),
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, texto.toString()),
    ).map { it.setType("text/plain").setPackage(PAQUETE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

    /** Su ficha en Play Store; si no hay Play Store, no hace nada. */
    fun instala(ctx: Context) {
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=$PAQUETE")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (e: Exception) { Log.w("Traductor", "no hay tienda: " + e.message) }
    }

    /** Falso: no está instalado. */
    fun abre(ctx: Context, texto: CharSequence) = intentos(texto).any { i ->
        try { ctx.startActivity(i); true } catch (e: Exception) { Log.w("Traductor", "no se abre: " + e.message); false }
    }
}
