package com.malwinj.yeetcalculator.component

import com.malwinj.yeetcalculator.engine.FastCompiler
import com.malwinj.yeetcalculator.engine.Library
import com.malwinj.yeetcalculator.engine.Parser
import kotlin.math.abs

/**
 * Compiles graph expressions with x and y available.
 * A plain expression is y=f(x), y=... is explicit, and other equations are zero-level sets.
 */
internal class GraphFunction(
    private val source: String,
    private val radians: Boolean = false,
    forceImplicit: Boolean = false
) {
    private fun normalizeEquation(input: String): String {
        val equals = input.indexOf('=')
        if (equals < 0 || input.indexOf('=', equals + 1) >= 0) return input
        val previous = input.getOrNull(equals - 1)
        val next = input.getOrNull(equals + 1)
        if (previous == '<' || previous == '>' || previous == '!' || next == '=') return input

        val left = input.substring(0, equals).trim()
        val right = input.substring(equals + 1).trim()
        if (left.isEmpty() || right.isEmpty()) return input
        return if (left.equals("y", ignoreCase = true)) right else "($left)-($right)"
    }

    private val equalsIndex = source.indexOf('=')
    private val explicitYEquation = equalsIndex >= 0 &&
        source.substring(0, equalsIndex).trim().equals("y", ignoreCase = true)
    private val normalizedExpression = normalizeEquation(source)
    private val containsY = Regex("(?<![\\p{L}\\d_])y(?![\\p{L}\\d_])", RegexOption.IGNORE_CASE)
        .containsMatchIn(normalizedExpression)

    /** Equations other than y=... represent F(x,y)=0. */
    val isImplicit: Boolean = forceImplicit || (!explicitYEquation && (equalsIndex >= 0 || containsY))

    private val library = Library()
    val sourceExpression: String
        get() = if (isImplicit && !source.contains("=")) "$source=0" else source

    private val expression = FastCompiler(
        variables = listOf("x", "y"),
        degrees = !radians,
        library = library
    ).compile(Parser(normalizedExpression, library).parse())

    /**
     * The original expression is still used for root calculations.
     * Product factors are independently exposed for plotting so one factor's domain
     * (for example, sqrt(0.64-(x+1.8)^2)) cannot hide every other factor's curve.
     */
    val plotComponents: List<GraphFunction> by lazy {
        val factors = splitZeroProductFactors(source)
        if (factors.size > 1) factors.map { GraphFunction(it, radians, forceImplicit = true) }
        else listOf(this)
    }

    /** Evaluate explicit y=f(x), or evaluate the implicit expression on y=0. */
    fun valueAt(x: Double): Double? = valueAt(x, 0.0)

    /** Evaluate F(x,y), used by the implicit contour plotter. */
    fun valueAt(x: Double, y: Double): Double? {
        if (!x.isFinite() || !y.isFinite()) return null
        return try {
            expression.at(doubleArrayOf(x, y)).takeIf { it.isFinite() }
        } catch (_: Exception) {
            null
        }
    }

    private fun splitZeroProductFactors(input: String): List<String> {
        val equals = input.indexOf('=')
        if (equals < 0 || input.indexOf('=', equals + 1) >= 0) return emptyList()
        if (!input.substring(equals + 1).trim().matches(Regex("0+(?:\\.0*)?"))) return emptyList()

        val product = input.substring(0, equals).trim()
        val factors = ArrayList<String>()
        var index = 0
        while (index < product.length) {
            while (index < product.length && product[index].isWhitespace()) index++
            if (index >= product.length) break
            if (product[index] == '*') {
                index++
                while (index < product.length && product[index].isWhitespace()) index++
            }
            if (index >= product.length || product[index] != '(') return emptyList()

            val start = index
            var depth = 0
            var end = -1
            while (index < product.length) {
                when (product[index]) {
                    '(' -> depth++
                    ')' -> {
                        depth--
                        if (depth == 0) {
                            end = index
                            index++
                            break
                        }
                    }
                }
                index++
            }
            if (end < 0) return emptyList()
            factors += product.substring(start, end + 1)

            while (index < product.length && product[index].isWhitespace()) index++
            if (index < product.length && product[index] == '*') {
                index++
            } else if (index < product.length && product[index] != '(') {
                return emptyList()
            }
        }
        return factors.takeIf { it.size > 1 } ?: emptyList()
    }
}

