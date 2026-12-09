package com.dloren.mispantallas.util

import org.junit.Assert.assertEquals
import org.junit.Test

/** Comprueba cómo se reconoce lo que se escribe en "Cliente": número, @usuario o nombre. */
class WhatsAppHelperTest {

    @Test
    fun `numeros con cualquier formato se reconocen como telefono`() {
        assertEquals("573001234567", WhatsAppHelper.extractPhoneDigits("573001234567"))
        assertEquals("573001234567", WhatsAppHelper.extractPhoneDigits("+57 300 123 4567"))
        assertEquals("573001234567", WhatsAppHelper.extractPhoneDigits("+57 (300) 123-4567"))
        assertEquals("573001234567", WhatsAppHelper.extractPhoneDigits("57.300.123.4567"))
        // Espacio duro y marcas invisibles que agrega WhatsApp al copiar un número.
        assertEquals("573001234567", WhatsAppHelper.extractPhoneDigits("‪+57 300 1234567‬"))
    }

    @Test
    fun `usuarios y nombres no se toman como telefono`() {
        assertEquals("", WhatsAppHelper.extractPhoneDigits("@Marisol116"))
        assertEquals("", WhatsAppHelper.extractPhoneDigits("Marisol Pérez"))
        assertEquals("", WhatsAppHelper.extractPhoneDigits("12345"))
        assertEquals("", WhatsAppHelper.extractPhoneDigits("@12345678"))
    }

    @Test
    fun `usuarios con arroba se reconocen`() {
        assertEquals("Marisol116", WhatsAppHelper.extractUsername("@Marisol116"))
        assertEquals("juan.perez_7", WhatsAppHelper.extractUsername("  @juan.perez_7 "))
    }

    @Test
    fun `nombres comunes y numeros no son usuarios`() {
        assertEquals("", WhatsAppHelper.extractUsername("Marisol"))
        assertEquals("", WhatsAppHelper.extractUsername("Marisol Pérez"))
        assertEquals("", WhatsAppHelper.extractUsername("@Marisol Pérez"))
        assertEquals("", WhatsAppHelper.extractUsername("+57 300 123 4567"))
        assertEquals("", WhatsAppHelper.extractUsername("@12345678"))
        assertEquals("", WhatsAppHelper.extractUsername("@"))
    }
}
