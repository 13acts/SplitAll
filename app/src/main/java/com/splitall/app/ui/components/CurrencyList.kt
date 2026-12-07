package com.splitall.app.ui.components

import java.util.Currency
import java.util.Locale

data class CurrencyInfo(
    val code: String,
    val symbol: String,
    val displayName: String,
) {
    fun label(): String = "$symbol — $code ($displayName)"
}

/** A curated list of currencies, EUR first (it's a French-market app). */
val CURRENCY_LIST: List<CurrencyInfo> = listOf(
    "EUR", "USD", "GBP", "CHF", "CAD", "AUD", "JPY", "CNY",
    "SEK", "NOK", "DKK", "PLN", "CZK", "HUF", "RON", "TRY",
    "MAD", "DZD", "TND", "XOF",
).map { code ->
    val currency = try {
        Currency.getInstance(code)
    } catch (_: IllegalArgumentException) {
        null
    }
    CurrencyInfo(
        code = code,
        symbol = currency?.getSymbol(Locale.US) ?: code,
        displayName = currency?.getDisplayName(Locale.ENGLISH) ?: code,
    )
}

fun currencySymbol(code: String): String =
    try {
        Currency.getInstance(code).getSymbol(Locale.getDefault())
    } catch (_: IllegalArgumentException) {
        code
    }
