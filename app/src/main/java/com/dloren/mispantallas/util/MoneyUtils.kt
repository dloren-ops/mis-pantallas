package com.dloren.mispantallas.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/** Formatea un monto con separador de miles y 2 decimales, según el locale del dispositivo. */
fun formatCurrency(amount: Double): String = String.format(Locale.getDefault(), "%,.2f", amount)

/** Deja de lo que se escribe en una casilla de dinero solo lo que puede ser un monto. */
fun filterAmountInput(text: String): String = text.filter { it in '0'..'9' || it == '.' || it == ',' }

/** Miles separados con punto o con coma: "15.000", "1,500,000". */
private val THOUSANDS = Regex("[1-9]\\d{0,2}([.,]\\d{3})+")

/**
 * El monto escrito en una casilla, con los decimales separados con punto o con coma. "15.000" son
 * quince mil, no quince. null si no hay ningún monto.
 */
fun parseAmount(text: String): Double? {
    val clean = filterAmountInput(text)
    if (THOUSANDS.matches(clean)) return clean.filter { it.isDigit() }.toDouble()
    val separator = clean.lastIndexOfAny(charArrayOf('.', ','))
    val whole = if (separator < 0) clean else clean.take(separator).filter { it.isDigit() }
    val decimals = if (separator < 0) "" else clean.drop(separator + 1)
    return "$whole.$decimals".toDoubleOrNull()
}

/** Un monto como se escribe en una casilla, sin decimales de más. Vacío si no hay monto. */
fun amountText(amount: Double): String =
    if (amount <= 0.0) {
        ""
    } else {
        BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    }