/** Splits graph input on newlines, semicolons, and a following y(t)=... or t=... directive. */
internal object GraphInputParser {
    fun split(source: String): List<String> {
        val expressions = ArrayList<String>()
        var start = 0
        var depth = 0
        var index = 0

        fun add(end: Int) {
            val expression = source.substring(start, end).trim()
            if (expression.isNotEmpty()) expressions += expression
            start = end + 1
        }

        while (index < source.length) {
            val char = source[index]
            if (char == '(') depth++
            if (char == ')') depth = (depth - 1).coerceAtLeast(0)

            if (depth == 0 && (char == '\n' || char == '\r' || char == ';')) {
                add(index)
            } else if (depth == 0 && char.isWhitespace()) {
                var next = index
                while (next < source.length && source[next].isWhitespace()) next++
                val currentHasEquation = source.substring(start, index).contains('=')
                val nextToken = source.substring(next).trimStart()
                val beginsYEquation = Regex(
                    "^y\\s*(?:\\(\\s*t\\s*\\))?\\s*=",
                    RegexOption.IGNORE_CASE
                ).containsMatchIn(nextToken)
                val beginsParameterRange = Regex(
                    "^(?:t|theta|θ)\\s*=",
                    RegexOption.IGNORE_CASE
                ).containsMatchIn(nextToken)
                val beginsCartesianRange = Regex(
                    "^x\\s*=.*\\.\\.",
                    RegexOption.IGNORE_CASE
                ).containsMatchIn(nextToken)
                if (currentHasEquation && (beginsYEquation || beginsParameterRange || beginsCartesianRange)) {
                    add(index)
                    index = next - 1
                }
            }
            index++
        }
        val last = source.substring(start).trim()
        if (last.isNotEmpty()) expressions += last
        return expressions
    }
}

/**
 * Parametric curve x(t), y(t). Graph parameter t is always interpreted in radians,
 * independently of the calculator's DEG/RAD setting.
 */
internal class ParametricGraphFunction(
    val xSource: String,
    val ySource: String,
    val parameterStart: Double = 0.0,
    val parameterEnd: Double = 12.0 * Math.PI
) {
    private val library = Library()
    private val xExpression = FastCompiler(
        variables = listOf("t"),
        degrees = false,
        library = library
    ).compile(Parser(xSource, library).parse())
    private val yExpression = FastCompiler(
        variables = listOf("t"),
        degrees = false,
        library = library
    ).compile(Parser(ySource, library).parse())

    init {
        require(parameterStart.isFinite() && parameterEnd.isFinite() &&
            parameterStart != parameterEnd
        ) { "Invalid parameter interval" }
    }

    fun pointAt(parameter: Double): Pair<Double, Double>? {
        if (!parameter.isFinite()) return null
        return try {
            val x = xExpression.at(doubleArrayOf(parameter))
            val y = yExpression.at(doubleArrayOf(parameter))
            if (x.isFinite() && y.isFinite()) x to y else null
        } catch (_: Exception) {
            null
        }
    }
}

/**
 * Polar curve r=f(t), converted into Cartesian points for the native Canvas renderer.
 * The angle parameter is always in radians.
 */
