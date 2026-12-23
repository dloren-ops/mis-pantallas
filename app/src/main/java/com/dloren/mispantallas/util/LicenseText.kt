package com.dloren.mispantallas.util

import android.content.Context
import com.dloren.mispantallas.R
import com.dloren.mispantallas.data.licenseDaysLeft

/** Cuánto le falta a una licencia que está por vencer: "Tu licencia vence hoy", "…en 5 días". */
fun licenseEndingText(context: Context, expiresAtMillis: Long, now: Long = System.currentTimeMillis()): String =
    when (val days = licenseDaysLeft(expiresAtMillis, now)) {
        0L -> context.getString(R.string.license_ends_today)
        1L -> context.getString(R.string.license_ends_tomorrow)
        else -> context.getString(R.string.license_ends_in_days, days)
    }
