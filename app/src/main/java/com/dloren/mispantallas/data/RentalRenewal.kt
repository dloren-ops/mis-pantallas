package com.dloren.mispantallas.data

import com.dloren.mispantallas.util.DateUtils
import com.dloren.mispantallas.util.DateUtils.toStartOfDayMillis
import kotlin.math.round

/**
 * El día desde el que se cuenta la renovación de este alquiler. Si todavía no venció es el día en
 * que vence, así los días nuevos se suman a los que le quedan. Si ya venció se cuenta desde hoy, o
 * con [fromExpiry] desde que venció, para quien siguió usando la pantalla sin pagar.
 */
fun Account.renewalStartMillis(fromExpiry: Boolean = false, now: Long = System.currentTimeMillis()): Long =
    if (fromExpiry || !isExpired(now)) endDateMillis else DateUtils.toLocalDate(now).toStartOfDayMillis()

/** Este alquiler por [days] días contados desde [startMillis], con el precio de esos días. */
fun Account.renewed(days: Int, startMillis: Long, price: Double = priceFor(days)): Account =
    startingAt(startMillis).copy(durationDays = days, price = price)

/** Lo que cuestan [days] días de esta pantalla según su precio; 0 si no se le cargó. */
fun Account.priceFor(days: Int): Double {
    val exact = if (durationDays <= 0 || days == durationDays) price else price * days / durationDays
    return round(exact * 100) / 100
}
