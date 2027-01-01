package com.malwinj.yeetcalculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.malwinj.yeetcalculator.component.CalcResult
import com.malwinj.yeetcalculator.component.Calculator
import com.malwinj.yeetcalculator.enums.AngleMode

class CalculatorEngineTest {
    private val calc = Calculator()

    private fun value(expression: String): CalcResult.Value =
        calc.evaluate(expression) as? CalcResult.Value
            ?: throw AssertionError("$expression -> ${calc.evaluate(expression)}")

    @Test
    fun exactArithmeticAndFractions() {
        assertEquals("0.3", value("0.1+0.2").text)
        assertEquals("1", value("100000000000000000000+1-100000000000000000000").text)
        assertEquals("0.3333333333333333", value("1/3").text)
        assertEquals("1", value("1/3").text.let { "$it*3" }.let { value(it).text })
        assertEquals("3/4", value("0.75").fraction)
        assertEquals("-7/3", value("-7/3").fraction)
        assertEquals(null, value("4/2").fraction)
    }

    @Test
    fun scientificAndCombinatoricFunctions() {
        assertEquals("0.5", value("sin(30)").text)
        assertEquals("120", value("5!").text)
        assertEquals("10", value("nCr(5,2)").text)
        assertEquals("120", value("nPr(5,5)").text)
        assertEquals("12", value("gcd(24,36)").text)
        assertEquals("72", value("lcm(24,36)").text)
        assertEquals("5", value("log2(32)").text)
    }

    @Test
    fun irrationalResultsKeepPrecisionAndRoundTrip() {
        val root = value("sqrt(2)").text
        assertTrue(root.startsWith("1.414213562373095048801688724209"))
        assertEquals("2", value("$root^2").text)
        assertEquals("2", value("sqrt(2)^2").text)
    }

    @Test
    fun selectedPrecisionAppliesToNonRationalFunctions() {
        calc.precision = "1e-99"
        assertTrue(value("ln(2)").text.startsWith("0.693147180559945309417232121458176568"))
        val log10 = value("log10(2)").text
        assertTrue("log10(2) returned $log10", log10.startsWith("0.301029995663981195213738894724493026"))
        val sinh = value("sinh(1)").text
        assertTrue("sinh(1) returned $sinh", sinh.startsWith("1.175201193643801456882381850595600815"))
    }

    @Test
    fun angleModeIsRespected() {
        calc.angleMode = AngleMode.RADIAN
        assertEquals("1", value("sin(pi/2)").text)
        calc.angleMode = AngleMode.DEGREE
        assertEquals("0.5", value("sin(30)").text)
    }

    @Test
    fun relativePercentCanBeDisabled() {
        assertEquals("180", value("200-10%").text)
        calc.strictPercentages = true
        assertEquals("199.9", value("200-10%").text)
    }

    @Test
    fun errorsRemainClassifiedForTheUi() {
        assertEquals(CalcResult.Error.INVALID, calc.evaluate("5+"))
        assertEquals(CalcResult.Error.DIVIDE_BY_ZERO, calc.evaluate("1/0"))
        assertEquals(CalcResult.Error.UNDEFINED, calc.evaluate("tan(90)"))
        assertEquals(CalcResult.Error.UNDEFINED, calc.evaluate("solve(x^2+1,x,0,5)"))
        assertEquals(CalcResult.Error.TOO_LARGE, calc.evaluate("1E9999999999"))
    }

    @Test
    fun precisionPreferenceFormatsLargeIntegersSafely() {
        calc.disableScientificNotation = true
        assertEquals("1267650600228229401496703205376", value("2^100").text)
        assertTrue(value("10^5000").text.startsWith("1.0E5000"))
    }
}
