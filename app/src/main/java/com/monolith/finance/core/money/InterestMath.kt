package com.monolith.finance.core.money

import java.math.BigInteger

object InterestMath {
    private val TEN_THOUSAND = BigInteger.valueOf(10_000L)
    private val HALF = BigInteger.valueOf(5_000L)

    /** Computes principal * basisPoints / 10000 with half-up rounding, using integer arithmetic only. */
    fun interestForPeriod(principal: Money, basisPoints: Int): Money {
        require(basisPoints >= 0) { "Interest basis points must be non-negative" }
        val numerator = BigInteger.valueOf(principal.paise)
            .multiply(BigInteger.valueOf(basisPoints.toLong()))
        val result = divideHalfUp(numerator, TEN_THOUSAND)
        return Money(result.longValueExact())
    }

    /** Computes amount * numerator / denominator with half-up rounding, using integer arithmetic only. */
    fun proRata(amount: Money, numerator: Long, denominator: Long): Money {
        require(denominator > 0L) { "Denominator must be positive" }
        val result = divideHalfUp(
            BigInteger.valueOf(amount.paise).multiply(BigInteger.valueOf(numerator)),
            BigInteger.valueOf(denominator),
        )
        return Money(result.longValueExact())
    }

    private fun divideHalfUp(numerator: BigInteger, positiveDenominator: BigInteger): BigInteger {
        val negative = numerator.signum() < 0
        val abs = numerator.abs()
        val half = positiveDenominator.divide(BigInteger.valueOf(2L))
        val rounded = abs.add(half).divide(positiveDenominator)
        return if (negative) rounded.negate() else rounded
    }
}
