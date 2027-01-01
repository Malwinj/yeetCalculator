package com.malwinj.yeetcalculator.views

import android.animation.ObjectAnimator
import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.MotionEvent
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.GridLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.isVisible
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textview.MaterialTextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import com.malwinj.yeetcalculator.R
import com.malwinj.yeetcalculator.component.CalcResult
import com.malwinj.yeetcalculator.component.groupThousands
import com.malwinj.yeetcalculator.component.displayNumber
import com.malwinj.yeetcalculator.component.ResultLoader
import com.malwinj.yeetcalculator.component.loadSettings
import com.malwinj.yeetcalculator.component.SharedPrefs
import com.malwinj.yeetcalculator.component.startsNewCalculation
import com.malwinj.yeetcalculator.config.CalcBaseActivity
import com.malwinj.yeetcalculator.enums.AngleMode
import com.malwinj.yeetcalculator.enums.CalcMode
import com.malwinj.yeetcalculator.models.CalcViewModel
import com.malwinj.yeetcalculator.adapters.InlineHistoryAdapter
import com.malwinj.yeetcalculator.floating.FloatingCalcActivity
import com.malwinj.yeetcalculator.utils.copyToClipboard
import com.malwinj.yeetcalculator.utils.getScreenOrientation
import com.malwinj.yeetcalculator.utils.getThemeColor
import com.malwinj.yeetcalculator.utils.hideLayoutWithAnimationF
import com.malwinj.yeetcalculator.utils.setVibOnClick
import com.malwinj.yeetcalculator.utils.showLayoutWithAnimationF
import com.malwinj.yeetcalculator.widget.CalcText
import com.malwinj.yeetcalculator.widget.CalcTextListener
import com.malwinj.yeetcalculator.widget.ParenthesesAutoCompleter

class CalculatorActivity : CalcBaseActivity(), View.OnClickListener {
    private lateinit var mviewModel: CalcViewModel
    private val mCoroutineScope = CoroutineScope(Dispatchers.Main)
    private val IOCoroutineScope = CoroutineScope(Dispatchers.IO)
    private var variable_charlist = ArrayList<String>()

    private lateinit var settingsButton: MaterialButton
    private lateinit var floatingWindowButton: MaterialButton

    private lateinit var histLauncher: ActivityResultLauncher<Intent>
    private lateinit var settingsLauncher: ActivityResultLauncher<Intent>

    private lateinit var textexpression: CalcText
    private lateinit var textres: MaterialTextView
    private lateinit var inlineHistoryList: RecyclerView
    private lateinit var inlineHistoryAdapter: InlineHistoryAdapter
    private var result: String = ""
    private val resultLoader = ResultLoader(mCoroutineScope){ Calc.evaluate(it) }

    // Buttons list
    private var button_list = ArrayList<MaterialButton>()

    // Buttons - All
    private lateinit var gradbt: MaterialButton
    private lateinit var lambertW0bt: MaterialButton
    private lateinit var histOthBt: MaterialButton

    private lateinit var anglebt: MaterialButton
    private lateinit var othconstbt: MaterialButton
    private lateinit var varBt: MaterialButton

    private lateinit var varModeButton: MaterialButton
    private lateinit var scientificModeButton: MaterialButton

    private lateinit var angleconvbt: MaterialButton
    private lateinit var factbt: MaterialButton
    private lateinit var sinbt: MaterialButton
    private lateinit var cosbt: MaterialButton
    private lateinit var tanbt: MaterialButton
    private lateinit var ebt: MaterialButton
    private lateinit var lnbt: MaterialButton
    private lateinit var logbt: MaterialButton

    // Buttons - Normal Buttons
    private lateinit var sqrootbt: MaterialButton
    private lateinit var pibt: MaterialButton
    private lateinit var leftbracbt: MaterialButton
    private lateinit var rightbracbt: MaterialButton
    private lateinit var commabt: MaterialButton
    private lateinit var spacebt: MaterialButton
    private lateinit var acbt: MaterialButton
    private lateinit var powerbt: MaterialButton
    private lateinit var percentbt: MaterialButton
    private lateinit var dividebt: MaterialButton
    private lateinit var mulbt: MaterialButton
    private lateinit var minusbt: MaterialButton
    private lateinit var plusbt: MaterialButton
    private lateinit var equalbt: MaterialButton
    private lateinit var bkspacebt: MaterialButton
    private lateinit var num7bt: MaterialButton
    private lateinit var num8bt: MaterialButton
    private lateinit var num9bt: MaterialButton
    private lateinit var num4bt: MaterialButton
    private lateinit var num5bt: MaterialButton
    private lateinit var num6bt: MaterialButton
    private lateinit var num1bt: MaterialButton
    private lateinit var num2bt: MaterialButton
    private lateinit var num3bt: MaterialButton
    private lateinit var num0bt: MaterialButton
    private lateinit var pointbt: MaterialButton

    private lateinit var angleViewbt: MaterialButton

    // Drop Misc Buttons
    private lateinit var num0second: MaterialButton
    private lateinit var point0second: MaterialButton
    private lateinit var equalbtsecond: MaterialButton

    // Drop Container
    private lateinit var dropContainer: FrameLayout
    private lateinit var dropLineContainer: LinearLayout
    private lateinit var dropImgView: ImageView

    // Main Containers - Portrait
    private lateinit var droppedBtnLyt: FrameLayout
    private lateinit var mainbuttonlyt: FrameLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        initCalculationPrefs()

        mviewModel = ViewModelProvider(this)[CalcViewModel::class.java]
        mviewModel.hapticPref = preferences.getBoolean(SharedPrefs.HAPTICKEY, true)

        modeSelector = findViewById(R.id.modeselector)
        setupModeSelector()

        angleViewbt = findViewById(R.id.currentAngleView)
        settingsButton = findViewById(R.id.settingsButton)
        floatingWindowButton = findViewById(R.id.floatingWindowButton)

        textexpression = findViewById(R.id.textexpression)
        textexpression.showSoftInputOnFocus = false
        ParenthesesAutoCompleter.attach(textexpression) {
            preferences.getBoolean(SharedPrefs.AUTO_PARENTHESES_COMPLETION, true)
        }

