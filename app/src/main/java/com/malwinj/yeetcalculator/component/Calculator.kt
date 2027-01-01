package com.malwinj.yeetcalculator.component

import android.content.SharedPreferences
import java.math.BigDecimal
import java.math.RoundingMode
import com.malwinj.yeetcalculator.engine.Evaluator
import com.malwinj.yeetcalculator.engine.Library
import com.malwinj.yeetcalculator.engine.MathError
import com.malwinj.yeetcalculator.engine.Num
import com.malwinj.yeetcalculator.engine.Parser
import com.malwinj.yeetcalculator.enums.AngleMode

/**
 * Thin app adapter around the upstream expression engine.
 *
 * Integers and fractions remain exact; other results use guarded BigDecimal arithmetic. A shared
 * Library remembers displayed answers so continuing a calculation does not lose hidden precision.
 */
class Calculator {
    var angleMode = AngleMode.DEGREE
    var almostInt = true
    var canonInt = false
    var disableScientificNotation = false
    var strictPercentages = false
    var precision = "Default precision"
    val m_history = History()

    private val library = Library()
    private var manualDigits: Int? = null

    /** Test/debug override; normal app use is controlled by the Precision setting. */
    var digits: Int
        get() = manualDigits ?: precisionDigits()
        set(value) { manualDigits = value.coerceIn(10, 500) }

    private fun precisionDigits(): Int = when (precision) {
        "1e-60" -> 60
        "1e-99" -> 99
        "1e-323" -> 120
        else -> 34
    }

    private fun displayDigits(): Int =
        manualDigits ?: if (precision == "Default precision") 16 else precisionDigits()

    fun evaluate(expr: String): CalcResult {
        return try {
            val normalized = removeThousandsSeparators(expr)
            val node = Parser(
                normalized,
                library,
                relativePercent = !strictPercentages
            ).parse()
            val precisionDigits = digits
            val evaluator = Evaluator(
                precisionDigits,
                degrees = angleMode != AngleMode.RADIAN,
                library = library
            )
            val calculated = evaluator.evaluate(node)
            val value = if (almostInt && calculated is Num.Approx && calculated.value.signum() != 0) {
                val nearest = calculated.value.setScale(0, RoundingMode.HALF_UP)
                val tolerance = BigDecimal.ONE.scaleByPowerOfTen(-(precisionDigits - 4))
                if (calculated.value.subtract(nearest).abs() <= tolerance) {
                    Num.Exact(Rational.of(nearest))
                } else calculated
            } else calculated

            when (value) {
                is Num.Exact -> exactResult(value.value)
                is Num.Approx -> {
                    val text = formatDecimal(value.value.stripTrailingZeros(), disableScientificNotation)
                    library.remember(text, value)
                    CalcResult.Value(text, null)
                }
            }
        } catch (error: MathError) {
            when (error.reason) {
                MathError.Reason.INVALID -> CalcResult.Error.INVALID
                MathError.Reason.DIVIDE_BY_ZERO -> CalcResult.Error.DIVIDE_BY_ZERO
                MathError.Reason.TOO_LARGE -> CalcResult.Error.TOO_LARGE
                MathError.Reason.UNDEFINED,
                MathError.Reason.TOO_SLOW,
                MathError.Reason.NO_SOLUTION -> CalcResult.Error.UNDEFINED
            }
        } catch (_: Exception) {
            CalcResult.Error.INVALID
        }
    }

    private fun exactResult(value: Rational): CalcResult {
        val shown = toDisplayDecimal(value, disableScientificNotation, displayDigits())
        val text = formatDecimal(shown, disableScientificNotation)
        if (Rational.of(shown) != value) {
            library.remember(text, Num.Exact(value))
        }
        return CalcResult.Value(text, formatFraction(value))
    }

    fun addToHistory(ex: String, res: String) {
        m_history.addToDb(ex, res)
    }
}

fun Calculator.loadSettings(preferences: SharedPreferences) {
    almostInt = preferences.getBoolean(SharedPrefs.ALMINTKEY, true)
    canonInt = preferences.getBoolean(SharedPrefs.CANINTKEY, false)
    disableScientificNotation = preferences.getBoolean(SharedPrefs.DISABLESCINOTATIONKEY, false)
    strictPercentages = preferences.getBoolean(SharedPrefs.STRICTPERCENTKEY, false)
    precision = preferences.getString(SharedPrefs.PRECKEY, null) ?: "Default precision"
}
