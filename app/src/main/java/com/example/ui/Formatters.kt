package com.example.ui

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object Formatters {
    private val usSymbols = DecimalFormatSymbols(Locale.US)
    private val pesoWithCents = DecimalFormat("#,##0.00", usSymbols)
    private val pesoWhole = DecimalFormat("#,##0", usSymbols)
    private val kwhDecimal = DecimalFormat("#,##0.0", usSymbols)
    private val rateDecimal = DecimalFormat("0.00", usSymbols)

    fun peso(amount: Double): String = "₱${pesoWithCents.format(amount)}"

    fun pesoRounded(amount: Double): String = "₱${pesoWhole.format(amount.roundToInt())}"

    fun pesoCompact(amount: Double): String {
        return if (amount >= 100.0) {
            "₱${pesoWhole.format(amount.roundToInt())}"
        } else {
            "₱${pesoWithCents.format(amount)}"
        }
    }

    fun kwh(amount: Double): String = "${kwhDecimal.format(amount)} kWh"

    fun rate(ratePerKwh: Double): String = "₱${rateDecimal.format(ratePerKwh)}/kWh"

    fun watts(watts: Double): String {
        return if (watts % 1.0 == 0.0) {
            "${watts.toInt()}W"
        } else {
            String.format(Locale.US, "%.1fW", watts)
        }
    }

    fun hours(hours: Double): String {
        val rounded = (hours * 10.0).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) {
            "${rounded.toInt()}h"
        } else {
            String.format(Locale.US, "%.1fh", rounded)
        }
    }

    fun percent(fraction: Float): String {
        val pct = (fraction * 100f).roundToInt()
        return "$pct%"
    }

    fun signedPercent(percentValue: Double): String {
        val sign = if (percentValue > 0.05) "+" else if (percentValue < -0.05) "-" else ""
        return String.format(Locale.US, "%s%.1f%%", sign, abs(percentValue))
    }

    fun signedKwh(value: Double): String {
        val sign = if (value > 0.05) "+" else if (value < -0.05) "-" else ""
        return "$sign${kwhDecimal.format(abs(value))} kWh"
    }

    fun signedPeso(value: Double): String {
        val sign = if (value > 0.005) "+" else if (value < -0.005) "-" else ""
        return "${sign}₱${pesoWithCents.format(abs(value))}"
    }
}
