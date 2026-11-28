package com.bloxenix.player.util

import android.text.InputFilter
import android.text.Spanned
import android.widget.EditText

object UsernameUtils {

    val USERNAME_PATTERN = Regex("^[a-zA-Z0-9_]{3,20}$")

    fun isValidUsername(username: String): Boolean {
        return USERNAME_PATTERN.matches(username)
    }

    class UsernameInputFilter : InputFilter {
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
            for (i in start until end) {
                val c = source[i]
                // Allow latin letters (both upper and lower), digits, and underscores
                if (c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '_') {
                    sb.append(c)
                } else {
                    hasChanges = true
                }
            }
            return if (hasChanges) sb.toString() else null
        }
    }

    fun applyUsernameFilter(editText: EditText, maxLength: Int = 20) {
        val existingFilters = editText.filters ?: arrayOf()
        val newFilters = existingFilters
            .filterNot { it is UsernameInputFilter || it is InputFilter.LengthFilter }
            .toMutableList()
        newFilters.add(UsernameInputFilter())
        newFilters.add(InputFilter.LengthFilter(maxLength))
        editText.filters = newFilters.toTypedArray()
    }
}
