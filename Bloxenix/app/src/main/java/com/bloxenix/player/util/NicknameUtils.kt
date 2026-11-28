package com.bloxenix.player.util

import android.content.Context
import android.text.InputFilter
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ImageSpan
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.content.res.AppCompatResources
import com.bloxenix.player.R

object NicknameUtils {

    // Regex for username: strictly lowercase latin letters, digits, and underscore
    val USERNAME_PATTERN = Regex("^[a-z0-9_]{3,20}$")

    // Regex for nickname: same as username + '(', ')', '.', ' ', '-', and '𖦹'
    val NICKNAME_PATTERN = Regex("^[a-z0-9_(). \\-𖦹\u19B9]{1,30}$")

    fun isValidUsername(username: String): Boolean {
        return USERNAME_PATTERN.matches(username)
    }

    fun isValidNickname(nickname: String): Boolean {
        return NICKNAME_PATTERN.matches(nickname)
    }

    class NicknameInputFilter : InputFilter {
        private val allowedSpecialChars = setOf('(', ')', '.', '-', ' ', '\u19B9')

        override fun filter(
            source: CharSequence,
            start: Int,
            end: Int,
            dest: Spanned,
            dstart: Int,
            dend: Int
        ): CharSequence? {
            var hasChanges = false
            val sb = StringBuilder(end - start)
            var i = start
            while (i < end) {
                val c = source[i]
                if (i + 1 < end && Character.isSurrogatePair(c, source[i + 1])) {
                    val strSymbol = source.subSequence(i, i + 2).toString()
                    if (strSymbol == "𖦹") {
                        sb.append(strSymbol)
                        i += 2
                        continue
                    }
                }
                val lower = c.lowercaseChar()
                if (lower in 'a'..'z' || lower in '0'..'9' || lower == '_' || c in allowedSpecialChars || c.toString() == "𖦹") {
                    sb.append(if (c in allowedSpecialChars) c else lower)
                    if (c !in allowedSpecialChars && lower != c) {
                        hasChanges = true
                    }
                } else {
                    hasChanges = true
                }
                i++
            }
            return if (hasChanges) sb.toString() else null
        }
    }

    fun applyNicknameFilter(editText: EditText, maxLength: Int = 30) {
        val existingFilters = editText.filters ?: arrayOf()
        val newFilters = existingFilters
            .filterNot { it is NicknameInputFilter || it is InputFilter.LengthFilter }
            .toMutableList()
        newFilters.add(NicknameInputFilter())
        newFilters.add(InputFilter.LengthFilter(maxLength))
        editText.filters = newFilters.toTypedArray()
    }

    fun formatNickname(context: Context, text: CharSequence): CharSequence {
        val str = text.toString()
        val targetSymbol = "𖦹"
        if (!str.contains(targetSymbol) && !str.contains("\u19B9")) return text

        val ssb = SpannableStringBuilder(text)
        val drawable = AppCompatResources.getDrawable(context, R.drawable.ic_x_icon_vector)?.mutate()
            ?: AppCompatResources.getDrawable(context, R.drawable.ic_x_icon)?.mutate()
            ?: return text

        val density = context.resources.displayMetrics.density
        val size = (16 * density).toInt()
        drawable.setBounds(0, 0, size, size)

        val symbolsToReplace = listOf("𖦹", "\u19B9")
        for (sym in symbolsToReplace) {
            var searchStart = 0
            while (searchStart < ssb.length) {
                val currentStr = ssb.toString()
                val foundIdx = currentStr.indexOf(sym, searchStart)
                if (foundIdx < 0) break

                val span = ImageSpan(drawable, ImageSpan.ALIGN_BOTTOM)
                ssb.setSpan(span, foundIdx, foundIdx + sym.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                searchStart = foundIdx + sym.length
            }
        }
        return ssb
    }

    fun setFormattedNickname(textView: TextView, rawNickname: String, isVerified: Boolean = false) {
        val formatted = formatNickname(textView.context, rawNickname)
        textView.text = formatted
        VerifiedBadgeUtils.setVerifiedBadge(textView, isVerified)
    }
}
