package com.example

import com.example.core.MathEvaluator
import com.example.core.UnitAndCurrencyConverter
import com.example.core.UnitCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OmnixMathAndConverterTest {

    @Test
    fun mathEvaluator_handlesPrecedenceAndFunctions() {
        val arithmetic = MathEvaluator.evaluate("2 + 3 * 4")
        assertTrue(arithmetic.isSuccess)
        assertEquals(14.0, arithmetic.getOrThrow(), 1e-6)

        val complex = MathEvaluator.evaluate("sqrt(144) + 5^2")
        assertTrue(complex.isSuccess)
        assertEquals(37.0, complex.getOrThrow(), 1e-6)

        val unicodeOps = MathEvaluator.evaluate("12 × 5 ÷ 3 − 4")
        assertTrue(unicodeOps.isSuccess)
        assertEquals(16.0, unicodeOps.getOrThrow(), 1e-6)
    }

    @Test
    fun mathEvaluator_handlesPercentageAndInvalidInput() {
        val percent = MathEvaluator.tryEvaluateNaturalPrompt("What is 18% of 200?")
        assertNotNull(percent)
        assertEquals(36.0, percent!!.second, 1e-6)

        val divByZero = MathEvaluator.evaluate("10 / 0")
        assertTrue(divByZero.isFailure)

        val nonMathPrompt = MathEvaluator.tryEvaluateNaturalPrompt("Explain quantum computing")
        assertNull(nonMathPrompt)
    }

    @Test
    fun unitConverter_convertsLengthTemperatureAndData() {
        val meters = UnitAndCurrencyConverter.convertUnit(
            category = UnitCategory.LENGTH,
            value = 2.5,
            fromId = "km",
            toId = "m"
        )
        assertEquals(2500.0, meters, 1e-6)

        val fahrenheit = UnitAndCurrencyConverter.convertUnit(
            category = UnitCategory.TEMPERATURE,
            value = 100.0,
            fromId = "C",
            toId = "F"
        )
        assertEquals(212.0, fahrenheit, 1e-6)

        val celsius = UnitAndCurrencyConverter.convertUnit(
            category = UnitCategory.TEMPERATURE,
            value = 32.0,
            fromId = "F",
            toId = "C"
        )
        assertEquals(0.0, celsius, 1e-6)

        val mb = UnitAndCurrencyConverter.convertUnit(
            category = UnitCategory.DATA,
            value = 2.0,
            fromId = "GB",
            toId = "MB"
        )
        assertEquals(2048.0, mb, 1e-6)
    }

    @Test
    fun currencyConverter_usesRatesDeterministically() {
        val inr = UnitAndCurrencyConverter.convertCurrency(
            amount = 10.0,
            fromCode = "USD",
            toCode = "INR",
            ratesFromUsd = UnitAndCurrencyConverter.fallbackUsdRates
        )
        assertEquals(845.0, inr, 1e-6)
    }
}
