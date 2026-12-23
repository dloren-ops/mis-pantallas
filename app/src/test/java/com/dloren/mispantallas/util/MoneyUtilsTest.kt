package com.dloren.mispantallas.util

import org.junit.Assert.assertEquals
import org.junit.Test

/** Comprueba que un monto se entienda igual se escriba con punto, con coma o sin nada. */
class MoneyUtilsTest {

    @Test
    fun `los miles se entienden con punto o con coma`() {
        listOf("15000", "15.000", "15,000", "15000.0", "15000,00").forEach { assertEquals(it, 15000.0, parseAmount(it)!!, 0.0) }
        listOf("1500000", "1.500.000", "1,500,000", "1.500.000,00").forEach { assertEquals(it, 1_500_000.0, parseAmount(it)!!, 0.0) }
    }

    @Test
    fun `los decimales se entienden con punto o con coma`() {
        listOf("3.5", "3,5", "3.50", "3,").zip(listOf(3.5, 3.5, 3.5, 3.0)).forEach { (text, amount) ->
            assertEquals(text, amount, parseAmount(text)!!, 0.0)
        }
        assertEquals(0.5, parseAmount("0.500")!!, 0.0)
        assertEquals(0.5, parseAmount(",5")!!, 0.0)
    }

    @Test
    fun `sin numeros no hay monto`() {
        listOf("", ".", ",", " ", "abc").forEach { assertEquals(it, null, parseAmount(it)) }
        assertEquals("15.000,5", filterAmountInput("$ 15.000,5 pesos"))
    }

    @Test
    fun `lo que se muestra en la casilla se vuelve a leer igual`() {
        assertEquals("15000", amountText(15000.0))
        assertEquals("15000000", amountText(15_000_000.0))
        assertEquals("3.5", amountText(3.5))
        assertEquals("100", amountText(100.0))
        assertEquals("", amountText(0.0))
        listOf(1.0, 3.5, 12.35, 999.99, 15000.0, 1234567.89, 15_000_000.0).forEach { assertEquals(it, parseAmount(amountText(it))!!, 0.0) }
    }
}