internal class PolarGraphFunction(
    val radiusSource: String,
    val parameterStart: Double = 0.0,
    val parameterEnd: Double = 2.0 * Math.PI
) {
    private val library = Library()
    private val normalizedSource = radiusSource
        .replace("θ", "t")
        .replace(Regex("\\btheta\\b", RegexOption.IGNORE_CASE), "t")
    private val radiusExpression = FastCompiler(
        variables = listOf("t"),
        degrees = false,
        library = library
    ).compile(Parser(normalizedSource, library).parse())

    init {
        require(parameterStart.isFinite() && parameterEnd.isFinite() &&
            parameterStart != parameterEnd
        ) { "Invalid polar parameter interval" }
    }

    fun pointAt(angle: Double): Pair<Double, Double>? {
        if (!angle.isFinite()) return null
        return try {
            val radius = radiusExpression.at(doubleArrayOf(angle))
            val x = radius * kotlin.math.cos(angle)
            val y = radius * kotlin.math.sin(angle)
            if (x.isFinite() && y.isFinite()) x to y else null
        } catch (_: Exception) {
            null
        }
    }
}

internal data class ParsedGraphInput(
    val cartesianExpressions: List<String>,
    val parametricCurves: List<ParametricGraphFunction>,
    val polarCurves: List<PolarGraphFunction>,
    val cartesianXRange: Pair<Double, Double>? = null
)

/**
 * Reads Cartesian x-ranges and paired x(t)=... / y(t)=... lines with an optional t=start..end directive.
 * Without a range, use 0..12π, which covers the conventional butterfly-curve interval.
 */
internal object ParametricInputParser {
    private val xPattern = Regex("^x\\s*\\(\\s*t\\s*\\)\\s*=\\s*(.+)$", RegexOption.IGNORE_CASE)
    private val yPattern = Regex("^y\\s*\\(\\s*t\\s*\\)\\s*=\\s*(.+)$", RegexOption.IGNORE_CASE)
    private val rangePattern = Regex("^(?:t|theta|θ)\\s*=\\s*(.+?)\\s*\\.\\.\\s*(.+)$", RegexOption.IGNORE_CASE)
    private val cartesianRangePattern = Regex("^x\\s*=\\s*(.+?)\\s*\\.\\.\\s*(.+)$", RegexOption.IGNORE_CASE)
    private val polarPattern = Regex("^r(?:\\s*\\(\\s*(?:t|theta|θ)\\s*\\))?\\s*=\\s*(.+)$", RegexOption.IGNORE_CASE)

    fun parse(entries: List<String>): ParsedGraphInput {
        val xExpressions = ArrayList<String>()
        val yExpressions = ArrayList<String>()
        val polarExpressions = ArrayList<String>()
        val cartesian = ArrayList<String>()
        var range: Pair<Double, Double>? = null
        var cartesianXRange: Pair<Double, Double>? = null

        entries.forEach { entry ->
            val trimmed = entry.trim()
            val xMatch = xPattern.matchEntire(trimmed)
            val yMatch = yPattern.matchEntire(trimmed)
            val rangeMatch = rangePattern.matchEntire(trimmed)
            val cartesianRangeMatch = cartesianRangePattern.matchEntire(trimmed)
            val polarMatch = polarPattern.matchEntire(trimmed)
            when {
                xMatch != null -> xExpressions += xMatch.groupValues[1].trim()
                yMatch != null -> yExpressions += yMatch.groupValues[1].trim()
                polarMatch != null -> polarExpressions += polarMatch.groupValues[1].trim()
                cartesianRangeMatch != null -> {
                    require(cartesianXRange == null) { "Only one Cartesian x-range is supported" }
                    val start = parseBound(cartesianRangeMatch.groupValues[1])
                        ?: throw IllegalArgumentException("Invalid x-range start")
                    val end = parseBound(cartesianRangeMatch.groupValues[2])
                        ?: throw IllegalArgumentException("Invalid x-range end")
                    require(start < end) { "The x-range start must be smaller than its end" }
                    cartesianXRange = start to end
                }
                rangeMatch != null -> {
                    require(range == null) { "Only one parameter range is supported" }
                    val start = parseBound(rangeMatch.groupValues[1])
                        ?: throw IllegalArgumentException("Invalid parameter start")
                    val end = parseBound(rangeMatch.groupValues[2])
                        ?: throw IllegalArgumentException("Invalid parameter end")
                    range = start to end
                }
                else -> cartesian += trimmed
            }
        }

        require(xExpressions.size == yExpressions.size) {
            "Parametric curves need matching x(t) and y(t) expressions"
        }
        val parameterRange = range ?: (0.0 to 12.0 * Math.PI)
        val parametric = xExpressions.indices.map { index ->
            ParametricGraphFunction(
                xExpressions[index],
                yExpressions[index],
                parameterRange.first,
                parameterRange.second
            )
        }
        val polarRange = range ?: (0.0 to 2.0 * Math.PI)
        val polar = polarExpressions.map { expression ->
            PolarGraphFunction(expression, polarRange.first, polarRange.second)
        }
        return ParsedGraphInput(cartesian, parametric, polar, cartesianXRange)
    }

