package com.monolith.finance.core.money

object MoneyFormatter {
    private const val SYMBOL = "\u20B9"

    fun format(money: Money, showSymbol: Boolean = true, trimZeroPaise: Boolean = true): String {
        val negative = money.paise < 0L
        val absolute = if (negative) {
            if (money.paise == Long.MIN_VALUE) throw ArithmeticException("Overflow") else -money.paise
        } else {
            money.paise
        }
        val rupees = absolute / 100L
        val paise = (absolute % 100L).toInt()
        val grouped = groupIndian(rupees)
        val decimals = when {
            trimZeroPaise && paise == 0 -> ""
            else -> ".${paise.toString().padStart(2, '0')}"
        }
        val body = grouped + decimals
        val withSymbol = if (showSymbol) "$SYMBOL$body" else body
        return if (negative) "-$withSymbol" else withSymbol
    }

    fun formatSigned(money: Money, showSymbol: Boolean = true, trimZeroPaise: Boolean = true): String {
        val formatted = format(money, showSymbol, trimZeroPaise)
        return if (money.isPositive) "+$formatted" else formatted
    }

    fun groupIndian(number: Long): String {
        val raw = number.toString()
        if (raw.length <= 3) return raw
        val lastThree = raw.substring(raw.length - 3)
        val prefix = raw.substring(0, raw.length - 3)
        val groups = mutableListOf<String>()
        var end = prefix.length
        while (end > 2) {
            groups.add(0, prefix.substring(end - 2, end))
            end -= 2
        }
        if (end > 0) groups.add(0, prefix.substring(0, end))
        return groups.joinToString(",") + "," + lastThree
    }

    /**
     * Parses a user-entered rupee amount into paise without floating point.
     * Accepts optional currency symbol, commas/spaces, optional minus sign, and up to two decimals.
     */
    fun parseInput(raw: String): Money? {
        var text = raw.trim().replace(SYMBOL, "").replace(",", "").replace(" ", "")
        if (text.isEmpty() || text == "-" || text == ".") return null
        var negative = false
        if (text.startsWith("-")) {
            negative = true
            text = text.substring(1)
        } else if (text.startsWith("+")) {
            text = text.substring(1)
        }
        if (text.isEmpty() || text.count { it == '.' } > 1) return null
        val parts = text.split(".")
        val wholeText = parts[0].ifEmpty { "0" }
        val fracText = if (parts.size == 2) parts[1] else ""
        if (!wholeText.all { it.isDigit() }) return null
        if (!fracText.all { it.isDigit() }) return null
        if (fracText.length > 2) {
            if (fracText.substring(2).any { it != '0' }) return null
        }
        val whole = wholeText.toLongOrNull() ?: return null
        val fracPadded = fracText.take(2).padEnd(2, '0')
        val frac = fracPadded.toLongOrNull() ?: return null
        val paise = try {
            Math.addExact(Math.multiplyExact(whole, 100L), frac)
        } catch (e: ArithmeticException) {
            return null
        }
        val signed = if (negative) -paise else paise
        return Money(signed)
    }
}
