package com.splitall.app.data.model

/**
 * Avatar colors assigned to members round-robin. Stored as ARGB Longs.
 */
object AvatarColors {
    val palette: List<Long> = listOf(
        0xFFE85D4A,
        0xFFF2A03D,
        0xFFD9B23C,
        0xFF6DBE6A,
        0xFF3FBF9F,
        0xFF4FA8DE,
        0xFF7A7ADB,
        0xFFB57ADB,
        0xFFE06FAF,
        0xFF8C7B6E,
        0xFF5E7A87,
        0xFFC96A5E,
    )

    fun pick(index: Int): Long = palette[((index % palette.size) + palette.size) % palette.size]
}
