// TotalKey. Creado por KnX & Claude (Anthropic). Copyright (C) 2026 KnX.
// SPDX-License-Identifier: GPL-3.0-only
package es.k4rnyx.totalkey

import helium314.keyboard.latin.makedict.DictIO
import org.junit.Assume
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test

/** Convierte diccionarios: DIC_ENTRA=x.dict DIC_SALE=x.combined, o al revés. Necesita MEDIR_LIB, como [Medidor]. */
@RunWith(RobolectricTestRunner::class)
class HazDiccionario {
    @Test fun convierte() {
        val entra = System.getenv("DIC_ENTRA")
        Assume.assumeTrue(entra != null)
        System.load(System.getenv("MEDIR_LIB")!!)
        val sale = System.getenv("DIC_SALE")!!
        if (entra!!.endsWith(".dict")) DictIO.writeCombinedDictionary(sale, DictIO.readBinaryDictionary(entra))
        else DictIO.writeBinaryDictionary(sale, DictIO.readCombinedDictionary(entra))
    }
}
