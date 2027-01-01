package com.malwinj.yeetcalculator

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.malwinj.yeetcalculator.component.migrateLocalizedPrefs

class YeetCalculatorApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        migrateLocalizedPrefs()
    }
}
