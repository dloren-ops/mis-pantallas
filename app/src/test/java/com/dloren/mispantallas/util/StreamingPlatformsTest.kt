package com.dloren.mispantallas.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Comprueba que guardar otra plataforma no la repita en la lista. */
class StreamingPlatformsTest {

    @Test
    fun `una plataforma nueva no esta en la lista`() {
        assertNull(findListedPlatform("Vix", emptyList()))
        assertNull(findListedPlatform("Netflix Kids", listOf("Vix")))
        assertNull(findListedPlatform("  ", listOf("Vix")))
    }

    @Test
    fun `se reconoce aunque se escriba con otras mayusculas o espacios`() {
        assertEquals("Netflix", findListedPlatform(" netflix ", emptyList()))
        assertEquals("Vix", findListedPlatform("VIX", listOf("IPTV", "Vix")))
    }
}