    private fun parseBound(source: String): Double? {
        val value = source.trim().lowercase(java.util.Locale.ROOT)
            .replace("π", "pi")
            .replace(" ", "")
        value.toDoubleOrNull()?.let { return it }
        if (value == "pi" || value == "+pi") return Math.PI
        if (value == "-pi") return -Math.PI

        val multiple = Regex("^([+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+))\\*?pi$")
            .matchEntire(value) ?: return null
        val coefficient = multiple.groupValues[1].toDoubleOrNull() ?: return null
        return coefficient * Math.PI
    }
}

/** A small marching-squares sampler for implicit contours F(x,y)=0. */
internal object ImplicitContourSampler {
    data class Segment(val x1: Double, val y1: Double, val x2: Double, val y2: Double)
    private data class Point(val x: Double, val y: Double)

    fun sample(
        evaluate: (Double, Double) -> Double?,
        minX: Double,
        maxX: Double,
        minY: Double,
        maxY: Double,
        columns: Int,
        rows: Int
    ): List<Segment> {
        if (!minX.isFinite() || !maxX.isFinite() || !minY.isFinite() || !maxY.isFinite() ||
            minX >= maxX || minY >= maxY || columns !in 2..500 || rows !in 2..500
        ) return emptyList()

        val stride = columns + 1
        val values = DoubleArray((columns + 1) * (rows + 1)) { Double.NaN }
        for (row in 0..rows) {
            val y = maxY - (maxY - minY) * row / rows
            for (column in 0..columns) {
                val x = minX + (maxX - minX) * column / columns
                values[row * stride + column] = evaluate(x, y) ?: Double.NaN
            }
        }

        val segments = ArrayList<Segment>()
        for (row in 0 until rows) {
            val yTop = maxY - (maxY - minY) * row / rows
            val yBottom = maxY - (maxY - minY) * (row + 1) / rows
            for (column in 0 until columns) {
                val xLeft = minX + (maxX - minX) * column / columns
                val xRight = minX + (maxX - minX) * (column + 1) / columns
                val topLeft = values[row * stride + column]
                val topRight = values[row * stride + column + 1]
                val bottomRight = values[(row + 1) * stride + column + 1]
                val bottomLeft = values[(row + 1) * stride + column]
                if (!topLeft.isFinite() || !topRight.isFinite() ||
                    !bottomRight.isFinite() || !bottomLeft.isFinite()
                ) continue

                // Edge order: top, right, bottom, left.
                val top = intersection(xLeft, yTop, xRight, yTop, topLeft, topRight)
                val right = intersection(xRight, yTop, xRight, yBottom, topRight, bottomRight)
                val bottom = intersection(xRight, yBottom, xLeft, yBottom, bottomRight, bottomLeft)
                val left = intersection(xLeft, yBottom, xLeft, yTop, bottomLeft, topLeft)
                if (top == null && right == null && bottom == null && left == null) continue

                val hits = ArrayList<Point>(4)
                if (top != null) hits.add(top)
                if (right != null && hits.none { samePoint(it, right) }) hits.add(right)
                if (bottom != null && hits.none { samePoint(it, bottom) }) hits.add(bottom)
                if (left != null && hits.none { samePoint(it, left) }) hits.add(left)

                when (hits.size) {
                    2 -> addSegment(segments, hits[0], hits[1])
                    4 -> {
                        // Resolve saddle cells using the value at the cell center.
                        val centerValue = evaluate((xLeft + xRight) / 2.0, (yTop + yBottom) / 2.0)
                        if (centerValue != null && centerValue.isFinite() &&
                            (centerValue < 0.0) == (topLeft < 0.0)
                        ) {
                            if (top != null && right != null) addSegment(segments, top, right)
                            if (bottom != null && left != null) addSegment(segments, bottom, left)
                        } else {
                            if (top != null && left != null) addSegment(segments, top, left)
                            if (right != null && bottom != null) addSegment(segments, right, bottom)
                        }
                    }
                    3 -> {
                        var first = hits[0]
                        var second = hits[1]
                        var maxDistance = -1.0
                        for (i in 0 until hits.size) {
                            for (j in i + 1 until hits.size) {
                                val dx = hits[i].x - hits[j].x
                                val dy = hits[i].y - hits[j].y
                                val distance = dx * dx + dy * dy
                                if (distance > maxDistance) {
                                    maxDistance = distance
                                    first = hits[i]
                                    second = hits[j]
                                }
                            }
                        }
                        addSegment(segments, first, second)
                    }
                }
            }
        }
        return segments
    }

