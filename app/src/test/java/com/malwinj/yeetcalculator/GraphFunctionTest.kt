package com.malwinj.yeetcalculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.malwinj.yeetcalculator.component.EquationSolver
import com.malwinj.yeetcalculator.component.GraphFunction
import com.malwinj.yeetcalculator.component.GraphInputParser
import com.malwinj.yeetcalculator.component.ImplicitContourSampler
import com.malwinj.yeetcalculator.component.ParametricInputParser
import kotlin.math.hypot
import kotlin.math.sqrt

class GraphFunctionTest {
    @Test
    fun plotsPolynomialAndEvaluatesVariables() {
        val function = GraphFunction("x^2 - 4")
        assertEquals(5.0, function.valueAt(3.0)!!, 1e-10)
        val roots = EquationSolver.findRealRoots(function::valueAt, -5.0, 5.0)
        assertEquals(2, roots.size)
        assertEquals(-2.0, roots[0], 1e-5)
        assertEquals(2.0, roots[1], 1e-5)
    }

    @Test
    fun acceptsEquationsAndFindsRepeatedRoots() {
        val equation = GraphFunction("x^2 = 4")
        val roots = EquationSolver.findRealRoots(equation::valueAt, -5.0, 5.0)
        assertEquals(2, roots.size)
        assertEquals(-2.0, roots[0], 1e-5)
        assertEquals(2.0, roots[1], 1e-5)

        val repeated = GraphFunction("(x - 0.13)^2 = 0")
        val repeatedRoots = EquationSolver.findRealRoots(repeated::valueAt, -5.0, 5.0)
        assertEquals(1, repeatedRoots.size)
        assertEquals(0.13, repeatedRoots[0], 1e-5)
    }

    @Test
    fun acceptsYEqualsPolynomialAndFindsExpectedRoots() {
        val function = GraphFunction("y = x^2 - 5")
        assertEquals(-5.0, function.valueAt(0.0)!!, 1e-10)
        val roots = EquationSolver.findRealRoots(function::valueAt, -5.0, 5.0)
        assertEquals(2, roots.size)
        assertEquals(-sqrt(5.0), roots[0], 1e-7)
        assertEquals(sqrt(5.0), roots[1], 1e-7)
    }


    @Test
    fun distinguishesExplicitAndImplicitEquations() {
        val explicit = GraphFunction("y = x^2 - 5")
        assertTrue(!explicit.isImplicit)
        assertEquals(4.0, explicit.valueAt(3.0)!!, 1e-10)

        val implicit = GraphFunction("x^2 + y^2 = 25")
        assertTrue(implicit.isImplicit)
        assertEquals(0.0, implicit.valueAt(3.0, 4.0)!!, 1e-10)
        assertEquals(0.0, implicit.valueAt(0.0, 5.0)!!, 1e-10)
    }

    @Test
    fun plotsProductOfThreeImplicitCirclesAsContours() {
        val expression = GraphFunction(
            "(x^2+y^2-25)" +
                "((x+1.8)^2+(y-1.5)^2-0.25)" +
                "((x-1.8)^2+(y-1.5)^2-0.25) = 0"
        )
        assertTrue(expression.isImplicit)
        // Check points on each boundary, not at the small circles' centers.
        assertEquals(0.0, expression.valueAt(5.0, 0.0)!!, 1e-8)
        assertEquals(0.0, expression.valueAt(-1.3, 1.5)!!, 1e-8)
        assertEquals(0.0, expression.valueAt(2.3, 1.5)!!, 1e-8)

        val contours = ImplicitContourSampler.sample(
            evaluate = { x, y -> expression.valueAt(x, y) },
            minX = -6.0,
            maxX = 6.0,
            minY = -6.0,
            maxY = 6.0,
            columns = 144,
            rows = 144
        )
        assertTrue("Expected sampled contours for all three circles", contours.size > 200)

        fun hasCircle(radius: Double, xCenter: Double, yCenter: Double): Boolean =
            contours.any { segment ->
                val x = (segment.x1 + segment.x2) / 2.0
                val y = (segment.y1 + segment.y2) / 2.0
                kotlin.math.abs(hypot(x - xCenter, y - yCenter) - radius) < 0.18
            }

        assertTrue("Large circle contour missing", hasCircle(5.0, 0.0, 0.0))
        assertTrue("Left circle contour missing", hasCircle(0.5, -1.8, 1.5))
        assertTrue("Right circle contour missing", hasCircle(0.5, 1.8, 1.5))

        val xIntercepts = EquationSolver.findRealRoots(expression::valueAt, -6.0, 6.0)
        assertEquals(2, xIntercepts.size)
        assertEquals(-5.0, xIntercepts[0], 1e-5)
        assertEquals(5.0, xIntercepts[1], 1e-5)
    }