        textexpression.addListener(object: CalcTextListener{
            // evaluates expression on paste event
            override fun onUpdate() {
                evaluate_expr()
            }

            override fun onCutText() {
                if(textexpression.text?.isNotEmpty()!!){
                    evaluate_expr()
                }
                else{
                    textres.setText("")
                    result = textres.text.toString()
                }
            }

            override fun onSolve(selectedText: String): String {
                return runBlocking {
                    val result = withContext(Dispatchers.Default) {
                        Calc.evaluate(selectedText)
                    }
                    when(result){
                        is CalcResult.Value -> result.text
                        is CalcResult.Error -> getString(result.message)
                    }
                }
            }
        })

        val fontPref = preferences.getBoolean(SharedPrefs.SYSFONTCALCKEY, false)
        if(fontPref){
            textexpression.typeface = Typeface.DEFAULT
        }

        textres = findViewById(R.id.textres)
        setupDisplay(textexpression, textres)
        textres.tooltipText = getString(R.string.copy_result_hint)
        textres.setOnLongClickListener {
            val currentExpression = textexpression.text?.toString()
            val valueToCopy = if (currentExpression == mviewModel.lastResult) {
                mviewModel.lastPreciseResult
            } else {
                result.takeIf { it.isNotBlank() }
            }
            valueToCopy?.takeIf { it.isNotBlank() }?.let {
                copyToClipboard(it)
                true
            } ?: false
        }
        setupInlineHistory()

        if(getScreenOrientation(applicationContext) == Configuration.ORIENTATION_PORTRAIT){
            dropContainer = findViewById(R.id.dropContainer)
            dropImgView = findViewById(R.id.dropArrow)
            droppedBtnLyt = findViewById(R.id.altButtonContainer)
            mainbuttonlyt = findViewById(R.id.buttonContainer)

            dropLineContainer = findViewById(R.id.dropLineContainer)

            var rotAnimator = ObjectAnimator()
            rotAnimator.setDuration(1000)

            dropContainer.setOnClickListener { view ->

                if (!droppedBtnLyt.isVisible) {
                    rotAnimator = ObjectAnimator.ofFloat(dropImgView, "rotation", 0f, 180f)
                    rotAnimator.start()
                    hideLayoutWithAnimationF(mainbuttonlyt, dropLineContainer, mainbuttonlyt, droppedBtnLyt)
                    showLayoutWithAnimationF(droppedBtnLyt, dropLineContainer)
                } else {
                    rotAnimator = ObjectAnimator.ofFloat(dropImgView, "rotation", 180f, 0f)
                    rotAnimator.start()
                    hideLayoutWithAnimationF(droppedBtnLyt, dropLineContainer, mainbuttonlyt, droppedBtnLyt)
                    showLayoutWithAnimationF(mainbuttonlyt, dropLineContainer)
                }
            }

            num0second = findViewById(R.id.numberzerosecond)
            point0second = findViewById(R.id.pointbuttonsecond)
            equalbtsecond = findViewById(R.id.equalopsecond)

            button_list.addAll(arrayListOf(num0second, point0second, equalbtsecond))
        }

        anglebt = findViewById(R.id.anglebutton)
        othconstbt = findViewById(R.id.otherconstbutton)

        gradbt = findViewById(R.id.gradbutton)
        lambertW0bt = findViewById(R.id.lambertWzerobutton)

        setupVarModeSelector()

        // Register buttons
        sqrootbt = findViewById(R.id.sqrtbutton)
        pibt = findViewById(R.id.pibutton)
        leftbracbt = findViewById(R.id.leftbracbutton)
        rightbracbt = findViewById(R.id.rightbracbutton)
        acbt = findViewById(R.id.acbutton)
        powerbt = findViewById(R.id.powerbutton)
        percentbt = findViewById(R.id.percentbutton)
        dividebt = findViewById(R.id.divideop)
        mulbt = findViewById(R.id.mulop)
        minusbt = findViewById(R.id.minusop)
        plusbt = findViewById(R.id.plusop)
        equalbt = findViewById(R.id.equalop)
        bkspacebt = findViewById(R.id.backspacebutton)

        num7bt = findViewById(R.id.numberseven)
        num8bt = findViewById(R.id.numbereight)
        num9bt = findViewById(R.id.numbernine)
        num4bt = findViewById(R.id.numberfour)
        num5bt = findViewById(R.id.numberfive)
        num6bt = findViewById(R.id.numbersix)
        num1bt = findViewById(R.id.numberone)
        num2bt = findViewById(R.id.numbertwo)
        num3bt = findViewById(R.id.numberthree)
        num0bt = findViewById(R.id.numberzero)
        pointbt = findViewById(R.id.pointbutton)
        histOthBt = findViewById(R.id.histOthBt)

        commabt = findViewById(R.id.commabutton)
        spacebt = findViewById(R.id.spacebutton)
        angleconvbt = findViewById(R.id.angleconvbutton)
        factbt = findViewById(R.id.factbutton)
        sinbt = findViewById(R.id.sinbutton)
        cosbt = findViewById(R.id.cosbutton)
        tanbt = findViewById(R.id.tanbutton)
        ebt = findViewById(R.id.eulernumbutton)
        lnbt = findViewById(R.id.naturallogbt)
        logbt = findViewById(R.id.commonlogbt)

        // Add buttons to button list
        button_list.addAll(arrayListOf(sqrootbt, pibt, leftbracbt,
            rightbracbt, acbt, powerbt,
            percentbt, dividebt, mulbt,
            minusbt, plusbt, equalbt,
            bkspacebt, num7bt, num8bt,
            num9bt, num4bt, num5bt,
            num6bt, num1bt, num2bt,
            num3bt, num0bt, pointbt,
            angleViewbt, settingsButton, floatingWindowButton, commabt, spacebt,
            varBt, anglebt, gradbt,
            lambertW0bt, angleconvbt, factbt,
            sinbt, cosbt, tanbt,
            ebt, othconstbt, lnbt,
            logbt, histOthBt))

        setupCalcModeSelector()

        // Set on click listener for every button
        setOnClickListeners()

        setOnLongClickListeners()

        restoreModesAndConfiguration(savedInstanceState)

        histLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val data: Intent? = result.data
                if (data != null) {
                    if(data.hasExtra("expression")){
                        addExpression(data.getStringExtra("expression").toString())
                        evaluate_expr()
                    }
                    else if(data.hasExtra("result")){
                        addExpression(data.getStringExtra("result").toString())
                        evaluate_expr()
                    }
                }
            }
        }

        settingsLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()){
            val newFontPref = preferences.getBoolean(SharedPrefs.SYSFONTCALCKEY, false)
            if(newFontPref){
                textexpression.typeface = Typeface.DEFAULT
            }
            else{
                val customFont = ResourcesCompat.getFont(this, R.font.nunitosans)
                textexpression.typeface = customFont
            }
            setupDisplay(textexpression, textres)

            mviewModel.hapticPref = preferences.getBoolean(SharedPrefs.HAPTICKEY, true)
            initCalculationPrefs()

            if(textexpression.text!!.isNotEmpty())
                evaluate_expr()
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val setIntent = Intent(Intent.ACTION_MAIN)
                setIntent.addCategory(Intent.CATEGORY_HOME)
                setIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                startActivity(setIntent)
            }
        })
    }


    private fun setupInlineHistory() {
        inlineHistoryList = findViewById(R.id.inlineHistoryList)
        inlineHistoryList.layoutManager = LinearLayoutManager(this)
        inlineHistoryAdapter = InlineHistoryAdapter { expression ->
            addExpression(expression)
            evaluate_expr()
        }
        inlineHistoryList.adapter = inlineHistoryAdapter
        inlineHistoryList.isNestedScrollingEnabled = false

        Calc.m_history.histViewModel?.histArrList?.observe(this) { items ->
            inlineHistoryAdapter.show(items) {
                inlineHistoryList.scrollToPosition(0)
            }
        }
        Calc.m_history.histViewModel?.listCount?.observe(this) {
            Calc.m_history.histViewModel?.histArrList?.value = Calc.m_history.getHistoryItems()
        }
        Calc.m_history.histViewModel?.histArrList?.value = Calc.m_history.getHistoryItems()

        val handle = findViewById<View>(R.id.historyResizeHandle)
        val stops = listOf(48, 72, 108, 144).map { (it * resources.displayMetrics.density).toInt() }
        var startY = 0f
        var startHeight = inlineHistoryList.layoutParams.height
        handle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startY = event.rawY
                    startHeight = inlineHistoryList.layoutParams.height
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val lp = inlineHistoryList.layoutParams
                    lp.height = (startHeight + (startY - event.rawY).toInt())
                        .coerceIn(stops.first(), stops.last())
                    inlineHistoryList.layoutParams = lp
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val lp = inlineHistoryList.layoutParams
                    lp.height = stops.minByOrNull { kotlin.math.abs(it - lp.height) } ?: startHeight
                    inlineHistoryList.layoutParams = lp
                    true
                }
                else -> true
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::inlineHistoryAdapter.isInitialized) inlineHistoryAdapter.refreshDisplay()
    }

    override fun onPause() {
        super.onPause()
        val expression = textexpression.text.toString()

        preferences.edit {
            putString(SharedPrefs.CALCEXPR, expression)
            putBoolean(SharedPrefs.CALCEXPRISRESULT, expression == mviewModel.lastResult)
            putString(SharedPrefs.CALCPRECISERESULT, mviewModel.lastPreciseResult)
            putString(SharedPrefs.CALCANGLEMODE, mviewModel.angleMode.name)
        }
    }

    // Every mode switch creates a new activity, so the expression has to be brought back
    private fun restoreExpression(){
        val expression = preferences.getString(SharedPrefs.CALCEXPR, "").toString()
        if(expression.isEmpty()) return

        if(preferences.getString(SharedPrefs.CALCANGLEMODE, null) == AngleMode.RADIAN.name){
            mviewModel.angleMode = AngleMode.RADIAN
        }

        textexpression.setText(expression)
        textexpression.setSelection(expression.length)

        if(preferences.getBoolean(SharedPrefs.CALCEXPRISRESULT, false)){
            mviewModel.lastResult = expression
            mviewModel.lastPreciseResult = preferences.getString(SharedPrefs.CALCPRECISERESULT, expression)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(getString(R.string.text_res), textres.text.toString())

        super.onSaveInstanceState(outState)
    }

    private fun restoreModesAndConfiguration(savedInstanceState: Bundle?){
        if(savedInstanceState != null){
            textres.text = savedInstanceState.getString(getString(R.string.text_res))
            result = textres.text.toString()
        }
        else{
            restoreExpression()
        }
        Calc.angleMode = mviewModel.angleMode

        if(mviewModel.angleMode == AngleMode.DEGREE){
            angleViewbt.setText(R.string.degreetext)
            setAngleButtonsFirstMode()
        }
        else if(mviewModel.angleMode == AngleMode.RADIAN){
            angleViewbt.setText(R.string.radiantext)
            setAngleButtonsSecondMode()
        }

        calcModeSetter()
    }

    private fun setAngleButtonsFirstMode(){
        anglebt.setText(AngleMode.RADIAN.str)
        angleconvbt.setText(getString(R.string.radconvtext))
    }

    private fun setAngleButtonsSecondMode(){
        anglebt.setText(AngleMode.DEGREE.str)
        angleconvbt.setText(getString(R.string.degconvtext))
    }

    private fun initCalculationPrefs(){
        Calc.loadSettings(preferences)
    }

    private fun setupVarModeSelector(){
        varBt = findViewById(R.id.varbutton)
        varModeButton = findViewById(R.id.varModeButton)

        variable_charlist.clear()
        variable_charlist.addAll(getString(R.string.alphabets).split(","))
        variable_charlist.addAll(getString(R.string.specialsym).split(","))

        val defaultIndex = variable_charlist.indexOf("x").takeIf { it >= 0 } ?: 0
        val selectedIndex = mviewModel.varModePos
            ?.takeIf { it in variable_charlist.indices }
            ?: defaultIndex

        mviewModel.varModePos = selectedIndex
        varBt.text = variable_charlist[selectedIndex]
        updateVariableModeButton()
        varModeButton.setOnClickListener { showVariablePicker() }
    }

    private fun updateVariableModeButton(){
        val current = varBt.text.toString()
        varModeButton.text = "VAR  $current"
        varModeButton.contentDescription = getString(R.string.choose_variable_content_description, current)
    }

    private fun showVariablePicker(){
        val grid = GridLayout(this).apply {
            columnCount = 4
            setPadding(dp(4), dp(6), dp(4), dp(6))
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(grid, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.variable_picker_title)
            .setView(scroll)
            .setNegativeButton(android.R.string.cancel, null)
            .create()

        val accent = getThemeColor(R.attr.calcTextDefaultColor)
        val foreground = getThemeColor(R.attr.textExpressionColor)
        val surface = getThemeColor(R.attr.altButtonBgColor)
        val selectedSurface = getThemeColor(R.attr.altButtonClickedColor)
        val border = getThemeColor(R.attr.modeBorderColor)
        val selectedIndex = mviewModel.varModePos ?: -1

        variable_charlist.forEachIndexed { index, symbol ->
            val selected = index == selectedIndex
            val key = MaterialButton(this).apply {
                text = symbol
                textSize = 17f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(if(selected) accent else foreground)
                backgroundTintList = ColorStateList.valueOf(if(selected) selectedSurface else surface)
                strokeWidth = dp(1)
                strokeColor = ColorStateList.valueOf(if(selected) accent else border)
                cornerRadius = dp(12)
                minWidth = 0
                minHeight = 0
                insetTop = 0
                insetBottom = 0
                insetLeft = 0
                insetRight = 0
                setOnClickListener {
                    mviewModel.varModePos = index
                    varBt.text = symbol
                    updateVariableModeButton()
                    dialog.dismiss()
                }
            }
            val params = GridLayout.LayoutParams(
                GridLayout.spec(index / 4, 1),
                GridLayout.spec(index % 4, 1, 1f)
            ).apply {
                width = 0
                height = dp(52)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            grid.addView(key, params)
        }

        val maxHeight = (resources.displayMetrics.heightPixels * 0.48f).toInt()
        scroll.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            maxHeight
        )
        dialog.show()
    }

    private fun setupCalcModeSelector(){
        scientificModeButton = findViewById(R.id.scientificModeButton)

        mviewModel.calcModePos?.let { savedIndex ->
            mviewModel.calcMode = CalcMode.values().getOrNull(savedIndex) ?: CalcMode.FIRSTMODE
        }
        mviewModel.calcModePos = mviewModel.calcMode.ordinal

        scientificModeButton.setOnClickListener { showCalcModePicker() }
        updateScientificModeButton()
    }

    private fun updateScientificModeButton(){
        val mode = mviewModel.calcMode
        val pageNumber = (mode.ordinal + 1).toString().padStart(2, '0')
        scientificModeButton.text = "$pageNumber  ${mode.label.uppercase()}"
        scientificModeButton.contentDescription = getString(R.string.scientific_page_picker_description)
    }

    private fun showCalcModePicker(){
        val labels = resources.getStringArray(R.array.calcmode_array)
        val descriptions = resources.getStringArray(R.array.calcmode_descriptions)
        val grid = GridLayout(this).apply {
            columnCount = 2
            setPadding(dp(4), dp(6), dp(4), dp(6))
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val hint = TextView(this).apply {
            text = getString(R.string.scientific_page_picker_hint)
            textSize = 12f
            setTextColor(getThemeColor(R.attr.textResultColor))
            setPadding(dp(10), dp(6), dp(10), dp(10))
        }
        content.addView(hint)
        content.addView(grid, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(content, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.scientific_page_picker_title)
            .setView(scroll)
            .setNegativeButton(android.R.string.cancel, null)
            .create()

        val accent = getThemeColor(R.attr.calcTextDefaultColor)
        val foreground = getThemeColor(R.attr.textExpressionColor)
        val secondary = getThemeColor(R.attr.textResultColor)
        val surface = getThemeColor(R.attr.boxBackgroundColor)
        val selectedSurface = getThemeColor(R.attr.altButtonClickedColor)
        val border = getThemeColor(R.attr.modeBorderColor)
        val currentIndex = mviewModel.calcMode.ordinal

        labels.forEachIndexed { index, label ->
            val selected = index == currentIndex
            val card = MaterialCardView(this).apply {
                radius = dp(14).toFloat()
                cardElevation = 0f
                strokeWidth = dp(if(selected) 2 else 1)
                setStrokeColor(ColorStateList.valueOf(if(selected) accent else border))
                setCardBackgroundColor(if(selected) selectedSurface else surface)
                setRippleColor(ColorStateList.valueOf(accent))
                isClickable = true
                isFocusable = true
                contentDescription = "$label scientific functions"
            }

            val cardContent = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(8), dp(12), dp(8))
            }
            val number = TextView(this).apply {
                text = (index + 1).toString().padStart(2, '0')
                textSize = 11f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(accent)
            }
            val title = TextView(this).apply {
                text = label
                textSize = 16f
                maxLines = 1
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(if(selected) accent else foreground)
            }
            val description = TextView(this).apply {
                text = descriptions.getOrElse(index) { "" }
                textSize = 11f
                maxLines = 1
                setTextColor(secondary)
            }
            cardContent.addView(number)
            cardContent.addView(title)
            cardContent.addView(description)
            card.addView(cardContent)
            card.setOnClickListener {
                selectCalcMode(index)
                dialog.dismiss()
            }

            val columnSpan = if(index == labels.lastIndex && labels.size % 2 == 1) 2 else 1
            val params = GridLayout.LayoutParams(
                GridLayout.spec(index / 2, 1),
                GridLayout.spec(index % 2, columnSpan, 1f)
            ).apply {
                width = 0
                height = dp(88)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            grid.addView(card, params)
        }

        val maxHeight = (resources.displayMetrics.heightPixels * 0.64f).toInt()
        scroll.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            maxHeight
        )
        dialog.show()
    }

    private fun selectCalcMode(index: Int){
        val selectedMode = CalcMode.values().getOrNull(index) ?: return
        mviewModel.calcModePos = index
        mviewModel.calcMode = selectedMode
        calcModeSetter()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun calcModeSetter(){
        if(mviewModel.calcMode == CalcMode.FIRSTMODE){
            mviewModel.lastSetFactBt = mviewModel.calcMode
            setCalcButtonsFirstMode()
        }
        else if(mviewModel.calcMode == CalcMode.SECONDMODE){
            mviewModel.lastSetFactBt = mviewModel.calcMode
            setCalcButtonsSecondMode()
        }
        else if(mviewModel.calcMode == CalcMode.THIRDMODE){
            mviewModel.lastSetFactBt = mviewModel.calcMode
            setCalcButtonsThirdMode()
        }
        else if(mviewModel.calcMode == CalcMode.FOURTHMODE){
            mviewModel.lastSetFactBt = mviewModel.calcMode
            setCalcButtonsFourthMode()
        }
        else if(mviewModel.calcMode == CalcMode.FIFTHMODE){
            mviewModel.lastSetFactBt = mviewModel.calcMode
            setCalcButtonsFifthMode()
        }
        else if(mviewModel.calcMode == CalcMode.SIXTHMODE){
            setCalcButtonsSixthMode()
        }
        else if(mviewModel.calcMode == CalcMode.SEVENTHMODE){
            setCalcButtonsSeventhMode()
        }
        else if(mviewModel.calcMode == CalcMode.EIGHTMODE){
            setCalcButtonsEigthMode()
        }
        else if(mviewModel.calcMode == CalcMode.NINTHMODE){
            setCalcButtonsNinthMode()
        }

        updateScientificModeButton()

        if(textexpression.text!!.isNotEmpty())
            evaluate_expr()
    }

    fun setOnClickListeners(){
        for (bt in button_list){
            bt.setOnClickListener(this)
        }
    }

    private fun setOnLongClickListeners() {
        bkspacebt.setOnLongClickListener {
            bkspacebt.isHapticFeedbackEnabled = mviewModel.hapticPref
            deletePreviousCharacter()
            true
        }
    }

    /** Deletes the selection, or one character immediately before the cursor. */
    private fun deletePreviousCharacter() {
        val current = textexpression.text?.toString().orEmpty()
        if (current.isEmpty()) return

        val selectionStart = textexpression.selectionStart.coerceIn(0, current.length)
        val selectionEnd = textexpression.selectionEnd.coerceIn(0, current.length)
        val start = minOf(selectionStart, selectionEnd)
        val end = if (selectionStart != selectionEnd) maxOf(selectionStart, selectionEnd) else selectionStart
        val deleteStart = if (start == end) (start - 1).coerceAtLeast(0) else start
        if (deleteStart == end) return

        resultLoader.cancel()
        mviewModel.lastResult = null
        mviewModel.lastPreciseResult = null
        val updated = current.removeRange(deleteStart, end)
        textexpression.setText(updated)
        textexpression.setSelection(deleteStart)

        if (updated.isNotEmpty()) {
            evaluate_expr()
        } else {
            textres.text = ""
            result = ""
        }
    }

    private fun clearFields() {
        resultLoader.cancel()
        mviewModel.lastResult = null
        mviewModel.lastPreciseResult = null
        textexpression.setText("")
        textres.setText("")
        result = textres.text.toString()
    }

    private fun evaluate_expr(){
        resultLoader.load(textexpression.text.toString()){ res ->
            // Unfinished input is usually invalid, errors are only shown on =
            val places = preferences.getInt(SharedPrefs.DISPLAY_PRECISION_KEY, 6).coerceIn(3, 15)
            textres.text = (res as? CalcResult.Value)?.text?.let { displayNumber(it, places) } ?: ""
            result = textres.text.toString()
        }
    }

    override fun onClick(view: View?) {
        val buttonId = view?.id

        if(buttonId!= null){
            if(getScreenOrientation(this) == Configuration.ORIENTATION_PORTRAIT){
                portraitButtonHandler(buttonId)
            }
            else{
                normalButtonHandler(buttonId)
            }
        }

        setVibOnClick(applicationContext)
    }

    private fun setCalcButtonsFirstMode(){
        sqrootbt.setText(getString(R.string.sqroot))
        othconstbt.setText(getString(R.string.goldenratio))
        factbt.setText(getString(R.string.factorialtext))
        sinbt.setText(getString(R.string.sintext))
        cosbt.setText(getString(R.string.costext))
        tanbt.setText(getString(R.string.tantext))
        ebt.setText(getString(R.string.eulersnumber))
        lnbt.setText(getString(R.string.naturallogtext))
        logbt.setText(getString(R.string.commonlogtext))
    }

    private fun setCalcButtonsSecondMode(){
        sqrootbt.setText(getString(R.string.squaretext))
        othconstbt.setText(getString(R.string.eulermascheroni))
        factbt.setText(getString(R.string.modulotext))
        sinbt.setText(getString(R.string.cosectext))
        cosbt.setText(getString(R.string.sectext))
        tanbt.setText(getString(R.string.cottext))
        ebt.setText(getString(R.string.eulersnumber))
        lnbt.setText(getString(R.string.eraisedtext))
        logbt.setText(getString(R.string.tenraisedtext))
    }

    private fun setCalcButtonsThirdMode(){
        sqrootbt.setText(getString(R.string.modulustext))
        othconstbt.setText(getString(R.string.parabolicconst))
        factbt.setText(getString(R.string.cuberoottext))
        sinbt.setText(getString(R.string.invsintext))
        cosbt.setText(getString(R.string.invcostext))
        tanbt.setText(getString(R.string.invtantext))
        ebt.setText(getString(R.string.invcosectext))
        lnbt.setText(getString(R.string.invsectext))
        logbt.setText(getString(R.string.invcottext))
    }

    private fun setCalcButtonsFourthMode(){
        sqrootbt.setText(getString(R.string.signum_text))
        othconstbt.setText(getString(R.string.speedoflight))
        factbt.setText(getString(R.string.fourthroottext))
        sinbt.setText(getString(R.string.sinhtext))
        cosbt.setText(getString(R.string.coshtext))
        tanbt.setText(getString(R.string.tanhtext))
        ebt.setText(getString(R.string.cschtext))
        lnbt.setText(getString(R.string.sechtext))
        logbt.setText(getString(R.string.cothtext))
    }

    private fun setCalcButtonsFifthMode(){
        sqrootbt.setText(getString(R.string.sinc_text))
        othconstbt.setText(getString(R.string.plancksconst))
        factbt.setText(getString(R.string.powertower))
        sinbt.setText(getString(R.string.invsinhtext))
        cosbt.setText(getString(R.string.invcoshtext))
        tanbt.setText(getString(R.string.invtanhtext))
        ebt.setText(getString(R.string.invcosechtext))
        lnbt.setText(getString(R.string.invsechtext))
        logbt.setText(getString(R.string.invcothtext))
    }

    private fun setCalcButtonsSixthMode(){
        sqrootbt.setText(getString(R.string.npr_text))
        othconstbt.setText(getString(R.string.boltzmannconst))
        sinbt.setText(getString(R.string.integraltext))
        cosbt.setText(getString(R.string.derivativetext))
        tanbt.setText(getString(R.string.leftdertext))
        ebt.setText(getString(R.string.nthdertext))
        lnbt.setText(getString(R.string.fwd_difftext))
        logbt.setText(getString(R.string.rightdertext))
    }

    private fun setCalcButtonsSeventhMode(){
        sqrootbt.setText(getString(R.string.ncr_text))
        othconstbt.setText(getString(R.string.viswanathconst))
        sinbt.setText(getString(R.string.backdifftext))
        cosbt.setText(getString(R.string.eqsolvtext))
        tanbt.setText(getString(R.string.stirlingnumonetext))
        ebt.setText(getString(R.string.berntext))
        lnbt.setText(getString(R.string.worptext))
        logbt.setText(getString(R.string.strlingnumtwotext))
    }

    private fun setCalcButtonsEigthMode(){
        sqrootbt.setText(getString(R.string.kdelta_text))
        othconstbt.setText(getString(R.string.plasticconst))
        sinbt.setText(getString(R.string.sigmatext))
        cosbt.setText(getString(R.string.prodtext))
        tanbt.setText(getString(R.string.avgtext))
        ebt.setText(getString(R.string.varitext))
        lnbt.setText(getString(R.string.stditext))
        logbt.setText(getString(R.string.meantext))
    }

    private fun setCalcButtonsNinthMode(){
        sqrootbt.setText(getString(R.string.gamma))
        othconstbt.setText(getString(R.string.sgngamma))
        sinbt.setText(getString(R.string.loggamma))
        cosbt.setText(getString(R.string.erf))
        tanbt.setText(getString(R.string.erfc))
        ebt.setText(getString(R.string.digamma))
        lnbt.setText(getString(R.string.erfInv))
        logbt.setText(getString(R.string.erfcInv))
    }

    private fun angleModeSetter(){
        if(mviewModel.angleMode == AngleMode.DEGREE){
            mviewModel.angleMode= AngleMode.RADIAN
            Calc.angleMode = mviewModel.angleMode
            angleViewbt.setText(mviewModel.angleMode.str)

            setAngleButtonsSecondMode()
        }
        else{
            mviewModel.angleMode = AngleMode.DEGREE
            Calc.angleMode = mviewModel.angleMode
            angleViewbt.setText(mviewModel.angleMode.str)

            setAngleButtonsFirstMode()
        }

        if(textexpression.text!!.isNotEmpty())
            evaluate_expr()
    }

    private fun addExpression(ex: String){
        val expression = textexpression.text.toString()
        val untouchedResult = expression == mviewModel.lastResult &&
            textexpression.selectionStart == expression.length

        if(shouldStartNewCalculation(ex)){
            textexpression.setText("")
            mviewModel.lastPreciseResult = null
        } else if (untouchedResult) {
            // Keep using the exact result when an operator is appended to a rounded display.
            mviewModel.lastPreciseResult?.let { precise ->
                textexpression.setText(precise)
                textexpression.setSelection(precise.length)
            }
            mviewModel.lastPreciseResult = null
        }
        mviewModel.lastResult = null

        val start = Math.max(textexpression.selectionStart, 0)
        val end = Math.max(textexpression.selectionEnd, 0)
        textexpression.text?.replace(Math.min(start, end), Math.max(start, end), ex, 0, ex.length)
    }

    private fun shouldStartNewCalculation(ex: String): Boolean {
        val expression = textexpression.text.toString()

        return expression == mviewModel.lastResult
                && textexpression.selectionStart == expression.length
                && startsNewCalculation(ex)
                && !preferences.getBoolean(SharedPrefs.APPENDTORESULTKEY, false)
    }

    private fun setResult(){
        val expression = textexpression.text.toString()
        if(expression.isEmpty() || expression == mviewModel.lastResult) return

        resultLoader.loadNow(expression){ res ->
            when(res){
                is CalcResult.Value -> commitResult(expression, res)
                is CalcResult.Error -> {
                    textres.setText(res.message)
                    result = ""
                }
            }
        }
    }

    private fun commitResult(expression: String, res: CalcResult.Value){
        val resultText = res.text
        IOCoroutineScope.launch {
            Calc.addToHistory(expression, resultText)
        }

        val showFraction = preferences.getBoolean(SharedPrefs.SHOWFRACTIONKEY, true)

        val places = preferences.getInt(SharedPrefs.DISPLAY_PRECISION_KEY, 6).coerceIn(3, 15)
        val shownResult = displayNumber(resultText, places)
        textexpression.setText(shownResult)
        textres.text = if (showFraction) res.fraction?.let(::groupThousands) ?: shownResult else shownResult
        textexpression.setSelection(textexpression.text!!.length)

        val leftjustres = preferences.getBoolean(SharedPrefs.LEFTJUSTRES, true)

        if (leftjustres) {
            textexpression.scrollToStart()
        }

        result = shownResult
        mviewModel.lastResult = shownResult
        mviewModel.lastPreciseResult = resultText
    }

    private fun portraitButtonHandler(id: Int){
        when(id){
            R.id.numberzerosecond -> {
                addExpression(getString(R.string.zero_text))
                evaluate_expr()
            }
            R.id.pointbuttonsecond -> {
                addExpression(getString(R.string.point_text))
                evaluate_expr()
            }
            R.id.equalopsecond -> {
                setResult()
            }
            else -> {
                normalButtonHandler(id)
            }
        }
    }

    private fun normalButtonHandler(id: Int){
        handleNormalButtons(id)
        handleGeneralButtons(id)
        handleNumberButtons(id)
    }

    private fun handleNormalButtons(id: Int){
        when(id){
            R.id.anglebutton -> {
                angleModeSetter()
            }
            R.id.commabutton -> {
                addExpression(getString(R.string.commachar))
                evaluate_expr()
            }
            R.id.spacebutton -> {
                addExpression(getString(R.string.spacechar))
                evaluate_expr()
            }
            R.id.varbutton -> {
                addExpression(varBt.text.toString())
                evaluate_expr()
            }
            R.id.sqrtbutton -> {
                if(mviewModel.calcMode == CalcMode.FIRSTMODE){
                    addExpression(getString(R.string.sqrootval))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SECONDMODE){
                    addExpression(getString(R.string.square_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.THIRDMODE){
                    addExpression(getString(R.string.abs_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.FOURTHMODE){
                    addExpression(getString(R.string.signum_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.FIFTHMODE){
                    addExpression(getString(R.string.sinc_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SIXTHMODE){
                    addExpression(getString(R.string.npr_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SEVENTHMODE){
                    addExpression(getString(R.string.ncr_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.EIGHTMODE){
                    addExpression(getString(R.string.kdelta_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.NINTHMODE){
                    addExpression(getString(R.string.gamma_func))
                    evaluate_expr()
                }
            }
            R.id.angleconvbutton -> {
                if(mviewModel.angleMode == AngleMode.DEGREE){
                    addExpression(getString(R.string.rad_func))
                    evaluate_expr()
                }
                else{
                    addExpression(getString(R.string.deg_func))
                    evaluate_expr()
                }
            }
            R.id.sinbutton -> {
                if(mviewModel.calcMode == CalcMode.FIRSTMODE){
                    addExpression(getString(R.string.sine_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SECONDMODE){
                    addExpression(getString(R.string.cosec_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.THIRDMODE){
                    addExpression(getString(R.string.invsin_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.FOURTHMODE){
                    addExpression(getString(R.string.sinh_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.FIFTHMODE){
                    addExpression(getString(R.string.invsinh_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SIXTHMODE){
                    addExpression(getString(R.string.integralfunc))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SEVENTHMODE){
                    addExpression(getString(R.string.backward_difffunc))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.EIGHTMODE){
                    addExpression(getString(R.string.sigma_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.NINTHMODE){
                    addExpression(getString(R.string.loggamma_func))
                    evaluate_expr()
                }
            }
            R.id.cosbutton -> {
                if(mviewModel.calcMode == CalcMode.FIRSTMODE){
                    addExpression(getString(R.string.cosine_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SECONDMODE){
                    addExpression(getString(R.string.sec_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.THIRDMODE){
                    addExpression(getString(R.string.invcos_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.FOURTHMODE){
                    addExpression(getString(R.string.cosh_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.FIFTHMODE){
                    addExpression(getString(R.string.invcosh_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SIXTHMODE){
                    addExpression(getString(R.string.derfunc))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SEVENTHMODE){
                    addExpression(getString(R.string.eqsolvefunc))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.EIGHTMODE){
                    addExpression(getString(R.string.prod_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.NINTHMODE){
                    addExpression(getString(R.string.erf_func))
                    evaluate_expr()
                }
            }
            R.id.tanbutton -> {
                if(mviewModel.calcMode == CalcMode.FIRSTMODE){
                    addExpression(getString(R.string.tan_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SECONDMODE){
                    addExpression(getString(R.string.cot_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.THIRDMODE){
                    addExpression(getString(R.string.invtan_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.FOURTHMODE){
                    addExpression(getString(R.string.tanh_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.FIFTHMODE){
                    addExpression(getString(R.string.invtanh_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SIXTHMODE){
                    addExpression(getString(R.string.leftderfunc))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SEVENTHMODE){
                    addExpression(getString(R.string.stirlingnumfunc))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.EIGHTMODE){
                    addExpression(getString(R.string.avg_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.NINTHMODE){
                    addExpression(getString(R.string.erfc_func))
                    evaluate_expr()
                }
            }
            R.id.eulernumbutton -> {
                if(mviewModel.calcMode == CalcMode.FIRSTMODE || mviewModel.calcMode == CalcMode.SECONDMODE){
                    addExpression(getString(R.string.eulersnumber))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.THIRDMODE){
                    addExpression(getString(R.string.invcsc_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.FOURTHMODE){
                    addExpression(getString(R.string.csch_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.FIFTHMODE){
                    addExpression(getString(R.string.invcsch_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SIXTHMODE){
                    addExpression(getString(R.string.nderfunc))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SEVENTHMODE){
                    addExpression(getString(R.string.bernfunc))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.EIGHTMODE){
                    addExpression(getString(R.string.vari_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.NINTHMODE){
                    addExpression(getString(R.string.digamma_func))
                    evaluate_expr()
                }
            }
            R.id.naturallogbt -> {
                if(mviewModel.calcMode == CalcMode.FIRSTMODE){
                    addExpression(getString(R.string.naturallog_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SECONDMODE){
                    addExpression(getString(R.string.eraised_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.THIRDMODE){
                    addExpression(getString(R.string.invsec_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.FOURTHMODE){
                    addExpression(getString(R.string.sech_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.FIFTHMODE){
                    addExpression(getString(R.string.invsech_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SIXTHMODE){
                    addExpression(getString(R.string.fwd_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SEVENTHMODE){
                    addExpression(getString(R.string.worpfunc))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.EIGHTMODE){
                    addExpression(getString(R.string.stdi_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.NINTHMODE){
                    addExpression(getString(R.string.erfInv_func))
                    evaluate_expr()
                }
            }
            R.id.commonlogbt -> {
                if(mviewModel.calcMode == CalcMode.FIRSTMODE){
                    addExpression(getString(R.string.commonlog_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SECONDMODE){
                    addExpression(getString(R.string.tenraised_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.THIRDMODE){
                    addExpression(getString(R.string.invcot_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.FOURTHMODE){
                    addExpression(getString(R.string.coth_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.FIFTHMODE){
                    addExpression(getString(R.string.invcoth_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SIXTHMODE){
                    addExpression(getString(R.string.rightderfunc))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SEVENTHMODE){
                    addExpression(getString(R.string.stirlingnum2func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.EIGHTMODE){
                    addExpression(getString(R.string.mean_func))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.NINTHMODE){
                    addExpression(getString(R.string.erfcInv_func))
                    evaluate_expr()
                }
            }
            R.id.otherconstbutton -> {
                if(mviewModel.calcMode == CalcMode.FIRSTMODE){
                    addExpression(getString(R.string.goldenratio_text))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SECONDMODE){
                    addExpression(getString(R.string.eulermascheroni_text))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.THIRDMODE){
                    addExpression(getString(R.string.parabolicconstant))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.FOURTHMODE){
                    addExpression(getString(R.string.lightspeed))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.FIFTHMODE){
                    addExpression(getString(R.string.plancksconstant))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SIXTHMODE){
                    addExpression(getString(R.string.boltzmannconstnum))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SEVENTHMODE){
                    addExpression(getString(R.string.viswanathconstant))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.EIGHTMODE){
                    addExpression(getString(R.string.plasticconstant))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.NINTHMODE){
                    addExpression(getString(R.string.sgngamma_func))
                    evaluate_expr()
                }
            }
            R.id.factbutton -> {
                if(mviewModel.calcMode == CalcMode.FIRSTMODE){
                    addExpression(getString(R.string.factorialtext))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.SECONDMODE){
                    addExpression(getString(R.string.moduloop))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.THIRDMODE){
                    addExpression(getString(R.string.cuberootval))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.FOURTHMODE){
                    addExpression(getString(R.string.fourthrootval))
                    evaluate_expr()
                }
                else if(mviewModel.calcMode == CalcMode.FIFTHMODE){
                    addExpression(getString(R.string.powertower))
                    evaluate_expr()
                }
                else{
                    when (mviewModel.lastSetFactBt) {
                        CalcMode.FIRSTMODE -> {
                            addExpression(getString(R.string.factorialtext))
                            evaluate_expr()
                        }
                        CalcMode.SECONDMODE -> {
                            addExpression(getString(R.string.moduloop))
                            evaluate_expr()
                        }
                        CalcMode.THIRDMODE -> {
                            addExpression(getString(R.string.cuberootval))
                            evaluate_expr()
                        }
                        CalcMode.FOURTHMODE -> {
                            addExpression(getString(R.string.fourthrootval))
                            evaluate_expr()
                        }
                        CalcMode.FIFTHMODE -> {
                            addExpression(getString(R.string.powertower))
                            evaluate_expr()
                        }
                        else -> {
                            addExpression(getString(R.string.factorialtext))
                            evaluate_expr()
                        }
                    }
                }
            }
            R.id.gradbutton -> {
                addExpression(getString(R.string.grad_func))
                evaluate_expr()
            }
            R.id.lambertWzerobutton -> {
                addExpression(getString(R.string.lambwzero_func))
                evaluate_expr()
            }
        }
    }

    fun handleGeneralButtons(id: Int){
        when(id){
            R.id.histOthBt -> {
                val hisintent = Intent(this, HistoryActivity::class.java)
                histLauncher.launch(hisintent)
            }
            R.id.currentAngleView -> {
                angleModeSetter()
            }
            R.id.settingsButton -> {
                val settingsIntent = Intent(this, SettingsActivity::class.java)
                settingsLauncher.launch(settingsIntent)
            }
            R.id.floatingWindowButton -> {
                startActivity(Intent(this, FloatingCalcActivity::class.java))
            }
            R.id.leftbracbutton -> {
                addExpression(getString(R.string.leftbracket))
                evaluate_expr()
            }
            R.id.rightbracbutton -> {
                addExpression(getString(R.string.rightbracket))
                evaluate_expr()
            }
            R.id.pibutton -> {
                addExpression(getString(R.string.pi_text))
                evaluate_expr()
            }
            R.id.acbutton -> {
                clearFields()
            }
            R.id.powerbutton -> {
                addExpression(getString(R.string.power_text))
                evaluate_expr()
            }
            R.id.percentbutton -> {
                addExpression(getString(R.string.percent_bttext))
                evaluate_expr()
            }
            R.id.divideop -> {
                addExpression(getString(R.string.divide_expr))
                evaluate_expr()
            }
            R.id.mulop -> {
                addExpression(getString(R.string.mul_expr))
                evaluate_expr()
            }
            R.id.minusop -> {
                addExpression(getString(R.string.minusop))
                evaluate_expr()
            }
            R.id.plusop -> {
                addExpression(getString(R.string.plusop))
                evaluate_expr()
            }
            R.id.pointbutton -> {
                addExpression(getString(R.string.point_text))
                evaluate_expr()
            }
            R.id.equalop -> {
                setResult()
            }
            R.id.backspacebutton -> {
                deletePreviousCharacter()
            }
        }
    }

    private fun handleNumberButtons(id: Int){
        when(id){
            R.id.numberseven -> {
                addExpression(getString(R.string.numberseven))
                evaluate_expr()
            }
            R.id.numbereight -> {
                addExpression(getString(R.string.numbereight))
                evaluate_expr()
            }
            R.id.numbernine -> {
                addExpression(getString(R.string.numbernine))
                evaluate_expr()
            }
            R.id.numberfour -> {
                addExpression(getString(R.string.numberfour))
                evaluate_expr()
            }
            R.id.numberfive -> {
                addExpression(getString(R.string.numberfive))
                evaluate_expr()
            }
            R.id.numbersix -> {
                addExpression(getString(R.string.numbersix))
                evaluate_expr()
            }
            R.id.numberone -> {
                addExpression(getString(R.string.numberone))
                evaluate_expr()
            }
            R.id.numbertwo -> {
                addExpression(getString(R.string.numbertwo))
                evaluate_expr()
            }
            R.id.numberthree -> {
                addExpression(getString(R.string.numberthree))
                evaluate_expr()
            }
            R.id.numberzero -> {
                addExpression(getString(R.string.zero_text))
                evaluate_expr()
            }
        }
    }
    override fun onDestroy() {
        resultLoader.dispose()
        mCoroutineScope.cancel()
        super.onDestroy()
    }
}
