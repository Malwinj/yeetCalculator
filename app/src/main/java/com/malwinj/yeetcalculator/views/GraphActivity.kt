package com.malwinj.yeetcalculator.views

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import com.malwinj.yeetcalculator.R
import com.malwinj.yeetcalculator.component.EquationSolver
import com.malwinj.yeetcalculator.component.GraphFunction
import com.malwinj.yeetcalculator.component.GraphInputParser
import com.malwinj.yeetcalculator.component.ParametricInputParser
import com.malwinj.yeetcalculator.component.SharedPrefs
import com.malwinj.yeetcalculator.config.CalcBaseActivity
import com.malwinj.yeetcalculator.config.CalcView
import com.malwinj.yeetcalculator.widget.GraphPlotView
import com.malwinj.yeetcalculator.widget.ParenthesesAutoCompleter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt

/** Lightweight native-Canvas graphing: Cartesian, implicit, parametric and polar curves. */
class GraphActivity : CalcBaseActivity() {
    private data class CurveEntry(
        val id: Int,
        val label: String,
        val source: String,
        val series: GraphPlotView.PlotSeries,
        val cartesianFunctions: List<GraphFunction> = emptyList(),
        val isParametric: Boolean = false,
        val isPolar: Boolean = false,
        var visible: Boolean = true
    )

    private lateinit var expressionInput: EditText
    private lateinit var plotView: GraphPlotView
    private lateinit var status: TextView
    private lateinit var editorContent: View
    private lateinit var panelToggle: MaterialButton
    private lateinit var expressionSummary: TextView
    private lateinit var curveList: LinearLayout
    private lateinit var curveListScroll: ScrollView
    private lateinit var graphRoot: View
    private lateinit var graphCanvasContainer: View
    private lateinit var curveManagement: View
    private lateinit var actionRow: View
    private var keyboardVisible = false
    private var expressionPanelExpanded = true
    private val curveEntries = ArrayList<CurveEntry>()
    private var nextCurveId = 1
    private var editingCurveId: Int? = null
    private var addingNewCurve = false
    private var plottedSource: String? = null
    private var radians = false

    private val curveColors = intArrayOf(
        Color.rgb(54, 177, 231), Color.rgb(255, 183, 77),
        Color.rgb(188, 145, 255), Color.rgb(255, 112, 145),
        Color.rgb(102, 205, 170), Color.rgb(255, 218, 94),
        Color.rgb(114, 193, 255), Color.rgb(230, 140, 230)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        currentView = CalcView.GRAPH
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_graph)

        modeSelector = findViewById(R.id.modeselector)
        setupModeSelector()

        expressionInput = findViewById(R.id.graphExpression)
        ParenthesesAutoCompleter.attach(expressionInput) {
            preferences.getBoolean(SharedPrefs.AUTO_PARENTHESES_COMPLETION, true)
        }
        plotView = findViewById(R.id.graphPlotView)
        status = findViewById(R.id.graphStatus)
        editorContent = findViewById(R.id.graphEditorContent)
        panelToggle = findViewById(R.id.graphPanelToggle)
        expressionSummary = findViewById(R.id.graphExpressionSummary)
        curveList = findViewById(R.id.graphCurveList)
        curveListScroll = findViewById(R.id.graphCurveListScroll)
        graphRoot = findViewById(R.id.graphRoot)
        graphCanvasContainer = findViewById(R.id.graphCanvasContainer)
        curveManagement = findViewById(R.id.graphCurveManagement)
        actionRow = findViewById(R.id.graphActionRow)
        configureKeyboardAwareEditor()

        findViewById<MaterialButton>(R.id.settingsButton).setOnClickListener {
            startActivity(android.content.Intent(this, SettingsActivity::class.java))
        }

