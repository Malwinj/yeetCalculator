package com.malwinj.yeetcalculator.models

import androidx.lifecycle.ViewModel
import com.malwinj.yeetcalculator.enums.AngleMode
import com.malwinj.yeetcalculator.enums.CalcMode

class CalcViewModel: ViewModel(){
    var calcMode: CalcMode = CalcMode.FIRSTMODE
    var angleMode: AngleMode = AngleMode.DEGREE
    var lastSetFactBt: CalcMode = CalcMode.FIRSTMODE
    var calcModePos: Int? = null
    var varModePos: Int? = null
    var hapticPref: Boolean = true

    // Set while the expression is the untouched result of the last calculation
    var lastResult: String? = null
    // Full-precision numeric result behind the rounded value shown to the user.
    var lastPreciseResult: String? = null
}