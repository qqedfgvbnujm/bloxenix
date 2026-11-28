package com.bloxenix.player.util

import java.math.BigDecimal
import java.math.RoundingMode

object CurrencyUtils {
    fun formatBloxys(amount: Double): String {
        if (amount.isNaN() || amount.isInfinite()) return "0"
        val bd = BigDecimal.valueOf(amount).setScale(3, RoundingMode.HALF_UP).stripTrailingZeros()
        return bd.toPlainString()
    }

    fun parseBloxys(input: String): Double {
        val cleaned = input.trim().replace(',', '.')
        val valDouble = cleaned.toDoubleOrNull() ?: 0.0
        return BigDecimal.valueOf(valDouble).setScale(3, RoundingMode.HALF_UP).toDouble()
    }

    fun addBloxys(a: Double, b: Double): Double {
        return BigDecimal.valueOf(a).add(BigDecimal.valueOf(b)).setScale(3, RoundingMode.HALF_UP).toDouble()
    }

    fun subtractBloxys(a: Double, b: Double): Double {
        return BigDecimal.valueOf(a).subtract(BigDecimal.valueOf(b)).setScale(3, RoundingMode.HALF_UP).toDouble()
    }
}

fun Double.formatBloxys(): String = CurrencyUtils.formatBloxys(this)