    private fun intersection(
        x1: Double, y1: Double, x2: Double, y2: Double, a: Double, b: Double
    ): Point? {
        if (!a.isFinite() || !b.isFinite()) return null
        val crosses = (a < 0.0 && b > 0.0) || (a > 0.0 && b < 0.0) ||
            (a == 0.0 && b != 0.0) || (b == 0.0 && a != 0.0)
        if (!crosses) return null
        val t = when {
            a == 0.0 -> 0.0
            b == 0.0 -> 1.0
            else -> {
                val scale = maxOf(abs(a), abs(b))
                (abs(a) / scale) / (abs(a) / scale + abs(b) / scale)
            }
        }
        return Point(x1 + (x2 - x1) * t, y1 + (y2 - y1) * t)
    }

    private fun samePoint(a: Point, b: Point): Boolean =
        abs(a.x - b.x) < 1e-10 && abs(a.y - b.y) < 1e-10

    private fun addSegment(segments: MutableList<Segment>, a: Point, b: Point) {
        if (!samePoint(a, b)) segments += Segment(a.x, a.y, b.x, b.y)
    }
}


/** Finds sign-changing and repeated real roots numerically in a finite interval. */
internal object EquationSolver {
    fun findRealRoots(
        evaluate: (Double) -> Double?,
        minimum: Double,
        maximum: Double,
        samples: Int = 800
    ): List<Double> {
        if (!minimum.isFinite() || !maximum.isFinite() || minimum >= maximum || samples < 2) return emptyList()

        val roots = ArrayList<Double>()
        fun addRoot(root: Double) {
            if (root.isFinite() && roots.none {
                    abs(it - root) <= 1e-6 * maxOf(1.0, abs(root))
                }
            ) roots += root
        }

        val xs = DoubleArray(samples + 1)
        val ys = arrayOfNulls<Double>(samples + 1)
        for (i in 0..samples) {
            xs[i] = minimum + (maximum - minimum) * i / samples
            ys[i] = evaluate(xs[i])
            val y = ys[i]
            if (y != null && y.isFinite() && abs(y) <= 1e-10) addRoot(xs[i])
        }

        for (i in 1..samples) {
            val leftY = ys[i - 1]
            val rightY = ys[i]
            if (leftY != null && rightY != null &&
                leftY.isFinite() && rightY.isFinite() &&
                leftY != 0.0 && rightY != 0.0 &&
                leftY.sign != rightY.sign
            ) {
                val candidate = bisect(evaluate, xs[i - 1], xs[i], leftY, rightY) ?: continue
                val residual = evaluate(candidate) ?: continue
                // A sign flip can also occur across a vertical asymptote. Verify the
                // residual before accepting the refined point as a genuine root.
                val endpointScale = minOf(abs(leftY), abs(rightY)).coerceAtLeast(1e-12)
                val residualLimit = maxOf(1e-12, endpointScale * 1e-8)
                if (residual.isFinite() && abs(residual) <= residualLimit) addRoot(candidate)
            }
        }

        // A sign-change scan alone misses even-multiplicity roots such as x^2 = 0.
        for (i in 1 until samples) {
            val previous = ys[i - 1]
            val current = ys[i]
            val next = ys[i + 1]
            if (previous != null && current != null && next != null &&
                previous.isFinite() && current.isFinite() && next.isFinite() &&
                abs(current) <= abs(previous) &&
                abs(current) <= abs(next)
            ) {
                val candidate = minimizeAbsolute(evaluate, xs[i - 1], xs[i + 1]) ?: continue
                val result = evaluate(candidate)
                if (result != null && result.isFinite() && abs(result) <= 1e-8) {
                    addRoot(candidate)
                }
            }
        }
        return roots.sorted()
    }

