package com.splitall.app.data.model

/** How an expense total is divided between participants. */
enum class SplitMethod {
    EQUAL,
    EXACT,
    SHARES,
    PERCENT,
}

/** Visual category of an expense. */
enum class ExpenseCategory {
    FOOD,
    DRINKS,
    TRANSPORT,
    ACCOMMODATION,
    ACTIVITIES,
    SHOPPING,
    UTILITIES,
    GIFTS,
    OTHER,
}
