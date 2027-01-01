package com.malwinj.yeetcalculator.floating

import android.content.Context
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import com.malwinj.yeetcalculator.R

fun Context.withSavedTheme(): Context = ContextThemeWrapper(this, R.style.Theme_YeetCalculator).apply {
    applyOverrideConfiguration(Configuration().apply {
        fontScale = 0f
        uiMode = Configuration.UI_MODE_NIGHT_YES
    })
}