    fun findIntersections(
        first: (Double) -> Double?,
        second: (Double) -> Double?,
        minimum: Double,
        maximum: Double,
        samples: Int = 800
    ): List<Pair<Double, Double>> {
        if (!minimum.isFinite() || !maximum.isFinite() || minimum >= maximum) return emptyList()

        // Coincident curves have infinitely many intersections; don't emit hundreds of markers.
        val probeCount = 8
        val coincident = (0..probeCount).all { index ->
            val x = minimum + (maximum - minimum) * index / probeCount
            val a = first(x)
            val b = second(x)
            a != null && b != null && a.isFinite() && b.isFinite() &&
                abs(a - b) <= 1e-10 * maxOf(1.0, abs(a), abs(b))
        }
        if (coincident) return emptyList()

        val roots = findRealRoots(
            evaluate = { x ->
                val a = first(x)
                val b = second(x)
                if (a == null || b == null) null else (a - b).takeIf { it.isFinite() }
            },
            minimum = minimum,
            maximum = maximum,
            samples = samples
        )
        return roots.mapNotNull { x ->
            val a = first(x)
            val b = second(x)
            if (a == null || b == null || !a.isFinite() || !b.isFinite()) null
            else x to ((a + b) / 2.0)
        }
    }

    private fun minimizeAbsolute(evaluate: (Double) -> Double?, start: Double, end: Double): Double? {
        var left = start
        var right = end
        val ratio = 0.6180339887498949
        var x1 = right - (right - left) * ratio
        var x2 = left + (right - left) * ratio
        var y1 = abs(evaluate(x1) ?: return null)
        var y2 = abs(evaluate(x2) ?: return null)

        repeat(48) {
            if (y1 <= y2) {
                right = x2
                x2 = x1
                y2 = y1
                x1 = right - (right - left) * ratio
                y1 = abs(evaluate(x1) ?: return null)
            } else {
                left = x1
                x1 = x2
                y1 = y2
                x2 = left + (right - left) * ratio
                y2 = abs(evaluate(x2) ?: return null)
            }
        }
        return (left + right) / 2.0
    }

    private fun bisect(
        evaluate: (Double) -> Double?,
        start: Double,
        end: Double,
        startValue: Double,
        endValue: Double
    ): Double? {
        var low = start
        var high = end
        var lowValue = startValue
        val highValue = endValue
        if (lowValue.sign == highValue.sign) return null

        repeat(80) {
            val middle = low + (high - low) / 2.0
            val middleValue = evaluate(middle) ?: return null
            if (!middleValue.isFinite()) return null
            if (abs(middleValue) <= 1e-12 ||
                high - low <= 1e-12 * maxOf(1.0, abs(middle))
            ) {
                return middle
            }
            if (middleValue.sign == lowValue.sign) {
                low = middle
                lowValue = middleValue
            } else {
                high = middle
            }
        }
        return low + (high - low) / 2.0
    }

    private val Double.sign: Int
        get() = when {
            this > 0.0 -> 1
            this < 0.0 -> -1
            else -> 0
        }
}
