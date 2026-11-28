package com.bloxenix.player.util

import android.content.Context
import com.bloxenix.player.ui.custom.AppCustomDialog

object AppRulesHelper {

    const val RULES_TEXT = """
        BLOXENIX APP RULES & COMMUNITY GUIDELINES:

        1. Respect & Safety:
           - Treat all players, creators, and moderators with respect.
           - Cheating, hacking, exploiting, or scamming is strictly prohibited.

        2. Content & UGC Guidelines:
           - Offensive, hate-speech, or inappropriate avatars, games, or messages are strictly forbidden.
           - Do not upload copyrighted or malicious content.

        3. Account & Security:
           - You are responsible for your account activity.
           - Impersonation of developers or moderators is not allowed.

        4. Violation Consequences:
           - Violations may result in warnings, temporary bans, or permanent account deletion.
    """

    fun showRulesDialog(context: Context, onAgree: (() -> Unit)? = null) {
        AppCustomDialog(
            context = context,
            title = "Bloxenix Rules & Guidelines",
            message = RULES_TEXT.trimIndent(),
            positiveText = if (onAgree != null) "Agree & Continue" else "OK",
            negativeText = if (onAgree != null) "Decline" else null,
            onPositive = { onAgree?.invoke() }
        ).show()
    }
}
