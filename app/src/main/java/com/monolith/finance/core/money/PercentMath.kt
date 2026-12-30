package com.monolith.finance.core.money

import java.math.BigInteger

object PercentMath {
    /** Integer-only percentage (truncated), capped by the caller. */
    fun percent(partPaise: Long, totalPaise: Long): Int {
        if (totalPaise <= 0L) return 0
        val p = BigInteger.valueOf(partPaise).multiply(BigInteger.valueOf(100L))
        return p.divide(BigInteger.valueOf(totalPaise)).toInt()
    }

    fun percentCapped(partPaise: Long, totalPaise: Long, cap: Int = 100): Int =
        percent(partPaise, totalPaise).coerceIn(0, cap)
}
