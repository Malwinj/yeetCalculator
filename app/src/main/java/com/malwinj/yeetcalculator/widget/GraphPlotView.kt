package com.malwinj.yeetcalculator.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.malwinj.yeetcalculator.R
import com.malwinj.yeetcalculator.component.ImplicitContourSampler
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Lightweight Canvas-based Cartesian plotter with touch pan, focal-point zoom and inspection. */
class GraphPlotView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    data class PlotSeries(
        val explicitEvaluator: ((Double) -> Double?)? = null,
        val implicitEvaluator: ((Double, Double) -> Double?)? = null,
        val parametricEvaluator: ((Double) -> Pair<Double, Double>?)? = null,
        val parameterStart: Double = 0.0,
        val parameterEnd: Double = 12.0 * Math.PI,
        val cachedParametricPoints: List<Pair<Double, Double>?> = emptyList(),
        val visible: Boolean = true,
        val domainStart: Double = -5.0,
        val domainEnd: Double = 5.0
    )

    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity
    private val surfaceColor = themeColor(R.attr.darkViewColor, Color.rgb(16, 23, 32))
    private val labelColor = themeColor(R.attr.textResultColor, Color.rgb(205, 211, 218))
    private val axisColor = themeColor(R.attr.textExpressionColor, Color.LTGRAY)

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(54, Color.red(labelColor), Color.green(labelColor), Color.blue(labelColor))
        strokeWidth = density
        style = Paint.Style.STROKE
    }
    private val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(190, Color.red(axisColor), Color.green(axisColor), Color.blue(axisColor))
        strokeWidth = 1.6f * density
        style = Paint.Style.STROKE
    }
    private val curvePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(54, 177, 231)
        strokeWidth = 2.6f * density
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = labelColor
        textSize = 12f * scaledDensity
        typeface = runCatching { ResourcesCompat.getFont(context, R.font.nunitosans) }
            .getOrNull() ?: Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    private val rootPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(255, 183, 77)
        style = Paint.Style.FILL
    }
    private val intersectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(202, 128, 255)
        style = Paint.Style.FILL
    }
    private val intersectionRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        strokeWidth = 1.6f * density
        style = Paint.Style.STROKE
    }
    private val selectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(145, 255, 183, 77)
        strokeWidth = density
        style = Paint.Style.STROKE
    }

    private var plotSeries: List<PlotSeries> = emptyList()

    private data class ExplicitCurvePathCache(
        val centerX: Double,
        val centerY: Double,
        val pixelsPerUnit: Float,
        val width: Int,
        val height: Int,
        val path: Path
    ) {
        fun matches(x: Double, y: Double, scale: Float, viewWidth: Int, viewHeight: Int) =
            centerX == x && centerY == y && pixelsPerUnit == scale &&
                width == viewWidth && height == viewHeight
    }

    // Function identity is stable for a plotted series. Reuse the screen-space path
    // for redraws that do not change the viewport.
    private val explicitCurvePathCache =
        java.util.IdentityHashMap<(Double) -> Double?, ExplicitCurvePathCache>()
    private var implicitAutoFitPending = false
    private val implicitContourCache = HashMap<Int, List<ImplicitContourSampler.Segment>>()
    private var implicitContoursDirty = true
    private val seriesColors = intArrayOf(
        Color.rgb(54, 177, 231), Color.rgb(255, 183, 77),
        Color.rgb(188, 145, 255), Color.rgb(255, 112, 145),
        Color.rgb(102, 205, 170), Color.rgb(255, 218, 94),
        Color.rgb(114, 193, 255), Color.rgb(230, 140, 230)
    )
    private var roots: List<Double> = emptyList()
    private var intersections: List<Pair<Double, Double>> = emptyList()
    private var selectedPoint: Pair<Double, Double>? = null
    private var centerX = 0.0
    private var centerY = 0.0
    private var pixelsPerUnit = 42f * density
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var moved = false
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    var onCoordinateSelected: ((Double, Double) -> Unit)? = null

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val oldScale = pixelsPerUnit
                val newScale = (oldScale * detector.scaleFactor).coerceIn(
                    1.5f * density,
                    500f * density
                )

                // Keep the world coordinate beneath the fingers fixed while zooming.
                val focusOffsetX = detector.focusX - width / 2f
                val focusOffsetY = detector.focusY - height / 2f
                val focusWorldX = centerX + focusOffsetX / oldScale
                val focusWorldY = centerY - focusOffsetY / oldScale
                centerX = clampCenter(focusWorldX - focusOffsetX / newScale)
                centerY = clampCenter(focusWorldY + focusOffsetY / newScale)
                pixelsPerUnit = newScale
                implicitAutoFitPending = false
                moved = true
                invalidate()
                return true
            }
        }
    )

    init {
        isClickable = true
        contentDescription = context.getString(R.string.graph_accessibility)
    }

    fun setFunction(function: ((Double) -> Double?)?) {
        setFunctions(if (function == null) emptyList() else listOf(PlotSeries(explicitEvaluator = function)))
    }

    fun setImplicitFunction(function: ((Double, Double) -> Double?)?) {
        setFunctions(if (function == null) emptyList() else listOf(PlotSeries(implicitEvaluator = function)))
    }

    fun setFunctions(functions: List<PlotSeries>) {
        plotSeries = functions
            .filter {
                it.explicitEvaluator != null || it.implicitEvaluator != null || it.parametricEvaluator != null
            }
            .map { series ->
                val evaluate = series.parametricEvaluator ?: return@map series
                val samples = ((abs(series.parameterEnd - series.parameterStart) * 96.0)
                    .toInt()).coerceIn(720, 3600)
                val points = ArrayList<Pair<Double, Double>?>(samples + 1)
                for (index in 0..samples) {
                    val t = series.parameterStart +
                        (series.parameterEnd - series.parameterStart) * index / samples
                    points += evaluate(t)
                }
                series.copy(cachedParametricPoints = points)
            }
        implicitContourCache.clear()
        explicitCurvePathCache.clear()
        implicitContoursDirty = true
        roots = emptyList()
        intersections = emptyList()
        selectedPoint = null
        implicitAutoFitPending = true
        if (width > 0 && height > 0) fitToFunctions()
        invalidate()
    }

    fun zoomBy(factor: Float) {
        if (!factor.isFinite() || factor <= 0f) return
        pixelsPerUnit = (pixelsPerUnit * factor).coerceIn(1.5f * density, 500f * density)
        implicitAutoFitPending = false
        implicitContoursDirty = true
        invalidate()
    }

    fun fitToFunctions() {
        implicitContoursDirty = true
        if (width <= 0 || height <= 0) {
            implicitAutoFitPending = true
            return
        }
        val visibleSeries = plotSeries.filter { it.visible }
        if (visibleSeries.any { it.implicitEvaluator != null }) {
            applyImplicitAutoFit()
        } else if (visibleSeries.any { it.parametricEvaluator != null }) {
            applyParametricAutoFit()
        } else if (visibleSeries.any { it.explicitEvaluator != null }) {
            applyExplicitAutoFit()
        } else {
            centerX = 0.0
            centerY = 0.0
            pixelsPerUnit = 42f * density
            implicitAutoFitPending = false
        }
        roots = emptyList()
        selectedPoint = null
        invalidate()
    }

    fun setSeriesVisibility(index: Int, visible: Boolean) {
        if (index !in plotSeries.indices) return
        if (plotSeries[index].visible == visible) return
        plotSeries = plotSeries.toMutableList().also {
            it[index] = it[index].copy(visible = visible)
        }
        implicitContoursDirty = true
        roots = emptyList()
        intersections = emptyList()
        invalidate()
    }

    fun setRoots(values: List<Double>) {
        roots = values.filter { it.isFinite() }.distinct().sorted()
        invalidate()
    }

    fun setIntersections(values: List<Pair<Double, Double>>) {
        intersections = values.filter { it.first.isFinite() && it.second.isFinite() }.distinct()
        invalidate()
    }

    /** Returns the current world center and pixel scale for activity-state restoration. */
    fun viewportState(): DoubleArray = doubleArrayOf(centerX, centerY, pixelsPerUnit.toDouble())

    /** Restores a saved view without triggering an automatic fit. */
    fun restoreViewport(state: DoubleArray) {
        if (state.size < 3 || state.take(3).any { !it.isFinite() }) return
        centerX = clampCenter(state[0])
        centerY = clampCenter(state[1])
        pixelsPerUnit = state[2].toFloat().coerceIn(1.5f * density, 500f * density)
        implicitAutoFitPending = false
        implicitContoursDirty = true
        invalidate()
    }

    fun visibleXRange(): Pair<Double, Double> {
        val half = if (width > 0) width / (2.0 * pixelsPerUnit) else 10.0
        return Pair(centerX - half, centerX + half)
    }

    fun resetView() = fitToFunctions()

    private fun applyImplicitAutoFit() {
        if (width <= 0 || height <= 0) {
            implicitAutoFitPending = true
            return
        }

        // Implicit contours do not provide a finite list of points before sampling.
        // Start with a useful origin-centered viewport, then expand it to include
        // every visible explicit, parametric, or polar curve in the same plot.
        var minX = -5.75
        var maxX = 5.75
        var minY = -5.75
        var maxY = 5.75

        fun include(x: Double, y: Double) {
            if (!x.isFinite() || !y.isFinite() || abs(x) > 1.0e8 || abs(y) > 1.0e8) return
            minX = min(minX, x)
            maxX = max(maxX, x)
            minY = min(minY, y)
            maxY = max(maxY, y)
        }

        plotSeries.filter { it.visible }.forEach { series ->
            series.cachedParametricPoints.forEach { point ->
                point?.let { include(it.first, it.second) }
            }
            val explicit = series.explicitEvaluator ?: return@forEach
            for (index in 0..240) {
                val x = -5.0 + 10.0 * index / 240.0
                explicit(x)?.let { include(x, it) }
            }
        }

        val spanX = (maxX - minX).coerceAtLeast(1e-6)
        val spanY = (maxY - minY).coerceAtLeast(1e-6)
        val paddingX = max(spanX * 0.08, 0.5)
        val paddingY = max(spanY * 0.08, 0.5)
        minX -= paddingX
        maxX += paddingX
        minY -= paddingY
        maxY += paddingY

        val horizontalSpace = (width - 56f * density).coerceAtLeast(1f)
        val verticalSpace = (height - 56f * density).coerceAtLeast(1f)
        val scaleX = horizontalSpace / (maxX - minX).toFloat()
        val scaleY = verticalSpace / (maxY - minY).toFloat()
        pixelsPerUnit = min(scaleX, scaleY).coerceIn(1.5f * density, 500f * density)
        centerX = (minX + maxX) / 2.0
        centerY = (minY + maxY) / 2.0
        implicitAutoFitPending = false
    }

    private fun applyExplicitAutoFit() {
        if (width <= 0 || height <= 0) {
            implicitAutoFitPending = true
            return
        }
        val explicitSeries = plotSeries.filter { it.visible && it.explicitEvaluator != null }
        if (explicitSeries.isEmpty()) return
        val minX = explicitSeries.minOf { min(it.domainStart, it.domainEnd) }
        val maxX = explicitSeries.maxOf { max(it.domainStart, it.domainEnd) }
        if (!minX.isFinite() || !maxX.isFinite() || minX >= maxX) {
            centerX = 0.0
            centerY = 0.0
            pixelsPerUnit = 42f * density
            implicitAutoFitPending = false
            return
        }
        var minY = 0.0
        var maxY = 0.0
        var found = false
        val samples = 240
        explicitSeries.forEach { series ->
            val evaluate = series.explicitEvaluator ?: return@forEach
            val seriesMin = min(series.domainStart, series.domainEnd)
            val seriesMax = max(series.domainStart, series.domainEnd)
            for (index in 0..samples) {
                val x = seriesMin + (seriesMax - seriesMin) * index / samples
                val y = evaluate(x)
                if (y != null && y.isFinite() && abs(y) < 1.0e8) {
                    minY = min(minY, y)
                    maxY = max(maxY, y)
                    found = true
                }
            }
        }
        if (!found) {
            centerX = 0.0
            centerY = 0.0
            pixelsPerUnit = 42f * density
            implicitAutoFitPending = false
            return
        }
        var spanY = maxY - minY
        if (spanY < 2.0) {
            val padding = max(1.0, (2.0 - spanY) / 2.0)
            minY -= padding
            maxY += padding
            spanY = maxY - minY
        }
        val horizontalSpace = (width - 48f * density).coerceAtLeast(1f)
        val verticalSpace = (height - 48f * density).coerceAtLeast(1f)
        val scaleX = horizontalSpace / (maxX - minX).toFloat()
        val scaleY = verticalSpace / spanY.toFloat()
        pixelsPerUnit = min(scaleX, scaleY).coerceIn(1.5f * density, 500f * density)
        centerX = (minX + maxX) / 2.0
        centerY = (minY + maxY) / 2.0
        implicitAutoFitPending = false
    }

    private fun applyParametricAutoFit() {
        if (width <= 0 || height <= 0) {
            implicitAutoFitPending = true
            return
        }
        var minX = Double.POSITIVE_INFINITY
        var maxX = Double.NEGATIVE_INFINITY
        var minY = Double.POSITIVE_INFINITY
        var maxY = Double.NEGATIVE_INFINITY
        var found = false

        fun include(x: Double, y: Double) {
            if (!x.isFinite() || !y.isFinite() || abs(x) > 1.0e8 || abs(y) > 1.0e8) return
            minX = min(minX, x)
            maxX = max(maxX, x)
            minY = min(minY, y)
            maxY = max(maxY, y)
            found = true
        }

        plotSeries.filter { it.visible }.forEach { series ->
            if (series.parametricEvaluator != null) {
                series.cachedParametricPoints.forEach { point ->
                    point?.let { include(it.first, it.second) }
                }
            }
            val explicit = series.explicitEvaluator
            if (explicit != null) {
                val seriesMin = min(series.domainStart, series.domainEnd)
                val seriesMax = max(series.domainStart, series.domainEnd)
                for (index in 0..240) {
                    val x = seriesMin + (seriesMax - seriesMin) * index / 240.0
                    explicit(x)?.let { include(x, it) }
                }
            }
        }

        if (!found) {
            centerX = 0.0
            centerY = 0.0
            pixelsPerUnit = 42f * density
            implicitAutoFitPending = false
            return
        }

        var spanX = (maxX - minX).coerceAtLeast(1e-6)
        var spanY = (maxY - minY).coerceAtLeast(1e-6)
        val paddingX = max(spanX * 0.08, 0.5)
        val paddingY = max(spanY * 0.08, 0.5)
        minX -= paddingX
        maxX += paddingX
        minY -= paddingY
        maxY += paddingY
        spanX = maxX - minX
        spanY = maxY - minY

        // One world unit always occupies the same number of pixels on both axes.
        val horizontalSpace = (width - 56f * density).coerceAtLeast(1f)
        val verticalSpace = (height - 56f * density).coerceAtLeast(1f)
        val scaleX = horizontalSpace / spanX.toFloat()
        val scaleY = verticalSpace / spanY.toFloat()
        pixelsPerUnit = min(scaleX, scaleY).coerceIn(1.5f * density, 500f * density)
        centerX = (minX + maxX) / 2.0
        centerY = (minY + maxY) / 2.0
        implicitAutoFitPending = false
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        implicitContoursDirty = true
        if (implicitAutoFitPending) fitToFunctions()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(surfaceColor)
        if (width <= 0 || height <= 0) return
        if (implicitAutoFitPending) fitToFunctions()

        val cx = width / 2f
        val cy = height / 2f
        val unit = pixelsPerUnit
        val halfWidth = cx / unit
        val halfHeight = cy / unit
        val left = centerX - halfWidth
        val right = centerX + halfWidth
        val bottom = centerY - halfHeight
        val top = centerY + halfHeight
        val axisX = cx + ((0.0 - centerX) * unit)
        val axisY = cy + (centerY * unit)

        drawGrid(canvas, left, right, bottom, top, axisX.toFloat(), axisY.toFloat(), cx, cy, unit)
        drawAxes(canvas, axisX.toFloat(), axisY.toFloat())
        if (plotSeries.isEmpty()) {
            drawCanvasHint(canvas)
            return
        }
        if (implicitContoursDirty) refreshImplicitContours(left, right, bottom, top)

        val originalColor = curvePaint.color
        plotSeries.forEachIndexed { index, series ->
            if (!series.visible) return@forEachIndexed
            curvePaint.color = seriesColors[index % seriesColors.size]
            val implicit = series.implicitEvaluator
            val parametric = series.parametricEvaluator
            when {
                implicit != null ->
                    drawImplicitCurve(canvas, implicitContourCache[index].orEmpty(), cx, cy, unit)
                parametric != null ->
                    drawParametricCurve(canvas, series.cachedParametricPoints, cx, cy, unit)
                else -> {
                    val explicit = series.explicitEvaluator ?: return@forEachIndexed
                    drawCurve(canvas, explicit, left, right, bottom, top, cx, cy, unit)
                }
            }
        }
        curvePaint.color = originalColor
        drawRoots(canvas, axisY.toFloat(), cx, unit)
        drawIntersections(canvas, cx, cy, unit)
        drawSelection(canvas, cx, cy, unit)
    }

    private fun drawGrid(
        canvas: Canvas,
        left: Double,
        right: Double,
        bottom: Double,
        top: Double,
        axisX: Float,
        axisY: Float,
        cx: Float,
        cy: Float,
        unit: Float
    ) {
        val step = niceStep(78f * density / unit)
        val labelHeight = textPaint.textSize
        val xLabelBaseline = when {
            axisY in 0f..height.toFloat() && axisY + labelHeight + 7f * density <= height ->
                axisY + labelHeight + 5f * density
            axisY in 0f..height.toFloat() -> axisY - 5f * density
            axisY < 0f -> labelHeight + 4f * density
            else -> height - 3f * density
        }.coerceIn(labelHeight + 1f * density, height - 2f * density)

        val oldAlign = textPaint.textAlign
        textPaint.textAlign = Paint.Align.CENTER
        var nextXLabelLeft = Float.NEGATIVE_INFINITY
        var xIndex = ceil(left / step).toLong()
        val lastXIndex = floor(right / step).toLong()
        var iterations = 0
        while (xIndex <= lastXIndex && iterations++ < 600) {
            val value = xIndex.toDouble() * step
            val px = (cx + ((value - centerX) * unit)).toFloat()
            canvas.drawLine(px, 0f, px, height.toFloat(), gridPaint)

            if (abs(value) > step * 0.5 && abs(px - axisX) > 13f * density) {
                val text = label(value)
                val halfText = textPaint.measureText(text) / 2f
                val labelLeft = px - halfText
                val labelRight = px + halfText
                if (labelLeft >= nextXLabelLeft + 7f * density &&
                    labelLeft >= 2f * density &&
                    labelRight <= width - 2f * density
                ) {
                    canvas.drawText(text, px, xLabelBaseline, textPaint)
                    nextXLabelLeft = labelRight
                }
            }
            if (xIndex == Long.MAX_VALUE) break
            xIndex++
        }

        val yPosition = yLabelPosition(axisX)
        textPaint.textAlign = yPosition.second
        var previousYLabel = Float.POSITIVE_INFINITY
        var yIndex = ceil(bottom / step).toLong()
        val lastYIndex = floor(top / step).toLong()
        iterations = 0
        while (yIndex <= lastYIndex && iterations++ < 600) {
            val value = yIndex.toDouble() * step
            val py = (cy - ((value - centerY) * unit)).toFloat()
            canvas.drawLine(0f, py, width.toFloat(), py, gridPaint)

            if (abs(value) > step * 0.5 && abs(py - axisY) > labelHeight * 1.35f) {
                val text = label(value)
                val textWidth = textPaint.measureText(text)
                val fits = when (yPosition.second) {
                    Paint.Align.RIGHT -> yPosition.first - textWidth >= 2f * density
                    Paint.Align.LEFT -> yPosition.first + textWidth <= width - 2f * density
                    else -> true
                }
                if (fits && previousYLabel - py >= labelHeight + 4f * density) {
                    canvas.drawText(text, yPosition.first, py - 3f * density, textPaint)
                    previousYLabel = py
                }
            }
            if (yIndex == Long.MAX_VALUE) break
            yIndex++
        }
        textPaint.textAlign = oldAlign
    }

    private fun yLabelPosition(axisX: Float): Pair<Float, Paint.Align> {
        val margin = 5f * density
        if (axisX < 0f) return Pair(margin, Paint.Align.LEFT)
        if (axisX > width) return Pair(width - margin, Paint.Align.RIGHT)
        return if (axisX >= width / 2f) {
            Pair(axisX - 6f * density, Paint.Align.RIGHT)
        } else {
            Pair(axisX + 6f * density, Paint.Align.LEFT)
        }
    }

    private fun drawAxes(canvas: Canvas, axisX: Float, axisY: Float) {
        if (axisX.isFinite() && axisX in 0f..width.toFloat()) {
            canvas.drawLine(axisX, 0f, axisX, height.toFloat(), axisPaint)
        }
        if (axisY.isFinite() && axisY in 0f..height.toFloat()) {
            canvas.drawLine(0f, axisY, width.toFloat(), axisY, axisPaint)
        }
    }

    private fun drawCanvasHint(canvas: Canvas) {
        val oldAlign = textPaint.textAlign
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(
            context.getString(R.string.graph_canvas_hint),
            width / 2f,
            height / 2f + textPaint.textSize / 2f,
            textPaint
        )
        textPaint.textAlign = oldAlign
    }

    private fun drawCurve(
        canvas: Canvas,
        function: (Double) -> Double?,
        left: Double,
        right: Double,
        bottom: Double,
        top: Double,
        cx: Float,
        cy: Float,
        unit: Float
    ) {
        val cached = explicitCurvePathCache[function]
        val path = if (cached != null &&
            cached.matches(centerX, centerY, pixelsPerUnit, width, height)
        ) {
            cached.path
        } else {
            buildAdaptiveCurvePath(function, cx, cy, unit).also { sampled ->
                explicitCurvePathCache[function] = ExplicitCurvePathCache(
                    centerX, centerY, pixelsPerUnit, width, height, sampled
                )
            }
        }
        canvas.drawPath(path, curvePaint)
    }

    private data class CurvePoint(val px: Double, val py: Double)

    /**
     * Samples at roughly four-pixel intervals, then subdivides only where the curve
     * bends, jumps or crosses an undefined region. A hard evaluation budget prevents
     * pathological equations from monopolising the UI thread.
     */
    private fun buildAdaptiveCurvePath(
        function: (Double) -> Double?,
        cx: Float,
        cy: Float,
        unit: Float
    ): Path {
        val path = Path()
        var penDown = false
        var previousY = 0.0
        var evaluations = 0
        val evaluationLimit = min(1600, max(400, width * 2))
        val baseSegments = (width / 4f).toInt().coerceIn(64, 320)

        fun sample(x: Double): CurvePoint? {
            if (evaluations >= evaluationLimit) return null
            evaluations++
            val y = function(x) ?: return null
            if (!y.isFinite()) return null
            val px = cx.toDouble() + (x - centerX) * unit
            val py = cy.toDouble() - (y - centerY) * unit
            if (!px.isFinite() || !py.isFinite() ||
                py < -height * 2.0 || py > height * 3.0
            ) return null
            return CurvePoint(px, py)
        }

        fun append(point: CurvePoint?) {
            if (point == null) {
                penDown = false
                return
            }
            if (!penDown || abs(point.py - previousY) > height * 0.85) {
                path.moveTo(point.px.toFloat(), point.py.toFloat())
            } else {
                path.lineTo(point.px.toFloat(), point.py.toFloat())
            }
            previousY = point.py
            penDown = true
        }

        fun subdivide(
            x0: Double,
            first: CurvePoint?,
            x1: Double,
            last: CurvePoint?,
            depth: Int
        ) {
            val middleX = x0 + (x1 - x0) / 2.0
            val sampledMiddle = evaluations < evaluationLimit
            val middle = if (sampledMiddle) sample(middleX) else null

            val crossesInvalidRegion = sampledMiddle && (
                (first == null) != (middle == null) ||
                    (middle == null) != (last == null)
                )
            val curvature = if (first != null && middle != null && last != null) {
                abs(middle.py - (first.py + last.py) / 2.0)
            } else {
                0.0
            }
            val steepJump = first != null && middle != null && last != null && (
                abs(first.py - middle.py) > height * 0.65 ||
                    abs(middle.py - last.py) > height * 0.65
                )
            val needsRefinement = crossesInvalidRegion || curvature > 0.8 || steepJump
            val canRefine = needsRefinement && depth < 7 &&
                evaluations < evaluationLimit - 1 &&
                (first != null || middle != null || last != null)

            if (canRefine) {
                subdivide(x0, first, middleX, middle, depth + 1)
                subdivide(middleX, middle, x1, last, depth + 1)
            } else {
                when {
                    !sampledMiddle -> append(last)
                    middle == null -> {
                        // Never join two valid endpoints across a sampled singularity.
                        append(null)
                        append(last)
                    }
                    first == null -> {
                        append(middle)
                        append(last)
                    }
                    else -> append(last)
                }
            }
        }

        val left = centerX - width / (2.0 * pixelsPerUnit)
        val right = centerX + width / (2.0 * pixelsPerUnit)
        var previousX = left
        var previousPoint = sample(left)
        append(previousPoint)

        for (index in 1..baseSegments) {
            val x = left + (right - left) * index / baseSegments
            val point = sample(x)
            subdivide(previousX, previousPoint, x, point, 0)
            previousX = x
            previousPoint = point
        }
        return path
    }

    private fun drawParametricCurve(
        canvas: Canvas,
        points: List<Pair<Double, Double>?>,
        cx: Float,
        cy: Float,
        unit: Float
    ) {
        val path = Path()
        var started = false
        var previousX = 0.0
        var previousY = 0.0

        points.forEach { point ->
            if (point == null) {
                started = false
                return@forEach
            }

            val px = cx.toDouble() + (point.first - centerX) * unit
            val py = cy.toDouble() - (point.second - centerY) * unit
            if (!px.isFinite() || !py.isFinite() ||
                px < -width * 2.0 || px > width * 3.0 ||
                py < -height * 2.0 || py > height * 3.0
            ) {
                started = false
                return@forEach
            }

            val jump = abs(px - previousX) > width * 0.45 ||
                abs(py - previousY) > height * 0.45
            if (!started || jump) {
                path.moveTo(px.toFloat(), py.toFloat())
            } else {
                path.lineTo(px.toFloat(), py.toFloat())
            }
            previousX = px
            previousY = py
            started = true
        }
        canvas.drawPath(path, curvePaint)
    }

    private fun refreshImplicitContours(
        left: Double,
        right: Double,
        bottom: Double,
        top: Double
    ) {
        implicitContourCache.clear()
        // Marching-squares evaluation can be expensive for compound expressions.
        // Cache world-space segments and recalculate after a gesture settles.
        val columns = (width / (4.5f * density)).toInt().coerceIn(32, 280)
        val rows = (height / (4.5f * density)).toInt().coerceIn(32, 420)
        plotSeries.forEachIndexed { index, series ->
            if (!series.visible) return@forEachIndexed
            val evaluate = series.implicitEvaluator ?: return@forEachIndexed
            implicitContourCache[index] = ImplicitContourSampler.sample(
                evaluate = evaluate,
                minX = left,
                maxX = right,
                minY = bottom,
                maxY = top,
                columns = columns,
                rows = rows
            )
        }
        implicitContoursDirty = false
    }

    private fun drawImplicitCurve(
        canvas: Canvas,
        segments: List<ImplicitContourSampler.Segment>,
        cx: Float,
        cy: Float,
        unit: Float
    ) {
        if (segments.isEmpty()) return

        val path = Path()
        segments.forEach { segment ->
            val x1 = cx.toDouble() + (segment.x1 - centerX) * unit
            val y1 = cy.toDouble() - (segment.y1 - centerY) * unit
            val x2 = cx.toDouble() + (segment.x2 - centerX) * unit
            val y2 = cy.toDouble() - (segment.y2 - centerY) * unit
            if (x1.isFinite() && y1.isFinite() && x2.isFinite() && y2.isFinite()) {
                path.moveTo(x1.toFloat(), y1.toFloat())
                path.lineTo(x2.toFloat(), y2.toFloat())
            }
        }
        canvas.drawPath(path, curvePaint)
    }

    private fun drawRoots(canvas: Canvas, axisY: Float, cx: Float, unit: Float) {
        if (axisY !in 0f..height.toFloat()) return
        roots.forEach { root ->
            val px = cx.toDouble() + ((root - centerX) * unit)
            if (px.isFinite() && px in 0.0..width.toDouble()) {
                canvas.drawCircle(px.toFloat(), axisY, 4f * density, rootPaint)
            }
        }
    }

    private fun drawIntersections(canvas: Canvas, cx: Float, cy: Float, unit: Float) {
        intersections.forEach { (x, y) ->
            val px = (cx.toDouble() + (x - centerX) * unit).toFloat()
            val py = (cy.toDouble() - (y - centerY) * unit).toFloat()
            if (px.isFinite() && py.isFinite() &&
                px in 0f..width.toFloat() && py in 0f..height.toFloat()
            ) {
                canvas.drawCircle(px, py, 6f * density, intersectionPaint)
                canvas.drawCircle(px, py, 6f * density, intersectionRingPaint)
            }
        }
    }

    private fun drawSelection(canvas: Canvas, cx: Float, cy: Float, unit: Float) {
        val point = selectedPoint ?: return
        val px = (cx.toDouble() + ((point.first - centerX) * unit)).toFloat()
        val py = (cy.toDouble() - ((point.second - centerY) * unit)).toFloat()
        if (!px.isFinite() || !py.isFinite() ||
            px !in 0f..width.toFloat() || py !in 0f..height.toFloat()
        ) return

        canvas.drawLine(px, 0f, px, height.toFloat(), selectionPaint)
        canvas.drawLine(0f, py, width.toFloat(), py, selectionPaint)
        canvas.drawCircle(px, py, 4f * density, rootPaint)
    }

    private fun niceStep(raw: Float): Double {
        if (!raw.isFinite() || raw <= 0f) return 1.0
        val power = 10.0.pow(floor(log10(raw.toDouble())))
        val scaled = raw / power
        val multiplier = when {
            scaled < 1.5 -> 1.0
            scaled < 3.5 -> 2.0
            scaled < 7.5 -> 5.0
            else -> 10.0
        }
        return multiplier * power
    }

    private fun label(value: Double): String =
        if (abs(value) >= 10000 || (abs(value) > 0 && abs(value) < 0.001)) {
            String.format(java.util.Locale.US, "%.2g", value)
        } else {
            String.format(java.util.Locale.US, "%.3f", value).trimEnd('0').trimEnd('.')
        }

    private fun themeColor(attribute: Int, fallback: Int): Int {
        val value = TypedValue()
        if (!context.theme.resolveAttribute(attribute, value, true)) return fallback
        return if (value.resourceId != 0) {
            runCatching { ContextCompat.getColor(context, value.resourceId) }.getOrDefault(fallback)
        } else {
            value.data
        }
    }

    private fun clampCenter(value: Double): Double = value.coerceIn(-1.0e12, 1.0e12)

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                lastX = event.x
                lastY = event.y
                moved = false
                return true
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                moved = true
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount == 1 && !scaleDetector.isInProgress) {
                    val dx = event.x - lastX
                    val dy = event.y - lastY
                    if (abs(event.x - downX) > touchSlop || abs(event.y - downY) > touchSlop) {
                        moved = true
                    }
                    if (moved) {
                        implicitAutoFitPending = false
                        centerX = clampCenter(centerX - dx / pixelsPerUnit)
                        centerY = clampCenter(centerY + dy / pixelsPerUnit)
                        invalidate()
                    }
                    lastX = event.x
                    lastY = event.y
                }
                return true
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val remainingIndex = if (event.actionIndex == 0) 1 else 0
                if (remainingIndex < event.pointerCount) {
                    lastX = event.getX(remainingIndex)
                    lastY = event.getY(remainingIndex)
                    downX = lastX
                    downY = lastY
                }
                moved = true
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (moved && plotSeries.any { it.visible && it.implicitEvaluator != null }) {
                    implicitContoursDirty = true
                    postInvalidateOnAnimation()
                }
                if (!moved && !scaleDetector.isInProgress &&
                    event.x in 0f..width.toFloat() && event.y in 0f..height.toFloat()
                ) {
                    val x = centerX + (event.x - width / 2f) / pixelsPerUnit
                    val y = centerY - (event.y - height / 2f) / pixelsPerUnit
                    selectedPoint = Pair(x, y)
                    onCoordinateSelected?.invoke(x, y)
                    invalidate()
                }
                performClick()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                moved = true
                if (plotSeries.any { it.visible && it.implicitEvaluator != null }) {
                    implicitContoursDirty = true
                    postInvalidateOnAnimation()
                }
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
