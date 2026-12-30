package com.monolith.finance.core.money

@JvmInline
value class Money(val paise: Long) : Comparable<Money> {
    operator fun plus(other: Money): Money = Money(Math.addExact(paise, other.paise))
    operator fun minus(other: Money): Money = Money(Math.subtractExact(paise, other.paise))
    operator fun unaryMinus(): Money = Money(Math.negateExact(paise))
    operator fun times(factor: Int): Money = Money(Math.multiplyExact(paise, factor.toLong()))
    operator fun times(factor: Long): Money = Money(Math.multiplyExact(paise, factor))

    val isZero: Boolean get() = paise == 0L
    val isPositive: Boolean get() = paise > 0L
    val isNegative: Boolean get() = paise < 0L
    val abs: Money get() = Money(if (paise == Long.MIN_VALUE) throw ArithmeticException("Overflow") else kotlin.math.abs(paise))

    override fun compareTo(other: Money): Int = paise.compareTo(other.paise)

    companion object {
        val ZERO = Money(0L)
        fun ofRupees(rupees: Long): Money = Money(Math.multiplyExact(rupees, 100L))
    }
}

fun Long.paise(): Money = Money(this)