    @Test
    fun plotsButterflyAsParametricCurveUsingRadians() {
        val factor = "e^cos(t)-2*cos(4*t)-sin(t/12)^5"
        val input = ParametricInputParser.parse(
            GraphInputParser.split("x(t) = sin(t)*($factor)\ny(t) = cos(t)*($factor)")
        )
        assertTrue(input.cartesianExpressions.isEmpty())
        assertEquals(1, input.parametricCurves.size)
        val curve = input.parametricCurves.single()
        assertEquals(0.0, curve.parameterStart, 0.0)
        assertEquals(12.0 * Math.PI, curve.parameterEnd, 1e-12)

        val atZero = curve.pointAt(0.0)!!
        assertEquals(0.0, atZero.first, 1e-10)
        assertEquals(Math.E - 2.0, atZero.second, 1e-10)

        val atQuarterTurn = curve.pointAt(Math.PI / 2.0)!!
        val factorAtQuarterTurn =
            -1.0 - kotlin.math.sin(Math.PI / 24.0).let { it * it * it * it * it }
        assertEquals(factorAtQuarterTurn, atQuarterTurn.first, 1e-10)
        assertEquals(0.0, atQuarterTurn.second, 1e-10)
    }

    @Test
    fun parsesCustomParametricRange() {
        val input = ParametricInputParser.parse(
            GraphInputParser.split("x(t)=cos(t)\ny(t)=sin(t)\nt=0..2*pi")
        )
        val curve = input.parametricCurves.single()
        assertEquals(0.0, curve.parameterStart, 0.0)
        assertEquals(2.0 * Math.PI, curve.parameterEnd, 1e-12)
        val point = curve.pointAt(Math.PI / 2.0)!!
        assertEquals(0.0, point.first, 1e-10)
        assertEquals(1.0, point.second, 1e-10)
    }

    @Test
    fun plotsPolarThreePetalRoseUsingThetaAndRadians() {
        val parsed = ParametricInputParser.parse(
            GraphInputParser.split("r=2*cos(3*θ)")
        )
        assertTrue(parsed.cartesianExpressions.isEmpty())
        assertTrue(parsed.parametricCurves.isEmpty())
        assertEquals(1, parsed.polarCurves.size)
        val curve = parsed.polarCurves.single()
        assertEquals(0.0, curve.parameterStart, 0.0)
        assertEquals(2.0 * Math.PI, curve.parameterEnd, 1e-12)

        val atZero = curve.pointAt(0.0)!!
        assertEquals(2.0, atZero.first, 1e-10)
        assertEquals(0.0, atZero.second, 1e-10)

        val atSecondPetal = curve.pointAt(2.0 * Math.PI / 3.0)!!
        assertEquals(-1.0, atSecondPetal.first, 1e-10)
        assertEquals(kotlin.math.sqrt(3.0), atSecondPetal.second, 1e-10)
    }

    @Test
    fun parsesPolarRFunctionAndCustomAngleRange() {
        val parsed = ParametricInputParser.parse(
            GraphInputParser.split("r(t)=1+cos(t)\nt=0..pi")
        )
        val curve = parsed.polarCurves.single()
        assertEquals(0.0, curve.parameterStart, 0.0)
        assertEquals(Math.PI, curve.parameterEnd, 1e-12)
        val atEnd = curve.pointAt(Math.PI)!!
        assertEquals(0.0, atEnd.first, 1e-10)
        assertEquals(0.0, atEnd.second, 1e-10)
    }

    @Test
    fun splitsPairedParametricEquationsOnOneLine() {
        assertEquals(
            listOf("x(t)=cos(t)", "y(t)=sin(t)"),
            GraphInputParser.split("x(t)=cos(t) y(t)=sin(t)")
        )
    }

    @Test
    fun findsIntersectionBetweenTwoExplicitCurves() {
        val steepLine = GraphFunction("y=15x")
        val horizontalLine = GraphFunction("y=60")
        val intersections = EquationSolver.findIntersections(
            steepLine::valueAt, horizontalLine::valueAt, -50.0, 50.0
        )
        assertEquals(1, intersections.size)
        assertEquals(4.0, intersections.single().first, 1e-7)
        assertEquals(60.0, intersections.single().second, 1e-7)
    }

    @Test
    fun acceptsMultipleEquationsInOneInput() {
        val entries = GraphInputParser.split("y=15x y=60")
        assertEquals(listOf("y=15x", "y=60"), entries)

        val line = GraphFunction(entries[0])
        val horizontal = GraphFunction(entries[1])
        assertTrue(!line.isImplicit)
        assertTrue(!horizontal.isImplicit)
        assertEquals(30.0, line.valueAt(2.0)!!, 1e-10)
        assertEquals(60.0, horizontal.valueAt(-3.0)!!, 1e-10)

        assertEquals(
            listOf("y=15x", "y=60"),
            GraphInputParser.split("y=15x\ny=60")
        )
        assertEquals(
            listOf("y=15x", "y=60"),
            GraphInputParser.split("y=15x; y=60")
        )
    }

