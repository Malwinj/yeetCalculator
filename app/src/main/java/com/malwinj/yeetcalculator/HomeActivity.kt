package com.malwinj.yeetcalculator

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.malwinj.yeetcalculator.component.SharedPrefs
import com.malwinj.yeetcalculator.config.ShortcutManager
import com.malwinj.yeetcalculator.views.CalculatorActivity
import com.malwinj.yeetcalculator.views.DateCalcActivity
import com.malwinj.yeetcalculator.views.UnitConvActivity

class HomeActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ShortcutManager.addDynamicShortcuts is a worker-thread API.
        // Keep shortcut maintenance off the launch/UI thread.
        lifecycleScope.launch(Dispatchers.IO) {
            ShortcutManager(applicationContext).addAllShortcuts()
        }

        val preferredMode = getSharedPreferences(SharedPrefs.PREF_NAME, MODE_PRIVATE)
            .getString(SharedPrefs.PREFMODEKEY, getString(R.string.calculator))

        val launcherActivity = when (preferredMode) {
            getString(R.string.converter) -> UnitConvActivity::class.java
            getString(R.string.date_mode) -> DateCalcActivity::class.java
            else -> CalculatorActivity::class.java
        }

        startActivity(Intent(this, launcherActivity))
        finish()
    }
}
