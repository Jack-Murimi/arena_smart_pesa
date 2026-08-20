package com.example.smartpesa.util

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/**
 * Currency formatter for SmartPesa.
 *
 * Amounts are shown as "KES 1,234". Cents are only rendered when they are actually present,
 * so a Ksh781.02 Fuliza repayment no longer silently displays as "KES 781", while the common
 * whole-shilling case stays uncluttered.
 */
object CurrencyFormatter {

    private const val CURRENCY = "KES"

    private val wholeFormat: NumberFormat = NumberFormat.getInstance(Locale("en", "KE")).apply {
        minimumFractionDigits = 0
        maximumFractionDigits = 0
    }

    private val centsFormat: NumberFormat = NumberFormat.getInstance(Locale("en", "KE")).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }

    /** e.g. "KES 1,234" or "KES 781.02" when the amount has cents. */
    fun format(amount: Double): String {
        val hasCents = abs(amount % 1.0) > 0.004
        val formatted = if (hasCents) centsFormat.format(amount) else wholeFormat.format(amount)
        return "$CURRENCY $formatted"
    }

    fun format(amount: Long): String = "$CURRENCY ${wholeFormat.format(amount)}"

    /** Prefixes "+" or "-" for ledger rows. The value itself is always shown as magnitude. */
    fun formatSigned(amount: Double, isIncome: Boolean): String {
        val sign = if (isIncome) "+" else "-"
        return "$sign${format(abs(amount))}"
    }

    /**
     * Short form for headline figures where width is tight: "KES 12.5K", "KES 1.2M".
     * Falls back to the full format below 10,000 so small amounts stay exact.
     */
    fun formatCompact(amount: Double): String {
        val value = abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            value >= 1_000_000 -> "$sign$CURRENCY ${trimZero(value / 1_000_000)}M"
            value >= 10_000 -> "$sign$CURRENCY ${trimZero(value / 1_000)}K"
            else -> format(amount)
        }
    }

    private fun trimZero(value: Double): String {
        val rounded = Math.round(value * 10.0) / 10.0
        return if (abs(rounded % 1.0) < 0.05) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", rounded)
        }
    }
}