    @Test
    fun splitsZeroProductIntoIndividuallyPlottableFactors() {
        val source =
            "(x^2+y^2-25)" +
                "((x+1.8)^2+(y-1.5)^2-0.25)" +
                "((x-1.8)^2+(y-1.5)^2-0.25)" +
                "(y+0.5x-1.7+sqrt(0.64-(x+1.8)^2)-sqrt(0.64-(x+1.8)^2))" +
                "(y-0.5x-1.7+sqrt(0.64-(x-1.8)^2)-sqrt(0.64-(x-1.8)^2))" +
                "(y-0.35(x+0.5)^2+2.5+sqrt(5.76-(x-0.2)^2)-sqrt(5.76-(x-0.2)^2))=0"
        val graph = GraphFunction(source)
        assertTrue(graph.isImplicit)
        val components = graph.plotComponents
        assertEquals(6, components.size)
        assertTrue(components.all { it.isImplicit })

        assertEquals(0.0, components[0].valueAt(5.0, 0.0)!!, 1e-8)
        assertEquals(0.0, components[1].valueAt(-1.3, 1.5)!!, 1e-8)
        assertEquals(0.0, components[2].valueAt(2.3, 1.5)!!, 1e-8)
        assertEquals(0.0, components[3].valueAt(-1.8, 2.6)!!, 1e-8)
        assertEquals(0.0, components[4].valueAt(1.8, 2.6)!!, 1e-8)
        assertEquals(0.0, components[5].valueAt(0.2, -2.3285)!!, 1e-8)

        // The separate square-root domains must not invalidate unrelated factors.
        assertTrue(components[3].valueAt(0.0, 2.6) == null)
        assertEquals(0.0, components[0].valueAt(0.0, 5.0)!!, 1e-8)

        val sampledSegments = components.map { component ->
            ImplicitContourSampler.sample(
                evaluate = { x, y -> component.valueAt(x, y) },
                minX = -5.75,
                maxX = 5.75,
                minY = -8.0,
                maxY = 8.0,
                columns = 240,
                rows = 280
            )
        }
        assertTrue("All six component curves should be drawable", sampledSegments.all { it.isNotEmpty() })
    }

    @Test
    fun parsesExplicitCartesianDomainOutsideDefaultRange() {
        val entries = GraphInputParser.split("y=1/(x-100)^2 x=90..110")
        assertEquals(listOf("y=1/(x-100)^2", "x=90..110"), entries)
        val parsed = ParametricInputParser.parse(entries)
        assertEquals(1, parsed.cartesianExpressions.size)
        assertEquals(90.0, parsed.cartesianXRange!!.first, 0.0)
        assertEquals(110.0, parsed.cartesianXRange.second, 0.0)
    }

    @Test
    fun splitsPolarExpressionAndRangeOnOneLine() {
        assertEquals(
            listOf("r=2*cos(3*t)", "t=0..2*pi"),
            GraphInputParser.split("r=2*cos(3*t) t=0..2*pi")
        )
    }

    @Test
    fun keepsImplicitProductFactorsImplicitWhenEditedIndividually() {
        val product = GraphFunction("(x-1)(y-2)=0")
        val factors = product.plotComponents
        assertEquals(2, factors.size)

        val xFactorSource = factors[0].sourceExpression
        assertEquals("(x-1)=0", xFactorSource)
        val edited = GraphFunction(xFactorSource)
        assertTrue(edited.isImplicit)
        assertEquals(0.0, edited.valueAt(1.0, 8.0)!!, 1e-10)
    }

    @Test
    fun doesNotReportVerticalAsymptoteAsRoot() {
        val tangent = GraphFunction("tan(x)", radians = true)
        val roots = EquationSolver.findRealRoots(tangent::valueAt, 1.0, 2.0)
        assertTrue(roots.isEmpty())
    }

    @Test
    fun supportsSquareRootFunctionAndRootSymbol() {
        val named = GraphFunction("sqrt(x)")
        assertEquals(3.0, named.valueAt(9.0)!!, 1e-10)

        val symbolWithBrackets = GraphFunction("√(x)")
        assertEquals(4.0, symbolWithBrackets.valueAt(16.0)!!, 1e-10)

        val symbolWithoutBrackets = GraphFunction("√x")
        assertEquals(5.0, symbolWithoutBrackets.valueAt(25.0)!!, 1e-10)
    }

    @Test
    fun supportsRadianFunctions() {
        val function = GraphFunction("sin(x)", radians = true)
        assertEquals(1.0, function.valueAt(Math.PI / 2)!!, 1e-10)
    }

    @Test
    fun rootFinderReturnsNoRootsForPositiveFunction() {
        val function = GraphFunction("x^2 + 1")
        assertTrue(EquationSolver.findRealRoots(function::valueAt, -5.0, 5.0).isEmpty())
    }
}
