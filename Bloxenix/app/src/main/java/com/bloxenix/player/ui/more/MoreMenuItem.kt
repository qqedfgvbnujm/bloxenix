package com.bloxenix.player.ui.more

data class MoreMenuItem(
    val title: String,
    val iconRes: Int,
    val isLocked: Boolean = false,
    val action: () -> Unit
)