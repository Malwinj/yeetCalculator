package com.malwinj.yeetcalculator.utils

import android.content.Context
import android.graphics.Typeface
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.malwinj.yeetcalculator.R

private data class LicenseEntry(val title: String, val asset: String)

/**
 * A small native license browser. License texts stay bundled for offline access and no
 * third-party About/Licenses UI or JSON transformation library is needed.
 */
fun showOpenSourceLicenses(context: Context) {
    val licenses = listOf(
        LicenseEntry("Third-party attributions", "licenses/NOTICE.txt"),
        LicenseEntry("yeetCalculator and upstream calculation engine — BSD 3-Clause", "licenses/BSD-3-Clause.txt"),
        LicenseEntry("AndroidX, Kotlin, Material and other libraries — Apache 2.0", "licenses/Apache-2.0.txt"),
        LicenseEntry("Nunito Sans font — SIL Open Font License 1.1", "licenses/OFL.txt")
    )

    AlertDialog.Builder(context)
        .setTitle(R.string.osslicenses)
        .setItems(licenses.map { it.title }.toTypedArray()) { _, index ->
            val license = licenses[index]
            val text = try {
                context.assets.open(license.asset).bufferedReader(Charsets.UTF_8).use { it.readText() }
            } catch (_: Exception) {
                "The bundled license text could not be read."
            }
            val body = TextView(context).apply {
                this.text = text
                textSize = 13f
                typeface = Typeface.MONOSPACE
                setTextIsSelectable(true)
                val inset = (16 * resources.displayMetrics.density).toInt()
                setPadding(inset, inset, inset, inset)
            }
            val scroll = ScrollView(context).apply {
                isFillViewport = true
                addView(body)
            }
            AlertDialog.Builder(context)
                .setTitle(license.title)
                .setView(scroll)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
        .setNegativeButton(android.R.string.cancel, null)
        .show()
}