        panelToggle.setOnClickListener {
            if (keyboardVisible) {
                plotExpression()
                hideGraphKeyboard()
            } else {
                setExpressionPanelExpanded(!expressionPanelExpanded)
            }
        }
        findViewById<View>(R.id.graphPanelHeader).setOnClickListener {
            if (keyboardVisible) hideGraphKeyboard()
            else setExpressionPanelExpanded(!expressionPanelExpanded)
        }
        findViewById<MaterialButton>(R.id.graphAddCurveButton).setOnClickListener {
            beginAddingCurve()
        }
        findViewById<MaterialButton>(R.id.graphPlotButton).setOnClickListener { plotExpression() }
        findViewById<MaterialButton>(R.id.graphRootsButton).setOnClickListener { findRoots() }
        expressionInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                plotExpression()
                hideGraphKeyboard()
                true
            } else false
        }
        plotView.onCoordinateSelected = { x, y ->
            status.text = getString(
                R.string.graph_coordinates,
                formatCoordinate(x),
                formatCoordinate(y)
            )
        }
        radians = preferences.getString(SharedPrefs.CALCANGLEMODE, "DEGREE") == "RADIAN"
        if (savedInstanceState != null) {
            restoreGraphState(savedInstanceState)
        } else {
            renderCurveList()
            setExpressionPanelExpanded(true)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(STATE_CURVE_SOURCES, ArrayList(curveEntries.map { it.source }))
        outState.putBooleanArray(
            STATE_CURVE_VISIBILITY,
            BooleanArray(curveEntries.size) { index -> curveEntries[index].visible }
        )
        outState.putString(STATE_EDITOR_TEXT, expressionInput.text?.toString().orEmpty())
        outState.putString(STATE_PLOTTED_SOURCE, plottedSource)
        outState.putBoolean(STATE_PANEL_EXPANDED, expressionPanelExpanded)
        outState.putInt(STATE_EDITING_INDEX, curveEntries.indexOfFirst { it.id == editingCurveId })
        outState.putBoolean(STATE_ADDING_CURVE, addingNewCurve)
        outState.putDoubleArray(STATE_VIEWPORT, plotView.viewportState())
    }

    private fun restoreGraphState(state: Bundle) {
        val sources = state.getStringArrayList(STATE_CURVE_SOURCES).orEmpty()
        val visibility = state.getBooleanArray(STATE_CURVE_VISIBILITY)
        curveEntries.clear()
        sources.forEachIndexed { index, source ->
            val restoredEntries = runCatching { buildCurveEntries(source) }.getOrDefault(emptyList())
            restoredEntries.forEach { entry ->
                entry.visible = visibility?.getOrNull(index) ?: true
                curveEntries += entry
            }
        }
        expressionInput.setText(state.getString(STATE_EDITOR_TEXT).orEmpty())
        plottedSource = state.getString(STATE_PLOTTED_SOURCE)
        rebuildPlot()
        state.getDoubleArray(STATE_VIEWPORT)?.let(plotView::restoreViewport)
        renderCurveList()
        val editingIndex = state.getInt(STATE_EDITING_INDEX, -1)
        editingCurveId = curveEntries.getOrNull(editingIndex)?.id
        addingNewCurve = state.getBoolean(STATE_ADDING_CURVE, false)
        setExpressionPanelExpanded(state.getBoolean(STATE_PANEL_EXPANDED, true))
    }

    private fun plotExpression(): Boolean {
        val source = expressionInput.text?.toString()?.trim().orEmpty()
        if (source.isEmpty()) {
            status.text = getString(R.string.graph_empty_expression)
            setExpressionPanelExpanded(true)
            return false
        }

        return try {
            val additions = buildCurveEntries(source)
            require(additions.isNotEmpty()) { "No plottable curves" }

            when {
                editingCurveId != null -> {
                    val index = curveEntries.indexOfFirst { it.id == editingCurveId }
                    require(index >= 0) { "The selected curve no longer exists" }
                    curveEntries.removeAt(index)
                    curveEntries.addAll(index, additions)
                }
                addingNewCurve -> curveEntries.addAll(additions)
                else -> {
                    curveEntries.clear()
                    curveEntries.addAll(additions)
                }
            }

            editingCurveId = null
            addingNewCurve = false
            plottedSource = source
            rebuildPlot()
            renderCurveList()
            status.text = when {
                additions.any { it.isPolar } ->
                    getString(R.string.graph_polar_plotted)
                additions.any { it.isParametric } ->
                    getString(R.string.graph_parametric_plotted)
                additions.size > 1 ->
                    getString(R.string.graph_plotted_multiple, additions.size)
                additions.singleOrNull()?.cartesianFunctions?.firstOrNull()?.isImplicit == true ->
                    getString(R.string.graph_implicit_plotted)
                else -> getString(R.string.graph_plotted)
            }
            setExpressionPanelExpanded(false)
            true
        } catch (_: Exception) {
            status.text = getString(R.string.graph_invalid_expression)
            setExpressionPanelExpanded(true)
            false
        }
    }

    private fun buildCurveEntries(source: String): List<CurveEntry> {
        val parsed = ParametricInputParser.parse(GraphInputParser.split(source))
        val result = ArrayList<CurveEntry>()

        parsed.cartesianExpressions.forEach { expression ->
            val graph = GraphFunction(expression, radians)
            graph.plotComponents.forEach { component ->
                val series = if (component.isImplicit) {
                    GraphPlotView.PlotSeries(implicitEvaluator = component::valueAt)
                } else {
                    GraphPlotView.PlotSeries(explicitEvaluator = component::valueAt)
                }
                val domain = parsed.cartesianXRange ?: (-5.0 to 5.0)
                val sourceBlock = buildString {
                    append(component.sourceExpression)
                    if (parsed.cartesianXRange != null) {
                        append('\n').append("x=")
                            .append(formatPrecise(domain.first))
                            .append("..")
                            .append(formatPrecise(domain.second))
                    }
                }
                result += CurveEntry(
                    id = nextCurveId++,
                    label = curveLabel(
                        if (component.isImplicit) getString(R.string.graph_implicit_type)
                        else getString(R.string.graph_cartesian_type),
                        sourceBlock
                    ),
                    source = sourceBlock,
                    series = series.copy(domainStart = domain.first, domainEnd = domain.second),
                    cartesianFunctions = listOf(component)
                )
            }
        }

        parsed.parametricCurves.forEach { curve ->
            val sourceBlock = buildString {
                append("x(t)=").append(curve.xSource)
                append('\n').append("y(t)=").append(curve.ySource)
                if (!isDefaultRange(curve.parameterStart, curve.parameterEnd, 0.0, 12.0 * PI)) {
                    append('\n').append(parameterDirective(curve.parameterStart, curve.parameterEnd))
                }
            }
            result += CurveEntry(
                id = nextCurveId++,
                label = curveLabel(getString(R.string.graph_parametric_type), sourceBlock),
                source = sourceBlock,
                series = GraphPlotView.PlotSeries(
                    parametricEvaluator = curve::pointAt,
                    parameterStart = curve.parameterStart,
                    parameterEnd = curve.parameterEnd
                ),
                isParametric = true
            )
        }

        parsed.polarCurves.forEach { curve ->
            val sourceBlock = buildString {
                append("r(t)=").append(curve.radiusSource)
                if (!isDefaultRange(curve.parameterStart, curve.parameterEnd, 0.0, 2.0 * PI)) {
                    append('\n').append(parameterDirective(curve.parameterStart, curve.parameterEnd))
                }
            }
            result += CurveEntry(
                id = nextCurveId++,
                label = curveLabel(getString(R.string.graph_polar_type), sourceBlock),
                source = sourceBlock,
                series = GraphPlotView.PlotSeries(
                    parametricEvaluator = curve::pointAt,
                    parameterStart = curve.parameterStart,
                    parameterEnd = curve.parameterEnd
                ),
                isParametric = true,
                isPolar = true
            )
        }
        return result
    }

    private fun rebuildPlot() {
        plotView.setFunctions(curveEntries.map { it.series.copy(visible = it.visible) })
        updateCurveSummary()
    }

    private fun renderCurveList() {
        curveList.removeAllViews()
        if (curveEntries.isEmpty()) {
            val empty = TextView(this).apply {
                text = getString(R.string.graph_curve_list_empty)
                textSize = 12f
                setTextColor(resolveThemeColor(R.attr.textResultColor, Color.LTGRAY))
                setPadding(dp(4), dp(4), dp(4), dp(8))
            }
            curveList.addView(empty)
            curveList.post {
                val params = curveListScroll.layoutParams
                params.height = curveList.measuredHeight.coerceAtMost(dp(132))
                curveListScroll.layoutParams = params
            }
            return
        }

        curveEntries.forEachIndexed { index, entry ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(7), dp(3), dp(4), dp(3))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(12).toFloat()
                    setColor(Color.argb(22, 128, 128, 128))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(44)
                ).apply { bottomMargin = dp(4) }
            }

            val dot = TextView(this).apply {
                text = "●"
                textSize = 13f
                setTextColor(curveColors[index % curveColors.size])
                gravity = Gravity.CENTER
            }
            row.addView(dot, LinearLayout.LayoutParams(dp(20), dp(36)))

            val label = TextView(this).apply {
                text = entry.label
                textSize = 12f
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                gravity = Gravity.CENTER_VERTICAL
                setTextColor(resolveThemeColor(R.attr.calcTextDefaultColor, Color.WHITE))
                alpha = if (entry.visible) 1f else 0.48f
            }
            row.addView(label, LinearLayout.LayoutParams(0, dp(36), 1f))

            row.addView(
                actionButton(
                    if (entry.visible) getString(R.string.graph_curve_hide)
                    else getString(R.string.graph_curve_show)
                ) {
                    entry.visible = !entry.visible
                    plotView.setSeriesVisibility(index, entry.visible)
                    renderCurveList()
                    updateCurveSummary()
                },
                LinearLayout.LayoutParams(dp(54), dp(34))
            )
            row.addView(
                actionButton(getString(R.string.graph_curve_edit)) {
                    editingCurveId = entry.id
                    addingNewCurve = false
                    expressionInput.setText(entry.source)
                    expressionInput.setSelection(expressionInput.text?.length ?: 0)
                    setExpressionPanelExpanded(true)
                    focusGraphEditor()
                },
                LinearLayout.LayoutParams(dp(44), dp(34)).apply { marginStart = dp(3) }
            )
            row.addView(
                actionButton("×", getString(R.string.graph_curve_delete)) {
                    curveEntries.removeAll { it.id == entry.id }
                    editingCurveId = null
                    rebuildPlot()
                    renderCurveList()
                    status.text = getString(R.string.graph_curve_removed)
                },
                LinearLayout.LayoutParams(dp(36), dp(34)).apply { marginStart = dp(3) }
            )
            curveList.addView(row)
        }
        curveList.post {
            val params = curveListScroll.layoutParams
            params.height = curveList.measuredHeight.coerceAtMost(dp(132))
            curveListScroll.layoutParams = params
        }
    }

    private fun actionButton(
        title: String,
        description: String = title,
        action: () -> Unit
    ): TextView = TextView(this).apply {
        text = title
        contentDescription = description
        textSize = 11f
        gravity = Gravity.CENTER
        isClickable = true
        isFocusable = true
        setPadding(dp(3), 0, dp(3), 0)
        setTextColor(resolveThemeColor(R.attr.calcTextDefaultColor, Color.WHITE))
        val selectable = TypedValue()
        if (theme.resolveAttribute(android.R.attr.selectableItemBackground, selectable, true) &&
            selectable.resourceId != 0
        ) setBackgroundResource(selectable.resourceId)
        setOnClickListener { action() }
    }

    private fun beginAddingCurve() {
        editingCurveId = null
        addingNewCurve = true
        expressionInput.setText("")
        setExpressionPanelExpanded(true)
        focusGraphEditor()
        status.text = getString(R.string.graph_add_curve_hint)
    }

    private fun updateCurveSummary() {
        val visibleCount = curveEntries.count { it.visible }
        expressionSummary.text = resources.getQuantityString(
            R.plurals.graph_curve_count, visibleCount, visibleCount
        )
    }

    private fun findRoots() {
        val source = expressionInput.text?.toString()?.trim().orEmpty()
        if (source.isNotEmpty() && source != plottedSource) {
            if (!plotExpression()) return
        }
        val visibleEntries = curveEntries.filter { it.visible }
        val cartesian = visibleEntries.flatMap { it.cartesianFunctions }
        if (cartesian.isEmpty()) {
            status.text = getString(R.string.graph_roots_cartesian_only)
            return
        }

        val range = plotView.visibleXRange()
        val roots = cartesian.flatMap { function ->
            EquationSolver.findRealRoots(function::valueAt, range.first, range.second)
        }.distinct().sorted()
        plotView.setRoots(roots)

        val explicit = cartesian.filterNot { it.isImplicit }
        val intersections = ArrayList<Pair<Double, Double>>()
        for (first in explicit.indices) {
            for (second in first + 1 until explicit.size) {
                intersections += EquationSolver.findIntersections(
                    explicit[first]::valueAt,
                    explicit[second]::valueAt,
                    range.first,
                    range.second
                )
            }
        }
        plotView.setIntersections(intersections)

        val hasImplicit = cartesian.any { it.isImplicit }
        val rootText = if (roots.isEmpty()) {
            if (hasImplicit) getString(R.string.graph_no_x_intercepts)
            else getString(R.string.graph_no_roots)
        } else {
            val prefix = if (hasImplicit) R.string.graph_x_intercepts_prefix
            else R.string.graph_roots_prefix
            getString(prefix) + " " + roots.joinToString(", ") { formatCoordinate(it) }
        }
        val intersectionText = if (intersections.isEmpty()) "" else
            getString(R.string.graph_intersections_prefix) + " " +
                intersections.joinToString("; ") {
                    "(" + formatCoordinate(it.first) + ", " + formatCoordinate(it.second) + ")"
                }
        val additionalModes = visibleEntries.any { it.isParametric }
        val modeNote = if (additionalModes) "\n" + getString(R.string.graph_roots_cartesian_note) else ""
        status.text = (if (intersectionText.isEmpty()) rootText else rootText + "\n" + intersectionText) + modeNote
    }

    private fun curveLabel(type: String, source: String): String {
        val compact = source.replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
        val short = if (compact.length > 38) compact.take(35) + "…" else compact
        return type + "  " + short
    }

    private fun parameterDirective(start: Double, end: Double): String =
        "t=" + formatPrecise(start) + ".." + formatPrecise(end)

    private fun formatPrecise(value: Double): String = String.format(Locale.US, "%.12g", value)

    private fun isDefaultRange(
        start: Double,
        end: Double,
        defaultStart: Double,
        defaultEnd: Double
    ): Boolean = abs(start - defaultStart) < 1e-10 && abs(end - defaultEnd) < 1e-10

    private fun setExpressionPanelExpanded(expanded: Boolean) {
        expressionPanelExpanded = expanded
        editorContent.visibility = if (expanded) View.VISIBLE else View.GONE
        panelToggle.setText(
            if (expanded) R.string.graph_panel_done else R.string.graph_panel_edit
        )
        panelToggle.contentDescription = getString(
            if (expanded) R.string.graph_panel_collapse else R.string.graph_panel_expand
        )
    }

    /**
     * Give the expression editor the whole usable screen while the IME is open.
     * The plot and secondary actions return as soon as the keyboard is dismissed.
     */
    private fun configureKeyboardAwareEditor() {
        ViewCompat.setOnApplyWindowInsetsListener(graphRoot) { _, insets ->
            val visible = insets.isVisible(WindowInsetsCompat.Type.ime())
            if (keyboardVisible != visible) {
                keyboardVisible = visible
                graphCanvasContainer.visibility = if (visible) View.GONE else View.VISIBLE
                curveManagement.visibility = if (visible) View.GONE else View.VISIBLE
                actionRow.visibility = if (visible) View.GONE else View.VISIBLE
                status.visibility = if (visible) View.GONE else View.VISIBLE
                if (visible) {
                    panelToggle.setText(R.string.graph_plot)
                    panelToggle.contentDescription = getString(R.string.graph_plot)
                } else {
                    setExpressionPanelExpanded(expressionPanelExpanded)
                }
            }
            insets
        }
        ViewCompat.requestApplyInsets(graphRoot)
    }

    private fun focusGraphEditor() {
        expressionInput.requestFocus()
        expressionInput.post {
            (getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager)
                ?.showSoftInput(expressionInput, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun hideGraphKeyboard() {
        (getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager)
            ?.hideSoftInputFromWindow(expressionInput.windowToken, 0)
        expressionInput.clearFocus()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    private fun resolveThemeColor(attribute: Int, fallback: Int): Int {
        val value = TypedValue()
        if (!theme.resolveAttribute(attribute, value, true)) return fallback
        return if (value.resourceId != 0) {
            runCatching { ContextCompat.getColor(this, value.resourceId) }.getOrDefault(fallback)
        } else {
            value.data
        }
    }

    private fun formatCoordinate(value: Double): String =
        String.format(Locale.US, "%.6g", value)

    private companion object {
        const val STATE_CURVE_SOURCES = "graph.curveSources"
        const val STATE_CURVE_VISIBILITY = "graph.curveVisibility"
        const val STATE_EDITOR_TEXT = "graph.editorText"
        const val STATE_PLOTTED_SOURCE = "graph.plottedSource"
        const val STATE_PANEL_EXPANDED = "graph.panelExpanded"
        const val STATE_EDITING_INDEX = "graph.editingIndex"
        const val STATE_ADDING_CURVE = "graph.addingCurve"
        const val STATE_VIEWPORT = "graph.viewport"
    }
}
