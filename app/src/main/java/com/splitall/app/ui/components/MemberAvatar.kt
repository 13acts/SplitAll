package com.splitall.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Round avatar with the member's initial and their assigned color. */
@Composable
fun MemberAvatar(
    name: String,
    colorArgb: Long,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .background(Color(colorArgb), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.trim().take(1).uppercase().ifEmpty { "?" },
            color = Color.White,
            style = if (size >= 32.dp) {
                MaterialTheme.typography.titleMedium
            } else {
                MaterialTheme.typography.labelMedium
            },
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Overlapping row of small avatars, e.g. on group cards. */
@Composable
fun AvatarStack(
    members: List<Pair<String, Long>>,
    maxVisible: Int = 5,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier,
) {
    val visible = members.take(maxVisible)
    Box(modifier = modifier) {
        visible.forEachIndexed { index, (name, color) ->
            val offset = size * (0.66f * index)
            MemberAvatar(
                name = name,
                colorArgb = color,
                size = size,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = offset),
            )
        }
    }
}
