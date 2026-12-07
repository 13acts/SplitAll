package com.splitall.app.engine

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * All money is stored and computed as signed 64-bit minor units (cents),
 * never floating point. [MAX_MINOR] keeps multiplications with weights
 * (up to 10,000) safely inside the Long range.
 */
object Money {
    const val MAX_MINOR: Long = 100_000_000_000L // 1 billion major units

    /** Parses free-form user input into minor units. Accepts "12", "12.5", "12,50", "12,5". */
    fun parseToMinor(text: String): Long? {
        val t = text.trim().replace(" ", "").replace("\u00A0", "")
        if (t.isEmpty()) return null
        if (t.count { it == ',' || it == '.' } > 1) return null
        val sepIdx = t.lastIndexOf(',')
        val sepIdxDot = t.lastIndexOf('.')
        val idx = maxOf(sepIdx, sepIdxDot)
        val intPart: String
        val fracPart: String
        if (idx == -1) {
            intPart = t
            fracPart = ""
        } else {
            intPart = t.substring(0, idx)
            fracPart = t.substring(idx + 1)
        }
        if (intPart.isEmpty() && fracPart.isEmpty()) return null
        if (intPart.any { !it.isDigit() }) return null
        if (fracPart.any { !it.isDigit() }) return null
        if (fracPart.length > 2) return null
        val whole = if (intPart.isEmpty()) 0L else intPart.toLongOrNull() ?: return null
        if (whole > MAX_MINOR / 100) return null
        val frac = if (fracPart.isEmpty()) 0L else fracPart.padEnd(2, '0').toLong()
        val value = whole * 100 + frac
        return if (value in 1..MAX_MINOR) value else null
    }

    /** Formats minor units with the currency symbol, e.g. "12,34 €" on a French locale. */
    fun formatMinor(amountMinor: Long, currencyCode: String): String {
        val currency = try {
            Currency.getInstance(currencyCode)
        } catch (_: IllegalArgumentException) {
            null
        }
        val format = NumberFormat.getCurrencyInstance(Locale.getDefault())
        format.currency = currency ?: Currency.getInstance(Locale.getDefault())
        // Zero-decimal currencies (JPY…) are still stored as x100 internally for
        // consistency; divide so the display is correct.
        val value = amountMinor / 100.0
        return format.format(value)
    }

    /** Formats minor units without a currency symbol, e.g. "12,34". */
    fun formatPlainMinor(amountMinor: Long): String {
        val format = NumberFormat.getNumberInstance(Locale.getDefault())
        format.maximumFractionDigits = 2
        format.minimumFractionDigits = 2
        return format.format(amountMinor / 100.0)
    }

    /** Formats an integer percent from basis points, e.g. 3350 -> "33,5". */
    fun formatPercent(bp: Long): String {
        val format = NumberFormat.getNumberInstance(Locale.getDefault())
        format.maximumFractionDigits = 1
        return format.format(bp / 100.0)
    }
}
